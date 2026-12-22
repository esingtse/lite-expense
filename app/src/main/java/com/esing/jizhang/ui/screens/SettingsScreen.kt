package com.esing.jizhang.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.esing.jizhang.data.AutoChannel
import com.esing.jizhang.data.AutoBookkeepService
import com.esing.jizhang.data.AutoKeywordRule
import com.esing.jizhang.data.ApkInstaller
import com.esing.jizhang.data.Category
import com.esing.jizhang.data.CsvCodec
import com.esing.jizhang.data.ImportSummary
import com.esing.jizhang.data.LedgerState
import com.esing.jizhang.data.RecurringEngine
import com.esing.jizhang.data.RecurringRule
import com.esing.jizhang.data.SyncConfig
import com.esing.jizhang.data.SyncStatus
import com.esing.jizhang.data.ThemeKey
import com.esing.jizhang.data.TxType
import com.esing.jizhang.data.UpdateClient
import com.esing.jizhang.data.UpdateInfo
import com.esing.jizhang.ui.components.CategoryAvatar
import com.esing.jizhang.ui.components.AppTopBar
import com.esing.jizhang.ui.components.CategoryEditorDialog
import com.esing.jizhang.ui.components.ConfirmDialog
import com.esing.jizhang.ui.components.EmojiPickerDialog
import com.esing.jizhang.ui.components.HeroBackdrop
import com.esing.jizhang.ui.components.PhoneBindingDialog
import com.esing.jizhang.ui.components.SegmentedControl
import com.esing.jizhang.ui.components.SoftCard
import com.esing.jizhang.ui.theme.AllPalettes
import com.esing.jizhang.ui.theme.AppTheme
import com.esing.jizhang.util.UserIdentity
import com.esing.jizhang.util.VoiceEngine
import com.esing.jizhang.util.VoiceEnginePrefs
import com.esing.jizhang.util.formatAmount
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: LedgerState,
    syncStatus: SyncStatus,
    syncConfig: SyncConfig,
    autoEnabled: Boolean,
    autoChannels: Set<AutoChannel>,
    autoDefaultCategories: Map<TxType, String>,
    autoKeywordRules: List<AutoKeywordRule>,
    onThemeChange: (ThemeKey) -> Unit,
    onAddCategory: (name: String, emoji: String, type: TxType) -> Category?,
    onDeleteCategory: (categoryId: String) -> Unit,
    onChangeCategoryEmoji: (categoryId: String, emoji: String) -> Unit,
    onOpenRuleEditor: (RecurringRule?) -> Unit,
    onToggleRule: (ruleId: String, enabled: Boolean) -> Unit,
    onDeleteRule: (ruleId: String) -> Unit,
    onImportCsv: (text: String) -> ImportSummary,
    onExportCsv: () -> String,
    onLoadDemo: () -> Int,
    onClearAll: () -> Unit,
    onOpenFamily: () -> Unit,
    onSaveSyncConfig: (serverUrl: String, token: String) -> Unit,
    onToggleSync: (Boolean) -> Unit,
    onSyncNow: () -> Unit,
    phone: String?,
    onChangePhone: (String) -> Unit,
    onAutoBookkeepChange: (Boolean) -> Unit,
    onAutoChannelChange: (AutoChannel, Boolean) -> Unit,
    onAutoDefaultCategoryChange: (TxType, String) -> Unit,
    onSaveAutoKeywordRule: (String?, String, String, String) -> Unit,
    onDeleteAutoKeywordRule: (String) -> Unit,
    onTestAutoNotify: () -> Unit,
    onResetAutoDedupe: () -> Unit,
    onMessage: (String) -> Unit
) {
    val palette = AppTheme.colors
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val versionName = remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull().orEmpty()
    }
    var categoryType by remember { mutableStateOf(TxType.EXPENSE) }
    var showCategoryDialog by remember { mutableStateOf(false) }
    var pendingDeleteCategory by remember { mutableStateOf<Category?>(null) }
    var emojiTarget by remember { mutableStateOf<Category?>(null) }
    var pendingDeleteRule by remember { mutableStateOf<RecurringRule?>(null) }
    var showDemoConfirm by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var importSummary by remember { mutableStateOf<ImportSummary?>(null) }
    var showSyncDialog by remember { mutableStateOf(false) }
    var showPhoneDialog by remember { mutableStateOf(false) }
    var showBackgroundHelp by remember { mutableStateOf(false) }
    var defaultCategoryTarget by remember { mutableStateOf<TxType?>(null) }
    var showKeywordRuleDialog by remember { mutableStateOf(false) }
    var editingKeywordRule by remember { mutableStateOf<AutoKeywordRule?>(null) }
    var voiceEngine by remember { mutableStateOf(VoiceEnginePrefs.get(context)) }
    val updateScope = rememberCoroutineScope()
    var updateChecking by remember { mutableStateOf(false) }
    var updateDownloading by remember { mutableStateOf(false) }
    var updateInfo by remember { mutableStateOf<UpdateInfo?>(null) }
    var updateProgress by remember { mutableStateOf(0f) }
    var pendingApk by remember { mutableStateOf<File?>(null) }
    var showInstallPermission by remember { mutableStateOf(false) }
    // 我的页只保留入口，点进去再展示具体设置
    var section by rememberSaveable { mutableStateOf<String?>(null) }
    BackHandler(enabled = section != null) { section = null }

    val lifecycleOwner = LocalLifecycleOwner.current
    var hasNotificationAccess by remember {
        mutableStateOf(
            NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
        )
    }
    var hasSmsPermission by remember { mutableStateOf(checkSmsPermission(context)) }
    var hasNotificationPermission by remember { mutableStateOf(checkNotificationPermission(context)) }
    var hasBatteryExemption by remember { mutableStateOf(checkBatteryExemption(context)) }
    var listenerConnected by remember { mutableStateOf(AutoBookkeepService.isConnected()) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasNotificationAccess =
                    NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
                hasSmsPermission = checkSmsPermission(context)
                hasNotificationPermission = checkNotificationPermission(context)
                hasBatteryExemption = checkBatteryExemption(context)
                listenerConnected = AutoBookkeepService.isConnected()
                // 从「安装未知应用」设置页返回且已授权时，继续安装已下载的包
                val apk = pendingApk
                if (apk != null && ApkInstaller.canInstall(context)) {
                    pendingApk = null
                    showInstallPermission = false
                    ApkInstaller.install(context, apk).onFailure {
                        onMessage("启动安装失败：${it.message ?: "未知错误"}")
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // 监听可能被 ROM 延迟绑定，停留本页时轮询一段时间确认连接状态
    LaunchedEffect(autoEnabled, hasNotificationAccess) {
        if (!autoEnabled || !hasNotificationAccess) return@LaunchedEffect
        repeat(15) {
            listenerConnected = AutoBookkeepService.isConnected()
            if (listenerConnected) return@LaunchedEffect
            delay(2_000L)
        }
    }

    val smsPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = result[Manifest.permission.RECEIVE_SMS] == true
        hasSmsPermission = granted
        if (granted) {
            onAutoChannelChange(AutoChannel.BANK_SMS, true)
            onMessage("已开启银行短信自动记账")
        } else {
            onMessage("未授予短信权限，银行短信自动记账未开启")
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted
        onMessage(
            if (granted) "已开启自动记账通知提醒"
            else "未开启通知权限，自动记账成功时不会提醒"
        )
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            }.onSuccess { bytes ->
                val text = bytes?.let { CsvCodec.decode(it) }
                if (text.isNullOrBlank()) {
                    importSummary = ImportSummary(0, 0, 0, "文件内容为空")
                } else {
                    importSummary = onImportCsv(text)
                }
            }.onFailure {
                importSummary = ImportSummary(0, 0, 0, it.message ?: "读取文件失败")
            }
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(onExportCsv()) }
            }.onSuccess {
                onMessage("CSV 已导出")
            }.onFailure {
                onMessage("导出失败：${it.message ?: "无法写入文件"}")
            }
        }
    }

    val themeCategories = remember(state.categories, categoryType) {
        state.categories.filter { it.type == categoryType }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(bottom = 124.dp),
        verticalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        if (section == null) {
        item(key = "title") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 22.dp, end = 22.dp, top = 18.dp, bottom = 2.dp)
            ) {
                Text("我的", style = MaterialTheme.typography.headlineSmall, color = palette.ink)
                Spacer(Modifier.height(4.dp))
                Text(
                    "外观、分类与数据，都在这里",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.muted
                )
            }
        }

        item(key = "profile") {
            Box(
                modifier = Modifier
                    .padding(horizontal = 18.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(palette.heroRadius))
                    .background(
                        Brush.linearGradient(listOf(palette.gradientStart, palette.gradientEnd))
                    )
            ) {
                HeroBackdrop(palette.heroPattern, Modifier.matchParentSize())
                Column(Modifier.padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(52.dp * palette.avatarRatio))
                                .background(Color.White.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("¥", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.width(13.dp))
                        Column {
                            Text(
                                "轻记账",
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                "简单记录，清楚生活",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.76f)
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        Surface(
                            color = Color.White.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(palette.buttonRadius)
                        ) {
                            Text(
                                "本地存储",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        ProfileStat("累计记账", "${state.records.size}", Modifier.weight(1f))
                        ProfileStat("自定义分类", "${state.categories.count { it.custom }}", Modifier.weight(1f))
                        ProfileStat("定时规则", "${state.rules.size}", Modifier.weight(1f))
                    }
                }
            }
        }

        item(key = "entries") {
            SoftCard(modifier = Modifier.padding(horizontal = 18.dp)) {
                DataRow(icon = Icons.Filled.Groups, title = "家庭账本", onClick = onOpenFamily)
                DataRow(icon = Icons.Filled.Palette, title = "外观主题", onClick = { section = "appearance" })
                DataRow(icon = Icons.Filled.Category, title = "分类管理", onClick = { section = "categories" })
                DataRow(icon = Icons.Filled.Repeat, title = "定时记账", onClick = { section = "recurring" })
                DataRow(icon = Icons.Filled.NotificationsActive, title = "自动记账", onClick = { section = "auto" })
                DataRow(icon = Icons.Filled.RecordVoiceOver, title = "语音识别", onClick = { section = "voice" })
                DataRow(icon = Icons.Filled.Sync, title = "同步备份", onClick = { section = "sync" })
                DataRow(icon = Icons.Filled.Storage, title = "数据管理", onClick = { section = "data" })
                DataRow(icon = Icons.Filled.Info, title = "关于轻记账", trailing = "v$versionName", onClick = { section = "about" })
            }
        }
        } else {
            item(key = "sectionTop") {
                AppTopBar(
                    title = when (section) {
                        "appearance" -> "外观主题"
                        "categories" -> "分类管理"
                        "recurring" -> "定时记账"
                        "auto" -> "自动记账"
                        "voice" -> "语音识别"
                        "sync" -> "同步备份"
                        "data" -> "数据管理"
                        else -> "关于轻记账"
                    },
                    onBack = { section = null },
                    actions = {
                        // 与下方卡片右缘（18dp）对齐
                        Box(Modifier.padding(end = 6.dp)) {
                            when (section) {
                                "categories" -> HeaderAction("添加分类") { showCategoryDialog = true }
                                "recurring" -> HeaderAction("添加") { onOpenRuleEditor(null) }
                                "auto" -> Switch(
                                    checked = autoEnabled,
                                    onCheckedChange = { enabled ->
                                        if (enabled && !hasNotificationPermission) {
                                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                        onAutoBookkeepChange(enabled)
                                    }
                                )
                                "sync" -> Switch(checked = syncConfig.enabled, onCheckedChange = onToggleSync)
                                "about" -> Text(
                                    "v$versionName",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.muted
                                )
                                else -> Unit
                            }
                        }
                    }
                )
            }
        }

        if (section == "appearance") item(key = "appearance") {
            SoftCard(modifier = Modifier.padding(horizontal = 18.dp)) {
                AllPalettes.chunked(3).forEach { rowPalettes ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowPalettes.forEach { p ->
                            val selected = state.theme == p.key
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(p.cardRadius.coerceAtMost(18.dp)))
                                    .background(if (selected) p.brandSoft else Color(0xFFF8F9FB))
                                    .border(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) p.brand else Color.Transparent,
                                        shape = RoundedCornerShape(p.cardRadius.coerceAtMost(18.dp))
                                    )
                                    .clickable { onThemeChange(p.key) }
                                    .padding(vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(RoundedCornerShape(30.dp * p.avatarRatio))
                                        .background(
                                            Brush.linearGradient(
                                                listOf(p.gradientStart, p.gradientEnd)
                                            )
                                        )
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    p.key.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) p.brandDeep else palette.ink
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
        }

        if (section == "categories") item(key = "categories") {
            SoftCard(modifier = Modifier.padding(horizontal = 18.dp)) {
                SegmentedControl(
                    options = listOf(TxType.EXPENSE, TxType.INCOME),
                    selected = categoryType,
                    onSelect = { categoryType = it },
                    label = { it.label },
                    selectedColor = { if (it == TxType.EXPENSE) palette.expense else palette.income }
                )
                Spacer(Modifier.height(12.dp))
                key(categoryType) {
                    CategoryManagementPager(
                        categories = themeCategories,
                        onDelete = { pendingDeleteCategory = it },
                        onChangeEmoji = { emojiTarget = it }
                    )
                }
            }
        }

        if (section == "recurring") item(key = "recurring") {
            SoftCard(modifier = Modifier.padding(horizontal = 18.dp)) {
                if (state.rules.isEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("🕒", fontSize = 22.sp)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "还没有定时记账，添加一条试试",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.muted
                        )
                    }
                } else {
                    state.rules.forEachIndexed { index, rule ->
                        if (index > 0) {
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 58.dp, end = 4.dp),
                                thickness = 0.6.dp,
                                color = palette.line
                            )
                        }
                        RuleRow(
                            rule = rule,
                            category = state.categories.firstOrNull { it.id == rule.categoryId },
                            onEdit = { onOpenRuleEditor(rule) },
                            onToggle = { onToggleRule(rule.id, it) },
                            onDelete = { pendingDeleteRule = rule }
                        )
                    }
                }
            }
        }

        if (section == "auto") item(key = "auto") {
            SoftCard(modifier = Modifier.padding(horizontal = 18.dp)) {
                if (autoEnabled) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "识别来源",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.muted,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AutoChannel.entries.forEach { channel ->
                            val enabled = channel in autoChannels
                            AutoChannelChip(channel = channel, enabled = enabled) {
                                if (channel == AutoChannel.BANK_SMS && !enabled && !hasSmsPermission) {
                                    smsPermissionLauncher.launch(
                                        arrayOf(Manifest.permission.RECEIVE_SMS)
                                    )
                                } else {
                                    onAutoChannelChange(channel, !enabled)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(
                        "默认分类",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.muted,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "设置后自动记账一律记入该分类，不设置则按商户关键词识别",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.muted,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TxType.entries.forEach { type ->
                            val category = state.categories.firstOrNull {
                                it.id == autoDefaultCategories[type] && it.type == type
                            }
                            AutoDefaultCategoryChip(
                                type = type,
                                category = category,
                                onClick = { defaultCategoryTarget = type }
                            )
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "关键词记账",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.muted
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                "支付宝通知包含关键词时，按设定的分类和备注入账，优先于默认分类",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.muted
                            )
                        }
                        TextButton(onClick = {
                            editingKeywordRule = null
                            showKeywordRuleDialog = true
                        }) {
                            Text(
                                "添加",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.brand
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    if (autoKeywordRules.isEmpty()) {
                        Text(
                            "还没有关键词规则，例如「麦当劳」记入餐饮",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.muted,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    } else {
                        autoKeywordRules.forEach { rule ->
                            KeywordRuleRow(
                                rule = rule,
                                category = state.categories.firstOrNull { it.id == rule.categoryId },
                                onClick = {
                                    editingKeywordRule = rule
                                    showKeywordRuleDialog = true
                                },
                                onDelete = { onDeleteAutoKeywordRule(rule.id) }
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    if (hasNotificationAccess) {
                        Text(
                            "已获得通知使用权，支付成功通知会自动入账，可随时在明细里修改。",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.muted,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFFFFF4E5))
                                .clickable {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        )
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "未开启通知使用权，点击去系统设置开启",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFB4690E),
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                Icons.Filled.ChevronRight,
                                contentDescription = null,
                                tint = Color(0xFFB4690E),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    if (autoEnabled && hasNotificationAccess && !listenerConnected) {
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFFFFF4E5))
                                .clickable {
                                    AutoBookkeepService.requestRebind(context)
                                    runCatching {
                                        context.startActivity(
                                            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        )
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "通知监听未连接，可能漏记。点此在系统设置里关闭再打开通知使用权",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFB4690E),
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                Icons.Filled.ChevronRight,
                                contentDescription = null,
                                tint = Color(0xFFB4690E),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    if (autoEnabled && !hasNotificationPermission) {
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFFFFF4E5))
                                .clickable {
                                    notificationPermissionLauncher.launch(
                                        Manifest.permission.POST_NOTIFICATIONS
                                    )
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "通知提醒未开启，自动记账成功时不会提醒，点击授予通知权限",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFB4690E),
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                Icons.Filled.ChevronRight,
                                contentDescription = null,
                                tint = Color(0xFFB4690E),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    if (AutoChannel.BANK_SMS in autoChannels && !hasSmsPermission) {
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFFFFF4E5))
                                .clickable {
                                    smsPermissionLauncher.launch(
                                        arrayOf(Manifest.permission.RECEIVE_SMS)
                                    )
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "银行短信已开启，但未授予短信权限，点击授权",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFB4690E),
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                Icons.Filled.ChevronRight,
                                contentDescription = null,
                                tint = Color(0xFFB4690E),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "银行短信只在本机解析金额和方向，不保存短信全文；账本仍会按你的同步设置备份。",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.muted,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.padding(start = 4.dp)) {
                        TextButton(onClick = onTestAutoNotify) {
                            Text(
                                "测试自动记账",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.brand
                            )
                        }
                        TextButton(onClick = onResetAutoDedupe) {
                            Text(
                                "重置去重记录",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.muted
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    if (hasBatteryExemption) {
                        Row(
                            modifier = Modifier.padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Filled.Check,
                                contentDescription = null,
                                tint = palette.income,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "后台运行已允许，支付通知在后台也能正常入账",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.muted
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFFFFF4E5))
                                .clickable { showBackgroundHelp = true }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Filled.BatteryAlert,
                                contentDescription = null,
                                tint = Color(0xFFB4690E),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "后台运行未完全允许",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFFB4690E)
                                )
                                Text(
                                    "系统可能冻结轻记账，导致通知漏记，点击去设置",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFB4690E).copy(alpha = 0.82f)
                                )
                            }
                            Icon(
                                Icons.Filled.ChevronRight,
                                contentDescription = null,
                                tint = Color(0xFFB4690E),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                } else {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "打开后会自动识别支付通知，银行短信需要单独授权。",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.muted,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }
        }

        if (section == "voice") item(key = "voice") {
            SoftCard(modifier = Modifier.padding(horizontal = 18.dp)) {
                SegmentedControl(
                    options = VoiceEngine.entries,
                    selected = voiceEngine,
                    onSelect = { engine ->
                        voiceEngine = engine
                        VoiceEnginePrefs.set(context, engine)
                        onMessage(
                            if (engine == VoiceEngine.SYSTEM) {
                                "已切换到系统语音"
                            } else {
                                "已切换到讯飞在线"
                            }
                        )
                    },
                    label = { it.label }
                )
            }
        }

        if (section == "sync") item(key = "sync") {
            SoftCard(modifier = Modifier.padding(horizontal = 18.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 4.dp, end = 8.dp, top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "手机号：${phone?.let { UserIdentity.masked(it) } ?: "未绑定"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.ink,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { showPhoneDialog = true }) {
                        Text(
                            if (phone == null) "绑定" else "更换",
                            color = palette.brand
                        )
                    }
                }

                Spacer(Modifier.height(4.dp))
                DataRow(
                    icon = Icons.Filled.Sync,
                    title = "立即同步",
                    subtitle = when {
                        syncStatus.syncing -> "正在同步…"
                        syncStatus.lastMessage.isNotBlank() -> syncStatus.lastMessage
                        else -> null
                    },
                    subtitleColor = if (syncStatus.lastOk) palette.income else null,
                    onClick = {
                        if (!syncConfig.enabled) {
                            onMessage("请先开启自动同步")
                        } else if (!syncStatus.syncing) {
                            onSyncNow()
                        }
                    }
                )
                DataRow(
                    icon = Icons.Filled.Settings,
                    title = "同步服务器设置",
                    onClick = { showSyncDialog = true }
                )
            }
        }

        if (section == "data") item(key = "data") {
            SoftCard(modifier = Modifier.padding(horizontal = 18.dp)) {
                DataRow(
                    icon = Icons.Filled.FileDownload,
                    title = "导出 CSV",
                    onClick = {
                        exportLauncher.launch("轻记账_账单_${LocalDate.now()}.csv")
                    }
                )
                DataRow(
                    icon = Icons.Filled.FileUpload,
                    title = "导入 CSV",
                    onClick = {
                        importLauncher.launch(
                            arrayOf(
                                "text/*",
                                "application/csv",
                                "application/vnd.ms-excel",
                                "application/octet-stream"
                            )
                        )
                    }
                )
                if (state.records.isEmpty() && state.rules.isEmpty() && state.familyRecords.isEmpty()) {
                    DataRow(
                        icon = Icons.Filled.AutoAwesome,
                        title = "载入示例数据",
                        onClick = { showDemoConfirm = true }
                    )
                }
                DataRow(
                    icon = Icons.Filled.DeleteForever,
                    title = "清空所有账单",
                    danger = true,
                    onClick = { showClearConfirm = true }
                )
            }
        }

        if (section == "about") item(key = "about") {
            SoftCard(modifier = Modifier.padding(horizontal = 18.dp)) {
                DataRow(
                    icon = Icons.Filled.SystemUpdate,
                    title = "检查更新",
                    onClick = {
                        if (!updateChecking && !updateDownloading) {
                            updateChecking = true
                            updateScope.launch {
                                UpdateClient.check(context)
                                    .onSuccess { info ->
                                        updateChecking = false
                                        if (info == null) {
                                            onMessage("已是最新版本 v$versionName")
                                        } else {
                                            updateProgress = 0f
                                            updateInfo = info
                                        }
                                    }
                                    .onFailure {
                                        updateChecking = false
                                        onMessage(
                                            "检查更新失败：${it.message ?: "请检查网络或服务器地址"}"
                                        )
                                    }
                            }
                        }
                    }
                )
            }
        }
    }

    if (showCategoryDialog) {
        CategoryEditorDialog(
            type = categoryType,
            onDismiss = { showCategoryDialog = false },
            onConfirm = { name, emoji ->
                onAddCategory(name, emoji, categoryType)
                showCategoryDialog = false
            }
        )
    }

    defaultCategoryTarget?.let { type ->
        val palette = AppTheme.colors
        val categories = state.categories.filter { it.type == type }
        val selectedId = autoDefaultCategories[type].orEmpty()
        AlertDialog(
            onDismissRequest = { defaultCategoryTarget = null },
            title = { Text("选择默认${type.label}分类") },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    AutoDefaultOptionRow(
                        emoji = "✨",
                        label = "智能识别",
                        subtitle = "按商户关键词猜测分类",
                        selected = selectedId.isBlank() ||
                            categories.none { it.id == selectedId },
                        onClick = {
                            onAutoDefaultCategoryChange(type, "")
                            defaultCategoryTarget = null
                        }
                    )
                    categories.forEach { category ->
                        HorizontalDivider(thickness = 0.6.dp, color = palette.line)
                        AutoDefaultOptionRow(
                            emoji = category.emoji,
                            label = category.name,
                            subtitle = null,
                            selected = category.id == selectedId,
                            onClick = {
                                onAutoDefaultCategoryChange(type, category.id)
                                defaultCategoryTarget = null
                            }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { defaultCategoryTarget = null }) {
                    Text("取消", color = palette.muted)
                }
            },
            containerColor = Color.White
        )
    }

    if (showKeywordRuleDialog) {
        key(editingKeywordRule?.id) {
            KeywordRuleDialog(
                initial = editingKeywordRule,
                categories = state.categories,
                onDismiss = { showKeywordRuleDialog = false },
                onConfirm = { keyword, categoryId, note ->
                    onSaveAutoKeywordRule(editingKeywordRule?.id, keyword, categoryId, note)
                    showKeywordRuleDialog = false
                }
            )
        }
    }

    pendingDeleteCategory?.let { category ->
        ConfirmDialog(
            title = "删除分类「${category.name}」？",
            message = "该分类下的账单和定时规则会归入同类别的「其他」中。",
            confirmLabel = "删除",
            danger = true,
            onDismiss = { pendingDeleteCategory = null },
            onConfirm = { onDeleteCategory(category.id) }
        )
    }

    pendingDeleteRule?.let { rule ->
        ConfirmDialog(
            title = "删除这条定时记账？",
            message = "已经生成的历史账单不会被删除。",
            confirmLabel = "删除",
            danger = true,
            onDismiss = { pendingDeleteRule = null },
            onConfirm = { onDeleteRule(rule.id) }
        )
    }

    if (showDemoConfirm) {
        ConfirmDialog(
            title = "载入示例数据？",
            message = "会向当前账本添加一组分布全年的示例账单，不会覆盖已有数据。",
            confirmLabel = "载入",
            onDismiss = { showDemoConfirm = false },
            onConfirm = {
                val count = onLoadDemo()
                onMessage(if (count > 0) "已添加 $count 笔示例账单" else "没有可添加的数据")
            }
        )
    }

    if (showClearConfirm) {
        ConfirmDialog(
            title = "清空所有数据？",
            message = "个人账单、定时规则和自定义分类都会删除，家庭账本和主题会保留。操作不可恢复，建议先导出 CSV 或同步备份。",
            confirmLabel = "确认清空",
            danger = true,
            onDismiss = { showClearConfirm = false },
            onConfirm = onClearAll
        )
    }

    importSummary?.let { summary ->
        AlertDialog(
            onDismissRequest = { importSummary = null },
            title = { Text(if (summary.error != null) "导入失败" else "导入完成") },
            text = {
                Text(
                    summary.error ?: "成功导入 ${summary.added} 笔账单，跳过 ${summary.skipped} 行无效数据，新增 ${summary.newCategories} 个分类。",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(onClick = { importSummary = null }) {
                    Text("知道了", color = palette.brand)
                }
            },
            containerColor = Color.White
        )
    }

    updateInfo?.let { info ->
        AlertDialog(
            onDismissRequest = { if (!updateDownloading) updateInfo = null },
            title = { Text("发现新版本 v${info.versionName}") },
            text = {
                Column {
                    if (updateDownloading) {
                        Text("正在下载安装包…", style = MaterialTheme.typography.bodyMedium, color = palette.ink)
                        Spacer(Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { updateProgress },
                            modifier = Modifier.fillMaxWidth(),
                            color = palette.brand,
                            trackColor = palette.line
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "${(updateProgress * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.muted
                        )
                    } else {
                        if (info.notes.isNotBlank()) {
                            Text(info.notes, style = MaterialTheme.typography.bodyMedium, color = palette.ink)
                            Spacer(Modifier.height(10.dp))
                        }
                        Text(
                            buildString {
                                append("当前版本 v$versionName")
                                if (info.size > 0) {
                                    append(" · 安装包 ${"%.1f".format(info.size / 1024.0 / 1024.0)} MB")
                                }
                                append("\n安装会覆盖现有版本，账本数据不受影响。")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.muted
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !updateDownloading,
                    onClick = {
                        updateDownloading = true
                        updateProgress = 0f
                        updateScope.launch {
                            UpdateClient.download(context, info) { done, total ->
                                val fraction = if (total > 0) done.toFloat() / total else 0f
                                withContext(Dispatchers.Main) {
                                    updateProgress = fraction.coerceIn(0f, 1f)
                                }
                            }.onSuccess { apk ->
                                updateDownloading = false
                                updateInfo = null
                                if (ApkInstaller.canInstall(context)) {
                                    ApkInstaller.install(context, apk).onFailure {
                                        onMessage("启动安装失败：${it.message ?: "未知错误"}")
                                    }
                                } else {
                                    pendingApk = apk
                                    showInstallPermission = true
                                }
                            }.onFailure {
                                updateDownloading = false
                                onMessage(it.message ?: "下载失败，请检查网络后重试")
                            }
                        }
                    }
                ) {
                    Text(
                        if (updateDownloading) "下载中…" else "立即更新",
                        color = if (updateDownloading) palette.muted else palette.brand
                    )
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !updateDownloading,
                    onClick = { updateInfo = null }
                ) {
                    Text("稍后", color = palette.muted)
                }
            },
            containerColor = Color.White
        )
    }

    if (showInstallPermission) {
        AlertDialog(
            onDismissRequest = { showInstallPermission = false },
            title = { Text("需要允许安装应用") },
            text = {
                Text(
                    "系统默认禁止安装未知来源应用。请在接下来的设置页里允许「轻记账」安装应用，返回后会继续安装。",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(onClick = { ApkInstaller.openPermissionSettings(context) }) {
                    Text("去设置", color = palette.brand)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showInstallPermission = false
                        pendingApk = null
                    }
                ) {
                    Text("取消", color = palette.muted)
                }
            },
            containerColor = Color.White
        )
    }

    if (showSyncDialog) {
        var server by remember { mutableStateOf(syncConfig.serverUrl) }
        var token by remember { mutableStateOf(syncConfig.token) }
        AlertDialog(
            onDismissRequest = { showSyncDialog = false },
            title = { Text("同步服务器") },
            text = {
                Column {
                    OutlinedTextField(
                        value = server,
                        onValueChange = { server = it },
                        label = { Text("服务器地址") },
                        placeholder = { Text("http://your-server:8787") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = token,
                        onValueChange = { token = it },
                        label = { Text("访问令牌") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "令牌需要与服务器上的 SYNC_TOKEN 一致。",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.muted
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSaveSyncConfig(server, token)
                        showSyncDialog = false
                    },
                    enabled = server.isNotBlank()
                ) {
                    Text("保存", color = if (server.isNotBlank()) palette.brand else palette.muted)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSyncDialog = false }) {
                    Text("取消", color = palette.muted)
                }
            },
            containerColor = Color.White
        )
    }

    if (showPhoneDialog) {
        PhoneBindingDialog(
            title = if (phone == null) "绑定手机号码" else "更换手机号码",
            message = if (phone == null) {
                "手机号用作设备标识。卸载重装或清除数据后，输入同一号码即可取回备份。"
            } else {
                "更换后，新备份会保存到新号码下；旧号码的备份仍保留在服务器上。"
            },
            confirmLabel = if (phone == null) "绑定" else "更换",
            dismissible = true,
            onDismiss = { showPhoneDialog = false },
            onConfirm = {
                onChangePhone(it)
                showPhoneDialog = false
            }
        )
    }

    emojiTarget?.let { category ->
        EmojiPickerDialog(
            title = "更换「${category.name}」图标",
            current = category.emoji,
            onDismiss = { emojiTarget = null },
            onSelect = { emoji -> onChangeCategoryEmoji(category.id, emoji) }
        )
    }

    if (showBackgroundHelp) {
        AlertDialog(
            onDismissRequest = { showBackgroundHelp = false },
            title = { Text("允许后台运行") },
            text = {
                Text(
                    "为了避免支付通知在后台被系统冻结，请允许轻记账后台运行。\n\n" +
                        "ColorOS / OnePlus：应用信息 → 耗电管理 → 完全允许后台行为。\n" +
                        "其他系统：电池优化 → 不限制。",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showBackgroundHelp = false
                        openBackgroundSettings(context)
                    }
                ) {
                    Text("打开设置", color = palette.brand)
                }
            },
            dismissButton = {
                TextButton(onClick = { showBackgroundHelp = false }) {
                    Text("取消", color = palette.muted)
                }
            },
            containerColor = Color.White
        )
    }
}

@Composable
private fun CategoryManagementPager(
    categories: List<Category>,
    onDelete: (Category) -> Unit,
    onChangeEmoji: (Category) -> Unit
) {
    val palette = AppTheme.colors
    val pages = remember(categories) {
        categories.chunked(6).ifEmpty { listOf(emptyList()) }
    }
    val pagerState = rememberPagerState(pageCount = { pages.size })

    LaunchedEffect(pages.size) {
        if (pagerState.currentPage > pages.lastIndex) {
            pagerState.scrollToPage(pages.lastIndex.coerceAtLeast(0))
        }
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .height(104.dp),
            pageSpacing = 12.dp
        ) { page ->
            val items = pages[page]
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                repeat(2) { row ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        repeat(3) { column ->
                            val category = items.getOrNull(row * 3 + column)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                                contentAlignment = Alignment.Center
                            ) {
                                if (category != null) {
                                    CategoryChip(
                                        category = category,
                                        onDelete = { onDelete(category) },
                                        onClick = { onChangeEmoji(category) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (pages.size > 1) {
            Row(
                modifier = Modifier.padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(pages.size) { index ->
                    val active = pagerState.currentPage == index
                    Box(
                        modifier = Modifier
                            .height(6.dp)
                            .width(if (active) 16.dp else 6.dp)
                            .clip(CircleShape)
                            .background(if (active) palette.brand else Color(0xFFD8DEE6))
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryChip(
    category: Category,
    onDelete: () -> Unit,
    onClick: () -> Unit
) {
    val palette = AppTheme.colors
    Box(
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xFFF6F8FA))
                .clickable(enabled = category.custom, onClick = onClick)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(category.emoji, fontSize = 14.sp)
            Spacer(Modifier.width(5.dp))
            Text(
                category.name,
                style = MaterialTheme.typography.labelMedium,
                color = palette.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (category.custom) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 3.dp, y = (-3).dp)
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(0.8.dp, palette.line, CircleShape)
                    .clickable(onClick = onDelete),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = "删除分类",
                    tint = palette.muted,
                    modifier = Modifier.size(11.dp)
                )
            }
        }
    }
}

@Composable
private fun ProfileStat(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(AppTheme.colors.buttonRadius),
        color = Color.White.copy(alpha = 0.14f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.titleMedium, color = Color.White)
            Spacer(Modifier.height(2.dp))
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.68f),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun RuleRow(
    rule: RecurringRule,
    category: Category?,
    onEdit: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    val palette = AppTheme.colors
    val nextRun = remember(rule) { RecurringEngine.nextRun(rule) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
            .padding(start = 4.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CategoryAvatar(emoji = category?.emoji ?: "🧾", size = 40.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    rule.note.ifBlank { category?.name ?: "定时记账" },
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.ink,
                    maxLines = 1,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    (if (rule.type == TxType.INCOME) "+" else "-") + "¥" + formatAmount(rule.amount),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (rule.type == TxType.INCOME) palette.income else palette.expense,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(Modifier.height(3.dp))
            Text(
                buildString {
                    append(RecurringEngine.scheduleLabel(rule))
                    if (rule.enabled && nextRun != null) {
                        append(" · 下次 ")
                        append(nextRun.monthValue)
                        append("月")
                        append(nextRun.dayOfMonth)
                        append("日")
                    } else if (!rule.enabled) {
                        append(" · 已暂停")
                    }
                },
                style = MaterialTheme.typography.labelSmall,
                color = palette.muted
            )
        }
        Switch(
            checked = rule.enabled,
            onCheckedChange = onToggle
        )
        IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) {
            Icon(
                Icons.Filled.DeleteOutline,
                contentDescription = "删除规则",
                tint = palette.muted.copy(alpha = 0.7f),
                modifier = Modifier.size(17.dp)
            )
        }
    }
}

@Composable
private fun DataRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    subtitleColor: Color? = null,
    danger: Boolean = false,
    trailing: String? = null,
    onClick: () -> Unit
) {
    val palette = AppTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(38.dp * palette.avatarRatio))
                .background(if (danger) palette.expense.copy(alpha = 0.08f) else palette.brandSoft),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (danger) palette.expense else palette.brand,
                modifier = Modifier.size(19.dp)
            )
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                color = if (danger) palette.expense else palette.ink
            )
            if (subtitle != null) {
                Spacer(Modifier.height(2.dp))
                Text(
                    subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = subtitleColor ?: palette.muted
                )
            }
        }
        if (trailing != null) {
            Text(trailing, style = MaterialTheme.typography.labelSmall, color = palette.muted)
            Spacer(Modifier.width(6.dp))
        }
        Icon(
            Icons.Filled.ChevronRight,
            contentDescription = null,
            tint = Color(0xFFC4CBD4),
            modifier = Modifier.size(18.dp)
        )
    }
}

/** 标题右侧的文字操作，如「添加分类」「添加」。 */
@Composable
private fun HeaderAction(label: String, onClick: () -> Unit) {
    Text(
        label,
        style = MaterialTheme.typography.labelLarge,
        color = AppTheme.colors.brand,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(start = 8.dp, end = 0.dp, top = 4.dp, bottom = 4.dp)
    )
}

@Composable
private fun AutoDefaultCategoryChip(
    type: TxType,
    category: Category?,
    onClick: () -> Unit
) {
    val palette = AppTheme.colors
    val label = category?.let { "${it.emoji} ${it.name}" } ?: "智能识别"
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (category != null) palette.brandSoft else Color(0xFFF4F6F9),
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                type.label,
                style = MaterialTheme.typography.labelSmall,
                color = if (category != null) palette.brand else palette.muted
            )
            Spacer(Modifier.width(5.dp))
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = if (category != null) palette.brandDeep else palette.ink
            )
        }
    }
}

@Composable
private fun KeywordRuleRow(
    rule: AutoKeywordRule,
    category: Category?,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = AppTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(34.dp * palette.avatarRatio))
                .background(palette.brandSoft),
            contentAlignment = Alignment.Center
        ) {
            Text(category?.emoji ?: "🧾", fontSize = 16.sp)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                "「${rule.keyword}」",
                style = MaterialTheme.typography.titleSmall,
                color = palette.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                buildString {
                    append("→ ${category?.name ?: "分类已删除"}")
                    if (rule.note.isNotBlank()) append(" · 备注「${rule.note}」")
                },
                style = MaterialTheme.typography.labelSmall,
                color = palette.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) {
            Icon(
                Icons.Filled.DeleteOutline,
                contentDescription = "删除关键词规则",
                tint = palette.muted.copy(alpha = 0.7f),
                modifier = Modifier.size(17.dp)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KeywordRuleDialog(
    initial: AutoKeywordRule?,
    categories: List<Category>,
    onDismiss: () -> Unit,
    onConfirm: (keyword: String, categoryId: String, note: String) -> Unit
) {
    val palette = AppTheme.colors
    var keyword by remember { mutableStateOf(initial?.keyword.orEmpty()) }
    val initialCategory = categories.firstOrNull { it.id == initial?.categoryId }
    var type by remember { mutableStateOf(initialCategory?.type ?: TxType.EXPENSE) }
    var categoryId by remember { mutableStateOf(initialCategory?.id.orEmpty()) }
    var note by remember { mutableStateOf(initial?.note.orEmpty()) }
    val canSave = keyword.isNotBlank() && categoryId.isNotBlank()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "添加关键词规则" else "编辑关键词规则") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = keyword,
                    onValueChange = { keyword = it.take(30) },
                    label = { Text("关键词") },
                    placeholder = { Text("如：麦当劳") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "收支类型",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.muted
                )
                Spacer(Modifier.height(6.dp))
                SegmentedControl(
                    options = listOf(TxType.EXPENSE, TxType.INCOME),
                    selected = type,
                    onSelect = {
                        type = it
                        categoryId = ""
                    },
                    label = { it.label },
                    selectedColor = { if (it == TxType.EXPENSE) palette.expense else palette.income }
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "分类",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.muted
                )
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    categories.filter { it.type == type }.forEach { category ->
                        val selected = category.id == categoryId
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (selected) palette.brandSoft else Color(0xFFF4F6F9),
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { categoryId = category.id }
                        ) {
                            Text(
                                "${category.emoji} ${category.name}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) palette.brandDeep else palette.ink,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(30) },
                    label = { Text("备注") },
                    placeholder = { Text("不填则沿用通知内容") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = canSave,
                onClick = { onConfirm(keyword, categoryId, note) }
            ) {
                Text("保存", color = if (canSave) palette.brand else palette.muted)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", color = palette.muted)
            }
        },
        containerColor = Color.White
    )
}

@Composable
private fun AutoDefaultOptionRow(
    emoji: String,
    label: String,
    subtitle: String?,
    selected: Boolean,
    onClick: () -> Unit
) {
    val palette = AppTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(emoji, fontSize = 20.sp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                label,
                style = MaterialTheme.typography.bodyMedium,
                color = if (selected) palette.brandDeep else palette.ink,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            )
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.muted
                )
            }
        }
        if (selected) {
            Icon(
                Icons.Filled.Check,
                contentDescription = "已选中",
                tint = palette.brand,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun AutoChannelChip(
    channel: AutoChannel,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val palette = AppTheme.colors
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (enabled) palette.brandSoft else Color(0xFFF4F6F9),
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (enabled) {
                Icon(
                    Icons.Filled.Check,
                    contentDescription = null,
                    tint = palette.brand,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(Modifier.width(4.dp))
            } else {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFC4CBD4))
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(
                channel.label,
                style = MaterialTheme.typography.labelMedium,
                color = if (enabled) palette.brandDeep else palette.muted
            )
        }
    }
}

private fun checkSmsPermission(context: android.content.Context): Boolean {
    return ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.RECEIVE_SMS
    ) == PackageManager.PERMISSION_GRANTED
}

private fun checkNotificationPermission(context: android.content.Context): Boolean {
    if (Build.VERSION.SDK_INT < 33) return true
    return ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.POST_NOTIFICATIONS
    ) == PackageManager.PERMISSION_GRANTED
}

private fun checkBatteryExemption(context: android.content.Context): Boolean {
    val power = context.getSystemService(android.content.Context.POWER_SERVICE) as? PowerManager
        ?: return false
    return power.isIgnoringBatteryOptimizations(context.packageName)
}

private fun openBackgroundSettings(context: android.content.Context) {
    val manufacturer = Build.MANUFACTURER.lowercase()
    val colorOs = manufacturer.contains("oppo") ||
        manufacturer.contains("oneplus") ||
        manufacturer.contains("realme")
    val packageUri = Uri.parse("package:${context.packageName}")
    val intent = if (colorOs) {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri)
    } else {
        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, packageUri)
    }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }.onFailure {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }
}
