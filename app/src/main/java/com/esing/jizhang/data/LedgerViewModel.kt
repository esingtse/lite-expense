package com.esing.jizhang.data

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.esing.jizhang.util.UserIdentity
import com.esing.jizhang.util.roundMoney
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.util.UUID

data class ImportSummary(
    val added: Int,
    val skipped: Int,
    val newCategories: Int,
    val error: String? = null
)

class LedgerViewModel(application: Application) : AndroidViewModel(application) {

    private val storage = LedgerStorage(application)
    private val autoStore = AutoPendingStore(application)
    private val syncPrefs = SyncPreferences(application)
    private val _state = MutableStateFlow(LedgerState())
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 12)
    private val _syncStatus = MutableStateFlow(syncPrefs.status())
    private val _syncConfig = MutableStateFlow(syncPrefs.load())
    private val _autoEnabled = MutableStateFlow(AutoBookkeepPrefs.isEnabled(application))
    private val _autoChannels = MutableStateFlow(AutoBookkeepPrefs.enabledChannels(application))
    private val _autoDefaults = MutableStateFlow(AutoBookkeepPrefs.defaultCategories(application))
    private val _autoKeywordRules = MutableStateFlow(AutoBookkeepPrefs.keywordRules(application))
    private val _autoKeywordChannels = MutableStateFlow(AutoBookkeepPrefs.keywordChannels(application))
    private val _phone = MutableStateFlow(UserIdentity.get(application))
    private val syncMutex = Mutex()
    /** 前台心跳任务，App 进入后台时取消。 */
    private var foregroundSyncJob: Job? = null

    val state: StateFlow<LedgerState> = _state.asStateFlow()
    val messages: SharedFlow<String> = _messages.asSharedFlow()
    val syncStatus: StateFlow<SyncStatus> = _syncStatus.asStateFlow()
    val syncConfig: StateFlow<SyncConfig> = _syncConfig.asStateFlow()
    val autoEnabled: StateFlow<Boolean> = _autoEnabled.asStateFlow()
    val autoChannels: StateFlow<Set<AutoChannel>> = _autoChannels.asStateFlow()
    val autoDefaultCategories: StateFlow<Map<TxType, String>> = _autoDefaults.asStateFlow()
    val autoKeywordRules: StateFlow<List<AutoKeywordRule>> = _autoKeywordRules.asStateFlow()
    val autoKeywordChannels: StateFlow<Set<AutoChannel>> = _autoKeywordChannels.asStateFlow()
    val phone: StateFlow<String?> = _phone.asStateFlow()

    init {
        var recurringCreated = 0
        var autoCount = 0
        // 原子读改写，避免与后台同步互相覆盖
        storage.update { disk ->
            val materialized = RecurringEngine.materialize(disk)
            recurringCreated = materialized.created
            val (merged, auto) = mergeAutoRecords(materialized.state)
            autoCount = auto
            merged
        }
        _state.value = storage.load()
        if (recurringCreated > 0) {
            _messages.tryEmit("已自动补记 $recurringCreated 笔定时账目")
        }
        if (autoCount > 0) {
            _messages.tryEmit("已自动记入 $autoCount 笔支付宝账单")
        }
        viewModelScope.launch {
            AutoBookkeepBus.events.collect { refresh() }
        }
    }

    private fun commit(newState: LedgerState, message: String? = null) {
        if (newState == _state.value) {
            if (message != null) _messages.tryEmit(message)
            return
        }
        // 只有账单、分类、规则变化才刷新变更时间；改家庭账本或主题不影响同步判定
        val stamped = newState.copy(
            updatedAt = if (LedgerRevision.isPersonalChange(_state.value, newState)) {
                System.currentTimeMillis()
            } else {
                _state.value.updatedAt
            }
        )
        _state.value = stamped
        storage.save(stamped)
        if (message != null) _messages.tryEmit(message)
    }

    /**
     * 前台无感同步：先确认服务器可达，再每 3 秒静默合并一次。
     * 连不上服务器就完全不启动，避免离线时反复失败。
     */
    fun startForegroundSync() {
        if (foregroundSyncJob?.isActive == true) return
        val config = syncPrefs.load()
        if (!config.enabled || config.serverUrl.isBlank()) return
        if (UserIdentity.get(getApplication()) == null) return
        foregroundSyncJob = viewModelScope.launch {
            if (!SyncClient.isReachable(getApplication())) return@launch
            // 首次带力上传，顺带同步家庭账本
            var force = true
            while (isActive) {
                runSilentSync(force)
                force = false
                delay(FOREGROUND_SYNC_INTERVAL_MS)
            }
        }
    }

    /** App 进入后台时暂停心跳。 */
    fun stopForegroundSync() {
        foregroundSyncJob?.cancel()
        foregroundSyncJob = null
    }

    private suspend fun runSilentSync(force: Boolean) {
        val result = syncMutex.withLock { SyncClient.sync(getApplication(), force) }
        val previous = _syncStatus.value
        // 3 秒一次，状态没变化就不动界面
        if (previous.lastOk != result.ok || previous.lastMessage != result.message) {
            val status = SyncStatus(
                lastSyncAt = System.currentTimeMillis(),
                lastOk = result.ok,
                lastMessage = result.message
            )
            syncPrefs.saveStatus(status)
            _syncStatus.value = status
        }
        if (result.ok && result.updated) refresh()
    }

    /** 从磁盘重新载入，合并后台 WorkManager 可能生成的账目 */
    fun refresh() {
        var recurringCreated = 0
        var autoCount = 0
        storage.update { disk ->
            val materialized = RecurringEngine.materialize(disk)
            recurringCreated = materialized.created
            val (merged, auto) = mergeAutoRecords(materialized.state)
            autoCount = auto
            merged
        }
        val disk = storage.load()
        if (disk != _state.value) {
            _state.value = disk
        }
        if (recurringCreated > 0) {
            _messages.tryEmit("已自动补记 $recurringCreated 笔定时账目")
        }
        if (autoCount > 0) {
            _messages.tryEmit("已自动记入 $autoCount 笔支付宝账单")
        }
        _syncStatus.value = syncPrefs.status()
        _syncConfig.value = syncPrefs.load()
        _autoEnabled.value = AutoBookkeepPrefs.isEnabled(getApplication())
        _autoChannels.value = AutoBookkeepPrefs.enabledChannels(getApplication())
        _autoDefaults.value = AutoBookkeepPrefs.defaultCategories(getApplication())
        _phone.value = UserIdentity.get(getApplication())
    }

    /** 把通知监听服务积攒的支付宝账单并入账本，合并后清空待处理队列。 */
    private fun mergeAutoRecords(state: LedgerState): Pair<LedgerState, Int> {
        val pending = autoStore.pending()
        if (pending.isEmpty()) return state to 0
        val existing = state.records.mapTo(HashSet()) { it.id }
        val fresh = pending.filter { it.id !in existing }
        autoStore.clear()
        if (fresh.isEmpty()) return state to 0
        return state.copy(records = state.records + fresh) to fresh.size
    }

    fun addRecord(
        type: TxType,
        amount: Double,
        categoryId: String,
        note: String,
        date: LocalDate
    ) {
        if (amount <= 0 || categoryId.isBlank()) return
        val record = LedgerRecord(
            id = "r-" + UUID.randomUUID().toString().take(12),
            type = type,
            amount = roundMoney(amount),
            categoryId = categoryId,
            note = note.trim(),
            date = date,
            createdAt = System.currentTimeMillis()
        )
        commit(_state.value.copy(records = _state.value.records + record), "已记一笔")
    }

    fun updateRecord(record: LedgerRecord) {
        if (record.amount <= 0) return
        val now = System.currentTimeMillis()
        val updated = _state.value.records.map {
            if (it.id == record.id) {
                record.copy(
                    amount = roundMoney(record.amount),
                    note = record.note.trim(),
                    updatedAt = now
                )
            } else {
                it
            }
        }
        commit(_state.value.copy(records = updated), "已保存修改")
    }

    fun deleteRecord(recordId: String) {
        val state = _state.value
        val now = System.currentTimeMillis()
        commit(
            state.copy(
                records = state.records.filterNot { it.id == recordId },
                // 写墓碑，避免另一台设备的旧快照把这条带回来
                deletedRecords = state.deletedRecords + (recordId to now)
            ),
            "已删除这笔记录"
        )
    }

    fun deleteRecords(recordIds: Set<String>) {
        if (recordIds.isEmpty()) return
        val state = _state.value
        val remaining = state.records.filterNot { it.id in recordIds }
        if (remaining.size == state.records.size) return
        val now = System.currentTimeMillis()
        commit(
            state.copy(
                records = remaining,
                deletedRecords = state.deletedRecords + recordIds.associateWith { now }
            ),
            "已删除 ${state.records.size - remaining.size} 笔记录"
        )
    }

    fun changeRecordsCategory(recordIds: Set<String>, categoryId: String) {
        if (recordIds.isEmpty()) return
        val category = _state.value.categories.firstOrNull { it.id == categoryId } ?: return
        val now = System.currentTimeMillis()
        var changed = 0
        val updated = _state.value.records.map { record ->
            if (record.id in recordIds && record.type == category.type) {
                changed++
                record.copy(categoryId = categoryId, updatedAt = now)
            } else {
                record
            }
        }
        if (changed == 0) {
            _messages.tryEmit("所选账单与分类类型不一致")
            return
        }
        commit(
            _state.value.copy(records = updated),
            "已将 $changed 笔账单改为「${category.name}」"
        )
    }

    fun addFamilyRecord(
        type: TxType,
        amount: Double,
        category: String,
        note: String,
        date: LocalDate
    ) {
        val name = FamilyCategories.normalize(type, category)
        if (amount <= 0) return
        val now = System.currentTimeMillis()
        val record = FamilyRecord(
            id = "f-" + UUID.randomUUID().toString().take(12),
            type = type,
            amount = roundMoney(amount),
            category = name,
            note = note.trim(),
            date = date,
            createdAt = now,
            updatedAt = now
        )
        commit(_state.value.copy(familyRecords = _state.value.familyRecords + record), "已记入家庭账本")
    }

    fun updateFamilyRecord(record: FamilyRecord) {
        if (record.amount <= 0) return
        val updated = _state.value.familyRecords.map {
            if (it.id == record.id) {
                record.copy(
                    amount = roundMoney(record.amount),
                    category = FamilyCategories.normalize(record.type, record.category),
                    note = record.note.trim(),
                    updatedAt = System.currentTimeMillis()
                )
            } else {
                it
            }
        }
        commit(_state.value.copy(familyRecords = updated), "已保存家庭账目")
    }

    fun deleteFamilyRecord(recordId: String) {
        commit(
            _state.value.copy(
                familyRecords = _state.value.familyRecords.filterNot { it.id == recordId },
                familyDeleted = _state.value.familyDeleted + (recordId to System.currentTimeMillis())
            ),
            "已删除家庭账目"
        )
    }

    fun saveSyncConfig(serverUrl: String, token: String) {
        val current = syncPrefs.load()
        val updated = current.copy(serverUrl = serverUrl.trim(), token = token.trim())
        syncPrefs.save(updated)
        _syncConfig.value = updated
        if (updated.enabled) SyncScheduler.schedule(getApplication())
        _messages.tryEmit("同步设置已保存")
    }

    fun setSyncEnabled(enabled: Boolean) {
        val current = syncPrefs.load()
        val updated = current.copy(enabled = enabled)
        syncPrefs.save(updated)
        _syncConfig.value = updated
        _syncStatus.value = syncPrefs.status()
        if (enabled) {
            SyncScheduler.schedule(getApplication())
            _messages.tryEmit("已开启每日 22:00 自动同步")
        } else {
            SyncScheduler.cancel(getApplication())
            _messages.tryEmit("已关闭自动同步")
        }
    }

    fun syncNow() = runSync(showMessage = true, force = true)

    /** 明细页下拉刷新：只拉取最新内容，本地没变化就不重复上传，也不弹提示。 */
    fun syncFromPull() = runSync(showMessage = false, force = false)

    private fun runSync(showMessage: Boolean, force: Boolean) {
        if (_syncStatus.value.syncing) return
        _syncStatus.value = _syncStatus.value.copy(syncing = true)
        viewModelScope.launch {
            val result = syncMutex.withLock { SyncClient.sync(getApplication(), force) }
            val status = SyncStatus(
                lastSyncAt = System.currentTimeMillis(),
                lastOk = result.ok,
                lastMessage = result.message
            )
            syncPrefs.saveStatus(status)
            _syncStatus.value = status
            refresh()
            if (showMessage) _messages.tryEmit(result.message)
        }
    }

    fun bindPhone(raw: String) {
        val normalized = UserIdentity.normalize(raw)
        if (!UserIdentity.isValid(normalized)) {
            _messages.tryEmit("请输入正确的 11 位手机号码")
            return
        }

        val firstBind = UserIdentity.get(getApplication()) == null
        UserIdentity.set(getApplication(), normalized)
        _phone.value = normalized
        val current = syncPrefs.load()
        syncPrefs.save(current.copy(deviceId = normalized))
        _syncConfig.value = syncPrefs.load()

        if (firstBind && !current.enabled && current.serverUrl.isNotBlank()) {
            val enabled = syncPrefs.load().copy(enabled = true)
            syncPrefs.save(enabled)
            _syncConfig.value = enabled
            SyncScheduler.schedule(getApplication())
        }

        val local = storage.load()
        val empty = local.records.isEmpty() && local.rules.isEmpty() &&
            local.familyRecords.isEmpty() && local.categories.none { it.custom }
        if (empty) {
            _messages.tryEmit("正在查找 ${UserIdentity.masked(normalized)} 的备份…")
        } else {
            _messages.tryEmit("手机号已绑定：${UserIdentity.masked(normalized)}")
        }
        // 统一走一次同步：服务器备份更新就拉取，本机更新就上传
        if (current.serverUrl.isNotBlank()) syncNow()
    }

    fun setAutoBookkeep(enabled: Boolean) {
        AutoBookkeepPrefs.setEnabled(getApplication(), enabled)
        _autoEnabled.value = enabled
        if (enabled) {
            AutoBookkeepKeeper.schedule(getApplication())
            AutoBookkeepKeeper.kick(getApplication(), 5L)
            AutoBookkeepKeepAliveService.start(getApplication())
            AutoBookkeepService.requestRebind(getApplication())
        } else {
            AutoBookkeepKeeper.cancel(getApplication())
            AutoBookkeepKeepAliveService.stop(getApplication())
        }
        _messages.tryEmit(if (enabled) "已开启自动记账" else "已关闭自动记账")
    }

    fun setAutoChannel(channel: AutoChannel, enabled: Boolean) {
        AutoBookkeepPrefs.setChannelEnabled(getApplication(), channel, enabled)
        _autoChannels.value = AutoBookkeepPrefs.enabledChannels(getApplication())
        _messages.tryEmit(
            if (enabled) "已开启「${channel.label}」自动记账" else "已关闭「${channel.label}」自动记账"
        )
    }

    fun setAutoDefaultCategory(type: TxType, categoryId: String) {
        AutoBookkeepPrefs.setDefaultCategory(getApplication(), type, categoryId)
        _autoDefaults.value = AutoBookkeepPrefs.defaultCategories(getApplication())
        val category = _state.value.categories.firstOrNull { it.id == categoryId && it.type == type }
        _messages.tryEmit(
            if (category != null) "自动记账默认${type.label}分类已设为「${category.name}」"
            else "已恢复按关键词识别自动记账${type.label}分类"
        )
    }

    fun setAutoKeywordChannel(channel: AutoChannel, enabled: Boolean) {
        if (channel !in KEYWORD_SUPPORTED_CHANNELS) return
        val current = AutoBookkeepPrefs.keywordChannels(getApplication()).toMutableSet()
        if (enabled) current += channel else current -= channel
        AutoBookkeepPrefs.setKeywordChannels(getApplication(), current)
        _autoKeywordChannels.value = AutoBookkeepPrefs.keywordChannels(getApplication())
        _messages.tryEmit(
            if (enabled) "已开启「${channel.label}」关键词记账" else "已关闭「${channel.label}」关键词记账"
        )
    }

    /** 保存关键词规则；id 为 null 时新增，否则更新已有规则。 */
    fun saveAutoKeywordRule(
        id: String?,
        channel: AutoChannel,
        keyword: String,
        categoryId: String,
        note: String
    ) {
        val trimmedKeyword = keyword.trim()
        if (trimmedKeyword.isBlank()) {
            _messages.tryEmit("关键词不能为空")
            return
        }
        val category = _state.value.categories.firstOrNull { it.id == categoryId }
        if (category == null) {
            _messages.tryEmit("请选择分类")
            return
        }
        val effectiveChannel = channel.takeIf { it in KEYWORD_SUPPORTED_CHANNELS } ?: AutoChannel.ALIPAY
        val current = AutoBookkeepPrefs.keywordRules(getApplication())
        val rule = AutoKeywordRule(
            id = id ?: ("kw-" + UUID.randomUUID().toString().take(8)),
            keyword = trimmedKeyword.take(30),
            categoryId = categoryId,
            note = note.trim().take(30),
            channel = effectiveChannel
        )
        val updated = if (current.any { it.id == rule.id }) {
            current.map { if (it.id == rule.id) rule else it }
        } else {
            current + rule
        }
        AutoBookkeepPrefs.setKeywordRules(getApplication(), updated)
        _autoKeywordRules.value = updated
        _messages.tryEmit("已保存关键词「${rule.keyword}」的记账规则")
    }

    fun deleteAutoKeywordRule(id: String) {
        val current = AutoBookkeepPrefs.keywordRules(getApplication())
        val rule = current.firstOrNull { it.id == id } ?: return
        val updated = current.filterNot { it.id == id }
        AutoBookkeepPrefs.setKeywordRules(getApplication(), updated)
        _autoKeywordRules.value = updated
        _messages.tryEmit("已删除关键词「${rule.keyword}」")
    }

    fun testAutoNotify() {
        val context = getApplication<Application>()
        val payment = ParsedPayment(
            type = TxType.EXPENSE,
            amount = 12.34,
            categoryId = "expense-food",
            note = "午餐",
            channel = AutoChannel.ALIPAY
        )
        val categories = _state.value.categories
        val categoryId = resolveAutoCategory(
            AutoBookkeepPrefs.defaultCategory(context, payment.type),
            payment.type,
            payment.categoryId,
            categories
        )
        val categoryName = categories.firstOrNull { it.id == categoryId }?.name ?: "未分类"
        // 模拟一次完整的自动记账：写入待入账队列、发通知、刷新明细
        AutoPendingStore(context).append(
            LedgerRecord(
                id = "auto-" + UUID.randomUUID().toString().take(12),
                type = payment.type,
                amount = payment.amount,
                categoryId = categoryId,
                note = "测试自动记账 · ${payment.note}",
                date = LocalDate.now(),
                createdAt = System.currentTimeMillis()
            )
        )
        AutoBookkeepNotifier.show(context, payment, categoryName)
        refresh()
        _messages.tryEmit("已模拟一笔自动记账：¥12.34 $categoryName，可在明细中删除")
    }

    fun resetAutoDedupe() {
        AutoBookkeepPrefs.resetDedupe(getApplication())
        val queued = AutoBookkeepService.scanActiveNotifications()
        refresh()
        _messages.tryEmit(
            if (queued > 0) "已重置去重并补记 $queued 笔" else "已重置自动记账去重记录"
        )
    }

    fun addCategory(name: String, emoji: String, type: TxType): Category? {
        val trimmed = name.trim().take(8)
        if (trimmed.isBlank()) return null
        val category = Defaults.newCategory(trimmed, emoji, type)
        commit(_state.value.copy(categories = _state.value.categories + category), "已添加分类「$trimmed」")
        return category
    }

    fun updateCategoryEmoji(categoryId: String, emoji: String) {
        val state = _state.value
        val category = state.categories.firstOrNull { it.id == categoryId } ?: return
        if (!category.custom) return
        commit(
            state.copy(
                categories = state.categories.map {
                    if (it.id == categoryId) it.copy(emoji = emoji.take(8)) else it
                }
            ),
            "已更换分类图标"
        )
    }

    fun deleteCategory(categoryId: String) {
        val category = _state.value.categories.firstOrNull { it.id == categoryId } ?: return
        if (!category.custom) {
            _messages.tryEmit("默认分类不可删除")
            return
        }
        val fallback = _state.value.categories.firstOrNull {
            it.id != categoryId && it.type == category.type && !it.custom
        } ?: _state.value.categories.firstOrNull { it.id != categoryId && it.type == category.type }
        ?: return

        val state = _state.value
        commit(
            state.copy(
                categories = state.categories.filterNot { it.id == categoryId },
                records = state.records.map {
                    if (it.categoryId == categoryId) it.copy(categoryId = fallback.id) else it
                },
                rules = state.rules.map {
                    if (it.categoryId == categoryId) it.copy(categoryId = fallback.id) else it
                }
            ),
            "已删除分类，相关账单归入「${fallback.name}」"
        )
        // 被删除的分类如果正被设为自动记账默认分类，回退到关键词识别
        val cleared = TxType.entries.filter {
            AutoBookkeepPrefs.defaultCategory(getApplication(), it) == categoryId
        }
        if (cleared.isNotEmpty()) {
            cleared.forEach { AutoBookkeepPrefs.setDefaultCategory(getApplication(), it, "") }
            _autoDefaults.value = AutoBookkeepPrefs.defaultCategories(getApplication())
        }
        // 指向已删除分类的关键词规则一并清理，避免展示无效配置
        val rules = AutoBookkeepPrefs.keywordRules(getApplication())
        if (rules.any { it.categoryId == categoryId }) {
            val kept = rules.filterNot { it.categoryId == categoryId }
            AutoBookkeepPrefs.setKeywordRules(getApplication(), kept)
            _autoKeywordRules.value = kept
        }
    }

    fun saveRule(rule: RecurringRule) {
        val state = _state.value
        val withRule = if (state.rules.any { it.id == rule.id }) {
            state.copy(rules = state.rules.map { if (it.id == rule.id) rule else it })
        } else {
            state.copy(rules = state.rules + rule)
        }
        val materialized = RecurringEngine.materialize(withRule)
        val message = if (materialized.created > 0) {
            "定时记账已保存，补记 ${materialized.created} 笔"
        } else {
            "定时记账已保存"
        }
        commit(materialized.state, message)
    }

    fun toggleRule(ruleId: String, enabled: Boolean) {
        val state = _state.value
        val updated = state.copy(
            rules = state.rules.map { if (it.id == ruleId) it.copy(enabled = enabled) else it }
        )
        val materialized = RecurringEngine.materialize(updated)
        commit(
            materialized.state,
            if (enabled) "已开启定时记账" else "已暂停定时记账"
        )
    }

    fun deleteRule(ruleId: String) {
        val state = _state.value
        commit(state.copy(rules = state.rules.filterNot { it.id == ruleId }), "已删除定时记账")
    }

    fun setTheme(theme: ThemeKey) {
        commit(_state.value.copy(theme = theme))
    }

    fun importCsv(text: String): ImportSummary {
        return runCatching {
            val current = _state.value
            val outcome = CsvCodec.import(text, current)
            val newCategories = outcome.categories.size - current.categories.size
            if (outcome.records.isEmpty()) {
                return ImportSummary(0, outcome.skipped, 0)
            }
            commit(
                current.copy(
                    records = current.records + outcome.records,
                    categories = outcome.categories
                ),
                "已导入 ${outcome.records.size} 笔账单"
            )
            ImportSummary(outcome.records.size, outcome.skipped, newCategories)
        }.getOrElse { error ->
            ImportSummary(0, 0, 0, error.message ?: "CSV 解析失败")
        }
    }

    fun exportCsv(): String = CsvCodec.export(_state.value)

    fun loadDemoData(): Int {
        val demo = DemoData.generate()
        if (demo.isEmpty()) return 0
        commit(
            _state.value.copy(records = _state.value.records + demo),
            "已载入 ${demo.size} 笔示例数据"
        )
        return demo.size
    }

    fun clearAll() {
        val state = _state.value
        val now = System.currentTimeMillis()
        commit(
            LedgerState(
                records = emptyList(),
                categories = Defaults.categories,
                rules = emptyList(),
                // 给清掉的账单写墓碑，另一台设备同步时也会删除
                deletedRecords = state.records.associate { it.id to now },
                familyRecords = state.familyRecords,
                familyDeleted = state.familyDeleted,
                theme = state.theme
            ),
            "数据已清空"
        )
    }

    fun csvTemplate(): String = CsvCodec.template()

    companion object {
        /** 前台无感同步的间隔。 */
        private const val FOREGROUND_SYNC_INTERVAL_MS = 3_000L
    }
}
