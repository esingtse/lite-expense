package com.esing.jizhang.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

data class FamilyMergeResult(
    val records: List<FamilyRecord>,
    val deleted: Map<String, Long>
)

/**
 * 家庭账本跨设备合并：同一 ID 取 updatedAt 更新的一条；
 * 删除用墓碑记录，旧设备上传的过期数据不会把已删账目带回来。
 */
object FamilyMerge {
    fun merge(
        localRecords: List<FamilyRecord>,
        localDeleted: Map<String, Long>,
        remoteRecords: List<FamilyRecord>,
        remoteDeleted: Map<String, Long>
    ): FamilyMergeResult {
        val deleted = mutableMapOf<String, Long>()
        (localDeleted.entries + remoteDeleted.entries).forEach { (id, time) ->
            val current = deleted[id]
            if (current == null || time > current) deleted[id] = time
        }

        val newest = mutableMapOf<String, FamilyRecord>()
        (localRecords + remoteRecords).forEach { record ->
            val current = newest[record.id]
            if (current == null || isNewer(record, current)) newest[record.id] = record
        }

        val kept = newest.values
            .filter { record ->
                val tombstone = deleted[record.id]
                tombstone == null || tombstone < record.updatedAt
            }
            .sortedWith(compareBy({ it.date }, { it.createdAt }))

        return FamilyMergeResult(kept, deleted)
    }

    private fun isNewer(candidate: FamilyRecord, current: FamilyRecord): Boolean =
        candidate.updatedAt > current.updatedAt ||
            (candidate.updatedAt == current.updatedAt && candidate.createdAt > current.createdAt)
}

object FamilySyncCodec {
    fun encode(records: List<FamilyRecord>, deleted: Map<String, Long>): JSONObject =
        JSONObject().apply {
            put("records", JSONArray().apply {
                records.forEach { record ->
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
            put("deleted", JSONObject().apply {
                deleted.forEach { (id, time) -> put(id, time) }
            })
        }

    fun decode(root: JSONObject): FamilyMergeResult {
        val records = mutableListOf<FamilyRecord>()
        val array = root.optJSONArray("records")
        if (array != null) {
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val date = runCatching { LocalDate.parse(obj.optString("date")) }.getOrNull()
                    ?: continue
                val amount = obj.optDouble("amount", 0.0)
                if (amount <= 0) continue
                val created = obj.optLong("createdAt", 0L)
                records.add(
                    FamilyRecord(
                        id = obj.optString("id"),
                        type = if (obj.optString("type") == TxType.INCOME.name) {
                            TxType.INCOME
                        } else {
                            TxType.EXPENSE
                        },
                        amount = amount,
                        category = obj.optString("category"),
                        note = obj.optString("note"),
                        date = date,
                        createdAt = created,
                        updatedAt = obj.optLong("updatedAt", created)
                    )
                )
            }
        }

        val deleted = mutableMapOf<String, Long>()
        root.optJSONObject("deleted")?.let { obj ->
            obj.keys().forEach { id ->
                val time = obj.optLong(id, 0L)
                if (id.isNotBlank() && time > 0) deleted[id] = time
            }
        }

        return FamilyMergeResult(
            records = records.filter { it.id.isNotBlank() },
            deleted = deleted
        )
    }
}
