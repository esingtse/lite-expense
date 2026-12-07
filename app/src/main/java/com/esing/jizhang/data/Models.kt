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
    GRAPHITE("石墨黑")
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
    val recurringKey: String? = null
)

/** 家庭账本按年记录大额收支，类目由用户手填，和个人账本完全分开统计。 */
data class FamilyRecord(
    val id: String,
    val type: TxType,
    val amount: Double,
    val category: String,
    val note: String,
    val date: LocalDate,
    val createdAt: Long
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
    val familyRecords: List<FamilyRecord> = emptyList(),
    val theme: ThemeKey = ThemeKey.MINT
)
