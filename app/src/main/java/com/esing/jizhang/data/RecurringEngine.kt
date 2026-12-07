package com.esing.jizhang.data

import java.time.LocalDate
import java.util.UUID

data class MaterializeResult(
    val state: LedgerState,
    val created: Int
)

object RecurringEngine {

    /** 把截止今天所有到期的定时规则补记成账单，保证重复执行不会重复入账 */
    fun materialize(
        state: LedgerState,
        today: LocalDate = LocalDate.now(),
        nowMillis: Long = System.currentTimeMillis()
    ): MaterializeResult {
        if (state.rules.none { it.enabled }) return MaterializeResult(state, 0)

        val existingKeys = state.records.mapNotNullTo(HashSet()) { it.recurringKey }
        val newRecords = mutableListOf<LedgerRecord>()
        var rulesChanged = false

        val updatedRules = state.rules.map { rule ->
            if (!rule.enabled || rule.startDate.isAfter(today)) return@map rule

            val from = when (val last = rule.lastGenerated) {
                null -> rule.startDate
                else -> maxOf(last.plusDays(1), rule.startDate)
            }
            if (from.isAfter(today)) return@map rule

            var cursor = from
            var guard = 0
            while (!cursor.isAfter(today) && guard < 800) {
                if (matches(rule, cursor)) {
                    val key = "recurring:${rule.id}:$cursor"
                    if (existingKeys.add(key)) {
                        newRecords += LedgerRecord(
                            id = "rec-" + UUID.randomUUID().toString().take(12),
                            type = rule.type,
                            amount = rule.amount,
                            categoryId = rule.categoryId,
                            note = rule.note,
                            date = cursor,
                            createdAt = nowMillis + newRecords.size,
                            recurringKey = key
                        )
                    }
                }
                cursor = cursor.plusDays(1)
                guard++
            }
            rulesChanged = true
            rule.copy(lastGenerated = today, updatedAt = nowMillis)
        }

        if (newRecords.isEmpty() && !rulesChanged) return MaterializeResult(state, 0)
        return MaterializeResult(
            state = state.copy(
                records = newRecords + state.records,
                rules = updatedRules
            ),
            created = newRecords.size
        )
    }

    fun matches(rule: RecurringRule, date: LocalDate): Boolean {
        return when (rule.frequency) {
            Frequency.DAILY -> true
            Frequency.WEEKLY -> date.dayOfWeek.value == rule.weeklyDay.coerceIn(1, 7)
            Frequency.MONTHLY -> date.dayOfMonth == rule.monthlyDay.coerceIn(1, 31)
                .coerceAtMost(date.lengthOfMonth())
        }
    }

    fun nextRun(rule: RecurringRule, from: LocalDate = LocalDate.now()): LocalDate? {
        if (!rule.enabled) return null
        var cursor = maxOf(from, rule.startDate)
        rule.lastGenerated?.let { last ->
            val next = last.plusDays(1)
            if (next.isAfter(cursor)) cursor = next
        }
        var guard = 0
        while (guard < 800) {
            if (matches(rule, cursor)) return cursor
            cursor = cursor.plusDays(1)
            guard++
        }
        return null
    }

    fun scheduleLabel(rule: RecurringRule): String {
        return when (rule.frequency) {
            Frequency.DAILY -> "每天"
            Frequency.WEEKLY -> "每周${listOf("一", "二", "三", "四", "五", "六", "日")[rule.weeklyDay.coerceIn(1, 7) - 1]}"
            Frequency.MONTHLY -> "每月${rule.monthlyDay.coerceIn(1, 31)}日"
        }
    }
}
