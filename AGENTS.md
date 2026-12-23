# 轻记账项目约定

本文档给后续接手本项目的 agent 使用：开发规范、需求边界、UI 约定和发布流程都以这里为准；与 `README.md` 冲突时，以代码和本文档为准并同步修正 README。

## 1. 项目定位

- 本地优先的个人 / 家庭记账 Android App，Kotlin + Jetpack Compose。
- 数据默认只存在手机；用户可自建同步服务，按手机号备份与恢复。
- 目标用户是作者自己和家人，不是公开上架产品；优先稳定、可恢复、无第三方数据上传。
- 当前版本：`1.7.6`（`versionCode 54`）。

## 2. 技术栈与目录

- Kotlin 2.0.21、Jetpack Compose（Material 3）、单 Activity + Compose 状态路由。
- `minSdk 26`、`targetSdk 36`、`compileSdk 36`、JDK 17。
- 本地存储：`filesDir/ledger.json`，JSON schema `version=2`，临时文件 + 原子替换。
- WorkManager：定时记账每日补记、每日 22:00 同步。
- OkHttp：讯飞 WebSocket、同步 HTTP。
- 图表：Compose Canvas 自绘，不引图表库。
- 测试：JUnit 4，`app/src/test/java/com/esing/jizhang/`。

关键文件：

```
data/Models.kt           数据模型（账单、分类、规则、家庭账本、主题）
data/LedgerStorage.kt    JSON 读写、快照导入导出
data/LedgerViewModel.kt  唯一业务状态源、所有写操作
data/RecurringEngine.kt  定时规则补记与去重
data/AutoBookkeep.kt     通知/短信解析、待入账队列、去重
data/Sync.kt             同步上传、恢复、WorkManager
data/FamilySync.kt       家庭账本跨设备合并
util/UserIdentity.kt     手机号绑定
util/VoiceParser.kt      语音文本解析
ui/JizhangApp.kt         路由、全局弹层、底部导航
ui/theme/Theme.kt        主题与排版
ui/components/           通用组件
ui/screens/              页面
sync-server/             Python 同步服务
```

## 3. 开发规范

### 3.1 语言与注释

- 全部使用简体中文：界面文案、注释、commit message、文档。
- 注释只写“为什么”，不复述代码；函数级注释 2-4 行；行尾注释不超过 10 字。
- 废弃代码直接删，不注释保留；TODO 统一 `// TODO(署名/日期): 事项`。
- 代码风格跟随现有文件：4 空格缩进、Compose 组件参数一行一个、命名用完整英文单词。

### 3.2 状态与数据

- 所有账本写操作必须走 `LedgerViewModel` 的 `commit()`，不要直接改 `LedgerStorage` 或绕过 ViewModel。
- `LedgerState` 是唯一状态源；新增字段必须同时处理：`Models.kt`、`LedgerStorage` 的解析与序列化、`clearAll` 的保留/清理策略。
- 默认分类的 `id` 不可修改（如 `expense-food`），否则历史账单会失去分类。
- 金额统一 `Double`，显示两位小数；写入前用 `roundMoney`。
- 删除家庭账目必须写墓碑 `familyDeleted[id] = now`；删除个人账单必须写墓碑 `deletedRecords[id] = now`，同步合并按墓碑剔除已删记录；家庭账本合并按 `updatedAt` 取新。
- 编辑账单要更新该条的 `updatedAt`，跨设备合并时以较新的一份为准。
- 定时规则、自定义分类属于“按设备备份”，不参与跨设备合并；不要把它们加到共享配置里。
- 新增持久化字段要考虑旧数据：缺省值必须能回退到合理默认。

### 3.3 构建与发版

