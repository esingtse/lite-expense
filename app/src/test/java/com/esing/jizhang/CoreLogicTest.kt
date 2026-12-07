package com.esing.jizhang

import com.esing.jizhang.data.Defaults
import com.esing.jizhang.data.DemoData
import com.esing.jizhang.data.Frequency
import com.esing.jizhang.data.LedgerRecord
import com.esing.jizhang.data.LedgerState
import com.esing.jizhang.data.RecurringEngine
import com.esing.jizhang.data.RecurringRule
import com.esing.jizhang.data.TxType
import com.esing.jizhang.util.Calculator
import com.esing.jizhang.util.VoiceParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CalculatorTest {
    @Test
    fun `加减法实时求和`() {
        assertEquals(13.5, Calculator.evaluate("12+3.5-2")!!, 0.0001)
        assertEquals(47.5, Calculator.evaluate("35.5+12")!!, 0.0001)
    }

    @Test
    fun `支持乘除与括号`() {
        assertEquals(50.0, Calculator.evaluate("100*2/4")!!, 0.0001)
        assertEquals(21.0, Calculator.evaluate("(3+4)*3")!!, 0.0001)
    }

    @Test
    fun `非法表达式返回空`() {
        assertNull(Calculator.evaluate("1+"))
        assertNull(Calculator.evaluate("3/0"))
        assertNull(Calculator.evaluate("abc"))
        assertNull(Calculator.evaluate(""))
    }

    @Test
    fun `无限小数按两位展示`() {
        assertEquals("0.3", Calculator.evaluateForDisplay("0.1+0.2"))
    }
}

class RecurringEngineTest {
    @Test
    fun `每月31日在小月自动记在月末且不会重复`() {
        val rule = RecurringRule(
            id = "rule-rent",
            type = TxType.EXPENSE,
            amount = 3600.0,
            categoryId = "expense-home",
            note = "房租",
            frequency = Frequency.MONTHLY,
            monthlyDay = 31,
            startDate = LocalDate.of(2026, 1, 1)
        )
        val state = LedgerState(
            categories = Defaults.categories,
            rules = listOf(rule)
        )

        val first = RecurringEngine.materialize(state, LocalDate.of(2026, 2, 28))
        assertEquals(2, first.created)
        assertEquals(listOf(LocalDate.of(2026, 1, 31), LocalDate.of(2026, 2, 28)), first.state.records.map { it.date }.sorted())
        assertEquals(LocalDate.of(2026, 2, 28), first.state.rules.first().lastGenerated)

        val second = RecurringEngine.materialize(first.state, LocalDate.of(2026, 2, 28))
        assertEquals(0, second.created)
        assertEquals(2, second.state.records.size)

        val next = RecurringEngine.nextRun(second.state.rules.first(), LocalDate.of(2026, 2, 28))
        assertEquals(LocalDate.of(2026, 3, 31), next)
    }

    @Test
    fun `每日规则可补记并保持幂等`() {
        val rule = RecurringRule(
            id = "rule-daily",
            type = TxType.EXPENSE,
            amount = 15.0,
            categoryId = "expense-food",
            note = "早餐",
            frequency = Frequency.DAILY,
            startDate = LocalDate.of(2026, 12, 1)
        )
        val state = LedgerState(categories = Defaults.categories, rules = listOf(rule))
        val first = RecurringEngine.materialize(state, LocalDate.of(2026, 12, 5))
        assertEquals(5, first.created)

        val second = RecurringEngine.materialize(first.state, LocalDate.of(2026, 12, 5))
        assertEquals(0, second.created)
        assertEquals(5, second.state.records.size)
        assertTrue(second.state.records.all { it.recurringKey != null })
    }

    @Test
    fun `暂停的规则不生成账单`() {
        val rule = RecurringRule(
            id = "rule-paused",
            type = TxType.EXPENSE,
            amount = 30.0,
            categoryId = "expense-food",
            note = "咖啡",
            frequency = Frequency.DAILY,
            startDate = LocalDate.of(2026, 12, 1),
            enabled = false
        )
        val result = RecurringEngine.materialize(
            LedgerState(categories = Defaults.categories, rules = listOf(rule)),
            LocalDate.of(2026, 12, 5)
        )
        assertEquals(0, result.created)
        assertTrue(result.state.records.isEmpty())
    }
}

class CsvCodecTest {
    @Test
    fun `导出后可完整导入含逗号和中文的备注`() {
        val category = Defaults.categories.first { it.id == "expense-food" }
        val record = LedgerRecord(
            id = "r1",
            type = TxType.EXPENSE,
            amount = 35.5,
            categoryId = category.id,
            note = "火锅,加饮料",
            date = LocalDate.of(2026, 12, 5),
            createdAt = 1L
        )
        val state = LedgerState(records = listOf(record), categories = Defaults.categories)
        val csv = com.esing.jizhang.data.CsvCodec.export(state)
        assertTrue(csv.startsWith("\uFEFF日期"))

        val outcome = com.esing.jizhang.data.CsvCodec.import(csv, LedgerState(categories = Defaults.categories))
        assertEquals(1, outcome.records.size)
        assertEquals("火锅,加饮料", outcome.records.first().note)
        assertEquals(35.5, outcome.records.first().amount, 0.0001)
        assertEquals(LocalDate.of(2026, 12, 5), outcome.records.first().date)
    }

