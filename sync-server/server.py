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
UPDATE_DIR = os.environ.get("UPDATE_DIR", "/update")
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


def as_int(value) -> int:
    try:
        return int(value or 0)
    except (TypeError, ValueError):
        return 0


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


def mask_device(device: str) -> str:
    if re.fullmatch(r"1[3-9]\d{9}", device):
        return device[:3] + "****" + device[7:]
    return device


def ledger_revision(stored: dict) -> int:
    """账本变更时间：优先用上传方给的 ledgerUpdatedAt，旧备份回退到条目里的最新时间。"""
    value = as_int(stored.get("ledgerUpdatedAt"))
    if value > 0:
        return value
    ledger = stored.get("ledger")
    if not isinstance(ledger, dict):
        return 0
    times = []
    for record in ledger.get("records") or []:
        if isinstance(record, dict):
            times.append(as_int(record.get("createdAt")))
    for record in ledger.get("familyRecords") or []:
        if isinstance(record, dict):
            times.append(max(as_int(record.get("createdAt")), as_int(record.get("updatedAt"))))
    deleted = ledger.get("familyDeleted")
    if isinstance(deleted, dict):
        times.extend(as_int(item) for item in deleted.values())
    return max(times) if times else 0


def latest_snapshot(device: str):
    """返回该手机号记录最新的快照：先比账本变更时间，再比文件时间。"""
    device_dir = os.path.join(DATA_DIR, device)
    if not os.path.isdir(device_dir):
        return None
    newest = None
    for root, _dirs, files in os.walk(device_dir):
        for name in files:
            if not name.endswith(".json"):
                continue
            path = os.path.join(root, name)
            try:
                mtime = os.path.getmtime(path)
                with open(path, "r", encoding="utf-8") as handle:
                    stored = json.load(handle)
            except (OSError, ValueError):
                continue
            if not isinstance(stored, dict):
                continue
            rank = (ledger_revision(stored), mtime)
            if newest is None or rank > newest[0]:
                newest = (rank, path, stored)
    if newest is None:
        return None
    relative = os.path.relpath(newest[1], DATA_DIR).replace(os.sep, "/")
    return relative, newest[2]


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


FAMILY_FILE = os.path.join(DATA_DIR, "family.json")


def _record_time(record: dict) -> int:
    try:
        return int(record.get("updatedAt") or record.get("createdAt") or 0)
    except (TypeError, ValueError):
        return 0


def merge_family(existing: dict, incoming: dict) -> dict:
    records = {}
    for source in (existing.get("records"), incoming.get("records")):
        if not isinstance(source, list):
            continue
        for record in source:
            if not isinstance(record, dict):
                continue
            record_id = str(record.get("id", ""))[:64]
            if not record_id:
                continue
            current = records.get(record_id)
            if current is None or _record_time(record) > _record_time(current):
                records[record_id] = record

    deleted = {}
    for source in (existing.get("deleted"), incoming.get("deleted")):
        if not isinstance(source, dict):
            continue
        for record_id, value in source.items():
            record_id = str(record_id)[:64]
            try:
                stamp = int(value)
            except (TypeError, ValueError):
                continue
            if record_id and stamp > deleted.get(record_id, 0):
                deleted[record_id] = stamp

    kept = [
        record
        for record_id, record in records.items()
        if deleted.get(record_id, 0) < _record_time(record)
    ]
    kept.sort(key=lambda item: (str(item.get("date", "")), _record_time(item)))
    return {"records": kept, "deleted": deleted}


def load_family() -> dict:
    try:
        with open(FAMILY_FILE, "r", encoding="utf-8") as handle:
            data = json.load(handle)
        if isinstance(data, dict):
            return data
    except (OSError, ValueError):
        pass
    return {"records": [], "deleted": {}}


