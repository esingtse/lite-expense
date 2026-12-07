package com.esing.jizhang

import com.esing.jizhang.data.FamilyMerge
import com.esing.jizhang.data.FamilyRecord
import com.esing.jizhang.data.TxType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class FamilyMergeTest {

    private fun record(
        id: String,
        amount: Double = 100.0,
        updatedAt: Long = 1_000L,
        note: String = ""
    ) = FamilyRecord(
        id = id,
        type = TxType.EXPENSE,
        amount = amount,
        category = "生活费用",
        note = note,
        date = LocalDate.of(2026, 1, 1),
        createdAt = 1_000L,
        updatedAt = updatedAt
    )

    @Test
    fun `不同设备新增的账目都会保留`() {
        val merged = FamilyMerge.merge(
            localRecords = listOf(record("a")),
            localDeleted = emptyMap(),
            remoteRecords = listOf(record("b")),
            remoteDeleted = emptyMap()
        )
        assertEquals(setOf("a", "b"), merged.records.map { it.id }.toSet())
    }

    @Test
    fun `同一笔账目取最后修改的那条`() {
        val merged = FamilyMerge.merge(
            localRecords = listOf(record("a", amount = 100.0, updatedAt = 1_000L)),
            localDeleted = emptyMap(),
            remoteRecords = listOf(record("a", amount = 200.0, updatedAt = 2_000L)),
            remoteDeleted = emptyMap()
        )
        assertEquals(1, merged.records.size)
        assertEquals(200.0, merged.records.first().amount, 0.001)
    }

    @Test
    fun `删除墓碑能阻止旧设备把记录带回来`() {
        val merged = FamilyMerge.merge(
            localRecords = emptyList(),
            localDeleted = mapOf("a" to 5_000L),
            remoteRecords = listOf(record("a", updatedAt = 1_000L)),
            remoteDeleted = emptyMap()
        )
        assertTrue(merged.records.isEmpty())
    }

    @Test
    fun `删除之后又编辑的记录会保留`() {
        val merged = FamilyMerge.merge(
            localRecords = listOf(record("a", updatedAt = 6_000L)),
            localDeleted = mapOf("a" to 5_000L),
            remoteRecords = emptyList(),
            remoteDeleted = emptyMap()
        )
        assertEquals(1, merged.records.size)
    }
}
