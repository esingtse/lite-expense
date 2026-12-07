package com.esing.jizhang.data

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

data class ImportOutcome(
    val records: List<LedgerRecord>,
    val categories: List<Category>,
    val skipped: Int
)

object CsvCodec {
    private val exportFormat = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private val importFormats = listOf(
        DateTimeFormatter.ofPattern("yyyy-M-d"),
        DateTimeFormatter.ofPattern("yyyy/M/d"),
        DateTimeFormatter.ofPattern("yyyy.M.d"),
        DateTimeFormatter.ofPattern("yyyy年M月d日"),
        DateTimeFormatter.ofPattern("yyyy/MM/dd")
    )

    fun export(state: LedgerState): String {
        val categoryMap = state.categories.associateBy { it.id }
        val builder = StringBuilder("\uFEFF")
        builder.append("日期,类型,分类,金额,备注\r\n")
        state.records
            .sortedWith(compareByDescending<LedgerRecord> { it.date }.thenByDescending { it.createdAt })
            .forEach { record ->
                val category = categoryMap[record.categoryId]?.name ?: "未分类"
                builder.append(
                    listOf(
                        record.date.format(exportFormat),
                        record.type.label,
                        category,
                        String.format(Locale.US, "%.2f", record.amount),
                        record.note
                    ).joinToString(",") { escape(it) }
                ).append("\r\n")
            }
        return builder.toString()
    }

    fun import(text: String, current: LedgerState): ImportOutcome {
        val rows = parseRows(text)
        if (rows.isEmpty()) return ImportOutcome(emptyList(), current.categories, 0)

        val header = detectHeader(rows.first())
        val dataRows = if (header != null) rows.drop(1) else rows
        val columns = header ?: Columns(date = 0, type = 1, category = 2, amount = 3, note = 4)

        val categories = current.categories.toMutableList()
        val records = mutableListOf<LedgerRecord>()
        var skipped = 0
        val baseTime = System.currentTimeMillis()

        dataRows.forEachIndexed { index, row ->
            if (row.all { it.isBlank() }) return@forEachIndexed
            fun cell(column: Int): String {
                if (column < 0 || column >= row.size) return ""
                return row[column].trim()
            }

            val date = parseDate(cell(columns.date))
            val amountRaw = cell(columns.amount)
            val amount = parseAmount(amountRaw)
            if (date == null || amount <= 0) {
                skipped++
                return@forEachIndexed
            }

            val typeCell = cell(columns.type)
            val rawAmount = amountRaw.replace(" ", "")
            val type = when {
                typeCell.contains("收") || typeCell.contains("income", true) -> TxType.INCOME
                typeCell.contains("支") || typeCell.contains("expense", true) -> TxType.EXPENSE
                rawAmount.startsWith("+") -> TxType.INCOME
                rawAmount.startsWith("-") -> TxType.EXPENSE
                else -> TxType.EXPENSE
            }

            val categoryName = cell(columns.category).ifBlank { "其他" }
            var category = categories.firstOrNull { it.name == categoryName && it.type == type }
            if (category == null) {
                category = Defaults.newCategory(categoryName.take(8), "🏷️", type)
                categories += category
            }

            records += LedgerRecord(
                id = "csv-" + UUID.randomUUID().toString().take(12),
                type = type,
                amount = amount,
                categoryId = category.id,
                note = cell(columns.note).ifBlank { categoryName },
                date = date,
                createdAt = baseTime + index
            )
        }

        return ImportOutcome(records, categories, skipped)
    }

    private fun parseAmount(raw: String): Double {
        val cleaned = raw.replace("¥", "").replace("￥", "")
            .replace(",", "").replace(" ", "")
            .removePrefix("+")
            .removePrefix("-")
        return cleaned.toDoubleOrNull()?.let { Math.round(Math.abs(it) * 100) / 100.0 } ?: 0.0
    }

    private fun parseDate(raw: String): LocalDate? {
        if (raw.isBlank()) return null
        importFormats.forEach { formatter ->
            runCatching { return LocalDate.parse(raw, formatter) }
        }
        return null
    }

    private fun escape(value: String): String {
        val needsQuote = value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')
        val escaped = value.replace("\"", "\"\"")
        return if (needsQuote) "\"$escaped\"" else escaped
    }

    private data class Columns(
        val date: Int,
        val type: Int,
        val category: Int,
        val amount: Int,
        val note: Int
    )

    private fun detectHeader(row: List<String>): Columns? {
        val normalized = row.map { it.trim().lowercase(Locale.getDefault()) }
        fun indexOf(vararg keys: String): Int {
            return normalized.indexOfFirst { cell -> keys.any { cell.contains(it) } }
        }
        val date = indexOf("日期", "date", "时间")
        val amount = indexOf("金额", "amount", "金额（元）", "钱")
        if (date < 0 || amount < 0) return null
        return Columns(
            date = date,
            type = indexOf("类型", "type", "收支"),
            category = indexOf("分类", "类别", "category"),
            amount = amount,
            note = indexOf("备注", "说明", "note", "remark")
        )
    }

    private fun parseRows(text: String): List<List<String>> {
        val source = text.removePrefix("\uFEFF")
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val cell = StringBuilder()
        var inQuotes = false
        var index = 0

        fun flushRow() {
            row.add(cell.toString())
            cell.clear()
            if (row.any { it.isNotBlank() }) rows.add(row)
            row = mutableListOf()
        }

        while (index < source.length) {
            val char = source[index]
            if (inQuotes) {
                when {
                    char == '"' && index + 1 < source.length && source[index + 1] == '"' -> {
                        cell.append('"')
                        index += 2
                    }
                    char == '"' -> {
                        inQuotes = false
                        index++
                    }
                    else -> {
                        cell.append(char)
                        index++
                    }
                }
            } else {
                when (char) {
                    '"' -> {
                        inQuotes = true
                        index++
                    }
                    ',' -> {
                        row.add(cell.toString())
                        cell.clear()
                        index++
                    }
                    '\n' -> {
                        flushRow()
                        index++
                    }
                    '\r' -> {
                        if (index + 1 < source.length && source[index + 1] == '\n') index++
                        flushRow()
                        index++
                    }
                    else -> {
                        cell.append(char)
                        index++
                    }
                }
            }
        }
        if (cell.isNotEmpty() || row.isNotEmpty()) flushRow()
        return rows
    }

    fun template(): String {
        return """
            |日期,类型,分类,金额,备注
            |2026-12-01,支出,餐饮,35.50,午餐
            |2026-12-05,收入,工资,12000,当月工资
        """.trimMargin()
    }

    /** 兼容 UTF-8（含 BOM）与 Excel 常见的 GBK 编码 */
    fun decode(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""
        if (bytes.size >= 3 &&
            bytes[0] == 0xEF.toByte() &&
            bytes[1] == 0xBB.toByte() &&
            bytes[2] == 0xBF.toByte()
        ) {
            return String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
        }
        val utf8 = runCatching {
            Charsets.UTF_8.newDecoder()
                .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
                .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT)
                .decode(java.nio.ByteBuffer.wrap(bytes))
                .toString()
        }.getOrNull()
        return utf8 ?: String(bytes, charset("GBK"))
    }
}