- 每次发版必须递增 `versionCode` 并同步 `versionName`，同时更新 `README.md` 顶部版本号和 `dist/index.html`。
- 本地构建 debug：`gradlew.bat :app:assembleDebug`。
- 交付用户使用 release：`gradlew.bat :app:assembleRelease`，产物 `app/build/outputs/apk/release/app-release.apk`。
- release 必须沿用 `keystore/jizhang-release.jks` 签名；更换签名会导致无法覆盖升级。
- 发布应用内更新：构建 release 后运行 `powershell -ExecutionPolicy Bypass -File scripts\publish-update.ps1 -VersionCode <code> -VersionName <name> -Notes "<说明>"`，生成 `sync-server/update/version.json` 并把 APK 复制到 `dist/` 与 `sync-server/update/`；再同步到服务器。
- 构建后至少跑一次 `gradlew.bat :app:testDebugUnitTest`。
- 新增依赖前先确认现有依赖能否满足，避免引入图表/网络等大库。
- APK 分发给家人时说明：同步 Token 内置在 APK 中，只建议家庭内部使用。

### 3.4 Git

- 基线分支 `main`；提交信息用 Conventional Commits + 中文，例如 `feat(detail): 明细条目优先显示备注`。
- 一个提交只做一件事；代码、数据、文档分开提交。
- 禁止 `Co-Authored-By`；只 `git add` 本次相关文件，不提交 `local.properties`、keystore、APK、备份。
- 推送前确认没有内网 IP、Token、密钥、手机号进入仓库。

### 3.5 测试与验收

- 改动涉及金额、日期、同步、合并逻辑时，必须补/改单元测试。
- 涉及 UI 的改动，安装到测试机后用 adb 截图核对，再清理截图。
- 关键回归项：
  - 新增/编辑/删除账单、家庭账目、定时规则、自定义分类；
  - 语音按住说话、松开识别、30 秒超时；
  - 手动同步、家庭账本合并、手机号恢复；
  - CSV 导入导出、搜索、图表；
  - 主题切换、状态栏图标明暗。
- 不允许为了“跑通”关闭权限、清空用户数据或修改服务器数据来绕过问题。

### 3.6 adb 测试后清理（必须）

在用户手机上通过 adb 做测试后，必须清理本次生成的残余文件：

- `/sdcard/*.png`、`/sdcard/*.xml`
- 测试用 `/sdcard/*.wav`、`/sdcard/*.mp4`
- `/data/local/tmp` 下本次推送的临时 json/xml

只删除本次测试生成的文件，不要动用户原有文件；清理后复查这些目录，确认没有本次残留。

测试机：OnePlus PLK110，无线 adb `192.168.2.119:5555`。断线时运行 `C:\Users\Esing\dev\adb-connect-phone.ps1` 重连。

### 3.7 仓库与密钥

以下内容不提交到 GitHub：

- `local.properties`：SDK 路径、讯飞密钥、同步服务器地址/Token、release 签名密码
- `keystore/`：release 签名文件，另备份在 `backups/` 和 NAS `~/jizhang-backups/keystore/`
- `backups/`、`dist/`、`*.apk`、`sync-server/update/`

release 包使用 `keystore/jizhang-release.jks` 签名。keystore 和密码丢失后无法覆盖升级，务必保留备份。

## 4. 详细需求与功能点

### 4.1 个人账本

- 首页按月展示：日期倒序，同一天按 `createdAt` 倒序；顶部显示本月支出、收入、结余和笔数。
- 明细行：优先显示备注；备注为空才显示分类名；左侧分类 Emoji 头像；第二行显示时间（搜索/分类详情可加日期）。
- 点击明细中的备注文字直接弹出内联编辑弹窗，原备注以灰色背景文字显示，可直接输入覆盖；点快捷标签填入；可一键清空；无操作按原备注保存；点弹窗外或键盘完成即保存，不跳转完整编辑页。
- 支持按日期 / 金额切换排序。
- 月份选择器为日历式，可翻年翻月；年份起点 2019。
- 长按账单进入多选；多选下可批量删除、批量切换分类，删除需二次确认；底部操作栏显示已选数量，可取消。
- 点击金额进入快速改金额浮层，背景压暗，支持加减键盘；也可进入完整编辑。
- 账单字段：类型、金额、分类、备注、日期、创建时间、定时规则指纹 `recurringKey`。

### 4.2 记账面板

