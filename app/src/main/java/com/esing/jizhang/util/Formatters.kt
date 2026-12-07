package com.esing.jizhang.util

import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

fun formatAmount(value: Double): String {
    return String.format(Locale.CHINA, "%,.2f", Math.abs(value))
}

fun formatMoney(value: Double): String = "¥" + formatAmount(value)

fun formatSigned(value: Double): String = if (value < 0) "-¥" + formatAmount(value) else "¥" + formatAmount(value)

fun roundMoney(value: Double): Double = Math.round((value + 1e-9) * 100) / 100.0

/** 金额转为键盘输入框展示格式，整数不带小数，其他保留有效小数 */
fun editableAmount(amount: Double): String {
    val rounded = roundMoney(amount)
    return if (rounded % 1.0 == 0.0) {
        rounded.toLong().toString()
    } else {
        java.math.BigDecimal.valueOf(rounded).stripTrailingZeros().toPlainString()
    }
}

fun monthTitle(month: YearMonth): String = "${month.year}年${month.monthValue}月"

fun monthShort(month: YearMonth): String = "${month.monthValue}月"

fun dateTitle(date: LocalDate, today: LocalDate = LocalDate.now()): String {
    return when (date) {
        today -> "今天"
        today.minusDays(1) -> "昨天"
        else -> "${date.monthValue}月${date.dayOfMonth}日"
    }
}

fun weekdayTitle(date: LocalDate): String {
    val names = arrayOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
    return names[date.dayOfWeek.value - 1]
}

fun dateWithWeekday(date: LocalDate, today: LocalDate = LocalDate.now()): String {
    return "${dateTitle(date, today)} ${weekdayTitle(date)}"
}

fun fullDateTitle(date: LocalDate): String {
    return "${date.year}年${date.monthValue}月${date.dayOfMonth}日 ${weekdayTitle(date)}"
}

fun shortDate(date: LocalDate): String = "${date.monthValue}/${date.dayOfMonth}"

fun percent(value: Double, total: Double): Float {
    if (total <= 0) return 0f
    return (value / total).toFloat().coerceIn(0f, 1f)
}

fun percentText(value: Double, total: Double): String {
    if (total <= 0) return "0%"
    val p = value / total * 100
    return String.format(Locale.CHINA, "%.1f%%", p)
}

fun parseYearMonth(text: String): YearMonth? = runCatching { YearMonth.parse(text) }.getOrNull()

fun formatCsvDate(date: LocalDate): String = date.format(DateTimeFormatter.ISO_LOCAL_DATE)

fun timeOf(timestamp: Long): String {
    val time = java.time.Instant.ofEpochMilli(timestamp)
        .atZone(java.time.ZoneId.systemDefault())
        .toLocalTime()
    return String.format(Locale.CHINA, "%02d:%02d", time.hour, time.minute)
}