def save_family(data: dict) -> None:
    os.makedirs(DATA_DIR, exist_ok=True)
    temp = FAMILY_FILE + ".tmp"
    with open(temp, "w", encoding="utf-8") as handle:
        json.dump(data, handle, ensure_ascii=False, indent=2)
        handle.flush()
        os.fsync(handle.fileno())
    os.replace(temp, FAMILY_FILE)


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

    def _update_manifest(self):
        """读取更新目录里的 version.json；没有清单时返回 None。"""
        try:
            with open(os.path.join(UPDATE_DIR, "version.json"), "r", encoding="utf-8") as handle:
                data = json.load(handle)
        except (OSError, ValueError):
            return None
        if isinstance(data, dict) and int(data.get("versionCode") or 0) > 0 and data.get("apk"):
            return data
        return None

    def _serve_update_manifest(self):
        manifest = self._update_manifest()
        if manifest is None:
            return self._json(404, {"ok": False, "error": "no update manifest"})
        payload = dict(manifest)
        payload.setdefault("ok", True)
        return self._json(200, payload)

    def _serve_update_apk(self):
        manifest = self._update_manifest()
        name = safe_name(str(manifest.get("apk", "")), "") if manifest else ""
        if not name.endswith(".apk"):
            return self._json(404, {"ok": False, "error": "no apk"})
        path = os.path.join(UPDATE_DIR, name)
        try:
            size = os.path.getsize(path)
            handle = open(path, "rb")
        except OSError:
            return self._json(404, {"ok": False, "error": "no apk"})
        self.send_response(200)
        self.send_header("Content-Type", "application/vnd.android.package-archive")
        self.send_header("Content-Length", str(size))
        self.send_header("Content-Disposition", f'attachment; filename="{name}"')
        self.send_header("Cache-Control", "no-store")
        self.end_headers()
        try:
            with handle:
                while True:
                    chunk = handle.read(64 * 1024)
                    if not chunk:
                        break
                    self.wfile.write(chunk)
        except (BrokenPipeError, ConnectionResetError):
            pass

    def do_GET(self):
        path = urlparse(self.path).path
        if path == "/health":
            return self._json(200, {"ok": True, "service": "jizhang-sync", "time": iso_now()})
        if path == "/api/version":
            return self._serve_update_manifest()
        if path in ("/api/apk", "/jizhang.apk"):
            # /jizhang.apk 让清单里的相对路径在静态站点和内置服务下都能用
            return self._serve_update_apk()
        if path == "/":
            devices = device_summary()
            rows = []
            for device in devices:
                years = "".join(
                    f"<li>{y['year']} 年 · {y['files']} 份 · 最新 {y['latest'] or '-'}</li>"
                    for y in device["years"]
                )
                rows.append(f"<h3>{mask_device(device['device'])}</h3><ul>{years or '<li>暂无备份</li>'}</ul>")
            html = (
                "<!doctype html><meta charset='utf-8'><title>轻记账同步服务</title>"
                "<style>body{font-family:system-ui;max-width:720px;margin:40px auto;padding:0 16px;"
                "color:#1b2430}code{background:#f2f4f7;padding:2px 6px;border-radius:6px}</style>"
                "<h1>轻记账同步服务</h1>"
                f"<p>运行中 · 保留最近 <b>{KEEP_FILES}</b> 份 · 数据目录 <code>{DATA_DIR}</code></p>"
                f"<p>家庭账本：<b>{len(load_family().get('records', []))}</b> 笔（跨设备合并）</p>"
                "<p>接口：<code>POST /api/sync</code>（需要 Bearer 令牌）</p>"
                f"{''.join(rows) or '<p>还没有任何设备同步过。</p>'}"
            )
            return self._send(200, html.encode("utf-8"), "text/html; charset=utf-8")
        if path == "/api/devices":
            if not self._authorized():
                return self._json(401, {"ok": False, "error": "invalid token"})
            return self._json(200, {"ok": True, "devices": device_summary()})
        if path == "/api/family":
            if not self._authorized():
                return self._json(401, {"ok": False, "error": "invalid token"})
            with LOCK:
                family = load_family()
            return self._json(
                200,
                {
                    "ok": True,
                    "records": family.get("records", []),
                    "deleted": family.get("deleted", {}),
                },
            )
        if path == "/api/backup/latest":
            if not self._authorized():
                return self._json(401, {"ok": False, "error": "invalid token"})
            device = safe_name(self.headers.get("X-Device-Id", ""), "")
            if not device:
                return self._json(400, {"ok": False, "error": "missing device id"})
            with LOCK:
                latest = latest_snapshot(device)
            if latest is None:
                return self._json(404, {"ok": False, "error": "no backup"})
            relative, stored = latest
            return self._json(
                200,
                {
                    "ok": True,
                    "file": relative,
                    "deviceName": stored.get("deviceName", ""),
                    "receivedAt": stored.get("receivedAt", ""),
                    "ledgerUpdatedAt": ledger_revision(stored),
                    "ledger": stored.get("ledger", {}),
                },
            )
        return self._json(404, {"ok": False, "error": "not found"})

    def do_POST(self):
        path = urlparse(self.path).path
        if path not in ("/api/sync", "/api/family"):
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
            if not isinstance(payload, dict):
                raise ValueError("payload must be object")
        except Exception as error:
            return self._json(400, {"ok": False, "error": f"invalid json: {error}"})

        if path == "/api/family":
            incoming = {
                "records": payload.get("records", []),
                "deleted": payload.get("deleted", {}),
            }
            if not isinstance(incoming["records"], list) or not isinstance(incoming["deleted"], dict):
                return self._json(400, {"ok": False, "error": "invalid family payload"})
            with LOCK:
                merged = merge_family(load_family(), incoming)
                save_family(merged)
            print(f"[{iso_now()}] family synced ({len(merged['records'])} records)", flush=True)
            return self._json(
                200,
                {
                    "ok": True,
                    "records": merged["records"],
                    "deleted": merged["deleted"],
                    "receivedAt": iso_now(),
                },
            )

        ledger = payload.get("ledger")
        if not isinstance(ledger, dict):
            return self._json(400, {"ok": False, "error": "invalid json: ledger must be object"})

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
                # 账本变更时间：客户端据此判断本机和备份谁更新
                "ledgerUpdatedAt": as_int(payload.get("ledgerUpdatedAt")),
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
