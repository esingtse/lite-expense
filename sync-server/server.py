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


FAMILY_FILE = os.path.join(DATA_DIR, "family.json")


def _record_time(record: dict) -> int:
    try:
        return int(record.get("updatedAt") or record.get("createdAt") or 0)
    except (TypeError, ValueError):
        return 0


def _is_alive(deleted_at: int, updated_at: int) -> bool:
    if not deleted_at:
        return True
    if updated_at <= 0:
        return False
    return deleted_at < updated_at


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
        if _is_alive(deleted.get(record_id, 0), _record_time(record))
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


CONFIG_FILE = os.path.join(DATA_DIR, "config.json")


def _merge_by_id(existing_items, incoming_items) -> dict:
    items = {}
    for source in (existing_items, incoming_items):
        if not isinstance(source, list):
            continue
        for item in source:
            if not isinstance(item, dict):
                continue
            item_id = str(item.get("id", ""))[:64]
            if not item_id:
                continue
            current = items.get(item_id)
            if current is None or _record_time(item) > _record_time(current):
                items[item_id] = item
    return items


def _merge_deleted(existing_deleted, incoming_deleted) -> dict:
    deleted = {}
    for source in (existing_deleted, incoming_deleted):
        if not isinstance(source, dict):
            continue
        for item_id, value in source.items():
            item_id = str(item_id)[:64]
            try:
                stamp = int(value)
            except (TypeError, ValueError):
                continue
            if item_id and stamp > deleted.get(item_id, 0):
                deleted[item_id] = stamp
    return deleted


def merge_config(existing: dict, incoming: dict) -> dict:
    rules = _merge_by_id(existing.get("rules"), incoming.get("rules"))
    rules_deleted = _merge_deleted(existing.get("rulesDeleted"), incoming.get("rulesDeleted"))
    categories = _merge_by_id(existing.get("categories"), incoming.get("categories"))
    categories_deleted = _merge_deleted(
        existing.get("categoriesDeleted"), incoming.get("categoriesDeleted")
    )

    kept_rules = [
        rule
        for rule_id, rule in rules.items()
        if _is_alive(rules_deleted.get(rule_id, 0), _record_time(rule))
    ]
    kept_rules.sort(key=lambda item: (str(item.get("startDate", "")), str(item.get("id", ""))))

    kept_categories = [
        category
        for category_id, category in categories.items()
        if _is_alive(categories_deleted.get(category_id, 0), _record_time(category))
    ]
    kept_categories.sort(key=lambda item: (_record_time(item), str(item.get("id", ""))))

    return {
        "rules": kept_rules,
        "rulesDeleted": rules_deleted,
        "categories": kept_categories,
        "categoriesDeleted": categories_deleted,
    }


def load_config() -> dict:
    try:
        with open(CONFIG_FILE, "r", encoding="utf-8") as handle:
            data = json.load(handle)
        if isinstance(data, dict):
            return data
    except (OSError, ValueError):
        pass
    return {"rules": [], "rulesDeleted": {}, "categories": [], "categoriesDeleted": {}}


def save_config(data: dict) -> None:
    os.makedirs(DATA_DIR, exist_ok=True)
    temp = CONFIG_FILE + ".tmp"
    with open(temp, "w", encoding="utf-8") as handle:
        json.dump(data, handle, ensure_ascii=False, indent=2)
        handle.flush()
        os.fsync(handle.fileno())
    os.replace(temp, CONFIG_FILE)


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
                f"<p>家庭账本：<b>{len(load_family().get('records', []))}</b> 笔（跨设备合并）</p>"
                f"<p>用户配置：定时规则 <b>{len(load_config().get('rules', []))}</b> 条 · "
                f"自定义分类 <b>{len(load_config().get('categories', []))}</b> 个（跨设备合并）</p>"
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
        if path == "/api/config":
            if not self._authorized():
                return self._json(401, {"ok": False, "error": "invalid token"})
            with LOCK:
                config = load_config()
            return self._json(
                200,
                {
                    "ok": True,
                    "rules": config.get("rules", []),
                    "rulesDeleted": config.get("rulesDeleted", {}),
                    "categories": config.get("categories", []),
                    "categoriesDeleted": config.get("categoriesDeleted", {}),
                },
            )
        return self._json(404, {"ok": False, "error": "not found"})

    def do_POST(self):
        path = urlparse(self.path).path
        if path not in ("/api/sync", "/api/family", "/api/config"):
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

        if path == "/api/config":
            incoming = {
                "rules": payload.get("rules", []),
                "rulesDeleted": payload.get("rulesDeleted", {}),
                "categories": payload.get("categories", []),
                "categoriesDeleted": payload.get("categoriesDeleted", {}),
            }
            if (
                not isinstance(incoming["rules"], list)
                or not isinstance(incoming["categories"], list)
                or not isinstance(incoming["rulesDeleted"], dict)
                or not isinstance(incoming["categoriesDeleted"], dict)
            ):
                return self._json(400, {"ok": False, "error": "invalid config payload"})
            with LOCK:
                merged = merge_config(load_config(), incoming)
                save_config(merged)
            print(
                f"[{iso_now()}] config synced ({len(merged['rules'])} rules, "
                f"{len(merged['categories'])} categories)",
                flush=True,
            )
            return self._json(
                200,
                {
                    "ok": True,
                    "rules": merged["rules"],
                    "rulesDeleted": merged["rulesDeleted"],
                    "categories": merged["categories"],
                    "categoriesDeleted": merged["categoriesDeleted"],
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
