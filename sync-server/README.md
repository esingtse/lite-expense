# 轻记账同步服务

把手机的完整账本快照备份到家里的服务器。服务只依赖 Python 标准库，跑在 Docker 里。

## 规则

- 按 `手机号 / 年份` 分目录保存个人账本快照，不同手机号互不覆盖。
- 家庭账本单独存放在 `data/family.json`，所有设备共用一份，同步时自动合并。
- 每天 App 在 22:00 自动上传一次，也可在「我的 → 立即同步」手动触发。
- 每个 `手机号/年份` 目录只保留最近 **7 份**（对应近七天）。
- 所有写入先写临时文件再原子替换，避免半份 JSON。
- 接口需要 Bearer Token；Token 在 `.env` 的 `SYNC_TOKEN` 里配置，App 端填同一个值。
- 网页上手机号会打码显示（如 `138****8000`），目录仍按完整号码保存。
- 应用内更新：`GET /api/version` 返回版本清单，`GET /api/apk` 下发安装包，不需要 Token；文件放在 `update/`（容器内 `/update`）。

## 家庭账本合并规则

- 同一 `id` 的账目取 `updatedAt` 更新的一条，`updatedAt` 相同再比较 `createdAt`。
- 删除写入 `deleted` 墓碑（`id -> 删除时间`），旧设备再上传同名记录不会把它带回来。
- 删除后又编辑的记录（`updatedAt` 晚于墓碑）会保留。
- 个人账单不参与合并，仍按设备各自归档。

## 目录结构

```
data/
  family.json
  <手机号>/
    2026/
      ledger-20261207-220000.json
      ledger-20261208-220001.json
      ...
update/
  version.json
  jizhang.apk
```

每份文件包含 `deviceId`、`deviceName`、`exportedAt`、`receivedAt` 和完整 `ledger`（个人账单、分类、定时规则、家庭账本、主题）。`update/version.json` 由 `scripts/publish-update.ps1` 生成，包含 `versionCode`、`versionName`、`apk`、`size`、`sha256`、`notes`。

## 部署

```bash
# 在运行 Docker 的服务器上
mkdir -p ~/jizhang-sync
# 把 server.py / Dockerfile / docker-compose.yml / .env.example 放进去
cd ~/jizhang-sync
cp .env.example .env
# 编辑 .env，把 SYNC_TOKEN 改成你自己的随机令牌
docker compose up -d --build
```

检查：

```bash
curl http://<服务器IP>:8787/health
curl -H "Authorization: Bearer <SYNC_TOKEN>" http://<服务器IP>:8787/api/devices
```

浏览器打开 `http://<服务器IP>:8787/` 可以看到各设备、年份和最新备份文件。

## 接口

### `POST /api/sync`

```http
Authorization: Bearer <SYNC_TOKEN>
X-Device-Id: <设备 ID>
Content-Type: application/json

{
  "deviceId": "...",
  "deviceName": "OnePlus ...",
  "exportedAt": "2026-12-07T22:00:00+08:00",
  "ledgerUpdatedAt": 1765000000000,
  "ledger": { "version": 2, "records": [], "familyRecords": [], ... }
}
```

返回：

```json
{"ok": true, "file": "<device>/2026/ledger-....json", "year": 2026, "kept": 7}
```

### `GET /api/devices`

需要同样的 Token，返回设备、年份、文件数和最新文件名。

### `POST /api/family`

上传本机家庭账本并取回合并后的结果：

```json
{
  "records": [
    {"id": "f-...", "type": "EXPENSE", "amount": 1200, "category": "房贷", "note": "", "date": "2026-01-01", "createdAt": 1765000000000, "updatedAt": 1765000000000}
  ],
  "deleted": {"f-old": 1765000000000}
}
```

返回同样的 `records` / `deleted`，客户端用它覆盖本地家庭账本。`GET /api/family` 可直接查看当前合并结果。

### `GET /api/backup/latest`

按请求头 `X-Device-Id`（手机号）返回该号码最新的完整快照，客户端用它比较本机与服务器谁的记账记录更新：

```http
Authorization: Bearer <SYNC_TOKEN>
X-Device-Id: 13800138000
```

返回：

```json
{"ok": true, "file": "13800138000/2026/ledger-....json", "receivedAt": "...", "deviceName": "...", "ledgerUpdatedAt": 1765000000000, "ledger": { ... }}
```

`ledgerUpdatedAt` 是上传方账本的最后修改时间；旧备份没有这个字段时返回 0，客户端会回退到账本条目里的最新时间。

没有备份时返回 `404`。

### `GET /api/version`

不需要 Token，返回 `update/version.json` 的内容：

```json
{
  "versionCode": 44,
  "versionName": "1.6.6",
  "apk": "jizhang.apk",
  "size": 11866740,
  "sha256": "...",
  "notes": "更新说明"
}
```

没有清单时返回 `404`。

### `GET /api/apk`

不需要 Token，按 `version.json` 的 `apk` 字段下发安装包，`Content-Type` 为 `application/vnd.android.package-archive`。同一文件也可以用 `/jizhang.apk` 访问，便于清单里写相对路径。

## 修改 Token

1. 改 `.env` 里的 `SYNC_TOKEN`；
2. `docker compose up -d`；
3. App「我的 → 同步服务器设置」里填入同样的 Token。

## 注意

- 服务使用明文 HTTP，只建议在家庭内网使用，不要直接暴露到公网。
- 清理旧文件由服务自动完成；手动删除请进入容器操作，例如：

  ```bash
  docker exec jizhang-sync ls -R /data
  ```

- 个人账本备份是单向的：App 上传快照，服务端不会回写个人账单；家庭账本是双向的，同步时会合并回每台设备。