- 底部 `+` 打开，支持支出 / 收入切换。
- 默认支出 9 类：餐饮 🍜、购物 🛍️、住房 🏠、交通 🚕、通讯 📱、运动 🏃、孩子 🧸、旅行 ✈️、其他 🧾。
- 默认收入 5 类：工资 💰、奖金 🎁、理财 📈、副业 💼、其他 🧾。
- 分类固定 2 行，每页 8 个，左右滑动，圆点指示。
- 金额支持 `+ - × ÷` 实时计算，最多两位小数；保存按钮显示当前金额。
- 备注支持一键清空；当前分类下出现频率最高的 10 条备注显示为单行横向滚动标签，点击填入，标签右上角可删除（只移除标签，不删历史账单）。
- 日期默认今天；展开日历可翻月，点选即回填并收起。
- 语音按钮在保存按钮右侧：按住说话、松开结束；录音浮层显示实时文字；短按提示；松开后最多等 30 秒。
- 编辑已有账单时隐藏语音按钮，避免误覆盖。

### 4.3 自定义分类

- 「我的 → 分类管理」按支出/收入分页展示；右上角添加。
- 添加时可填名称（最多 8 字）并选 Emoji。
- 点击自定义分类卡片可更换 Emoji；右上角小叉删除。
- 删除自定义分类时，相关账单和定时规则自动归入同类型默认分类；默认分类不可删。
- 分类按设备备份，不跨设备合并。

### 4.4 图表

- 支出 / 收入视图左右滑动切换；月度 / 年度按钮切换。
- 环形饼图显示分类占比，点击查看分类，长按后拖动连续切换。
- 分类排行榜显示金额和占比，点击进入该分类对应期间的明细。
- 折线图显示全年 12 个月走势；点击折线或月份显示当月支出/收入。
- 图表无第三方库，全部 Canvas 自绘。

### 4.5 月账单

- 展示年度收入、支出、结余；逐月列出月收入、月支出、月结余。
- 点击月份跳转到该月首页。

### 4.6 搜索

- 支持备注、分类、金额、日期模糊匹配；空格分隔多关键词。
- 结果高亮；点击进入编辑，长按弹操作面板，金额可快速修改。

### 4.7 CSV

- 导出全部个人账单，UTF-8 BOM，Excel 可直接打开。
- 导入支持 UTF-8 / GBK，自动识别表头，未知分类自动创建，坏行跳过并统计。
- 导入为追加，不覆盖已有账单。
- 列格式：`日期,类型,分类,金额,备注`；日期支持 `yyyy-MM-dd`、`yyyy/M/d`、`yyyy.M.d`、`yyyy年M月d日`。

### 4.8 定时记账

- 支持每天 / 每周 / 每月固定日期；设定开始日期，可启用/暂停。
- 保存后立即补记从开始日期到今天的到期账目；App 打开时补记一次，WorkManager 每日检查一次。
- 用 `recurringKey = recurring:<ruleId>:<date>` 去重，重复执行不会重复入账。
- 编辑页支持整页左右滑动切换支出 / 收入。
- 规则按设备备份，不跨设备合并。

### 4.9 家庭账本

- 入口「我的 → 家庭账本」，独立于个人账本统计。
- 只记录年度，不记具体日期；收入类目固定「工资 / 其他」，支出类目固定「房贷 / 生活费用 / 娃 / 其他」。
- 顶部显示当年总收入、总支出、结余；支持备注。
- 三张走势图：类目走势、生活支出走势、存款走势；可在图上左右拖动查看数值。
- 年份选择从 2019 开始，默认最近有数据的年份。
- 家庭账目跨设备合并：按 `id` + `updatedAt` 取新；删除写墓碑；旧设备不会把已删账目带回。

### 4.10 多平台自动记账

