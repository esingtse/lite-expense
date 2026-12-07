package com.esing.jizhang.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate

class LedgerStorage(context: Context) {
    private val file = File(context.filesDir, "ledger.json")

    @Synchronized
    fun load(): LedgerState {
        if (!file.exists()) return LedgerState()
        return runCatching {
            val root = JSONObject(file.readText())
            parseState(root)
        }.getOrElse { LedgerState() }
    }

    @Synchronized
    fun save(state: LedgerState) {
        runCatching {
            val temp = File(file.parentFile, "ledger.json.tmp")
            temp.writeText(state.toJson().toString())
            if (!temp.renameTo(file)) {
                file.writeText(temp.readText())
                temp.delete()
            }
        }
    }

    private fun parseState(root: JSONObject): LedgerState {
        val categories = parseArray(root.optJSONArray("categories")) { obj ->
            Category(
                id = obj.getString("id"),
                name = obj.getString("name"),
                emoji = obj.optString("emoji", "🧾"),
                type = parseType(obj.optString("type")),
                custom = obj.optBoolean("custom", false),
                createdAt = obj.optLong("createdAt", 0L),
                updatedAt = obj.optLong("updatedAt", obj.optLong("createdAt", 0L))
            )
        }.ifEmpty { Defaults.categories }

        val records = parseArray(root.optJSONArray("records")) { obj ->
            val date = runCatching { LocalDate.parse(obj.getString("date")) }.getOrNull()
                ?: return@parseArray null
            LedgerRecord(
                id = obj.getString("id"),
                type = parseType(obj.optString("type")),
                amount = obj.optDouble("amount", 0.0),
                categoryId = obj.optString("categoryId"),
                note = obj.optString("note"),
                date = date,
                createdAt = obj.optLong("createdAt", 0L),
                recurringKey = obj.optString("recurringKey").takeIf { it.isNotBlank() }
            )
        }.filter { it.amount > 0 }

        val rules = parseArray(root.optJSONArray("rules")) { obj ->
            val start = runCatching { LocalDate.parse(obj.getString("startDate")) }.getOrNull()
                ?: return@parseArray null
            val last = obj.optString("lastGenerated")
                .takeIf { it.isNotBlank() }
                ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            RecurringRule(
                id = obj.getString("id"),
                type = parseType(obj.optString("type")),
                amount = obj.optDouble("amount", 0.0),
                categoryId = obj.optString("categoryId"),
                note = obj.optString("note"),
                frequency = runCatching {
                    Frequency.valueOf(obj.optString("frequency"))
                }.getOrDefault(Frequency.MONTHLY),
                monthlyDay = obj.optInt("monthlyDay", 1).coerceIn(1, 31),
                weeklyDay = obj.optInt("weeklyDay", 1).coerceIn(1, 7),
                startDate = start,
                enabled = obj.optBoolean("enabled", true),
                lastGenerated = last,
                updatedAt = obj.optLong("updatedAt", 0L)
            )
        }.filter { it.amount > 0 }

        val theme = runCatching { ThemeKey.valueOf(root.optString("theme")) }
            .getOrDefault(ThemeKey.MINT)

        val familyRecords = parseArray(root.optJSONArray("familyRecords")) { obj ->
            val date = runCatching { LocalDate.parse(obj.getString("date")) }.getOrNull()
                ?: return@parseArray null
            val created = obj.optLong("createdAt", 0L)
            FamilyRecord(
                id = obj.getString("id"),
                type = parseType(obj.optString("type")),
                amount = obj.optDouble("amount", 0.0),
                category = obj.optString("category"),
                note = obj.optString("note"),
                date = date,
                createdAt = created,
                updatedAt = obj.optLong("updatedAt", created)
            )
        }.filter { it.amount > 0 }

        return LedgerState(
            records = records,
            categories = categories,
            rules = rules,
            familyRecords = familyRecords,
            familyDeleted = parseDeleted(root, "familyDeleted"),
            rulesDeleted = parseDeleted(root, "rulesDeleted"),
            categoriesDeleted = parseDeleted(root, "categoriesDeleted"),
            theme = theme
        )
    }

    private fun parseDeleted(root: JSONObject, key: String): Map<String, Long> {
        val result = mutableMapOf<String, Long>()
        root.optJSONObject(key)?.let { obj ->
            obj.keys().forEach { id ->
                val time = obj.optLong(id, 0L)
                if (id.isNotBlank() && time > 0) result[id] = time
            }
        }
        return result
    }

    /** 导出完整账本 JSON，用于本地同步快照。 */
    fun exportJson(state: LedgerState): String = state.toJson().toString()

    private fun parseType(value: String): TxType {
        return if (value == TxType.INCOME.name) TxType.INCOME else TxType.EXPENSE
    }

    private fun <T : Any> parseArray(array: JSONArray?, mapper: (JSONObject) -> T?): List<T> {
        if (array == null) return emptyList()
        val result = mutableListOf<T>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            mapper(obj)?.let(result::add)
        }
        return result
    }

    private fun LedgerState.toJson(): JSONObject {
        return JSONObject().apply {
            put("version", 2)
            put("theme", theme.name)
            put("categories", JSONArray().apply {
                categories.forEach { category ->
                    put(JSONObject().apply {
                        put("id", category.id)
                        put("name", category.name)
                        put("emoji", category.emoji)
                        put("type", category.type.name)
                        put("custom", category.custom)
                        put("createdAt", category.createdAt)
                        put("updatedAt", category.updatedAt)
                    })
                }
            })
            put("records", JSONArray().apply {
                records.forEach { record ->
                    put(JSONObject().apply {
                        put("id", record.id)
                        put("type", record.type.name)
                        put("amount", record.amount)
                        put("categoryId", record.categoryId)
                        put("note", record.note)
                        put("date", record.date.toString())
                        put("createdAt", record.createdAt)
                        record.recurringKey?.let { put("recurringKey", it) }
                    })
                }
            })
            put("rules", JSONArray().apply {
                rules.forEach { rule ->
                    put(JSONObject().apply {
                        put("id", rule.id)
                        put("type", rule.type.name)
                        put("amount", rule.amount)
                        put("categoryId", rule.categoryId)
                        put("note", rule.note)
                        put("frequency", rule.frequency.name)
                        put("monthlyDay", rule.monthlyDay)
                        put("weeklyDay", rule.weeklyDay)
                        put("startDate", rule.startDate.toString())
                        put("enabled", rule.enabled)
                        rule.lastGenerated?.let { put("lastGenerated", it.toString()) }
                        put("updatedAt", rule.updatedAt)
                    })
                }
            })
            put("familyRecords", JSONArray().apply {
                familyRecords.forEach { record ->
                    put(JSONObject().apply {
                        put("id", record.id)
                        put("type", record.type.name)
                        put("amount", record.amount)
                        put("category", record.category)
                        put("note", record.note)
                        put("date", record.date.toString())
                        put("createdAt", record.createdAt)
                        put("updatedAt", record.updatedAt)
                    })
                }
            })
            put("familyDeleted", JSONObject().apply {
                familyDeleted.forEach { (id, time) -> put(id, time) }
            })
            put("rulesDeleted", JSONObject().apply {
                rulesDeleted.forEach { (id, time) -> put(id, time) }
            })
            put("categoriesDeleted", JSONObject().apply {
                categoriesDeleted.forEach { (id, time) -> put(id, time) }
            })
        }
    }
}