    @Test
    fun `导入未知分类时自动创建并跳过无效行`() {        val csv = """
            日期,类型,分类,金额,备注
            2026-12-01,支出,宠物,88.00,猫粮
            bad-date,支出,宠物,20,无效
            2026/12/02,收入,稿费,500,文章稿费
        """.trimIndent()

        val outcome = com.esing.jizhang.data.CsvCodec.import(csv, LedgerState(categories = Defaults.categories))
        assertEquals(2, outcome.records.size)
        assertEquals(1, outcome.skipped)
        assertTrue(outcome.categories.any { it.name == "宠物" && it.type == TxType.EXPENSE })
        assertTrue(outcome.categories.any { it.name == "稿费" && it.type == TxType.INCOME })
    }

    @Test
    fun `GBK编码的CSV也能正常解析`() {
        val csv = "日期,类型,分类,金额,备注\n2026-12-06,支出,餐饮,20,早餐"
        val text = com.esing.jizhang.data.CsvCodec.decode(csv.toByteArray(charset("GBK")))
        assertTrue(text.contains("早餐"))
        val outcome = com.esing.jizhang.data.CsvCodec.import(
            text,
            LedgerState(categories = Defaults.categories)
        )
        assertEquals(1, outcome.records.size)
        assertEquals("早餐", outcome.records.first().note)
    }
}

class VoiceParserTest {
    private val categories = Defaults.categories
    private val today = LocalDate.of(2026, 12, 6)

    private fun parse(text: String) = VoiceParser.parse(text, categories, today)

    @Test
    fun `中文口语金额和分类识别`() {
        val result = parse("午餐花了三十五块五")
        assertEquals(TxType.EXPENSE, result.type)
        assertEquals(35.5, result.amount!!, 0.0001)
        assertEquals("expense-food", result.categoryId)
        assertEquals(today, result.date)
    }

    @Test
    fun `阿拉伯数字与带单位金额识别`() {
        val taxi = parse("打车28元")
        assertEquals(28.0, taxi.amount!!, 0.0001)
        assertEquals("expense-transport", taxi.categoryId)

        val clothes = parse("昨天买衣服花了399块")
        assertEquals(399.0, clothes.amount!!, 0.0001)
        assertEquals("expense-shopping", clothes.categoryId)
        assertEquals(today.minusDays(1), clothes.date)

        val kids = parse("孩子玩具100")
        assertEquals(100.0, kids.amount!!, 0.0001)
        assertEquals("expense-kids", kids.categoryId)
    }

    @Test
    fun `收入语音自动归到工资并支持万位口语`() {
        val result = parse("工资到账一万二")
        assertEquals(TxType.INCOME, result.type)
        assertEquals(12000.0, result.amount!!, 0.0001)
        assertEquals("income-salary", result.categoryId)
    }

    @Test
    fun `没有金额时返回空金额`() {
        val result = parse("随便记一笔")
        assertNull(result.amount)
    }
}

class DemoDataTest {
    @Test
    fun `任意日期生成示例数据都不会崩溃`() {
        listOf(
            LocalDate.of(2026, 1, 1),
            LocalDate.of(2026, 2, 1),
            LocalDate.of(2026, 12, 5),
            LocalDate.of(2026, 12, 31)
        ).forEach { today ->
            val records = DemoData.generate(today)
            assertTrue("${today} 应生成数据", records.isNotEmpty())
            assertTrue(
                "不能生成未来日期的账单",
                records.all { !it.date.isAfter(today) && it.date.year == today.year }
            )
        }
    }
}

class FuzzySearchTest {
    private val categories = Defaults.categories
    private val records = listOf(
        LedgerRecord(
            id = "r1",
            type = TxType.EXPENSE,
            amount = 3500.5,
            categoryId = "expense-home",
            note = "交房租",
            date = LocalDate.of(2026, 12, 1),
            createdAt = 1L
        ),
        LedgerRecord(
            id = "r2",
            type = TxType.EXPENSE,
            amount = 35.0,
            categoryId = "expense-food",
            note = "午餐",
            date = LocalDate.of(2026, 12, 5),
            createdAt = 2L
        )
    )

    @Test
    fun `支持备注分类金额和日期模糊搜索`() {
        assertEquals(listOf("r1"), com.esing.jizhang.util.FuzzySearch.search(records, categories, "房租").map { it.id })
        assertEquals(listOf("r1"), com.esing.jizhang.util.FuzzySearch.search(records, categories, "住房").map { it.id })
        assertEquals(listOf("r1"), com.esing.jizhang.util.FuzzySearch.search(records, categories, "3500").map { it.id })
        assertEquals(listOf("r2", "r1"), com.esing.jizhang.util.FuzzySearch.search(records, categories, "12月").map { it.id })
    }

    @Test
    fun `支持多关键词组合`() {
        assertEquals(listOf("r1"), com.esing.jizhang.util.FuzzySearch.search(records, categories, "住房 房租").map { it.id })
        assertTrue(com.esing.jizhang.util.FuzzySearch.search(records, categories, "不存在").isEmpty())
    }
}