- 入口「我的 → 自动记账」，需授予通知使用权。
- 监听支付宝、微信、美团、淘宝、抖音、快手、招商银行（`cmb.pb` 与掌上生活共用渠道）的支付通知；默认按商户关键词猜分类。「我的 → 自动记账」可按支出 / 收入分别配置默认分类，配置后自动记账一律记入该分类，分类被删除或类型不符时回退关键词识别。还支持「关键词记账」：复用自动记账的通知渠道模型，可独立选择哪些应用通知参与关键词记账（默认支付宝、招商银行），并按通知渠道添加自定义关键词规则（渠道、关键词、分类、备注，存 SharedPreferences），通知原文命中时按规则的分类和备注入账，优先于默认分类和关键词识别；指向的分类被删除时规则随之清理。
- 可选银行短信识别，只解析金额、方向、卡尾号，不保存短信全文。
- 同一笔交易可能同时有 App 通知和银行短信，10 分钟内按来源/金额指纹跨渠道去重。
- 每次回到 App 会扫描通知栏里仍存在的通知，补记服务被系统解绑期间漏掉的交易；已处理的通知按 key + 文本指纹记 7 天，反复扫描不会重复入账。
- 系统在应用更新、开机后可能不自动重绑通知监听：`AutoBookkeepRebindReceiver` 监听 `MY_PACKAGE_REPLACED` / `BOOT_COMPLETED`，`AutoBookkeepKeeperWorker` 每小时巡检并重绑，重绑成功后补扫通知栏；设置页在「已授权但监听未连接」时显示提示并引导重新授权。`requestRebind` 在部分 ROM 上可能无效，用户手动关闭再打开通知使用权是最终兜底。
- `AutoBookkeepService` 必须声明 `android:exported="true"`，否则应用更新后系统无法重新绑定通知监听，会直接漏记。
- App 在前台立即入账，否则进入待处理队列，下次打开时合并。
- 每次入账成功发送一条高优先级通知，保留在通知栏直到点击或清除。
- ColorOS 的流体云 LiveAlert 仍是系统/合作方能力（SystemUI 内 `oplus.livealert.card`、`liveAlertService` 白名单），普通侧载应用没有公开接口，不能强制上岛；当前实现为普通通知。
- 需要 `POST_NOTIFICATIONS` 权限；开启自动记账时会请求，未授权时设置页显示提示。
- 自动记录与手动记录一样，可编辑、删除。

### 4.11 手机号与同步

- 首次打开必须填写 11 位手机号；未填写前弹窗不可关闭，不能使用 App。
- 手机号就是设备唯一标识；同步目录为 `data/<手机号>/<年份>/ledger-*.json`。
- 同步只有一个入口「立即同步」：先取服务器上该手机号的最新备份，把两边的账单按 `id` 合并（同一条取 `updatedAt` 较新的一份，删除用 `deletedRecords` 墓碑），分类、定时规则、主题取较新的一端，然后上传合并后的结果。新设备 / 空账本直接采用服务器备份。
- 删除账单必须写墓碑 `deletedRecords[id] = now`，否则另一台设备的旧快照会把这条带回来。
- 明细页支持下拉刷新：下拉即触发一次同步，列表显示同步后的最新内容，不弹提示。
- 卸载重装 / 清除数据后，输入同一号码会自动同步一次，本机为空时即为拉取。
- 「我的 → 每日自动同步」内含手机号展示/更换、立即同步、服务器设置。
- 前台无感同步：App 在前台时每 3 秒静默合并一次（先拉取服务器最新备份，两边一致就不上传），进后台（`onStop`）立即暂停。启动心跳前先探测 `GET /health`，连不上服务器就完全不执行，避免离线反复失败。
- 心跳与下拉刷新只在合并结果与服务器内容不同才上传，防止高频同步把服务器按年保留的 7 份快照轮转掉；手动「立即同步」和每日 22:00 的同步会强制上传一份快照。
- 每天 22:00 自动执行一次同样的同步；新增、删除、编辑账单不需要单独触发，最多 3 秒后由心跳带上去。
- 同步内容：个人账单、分类、定时规则、家庭账本、主题；账单按 `id` 合并、家庭账本按 `updatedAt` 合并，删除均用墓碑。
- 备份接口 `GET /api/backup/latest`（返回 `ledgerUpdatedAt`）；同步接口 `POST /api/sync`；家庭账本 `POST/GET /api/family`。
- 同步使用明文 HTTP，仅限家庭内网；服务端 Token 在 `.env` 的 `SYNC_TOKEN`，App 端内置同一个值。

### 4.12 语音识别

- 默认系统 `SpeechRecognizer`，免费；不可用时自动回落到已配置的讯飞在线。
- 「我的 → 语音识别」可手动切换系统 / 讯飞。
- 解析「午餐三十五块五」「打车28元」「昨天买衣服399」等，自动识别金额、分类、收支类型、日期。
- 金额支持中文数字、口语「三十五块五」「一万二」「五毛」。
- 录音只在识别期间使用。

