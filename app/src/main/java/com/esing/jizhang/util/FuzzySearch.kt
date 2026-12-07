package com.esing.jizhang.util

import com.esing.jizhang.data.Category
import com.esing.jizhang.data.LedgerRecord
import java.time.format.DateTimeFormatter
import java.util.Locale

object FuzzySearch {

    fun search(
        records: List<LedgerRecord>,
        categories: List<Category>,
        rawQuery: String
    ): List<LedgerRecord> {
        val query = rawQuery.trim()
        if (query.isEmpty()) return Stats.sorted(records)
        val tokens = query.lowercase(Locale.getDefault()).split(Regex("\\s+")).filter { it.isNotEmpty() }
        val categoryMap = categories.associateBy { it.id }

        return records.mapNotNull { record ->
            val category = categoryMap[record.categoryId]
            val dateText = record.date.toString()
            val fields = listOf(
                record.note,
                category?.name ?: "",
                dateText,
                "${record.date.monthValue}月${record.date.dayOfMonth}日",
                "${record.date.monthValue}/${record.date.dayOfMonth}",
                formatAmount(record.amount),
                record.amount.toString(),
                record.type.label
            )
            var totalScore = 0
            for (token in tokens) {
                val numeric = token.all { it.isDigit() || it == '.' }
                val best = fields.maxOfOrNull { field ->
                    if (numeric) {
                        // 数字关键词只做直接包含，避免 3500 模糊命中 35.00
                        if (field.lowercase(Locale.getDefault()).contains(token)) 140 else 0
                    } else {
                        score(field, token)
                    }
                } ?: 0
                if (best <= 0) return@mapNotNull null
                totalScore += best
            }
            record to totalScore
        }
        .sortedWith(
            compareByDescending<Pair<LedgerRecord, Int>> { it.second }
                .thenByDescending { it.first.date }
                .thenByDescending { it.first.createdAt }
        )
        .map { it.first }
    }

    /** 返回匹配得分，0 表示不匹配。连续命中优先，其次按顺序命中 */
    fun score(text: String, token: String): Int {
        if (text.isBlank() || token.isBlank()) return 0
        val source = text.lowercase(Locale.getDefault())
        val query = token.lowercase(Locale.getDefault())
        val direct = source.indexOf(query)
        if (direct >= 0) {
            return 120 + query.length * 3 - direct.coerceAtMost(20)
        }
        var queryIndex = 0
        var gap = 0
        var lastMatch = -1
        for (i in source.indices) {
            if (queryIndex < query.length && source[i] == query[queryIndex]) {
                if (lastMatch >= 0) gap += i - lastMatch - 1
                lastMatch = i
                queryIndex++
            }
        }
        if (queryIndex != query.length) return 0
        return (60 - gap).coerceAtLeast(10)
    }

    fun highlightRanges(text: String, query: String): List<IntRange> {
        val ranges = mutableListOf<IntRange>()
        val lowerText = text.lowercase(Locale.getDefault())
        query.trim().lowercase(Locale.getDefault())
            .split(Regex("\\s+"))
            .filter { it.isNotEmpty() }
            .forEach { token ->
                var start = lowerText.indexOf(token)
                while (start >= 0) {
                    ranges += start until start + token.length
                    start = lowerText.indexOf(token, start + token.length)
                }
            }
        return ranges
    }

    fun isoDate(record: LedgerRecord): String = record.date.format(DateTimeFormatter.ISO_LOCAL_DATE)
}
