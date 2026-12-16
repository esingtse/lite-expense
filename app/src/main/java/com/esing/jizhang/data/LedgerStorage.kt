package com.esing.jizhang.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate

class LedgerStorage(context: Context) {
    private val file = File(context.filesDir, "ledger.json")

    fun load(): LedgerState = synchronized(LOCK) { loadRaw() }

    fun save(state: LedgerState) = synchronized(LOCK) { saveRaw(state) }

    /** 原子地读改写账本；读改写期间持锁，避免覆盖同一时刻的用户改动。 */
    fun update(transform: (LedgerState) -> LedgerState) = synchronized(LOCK) {
        val current = loadRaw()
        val next = transform(current)
        if (next != current) {
            // 只有个人账单相关的改动才刷新变更时间，家庭账本、主题不让本机显得“更新”
            saveRaw(
                next.copy(
                    updatedAt = if (LedgerRevision.isPersonalChange(current, next)) {
                        System.currentTimeMillis()
                    } else {
                        current.updatedAt
                    }
                )
            )
        }
    }

    private fun loadRaw(): LedgerState {
        if (!file.exists()) return LedgerState()
        return runCatching {
            val root = JSONObject(file.readText())
            parseState(root)
        }.getOrElse { LedgerState() }
    }

    private fun saveRaw(state: LedgerState) {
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
                createdAt = obj.optLong("createdAt", 0L)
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
                recurringKey = obj.optString("recurringKey").takeIf { it.isNotBlank() },
                updatedAt = obj.optLong("updatedAt", obj.optLong("createdAt", 0L))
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
                lastGenerated = last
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

        val familyDeleted = mutableMapOf<String, Long>()
        root.optJSONObject("familyDeleted")?.let { obj ->
            obj.keys().forEach { key ->
                val time = obj.optLong(key, 0L)
                if (key.isNotBlank() && time > 0) familyDeleted[key] = time
            }
        }

        val deletedRecords = mutableMapOf<String, Long>()
        root.optJSONObject("deletedRecords")?.let { obj ->
            obj.keys().forEach { key ->
                val time = obj.optLong(key, 0L)
                if (key.isNotBlank() && time > 0) deletedRecords[key] = time
            }
        }

        return LedgerState(
            records = records,
            categories = categories,
            rules = rules,
            deletedRecords = deletedRecords,
            familyRecords = familyRecords,
            familyDeleted = familyDeleted,
            theme = theme,
            // 旧数据没有 updatedAt，用条目里的最新时间兜底，避免同步时被误判成更旧
            updatedAt = root.optLong("updatedAt", 0L)
        ).let { parsed ->
            if (parsed.updatedAt > 0L) parsed
            else parsed.copy(updatedAt = LedgerRevision.of(parsed))
        }
    }

    /** 导出完整账本 JSON，用于本地同步快照。 */
    fun exportJson(state: LedgerState): String = state.toJson().toString()

    /** 从服务器快照恢复完整账本，格式不合法时返回 null。 */
    fun importJson(text: String): LedgerState? =
        runCatching { parseState(JSONObject(text)) }.getOrNull()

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
        val revision = LedgerRevision.of(this)
        return JSONObject().apply {
            put("version", 2)
            put("theme", theme.name)
            put("updatedAt", revision)
            put("categories", JSONArray().apply {
                categories.forEach { category ->
                    put(JSONObject().apply {
                        put("id", category.id)
                        put("name", category.name)
                        put("emoji", category.emoji)
                        put("type", category.type.name)
                        put("custom", category.custom)
                        put("createdAt", category.createdAt)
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
                        put("updatedAt", record.updatedAt)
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
                    })
                }
            })
            put("deletedRecords", JSONObject().apply {
                deletedRecords.forEach { (id, time) -> put(id, time) }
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
        }
    }

    companion object {
        // 进程内所有 LedgerStorage 实例共用一把锁，同步线程和 UI 线程不会互相覆盖写
        private val LOCK = Any()
    }
}