### 4.13 主题与设置

- 12 套主题：基础 6 套（薄荷绿、海盐蓝、暮光紫、樱花粉、落日橙、石墨黑）、风景 3 套（山野绿、极光青、雪岭蓝）、二次元 3 套（星野蓝、霓虹紫、晴空蓝）。除配色外各有风格：薄荷绿圆润轻盈（圆形头像、气泡纹理）、海盐蓝利落清爽（小圆角、海浪弧线）、暮光紫柔和梦幻（大圆角、光晕）、樱花粉甜软（胶囊按钮、花瓣散点）、落日橙热烈（粗字重、斜纹）、石墨黑硬朗（近直角、扁平无阴影、网格线）、山野绿自然（雾带与山脊）、极光青流动（极光光带）、雪岭蓝清冷（山峰剪影）、星野蓝梦幻（散点星空）、霓虹紫张扬（扫描线与霓虹光斑）、晴空蓝轻盈（云朵）。
- 圆角、头像比例、字重和头图纹理统一从 `AppPalette` 的 `cardRadius`/`heroRadius`/`buttonRadius`/`avatarRatio`/`cardElevation`/`titleWeight`/`titleSpacing`/`heroPattern` 读取，新组件不要写死圆角。
- 立即生效并持久化；主题属于设备偏好，不同步。
- 「我的」页只放入口列表：家庭账本、外观主题、分类管理、定时记账、自动记账、语音识别、同步备份、数据管理、关于轻记账；点进子页后展示具体设置，子页顶部有返回栏，系统返回键同样回到入口页。
- 设置页还包含：外观主题、分类管理、定时记账、自动记账、语音识别、手机号与同步、数据管理、关于。

### 4.14 应用内更新

- 入口「我的 → 关于轻记账 → 检查更新」。
- 更新站点默认复用同步服务器，也可在 `local.properties` 用 `update.server` 单独指定。
- App 请求 `GET /api/version`（静态站点为 `version.json`），按 `versionCode` 判断是否有新版本；清单字段：`versionCode`、`versionName`、`apk`、`size`、`sha256`、`notes`。
- 下载到 `cacheDir/update/`，校验大小与 SHA-256 后通过 FileProvider 调起系统安装器；Android 8+ 首次安装需授权 `REQUEST_INSTALL_PACKAGES`，未授权时引导到「安装未知应用」设置页，返回后自动继续安装。
- 安装包由 `sync-server` 的 `GET /api/apk` 下发；服务端从 `UPDATE_DIR`（Docker 挂载 `/update`）读取 `version.json` 与 APK。
- 发版时先递增 `versionCode`/`versionName`，再运行 `scripts/publish-update.ps1` 生成清单。

## 5. UI 设计规范

### 5.1 颜色与主题

- 颜色从 `AppTheme.colors` 取，禁止在页面里写死主题色。
- 6 套 `AppPalette`：`brand`、`brandDeep`、`brandSoft`、`gradientStart/End`；通用色 `background #F3F5F7`、`card #FFFFFF`、`ink #1B2430`、`muted #8A94A6`、`line #EDF0F4`。
- 支出 `#E5484D`，收入 `#149E72`；金额颜色必须遵循此规则。
- 首页顶部使用渐变，从 `gradientStart` 到 `gradientEnd`，延伸进状态栏。
- 状态栏图标：首页顶部渐变覆盖状态栏时为白色，滚动到浅色背景后自动变深；弹层/快速编辑时压暗背景。

### 5.2 排版

- 标题：`displaySmall 34sp Bold`（首页金额）、`headlineSmall 22sp Bold`、`titleLarge 19sp`、`titleMedium 16sp`、`titleSmall 14sp`（均 SemiBold）。
- 正文：`bodyLarge 16sp`、`bodyMedium 14sp`、`bodySmall 12sp`。
- 标签：`labelLarge 14sp Medium`、`labelMedium 12sp Medium`、`labelSmall 10sp`。
- 金额使用等宽感强的数字排版，重要金额加粗；备注/说明用 `muted`。

