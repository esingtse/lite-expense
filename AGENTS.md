# 轻记账项目约定

## adb 测试后清理（必须）

在用户手机上通过 adb 做测试后，必须清理本次生成的残余文件：

- `/sdcard/*.png`、`/sdcard/*.xml`
- 测试用 `/sdcard/*.wav`、`/sdcard/*.mp4`
- `/data/local/tmp` 下本次推送的临时 json/xml

只删除本次测试生成的文件，不要动用户原有文件；清理后复查这些目录，确认没有本次残留。

测试机：OnePlus PLK110，无线 adb `192.168.2.119:5555`。断线时运行 `C:\Users\Esing\dev\adb-connect-phone.ps1` 重连。

## 仓库与密钥

以下内容不提交到 GitHub：

- `local.properties`：SDK 路径、讯飞密钥、同步服务器地址/Token、release 签名密码
- `keystore/`：release 签名文件，另备份在 `backups/` 和 NAS `~/jizhang-backups/keystore/`
- `backups/`、`dist/`、`*.apk`

release 包使用 `keystore/jizhang-release.jks` 签名，后续升级必须沿用同一签名。
