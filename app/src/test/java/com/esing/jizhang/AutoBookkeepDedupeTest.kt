package com.esing.jizhang

import com.esing.jizhang.data.RecordedHint
import com.esing.jizhang.data.TxType
import com.esing.jizhang.data.isDuplicateTransaction
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoBookkeepDedupeTest {

    private val base = 1_796_700_000_000L
    private val hints = listOf(RecordedHint(TxType.EXPENSE, 34.82, base))

    @Test
    fun `同一笔跨渠道通知在窗口内视为重复`() {
        assertTrue(isDuplicateTransaction(TxType.EXPENSE, 34.82, base + 90_000L, hints))
    }

    @Test
    fun `超出窗口的同额消费不算重复`() {
        assertFalse(isDuplicateTransaction(TxType.EXPENSE, 34.82, base + 31L * 60_000L, hints))
    }

    @Test
    fun `金额或类型不同不算重复`() {
        assertFalse(isDuplicateTransaction(TxType.EXPENSE, 34.83, base, hints))
        assertFalse(isDuplicateTransaction(TxType.INCOME, 34.82, base, hints))
    }
}
