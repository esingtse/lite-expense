package com.esing.jizhang.data

import java.time.LocalDate

enum class TxType {
    EXPENSE,
    INCOME;

    val label: String
        get() = if (this == EXPENSE) "支出" else "收入"
}

enum class Frequency {
    DAILY,
    WEEKLY,
    MONTHLY;

    val label: String
        get() = when (this) {
            DAILY -> "每天"
            WEEKLY -> "每周"
            MONTHLY -> "每月"
        }
}

enum class ThemeKey(val label: String) {
    MINT("薄荷绿"),
    OCEAN("海盐蓝"),
    VIOLET("暮光紫"),
    ROSE("樱花粉"),
    SUNSET("落日橙"),
    GRAPHITE("石墨黑"),
    FOREST("山野绿"),
    AURORA("极光青"),
    SNOW("雪岭蓝"),
    STARRY("星野蓝"),
    NEON("霓虹紫"),
    SKY("晴空蓝")
}

enum class ChartScope { MONTH, YEAR }

enum class RecordSort(val label: String) {
    DATE("日期"),
    AMOUNT("金额")
}

data class Category(
    val id: String,
    val name: String,
    val emoji: String,
    val type: TxType,
    val custom: Boolean = false,
    val createdAt: Long = 0L
)

data class LedgerRecord(
    val id: String,
    val type: TxType,
    val amount: Double,
    val categoryId: String,
    val note: String,
    val date: LocalDate,
    val createdAt: Long,
    val recurringKey: String? = null,
    /** 最后修改时间，跨设备按条目合并时判断新旧；老数据默认等于创建时间。 */
    val updatedAt: Long = createdAt
)

/** 家庭账本按年记录大额收支，类目由用户手填，和个人账本完全分开统计。 */
data class FamilyRecord(
    val id: String,
    val type: TxType,
    val amount: Double,
    val category: String,
    val note: String,
    val date: LocalDate,
    val createdAt: Long,
    /** 最后修改时间，用于跨设备合并时判断新旧；老数据默认等于创建时间。 */
    val updatedAt: Long = createdAt
)

data class RecurringRule(
    val id: String,
    val type: TxType,
    val amount: Double,
    val categoryId: String,
    val note: String,
    val frequency: Frequency,
    val monthlyDay: Int = 1,
    val weeklyDay: Int = 1,
    val startDate: LocalDate,
    val enabled: Boolean = true,
    val lastGenerated: LocalDate? = null
)

data class LedgerState(
    val records: List<LedgerRecord> = emptyList(),
    val categories: List<Category> = Defaults.categories,
    val rules: List<RecurringRule> = emptyList(),
    /** 账单的删除墓碑：记录 ID -> 删除时间，跨设备同步时避免已删账单被旧快照带回。 */
    val deletedRecords: Map<String, Long> = emptyMap(),
    val familyRecords: List<FamilyRecord> = emptyList(),
    /** 家庭账目的删除墓碑：记录 ID -> 删除时间，跨设备同步时避免已删记录被旧数据带回。 */
    val familyDeleted: Map<String, Long> = emptyMap(),
    val theme: ThemeKey = ThemeKey.MINT,
    /** 本机账本最后修改时间，同步时用来判断本机和服务器备份谁更新。 */
    val updatedAt: Long = 0L
)

/** 账本的变更时间：只看个人账单相关数据，家庭账目和主题的改动不算，避免同步时误判谁更新。 */
object LedgerRevision {
    fun of(state: LedgerState): Long = maxOf(
        state.updatedAt,
        state.records.maxOfOrNull { it.createdAt } ?: 0L,
        state.categories.maxOfOrNull { it.createdAt } ?: 0L
    )

    /** 这次改动是否影响个人账本（新增/编辑/删除账单、分类、定时规则）。 */
    fun isPersonalChange(current: LedgerState, next: LedgerState): Boolean =
        next.records != current.records ||
            next.rules != current.rules ||
            next.categories != current.categories ||
            next.deletedRecords != current.deletedRecords
}
