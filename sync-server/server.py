#!/usr/bin/env python3
"""轻记账同步服务。

接收 App 发来的完整账本快照，按 设备/年度 分目录归档，每个目录只保留最近 N 份。
仅依赖 Python 标准库，方便放在家里的 Docker 里长期运行。
"""
import hmac
import json
import os
import re
import threading
from datetime import datetime
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import urlparse

TOKEN = os.environ.get("SYNC_TOKEN", "change-me")
DATA_DIR = os.environ.get("DATA_DIR", "/data")
KEEP_FILES = max(1, int(os.environ.get("KEEP_FILES", "7")))
MAX_BODY = int(os.environ.get("MAX_BODY", str(32 * 1024 * 1024)))
PORT = int(os.environ.get("PORT", "8787"))
LOCK = threading.Lock()


def iso_now() -> str:
    return datetime.now().astimezone().isoformat(timespec="seconds")


def safe_name(value: str, fallback: str) -> str:
    cleaned = re.sub(r"[^A-Za-z0-9_.-]", "_", value or "").strip("._")
    return (cleaned or fallback)[:64]


def year_of(value: str) -> int:
    match = re.match(r"(\d{4})", value or "")
    if match:
        year = int(match.group(1))
        if 2000 <= year <= 2100:
            return year
    return datetime.now().year


def device_summary() -> list:
    if not os.path.isdir(DATA_DIR):
        return []
    result = []
    for device in sorted(os.listdir(DATA_DIR)):
        device_dir = os.path.join(DATA_DIR, device)
        if not os.path.isdir(device_dir):
            continue
        years = []
        for year in sorted(os.listdir(device_dir), reverse=True):
            year_dir = os.path.join(device_dir, year)
            if not os.path.isdir(year_dir):
                continue
            files = sorted(name for name in os.listdir(year_dir) if name.endswith(".json"))
            years.append({"year": year, "files": len(files), "latest": files[-1] if files else None})
        result.append({"device": device, "years": years})
    return result


def cleanup(year_dir: str) -> int:
    files = sorted(
        (name for name in os.listdir(year_dir) if name.endswith(".json")),
        reverse=True,
    )
    for name in files[KEEP_FILES:]:
        try:
            os.remove(os.path.join(year_dir, name))
        except OSError:
            pass
    return min(len(files), KEEP_FILES)


class Handler(BaseHTTPRequestHandler):
    server_version = "JizhangSync/1.0"
    protocol_version = "HTTP/1.1"

    def log_message(self, fmt, *args):
        print(f"[{iso_now()}] {self.address_string()} {fmt % args}", flush=True)

    def _send(self, code: int, body: bytes, content_type: str):
        self.send_response(code)
        self.send_header("Content-Type", content_type)
        self.send_header("Content-Length", str(len(body)))
        self.send_header("Cache-Control", "no-store")
        self.end_headers()
        self.wfile.write(body)

    def _json(self, code: int, payload: dict):
        body = json.dumps(payload, ensure_ascii=False, indent=2).encode("utf-8")
        self._send(code, body, "application/json; charset=utf-8")

    def _authorized(self) -> bool:
        header = self.headers.get("Authorization", "")
        expected = f"Bearer {TOKEN}"
        return hmac.compare_digest(header.encode("utf-8"), expected.encode("utf-8"))

    def do_GET(self):
        path = urlparse(self.path).path
        if path == "/health":
            return self._json(200, {"ok": True, "service": "jizhang-sync", "time": iso_now()})
        if path == "/":
            devices = device_summary()
            rows = []
            for device in devices:
                years = "".join(
                    f"<li>{y['year']} 年 · {y['files']} 份 · 最新 {y['latest'] or '-'}</li>"
                    for y in device["years"]
                )
                rows.append(f"<h3>{device['device']}</h3><ul>{years or '<li>暂无备份</li>'}</ul>")
            html = (
                "<!doctype html><meta charset='utf-8'><title>轻记账同步服务</title>"
                "<style>body{font-family:system-ui;max-width:720px;margin:40px auto;padding:0 16px;"
                "color:#1b2430}code{background:#f2f4f7;padding:2px 6px;border-radius:6px}</style>"
                "<h1>轻记账同步服务</h1>"
                f"<p>运行中 · 保留最近 <b>{KEEP_FILES}</b> 份 · 数据目录 <code>{DATA_DIR}</code></p>"
                "<p>接口：<code>POST /api/sync</code>（需要 Bearer 令牌）</p>"
                f"{''.join(rows) or '<p>还没有任何设备同步过。</p>'}"
            )
            return self._send(200, html.encode("utf-8"), "text/html; charset=utf-8")
        if path == "/api/devices":
            if not self._authorized():
                return self._json(401, {"ok": False, "error": "invalid token"})
            return self._json(200, {"ok": True, "devices": device_summary()})
        return self._json(404, {"ok": False, "error": "not found"})

    def do_POST(self):
        if urlparse(self.path).path != "/api/sync":
            return self._json(404, {"ok": False, "error": "not found"})
        if not self._authorized():
            return self._json(401, {"ok": False, "error": "invalid token"})

        try:
            length = int(self.headers.get("Content-Length", "0"))
        except ValueError:
            length = 0
        if length <= 0 or length > MAX_BODY:
            return self._json(413, {"ok": False, "error": "invalid body size"})

        try:
            payload = json.loads(self.rfile.read(length).decode("utf-8"))
            ledger = payload["ledger"]
            if not isinstance(ledger, dict):
                raise ValueError("ledger must be object")
        except Exception as error:
            return self._json(400, {"ok": False, "error": f"invalid json: {error}"})

        device = safe_name(
            self.headers.get("X-Device-Id", "") or str(payload.get("deviceId", "")),
            "unknown-device",
        )
        year = year_of(str(payload.get("exportedAt", "")))
        year_dir = os.path.join(DATA_DIR, device, str(year))

        stamp = datetime.now()
        filename = f"ledger-{stamp:%Y%m%d-%H%M%S}.json"
        with LOCK:
            os.makedirs(year_dir, exist_ok=True)
            target = os.path.join(year_dir, filename)
            if os.path.exists(target):
                filename = f"ledger-{stamp:%Y%m%d-%H%M%S}-{int(stamp.timestamp() * 1000) % 1000:03d}.json"
                target = os.path.join(year_dir, filename)

            stored = {
                "deviceId": device,
                "deviceName": str(payload.get("deviceName", ""))[:80],
                "exportedAt": str(payload.get("exportedAt", ""))[:40],
                "receivedAt": iso_now(),
                "ledger": ledger,
            }
            temp = target + ".tmp"
            with open(temp, "w", encoding="utf-8") as handle:
                json.dump(stored, handle, ensure_ascii=False, indent=2)
                handle.flush()
                os.fsync(handle.fileno())
            os.replace(temp, target)
            kept = cleanup(year_dir)

        relative = os.path.join(device, str(year), filename).replace(os.sep, "/")
        print(f"[{iso_now()}] synced {relative} (kept {kept})", flush=True)
        return self._json(
            200,
            {
                "ok": True,
                "file": relative,
                "year": year,
                "kept": kept,
                "receivedAt": iso_now(),
            },
        )


def main():
    os.makedirs(DATA_DIR, exist_ok=True)
    server = ThreadingHTTPServer(("0.0.0.0", PORT), Handler)
    print(f"jizhang-sync listening on :{PORT}, data={DATA_DIR}, keep={KEEP_FILES}", flush=True)
    server.serve_forever()


if __name__ == "__main__":
    main()
