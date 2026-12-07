package com.esing.jizhang.data

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.esing.jizhang.util.roundMoney
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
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

    val state: StateFlow<LedgerState> = _state.asStateFlow()
    val messages: SharedFlow<String> = _messages.asSharedFlow()
    val syncStatus: StateFlow<SyncStatus> = _syncStatus.asStateFlow()
    val syncConfig: StateFlow<SyncConfig> = _syncConfig.asStateFlow()
    val autoEnabled: StateFlow<Boolean> = _autoEnabled.asStateFlow()
    val autoChannels: StateFlow<Set<AutoChannel>> = _autoChannels.asStateFlow()

    init {
        val loaded = storage.load()
        val materialized = RecurringEngine.materialize(loaded)
        val (merged, autoCount) = mergeAutoRecords(materialized.state)
        _state.value = merged
        if (merged != loaded) {
            storage.save(merged)
        }
        if (materialized.created > 0) {
            _messages.tryEmit("已自动补记 ${materialized.created} 笔定时账目")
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
        _state.value = newState
        storage.save(newState)
        if (message != null) _messages.tryEmit(message)
    }

    /** 从磁盘重新载入，合并后台 WorkManager 可能生成的账目 */
    fun refresh() {
        val disk = storage.load()
        val materialized = RecurringEngine.materialize(disk)
        val (merged, autoCount) = mergeAutoRecords(materialized.state)
        if (merged != _state.value) {
            _state.value = merged
            storage.save(merged)
        }
        if (materialized.created > 0) {
            _messages.tryEmit("已自动补记 ${materialized.created} 笔定时账目")
        }
        if (autoCount > 0) {
            _messages.tryEmit("已自动记入 $autoCount 笔支付宝账单")
        }
        _syncStatus.value = syncPrefs.status()
        _syncConfig.value = syncPrefs.load()
        _autoEnabled.value = AutoBookkeepPrefs.isEnabled(getApplication())
        _autoChannels.value = AutoBookkeepPrefs.enabledChannels(getApplication())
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
        val updated = _state.value.records.map {
            if (it.id == record.id) record.copy(amount = roundMoney(record.amount), note = record.note.trim()) else it
        }
        commit(_state.value.copy(records = updated), "已保存修改")
    }

    fun deleteRecord(recordId: String) {
        commit(
            _state.value.copy(records = _state.value.records.filterNot { it.id == recordId }),
            "已删除这笔记录"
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

    fun syncNow() {
        if (_syncStatus.value.syncing) return
        _syncStatus.value = _syncStatus.value.copy(syncing = true)
        viewModelScope.launch {
            val result = SyncClient.upload(getApplication())
            val status = SyncStatus(
                lastSyncAt = System.currentTimeMillis(),
                lastOk = result.ok,
                lastMessage = result.message
            )
            syncPrefs.saveStatus(status)
            _syncStatus.value = status
            refresh()
            _messages.tryEmit(result.message)
        }
    }

    fun setAutoBookkeep(enabled: Boolean) {
        AutoBookkeepPrefs.setEnabled(getApplication(), enabled)
        _autoEnabled.value = enabled
        _messages.tryEmit(if (enabled) "已开启自动记账" else "已关闭自动记账")
    }

    fun setAutoChannel(channel: AutoChannel, enabled: Boolean) {
        AutoBookkeepPrefs.setChannelEnabled(getApplication(), channel, enabled)
        _autoChannels.value = AutoBookkeepPrefs.enabledChannels(getApplication())
        _messages.tryEmit(
            if (enabled) "已开启「${channel.label}」自动记账" else "已关闭「${channel.label}」自动记账"
        )
    }

    fun addCategory(name: String, emoji: String, type: TxType): Category? {
        val trimmed = name.trim().take(8)
        if (trimmed.isBlank()) return null
        val category = Defaults.newCategory(trimmed, emoji, type)
        commit(_state.value.copy(categories = _state.value.categories + category), "已添加分类「$trimmed」")
        return category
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
        val now = System.currentTimeMillis()
        commit(
            state.copy(
                categories = state.categories.filterNot { it.id == categoryId },
                categoriesDeleted = state.categoriesDeleted + (categoryId to now),
                records = state.records.map {
                    if (it.categoryId == categoryId) it.copy(categoryId = fallback.id) else it
                },
                rules = state.rules.map {
                    if (it.categoryId == categoryId) {
                        it.copy(categoryId = fallback.id, updatedAt = now)
                    } else {
                        it
                    }
                }
            ),
            "已删除分类，相关账单归入「${fallback.name}」"
        )
    }

    fun saveRule(rule: RecurringRule) {
        val state = _state.value
        val now = System.currentTimeMillis()
        val stamped = rule.copy(updatedAt = now)
        val withRule = if (state.rules.any { it.id == rule.id }) {
            state.copy(
                rules = state.rules.map { if (it.id == rule.id) stamped else it },
                rulesDeleted = state.rulesDeleted - rule.id
            )
        } else {
            state.copy(
                rules = state.rules + stamped,
                rulesDeleted = state.rulesDeleted - rule.id
            )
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
        val now = System.currentTimeMillis()
        val updated = state.copy(
            rules = state.rules.map {
                if (it.id == ruleId) it.copy(enabled = enabled, updatedAt = now) else it
            }
        )
        val materialized = RecurringEngine.materialize(updated)
        commit(
            materialized.state,
            if (enabled) "已开启定时记账" else "已暂停定时记账"
        )
    }

    fun deleteRule(ruleId: String) {
        val state = _state.value
        commit(
            state.copy(
                rules = state.rules.filterNot { it.id == ruleId },
                rulesDeleted = state.rulesDeleted + (ruleId to System.currentTimeMillis())
            ),
            "已删除定时记账"
        )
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
                familyRecords = state.familyRecords,
                familyDeleted = state.familyDeleted,
                rulesDeleted = state.rulesDeleted + state.rules.associate { it.id to now },
                categoriesDeleted = state.categoriesDeleted +
                    state.categories.filter { it.custom }.associate { it.id to now },
                theme = state.theme
            ),
            "数据已清空"
        )
    }

    fun csvTemplate(): String = CsvCodec.template()
}
