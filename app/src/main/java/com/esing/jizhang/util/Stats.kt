package com.esing.jizhang.util

import com.esing.jizhang.data.Category
import com.esing.jizhang.data.LedgerRecord
import com.esing.jizhang.data.TxType
import java.time.LocalDate
import java.time.YearMonth

data class Summary(val expense: Double, val income: Double) {
    val balance: Double get() = income - expense
}

data class CategoryStat(
    val category: Category,
    val amount: Double,
    val count: Int
)

object Stats {

    fun summary(records: List<LedgerRecord>): Summary {
        var expense = 0.0
        var income = 0.0
        records.forEach { record ->
            if (record.type == TxType.EXPENSE) expense += record.amount else income += record.amount
        }
        return Summary(roundMoney(expense), roundMoney(income))
    }

    fun inMonth(records: List<LedgerRecord>, month: YearMonth): List<LedgerRecord> {
        return records.filter { YearMonth.from(it.date) == month }
    }

    fun inYear(records: List<LedgerRecord>, year: Int): List<LedgerRecord> {
        return records.filter { it.date.year == year }
    }

    fun categoryStats(
        records: List<LedgerRecord>,
        categories: List<Category>,
        type: TxType
    ): List<CategoryStat> {
        val map = categories.associateBy { it.id }
        val grouped = records
            .filter { it.type == type }
            .groupBy { it.categoryId }
            .mapNotNull { (categoryId, list) ->
                val category = map[categoryId] ?: return@mapNotNull null
                CategoryStat(category, roundMoney(list.sumOf { it.amount }), list.size)
            }
        return grouped.filter { it.amount > 0 }.sortedByDescending { it.amount }
    }

    /** 12 个月的金额序列，用于折线图 */
    fun monthlySeries(records: List<LedgerRecord>, year: Int, type: TxType): List<Double> {
        val values = DoubleArray(12)
        records.forEach { record ->
            if (record.type == type && record.date.year == year) {
                values[record.date.monthValue - 1] += record.amount
            }
        }
        return values.map { roundMoney(it) }
    }

    fun monthlySummary(records: List<LedgerRecord>, month: YearMonth): Summary {
        return summary(inMonth(records, month))
    }

    fun sorted(records: List<LedgerRecord>): List<LedgerRecord> {
        return records.sortedWith(compareByDescending<LedgerRecord> { it.date }.thenByDescending { it.createdAt })
    }

    fun years(records: List<LedgerRecord>, fallback: Int = LocalDate.now().year): List<Int> {
        val years = records.map { it.date.year }.distinct().sortedDescending()
        return if (years.isEmpty()) listOf(fallback) else years
    }
}
