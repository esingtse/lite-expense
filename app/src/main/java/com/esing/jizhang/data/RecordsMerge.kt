package com.esing.jizhang.data

/**
 * 个人账单跨设备合并：同一 ID 取 updatedAt 较新的一条；
 * 删除用墓碑记录时间，晚于记录的修改时间才算真正删除，避免旧快照把删掉的账带回来。
 */
object RecordsMerge {

    /**
     * 两台手机时钟可能有偏差，删除时间要留出容差；
     * 否则较慢的设备删账时墓碑时间会早于另一台创建记录的时间，删除不生效。
     */
    private const val CLOCK_TOLERANCE_MS = 5 * 60_000L

    fun merge(
        localRecords: List<LedgerRecord>,
        localDeleted: Map<String, Long>,
        remoteRecords: List<LedgerRecord>,
        remoteDeleted: Map<String, Long>
    ): Pair<List<LedgerRecord>, Map<String, Long>> {
        val deleted = (localDeleted.keys + remoteDeleted.keys).associateWith { id ->
            maxOf(localDeleted[id] ?: 0L, remoteDeleted[id] ?: 0L)
        }

        val byId = LinkedHashMap<String, LedgerRecord>()
        localRecords.forEach { byId[it.id] = it }
        remoteRecords.forEach { record ->
            val current = byId[record.id]
            if (current == null || record.updatedAt > current.updatedAt) {
                byId[record.id] = record
            }
        }

        val kept = byId.values.filter { record ->
            val tombstone = deleted[record.id]
            tombstone == null || record.updatedAt > tombstone + CLOCK_TOLERANCE_MS
        }
        return kept to deleted
    }
}
