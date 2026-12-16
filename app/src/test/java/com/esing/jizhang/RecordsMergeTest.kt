package com.esing.jizhang

import com.esing.jizhang.data.LedgerRecord
import com.esing.jizhang.data.RecordsMerge
import com.esing.jizhang.data.TxType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class RecordsMergeTest {

    private fun record(id: String, note: String, updatedAt: Long) = LedgerRecord(
        id = id,
        type = TxType.EXPENSE,
        amount = 10.0,
        categoryId = "expense-food",
        note = note,
        date = LocalDate.of(2026, 12, 10),
        createdAt = 100L,
        updatedAt = updatedAt
    )

    @Test
    fun `两边新增的账单都保留`() {
        val (merged, _) = RecordsMerge.merge(
            listOf(record("a", "本机", 200L)), emptyMap(),
            listOf(record("b", "另一台", 300L)), emptyMap()
        )
        assertEquals(setOf("a", "b"), merged.map { it.id }.toSet())
    }

    @Test
    fun `同一账单取修改时间较新的一条`() {
        val (merged, _) = RecordsMerge.merge(
            listOf(record("a", "新备注", 500L)), emptyMap(),
            listOf(record("a", "旧备注", 400L)), emptyMap()
        )
        assertEquals("新备注", merged.single().note)
    }

    @Test
    fun `删除墓碑不会被另一台设备的旧快照带回`() {
        val (merged, deleted) = RecordsMerge.merge(
            emptyList(), mapOf("a" to 600L),
            listOf(record("a", "旧快照里的", 400L)), emptyMap()
        )
        assertNull(merged.firstOrNull { it.id == "a" })
        assertEquals(600L, deleted["a"])
    }

    @Test
    fun `删除后很久又被修改的账单会保留`() {
        val (merged, _) = RecordsMerge.merge(
            listOf(record("a", "改过了", 1_000_000L)), mapOf("a" to 600_000L),
            emptyList(), emptyMap()
        )
        assertEquals("改过了", merged.single().note)
    }

    @Test
    fun `另一台设备时钟快几十秒也能删除`() {
        // 记录来自时钟快 30 秒的另一台设备，墓碑比记录时间“早”
        val (merged, _) = RecordsMerge.merge(
            emptyList(), mapOf("a" to 100_000L),
            listOf(record("a", "另一台记的", 130_000L)), emptyMap()
        )
        assertNull(merged.firstOrNull { it.id == "a" })
    }
}