### 5.3 间距与形状

- 页面左右边距 18dp；卡片之间 13dp；卡片内部默认 18dp，列表型卡片可用 `vertical=16dp`。
- 卡片圆角取 `palette.cardRadius`（默认 22dp，石墨黑 12dp、暮光紫与樱花粉 26dp），白底、阴影取 `palette.cardElevation`。
- 按钮/输入框圆角 14-18dp；分类头像圆角为尺寸的 `palette.avatarRatio`（各主题 24%-50%）。
- 底部导航固定，内容区底部预留 118dp，避免被悬浮 `+` 和导航遮挡。
- 图标使用 Material Icons，尺寸 18-24dp；分类 Emoji 用系统字体。

### 5.4 组件约定

- 容器标题统一在卡片左上角，同一水平位置；标题前不加装饰图标。
- 卡片标题用 `SectionHeader`；标题右侧可放文字操作（如「添加分类」）或 Switch。
- 单行操作项用 `DataRow`：38dp 图标 + 标题/副标题 + 右箭头。
- 主要按钮：品牌色实心、白字、圆角 16dp、高度 52dp。
- 次要操作：文字按钮，品牌色；危险操作：支出红。
- 弹窗统一白底、圆角、标题 + 说明 + 主次按钮；删除类必须二次确认。
- 分类卡片右上角删除角标不能被圆角裁剪；点击卡片换 Emoji，点角标删除。

### 5.5 交互

- 列表支持点击编辑、长按进入多选、左滑删除（明细/分类详情）。
- 多选时底部导航替换为操作栏：已选数量、取消、切换分类、删除；选中行用品牌浅色背景和勾选图标标记。
- 切换分类只允许同类型（全支出或全收入）的账单；混合类型时提示先缩小选择范围。
- 月份、年份选择器为弹窗/底部面板，点选即生效。
- 语音为按住说话、松开结束；浮层显示「正在聆听… / 正在识别…」和实时文本。
- 所有 destructive 操作必须可取消；删除后不可恢复的文案要明确。
- 动画克制：展开/收起用 `AnimatedVisibility`，页面切换不加复杂转场。

### 5.6 文案

- 简洁、口语化、不用营销词；金额用 `¥`，方向用「支出 / 收入」。
- 空状态给出下一步动作，例如「点击底部的 + 号，记录第一笔收支」。
- 错误提示说明原因和下一步，例如「系统没有可用的语音识别服务，请在「我的 → 语音识别」里切换到讯飞在线」。

## 6. 已知限制

- 数据默认只在本机，卸载会清空；依赖同步或 CSV 备份。
- ColorOS 可能限制后台，需允许后台运行并加入电池优化白名单。
- 系统语音依赖设备上的识别服务；部分 ROM 不开放给第三方。
- 定时记账和每日同步由 WorkManager 调度，可能被系统延后。
- 同步为明文 HTTP，只建议家庭内网使用。
- 同一手机号即同一设备标识；换号会使用新的备份目录。
- Android 自动备份可能恢复 App 数据，重装后不一定出现手机号弹窗。

## 7. 常用命令

```bash
# 构建 debug
gradlew.bat :app:assembleDebug

# 构建 release（正式签名）
gradlew.bat :app:assembleRelease

# 单元测试
gradlew.bat :app:testDebugUnitTest

# 安装 release
adb install -r app/build/outputs/apk/release/app-release.apk

# 无线 adb 重连
powershell -ExecutionPolicy Bypass -File C:\Users\Esing\dev\adb-connect-phone.ps1
```

## 8. 修改前检查清单

- 改数据模型：是否处理旧 JSON、快照恢复、`clearAll`？
- 改同步：是否保持“家庭账本合并、其余按设备备份”的边界？
- 改 UI：是否使用主题色、18dp 边距、`cardRadius` 卡片圆角、统一标题位置？
- 改金额/日期：是否有单元测试？显示是否两位小数？
- 发版：`versionCode`/`versionName`、README、下载页、`sync-server/update/version.json` 是否同步？
- 测试后：是否清理手机上的截图/XML/临时文件？
