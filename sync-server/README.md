# 轻记账同步服务

把手机的完整账本快照备份到家里的服务器。服务只依赖 Python 标准库，跑在 Docker 里。

## 规则

- 按 `设备 ID / 年份` 分目录保存，不同设备互不覆盖。
- 每天 App 在 22:00 自动上传一次，也可在「我的 → 立即同步」手动触发。
- 每个 `设备/年份` 目录只保留最近 **7 份**（对应近七天）。
- 所有写入先写临时文件再原子替换，避免半份 JSON。
- 接口需要 Bearer Token；Token 在 `docker-compose.yml` 的 `SYNC_TOKEN` 里配置，App 端填同一个值。

## 目录结构

```
data/
  <device-id>/
    2026/
      ledger-20261207-220000.json
      ledger-20261208-220001.json
      ...
```

每份文件包含 `deviceId`、`deviceName`、`exportedAt`、`receivedAt` 和完整 `ledger`（个人账单、分类、定时规则、家庭账本、主题）。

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
  "ledger": { "version": 2, "records": [], "familyRecords": [], ... }
}
```

返回：

```json
{"ok": true, "file": "<device>/2026/ledger-....json", "year": 2026, "kept": 7}
```

### `GET /api/devices`

需要同样的 Token，返回设备、年份、文件数和最新文件名。

## 修改 Token

1. 改 `docker-compose.yml` 里的 `SYNC_TOKEN`；
2. `docker compose up -d`；
3. App「我的 → 同步服务器设置」里填入同样的 Token。

## 注意

- 服务使用明文 HTTP，只建议在家庭内网使用，不要直接暴露到公网。
- 清理旧文件由服务自动完成；手动删除请进入容器操作，例如：

  ```bash
  docker exec jizhang-sync ls -R /data
  ```

- 备份是单向的：App 上传快照，服务端不会回写手机。
