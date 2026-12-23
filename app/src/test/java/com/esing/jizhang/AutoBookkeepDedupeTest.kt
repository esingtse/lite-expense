package com.esing.jizhang

import com.esing.jizhang.data.AutoChannel
import com.esing.jizhang.data.AutoKeywordRule
import com.esing.jizhang.data.Category
import com.esing.jizhang.data.RecordedHint
import com.esing.jizhang.data.TxType
import com.esing.jizhang.data.isDuplicateTransaction
import com.esing.jizhang.data.matchKeywordRule
import com.esing.jizhang.data.resolveAutoCategory
import org.junit.Assert.assertEquals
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

    private val categories = listOf(
        Category("expense-food", "餐饮", "🍜", TxType.EXPENSE),
        Category("expense-shopping", "购物", "🛍️", TxType.EXPENSE),
        Category("income-salary", "工资", "💰", TxType.INCOME)
    )

    @Test
    fun `配置了默认分类时优先使用配置值`() {
        assertEquals(
            "expense-shopping",
            resolveAutoCategory("expense-shopping", TxType.EXPENSE, "expense-food", categories)
        )
    }

    @Test
    fun `未配置默认分类时回退关键词识别结果`() {
        assertEquals(
            "expense-food",
            resolveAutoCategory("", TxType.EXPENSE, "expense-food", categories)
        )
        assertEquals(
            "expense-food",
            resolveAutoCategory(null, TxType.EXPENSE, "expense-food", categories)
        )
    }

    @Test
    fun `默认分类被删除或类型不符时回退关键词识别结果`() {
        assertEquals(
            "expense-food",
            resolveAutoCategory("expense-missing", TxType.EXPENSE, "expense-food", categories)
        )
        // 收入账单不能落到支出分类上
        assertEquals(
            "income-salary",
            resolveAutoCategory("expense-food", TxType.INCOME, "income-salary", categories)
        )
    }

    @Test
    fun `支付宝通知命中关键词时返回对应规则`() {
        val rules = listOf(
            AutoKeywordRule("kw-1", "麦当劳", "expense-food", "午饭"),
            AutoKeywordRule("kw-2", "工资", "income-salary", "")
        )
        val matched = matchKeywordRule("支付宝 付款成功 向麦当劳付款 35.00元", rules, categories)
        assertEquals("kw-1", matched?.id)
        assertEquals("午饭", matched?.note)
    }

    @Test
    fun `关键词匹配不区分大小写且按保存顺序取第一条`() {
        val rules = listOf(
            AutoKeywordRule("kw-1", "KFC", "expense-shopping", "A"),
            AutoKeywordRule("kw-2", "kfc", "expense-food", "B")
        )
        val matched = matchKeywordRule("alipay kfc 支付成功 ¥20", rules, categories)
        assertEquals("kw-1", matched?.id)
    }

    @Test
    fun `未命中关键词或分类已删除时返回 null`() {
        val rules = listOf(
            AutoKeywordRule("kw-1", "星巴克", "expense-food", "咖啡"),
            AutoKeywordRule("kw-2", "麦当劳", "expense-deleted", "午饭")
        )
        assertEquals(null, matchKeywordRule("支付宝 向超市付款 12元", rules, categories))
        assertEquals(null, matchKeywordRule("支付宝 向麦当劳付款 20元", rules, categories))
        assertEquals(null, matchKeywordRule("", listOf(AutoKeywordRule("kw-3", "麦当劳", "expense-food", "")), categories))
    }

    @Test
    fun `关键词规则只匹配所属通知渠道`() {
        val rules = listOf(
            AutoKeywordRule("kw-cmb", "消费", "expense-food", "咖啡", AutoChannel.CMB),
            AutoKeywordRule("kw-alipay", "消费", "expense-shopping", "购物", AutoChannel.ALIPAY)
        )
        val cmbText = "招商银行 信用卡通知：您尾号5756的招行信用卡消费35.00人民币。"
        assertEquals("kw-cmb", matchKeywordRule(cmbText, rules, categories, AutoChannel.CMB)?.id)
        assertEquals("kw-alipay", matchKeywordRule("支付宝 你在星巴克消费 35元", rules, categories, AutoChannel.ALIPAY)?.id)
        // 支付宝规则不会命中招行通知，反之亦然
        val onlyAlipay = listOf(AutoKeywordRule("kw-1", "消费", "expense-food", "午饭"))
        assertEquals(null, matchKeywordRule(cmbText, onlyAlipay, categories, AutoChannel.CMB))
    }

    @Test
    fun `旧规则未指定渠道时默认支付宝`() {
        assertEquals(AutoChannel.ALIPAY, AutoKeywordRule("kw-1", "麦当劳", "expense-food", "午饭").channel)
    }
}
