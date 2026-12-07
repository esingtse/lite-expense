package com.esing.jizhang.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

data class ConfigMergeResult(
    val rules: List<RecurringRule>,
    val rulesDeleted: Map<String, Long>,
    val categories: List<Category>,
    val categoriesDeleted: Map<String, Long>
)

/**
 * 用户配置（定时规则、自定义分类）跨设备合并：按 updatedAt 取新，
 * 删除用墓碑记录，避免旧设备把已删配置带回来。
 */
object ConfigMerge {
    fun merge(
        localRules: List<RecurringRule>,
        localRulesDeleted: Map<String, Long>,
        remoteRules: List<RecurringRule>,
        remoteRulesDeleted: Map<String, Long>,
        localCategories: List<Category>,
        localCategoriesDeleted: Map<String, Long>,
        remoteCategories: List<Category>,
        remoteCategoriesDeleted: Map<String, Long>
    ): ConfigMergeResult {
        val rulesDeleted = mergeDeleted(localRulesDeleted, remoteRulesDeleted)
        val rules = newestById(localRules + remoteRules) { it.id to it.updatedAt }
            .filter { (id, rule) -> isAlive(rulesDeleted[id], rule.updatedAt) }
            .map { it.second }
            .sortedWith(compareBy({ it.startDate }, { it.id }))

        val categoriesDeleted = mergeDeleted(localCategoriesDeleted, remoteCategoriesDeleted)
        val categories = newestById(
            (localCategories + remoteCategories).filter { it.custom }
        ) { it.id to it.updatedAt }
            .filter { (id, category) -> isAlive(categoriesDeleted[id], category.updatedAt) }
            .map { it.second }
            .sortedWith(compareBy({ it.createdAt }, { it.id }))

        return ConfigMergeResult(rules, rulesDeleted, categories, categoriesDeleted)
    }

    private fun mergeDeleted(first: Map<String, Long>, second: Map<String, Long>): Map<String, Long> {
        val merged = mutableMapOf<String, Long>()
        (first.entries + second.entries).forEach { (id, time) ->
            val current = merged[id]
            if (current == null || time > current) merged[id] = time
        }
        return merged
    }

    private fun <T> newestById(items: List<T>, keyOf: (T) -> Pair<String, Long>): List<Pair<String, T>> {
        val newest = mutableMapOf<String, T>()
        items.forEach { item ->
            val (id, updatedAt) = keyOf(item)
            val current = newest[id]
            if (current == null || updatedAt > keyOf(current).second) newest[id] = item
        }
        return newest.map { it.key to it.value }
    }

    private fun isAlive(tombstone: Long?, updatedAt: Long): Boolean =
        tombstone == null || tombstone < updatedAt
}

object ConfigSyncCodec {
    fun encode(
        rules: List<RecurringRule>,
        rulesDeleted: Map<String, Long>,
        categories: List<Category>,
        categoriesDeleted: Map<String, Long>
    ): JSONObject = JSONObject().apply {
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
        put("categories", JSONArray().apply {
            categories.filter { it.custom }.forEach { category ->
                put(JSONObject().apply {
                    put("id", category.id)
                    put("name", category.name)
                    put("emoji", category.emoji)
                    put("type", category.type.name)
                    put("custom", true)
                    put("createdAt", category.createdAt)
                    put("updatedAt", category.updatedAt)
                })
            }
        })
        put("rulesDeleted", JSONObject().apply {
            rulesDeleted.forEach { (id, time) -> put(id, time) }
        })
        put("categoriesDeleted", JSONObject().apply {
            categoriesDeleted.forEach { (id, time) -> put(id, time) }
        })
    }

    fun decode(root: JSONObject): ConfigMergeResult {
        val rules = mutableListOf<RecurringRule>()
        root.optJSONArray("rules")?.let { array ->
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val start = runCatching { LocalDate.parse(obj.optString("startDate")) }
                    .getOrNull() ?: continue
                val amount = obj.optDouble("amount", 0.0)
                if (amount <= 0) continue
                val last = obj.optString("lastGenerated")
                    .takeIf { it.isNotBlank() }
                    ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                rules.add(
                    RecurringRule(
                        id = obj.optString("id"),
                        type = parseType(obj.optString("type")),
                        amount = amount,
                        categoryId = obj.optString("categoryId"),
                        note = obj.optString("note"),
                        frequency = runCatching { Frequency.valueOf(obj.optString("frequency")) }
                            .getOrDefault(Frequency.MONTHLY),
                        monthlyDay = obj.optInt("monthlyDay", 1).coerceIn(1, 31),
                        weeklyDay = obj.optInt("weeklyDay", 1).coerceIn(1, 7),
                        startDate = start,
                        enabled = obj.optBoolean("enabled", true),
                        lastGenerated = last,
                        updatedAt = obj.optLong("updatedAt", 0L)
                    )
                )
            }
        }

        val categories = mutableListOf<Category>()
        root.optJSONArray("categories")?.let { array ->
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val id = obj.optString("id")
                if (id.isBlank()) continue
                val created = obj.optLong("createdAt", 0L)
                categories.add(
                    Category(
                        id = id,
                        name = obj.optString("name"),
                        emoji = obj.optString("emoji", "🧾"),
                        type = parseType(obj.optString("type")),
                        custom = true,
                        createdAt = created,
                        updatedAt = obj.optLong("updatedAt", created)
                    )
                )
            }
        }

        return ConfigMergeResult(
            rules = rules.filter { it.id.isNotBlank() },
            rulesDeleted = parseDeleted(root, "rulesDeleted"),
            categories = categories,
            categoriesDeleted = parseDeleted(root, "categoriesDeleted")
        )
    }

    private fun parseType(value: String): TxType =
        if (value == TxType.INCOME.name) TxType.INCOME else TxType.EXPENSE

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
}
