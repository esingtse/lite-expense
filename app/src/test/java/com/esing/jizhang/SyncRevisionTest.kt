package com.esing.jizhang

import com.esing.jizhang.data.FamilyRecord
import com.esing.jizhang.data.LedgerRecord
import com.esing.jizhang.data.LedgerRevision
import com.esing.jizhang.data.LedgerState
import com.esing.jizhang.data.TxType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SyncRevisionTest {

    private fun record(id: String, createdAt: Long) = LedgerRecord(
        id = id,
        type = TxType.EXPENSE,
        amount = 10.0,
        categoryId = "expense-food",
        note = "",
        date = LocalDate.of(2026, 1, 1),
        createdAt = createdAt
    )

    @Test
    fun `优先使用账本变更时间`() {
        val state = LedgerState(
            records = listOf(record("r1", 100L)),
            updatedAt = 500L
        )
        assertEquals(500L, LedgerRevision.of(state))
    }

    @Test
    fun `没有变更时间时回退到最新条目`() {
        val state = LedgerState(
            records = listOf(record("r1", 100L), record("r2", 300L)),
            updatedAt = 0L
        )
        assertEquals(300L, LedgerRevision.of(state))
    }

    @Test
    fun `家庭账目和删除墓碑不算个人账本版本`() {
        val family = FamilyRecord(
            id = "f1",
            type = TxType.INCOME,
            amount = 1000.0,
            category = "工资",
            note = "",
            date = LocalDate.of(2026, 1, 1),
            createdAt = 100L,
            updatedAt = 900L
        )
        val edited = LedgerState(familyRecords = listOf(family), updatedAt = 200L)
        assertEquals(200L, LedgerRevision.of(edited))

        val deleted = LedgerState(familyDeleted = mapOf("f2" to 1200L))
        assertEquals(0L, LedgerRevision.of(deleted))
    }

    @Test
    fun `家庭账本变化不刷新个人账本版本`() {
        val before = LedgerState(updatedAt = 100L)
        val after = before.copy(familyDeleted = mapOf("f2" to 200L))
        assertFalse(LedgerRevision.isPersonalChange(before, after))

        val added = before.copy(records = listOf(record("r1", 300L)))
        assertTrue(LedgerRevision.isPersonalChange(before, added))
    }

    @Test
    fun `空账本变更时间为零`() {
        assertEquals(0L, LedgerRevision.of(LedgerState()))
    }
}
