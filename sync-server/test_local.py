"""本地自测：启动内存服务，验证鉴权、归档与只保留最近 7 份。"""
import json
import os
import tempfile
import threading
import urllib.error
import urllib.request

TOKEN = "test-token"
data_dir = tempfile.mkdtemp(prefix="jizhang-sync-")
update_dir = tempfile.mkdtemp(prefix="jizhang-update-")
os.environ.update(
    PORT="18787",
    DATA_DIR=data_dir,
    UPDATE_DIR=update_dir,
    SYNC_TOKEN=TOKEN,
    KEEP_FILES="7",
)

import server  # noqa: E402

srv = server.ThreadingHTTPServer(("127.0.0.1", 18787), server.Handler)
threading.Thread(target=srv.serve_forever, daemon=True).start()
base = "http://127.0.0.1:18787"


def request(path, method="GET", body=None, token=TOKEN):
    req = urllib.request.Request(base + path, method=method)
    if token:
        req.add_header("Authorization", f"Bearer {token}")
    if body is not None:
        raw = json.dumps(body).encode()
        req.data = raw
        req.add_header("Content-Type", "application/json")
        req.add_header("Content-Length", str(len(raw)))
    try:
        with urllib.request.urlopen(req) as resp:
            return resp.status, resp.read().decode()
    except urllib.error.HTTPError as error:
        return error.code, error.read().decode()


assert request("/health", token=None)[0] == 200
assert request("/api/sync", method="POST", body={"ledger": {}}, token="bad")[0] == 401
assert request("/api/sync", method="POST", body={"ledger": "bad"})[0] == 400

payload = {
    "deviceId": "test-device",
    "deviceName": "OnePlus 9R",
    "exportedAt": "2026-12-07T22:00:00+08:00",
    "ledgerUpdatedAt": 1000,
    "ledger": {"version": 2, "records": [], "familyRecords": [{"amount": 100}]},
}
for _ in range(9):
    code, text = request("/api/sync", method="POST", body=payload)
    assert code == 200, text

code, text = request("/api/devices")
devices = json.loads(text)["devices"]
files = devices[0]["years"][0]["files"]
assert files == 7, f"expected 7 files, got {files}"
assert devices[0]["device"] == "test-device"
assert devices[0]["years"][0]["year"] == "2026"

saved = os.path.join(data_dir, "test-device", "2026")
names = sorted(os.listdir(saved))
with open(os.path.join(saved, names[-1]), encoding="utf-8") as handle:
    stored = json.load(handle)
assert stored["deviceName"] == "OnePlus 9R"
assert stored["ledger"]["familyRecords"][0]["amount"] == 100
assert stored["ledgerUpdatedAt"] == 1000

# 后上传的旧记录不能变成「最新备份」
stale = dict(payload, ledgerUpdatedAt=500)
code, text = request("/api/sync", method="POST", body=stale)
assert code == 200, text
req_headers = {"Authorization": f"Bearer {TOKEN}", "X-Device-Id": "test-device"}
req = urllib.request.Request(base + "/api/backup/latest")
for key, value in req_headers.items():
    req.add_header(key, value)
with urllib.request.urlopen(req) as resp:
    latest = json.loads(resp.read().decode())
assert latest["ledgerUpdatedAt"] == 1000, latest

root = request("/", token=None)
assert root[0] == 200 and "test-device" in root[1]

# 更新接口：无清单返回 404，有清单后可读版本并按清单下发 APK
assert request("/api/version", token=None)[0] == 404
assert request("/api/apk", token=None)[0] == 404
apk_bytes = b"fake-apk-content"
with open(os.path.join(update_dir, "jizhang.apk"), "wb") as handle:
    handle.write(apk_bytes)
manifest = {
    "versionCode": 44,
    "versionName": "1.6.6",
    "apk": "jizhang.apk",
    "size": len(apk_bytes),
    "sha256": "x" * 64,
    "notes": "test",
}
with open(os.path.join(update_dir, "version.json"), "w", encoding="utf-8") as handle:
    json.dump(manifest, handle)

code, text = request("/api/version", token=None)
assert code == 200 and json.loads(text)["versionCode"] == 44
code, body = request("/api/apk", token=None)
assert code == 200 and body == apk_bytes.decode()
code, body = request("/jizhang.apk", token=None)
assert code == 200 and body == apk_bytes.decode()

srv.shutdown()
print("OK: auth / sync / year dir / keep-7 / dashboard all passed")
print("data dir:", data_dir)
print("files:", names)
