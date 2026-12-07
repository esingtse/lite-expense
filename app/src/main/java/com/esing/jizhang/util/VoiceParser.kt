package com.esing.jizhang.util

import com.esing.jizhang.data.Category
import com.esing.jizhang.data.TxType
import java.time.LocalDate

data class VoiceParseResult(
    val rawText: String,
    val type: TxType,
    val amount: Double?,
    val categoryId: String,
    val date: LocalDate
)

/**
 * 解析系统语音识别返回的中文文本：
 * 识别收支类型、金额、分类和日期（默认今天），用于快速记账。
 */
object VoiceParser {

    private val incomeWords = listOf(
        "工资", "薪水", "奖金", "年终奖", "理财", "基金", "股票", "收益", "利息",
        "副业", "兼职", "稿费", "外快", "私活", "报销", "退款", "红包", "进账",
        "收到", "收入", "赚了", "卖了"
    )

    private val expenseCategoryKeywords = mapOf(
        "expense-food" to listOf(
            "吃饭", "早餐", "午餐", "晚餐", "夜宵", "外卖", "咖啡", "奶茶", "火锅",
            "烧烤", "水果", "零食", "买菜", "面包", "饮料", "聚餐", "餐厅", "食堂", "餐", "饭"
        ),
        "expense-shopping" to listOf(
            "购物", "买", "超市", "衣服", "鞋", "日用品", "淘宝", "京东", "网购",
            "化妆品", "护肤品", "包包", "裤子", "帽子", "耳机", "手机壳"
        ),
        "expense-home" to listOf(
            "房租", "电费", "水费", "燃气", "物业", "房贷", "装修", "家具", "家电"
        ),
        "expense-transport" to listOf(
            "打车", "出租车", "地铁", "公交", "高铁", "火车", "加油", "停车",
            "单车", "车票", "通勤", "滴滴", "代驾"
        ),
        "expense-telecom" to listOf(
            "话费", "流量", "宽带", "手机", "网费", "套餐", "充值"
        ),
        "expense-sport" to listOf(
            "健身", "跑步", "游泳", "羽毛球", "篮球", "瑜伽", "运动", "球馆", "私教"
        ),
        "expense-kids" to listOf(
            "孩子", "宝宝", "玩具", "绘本", "幼儿园", "奶粉", "尿不湿", "亲子", "儿童", "小朋友"
        ),
        "expense-travel" to listOf(
            "旅行", "旅游", "酒店", "民宿", "门票", "景区", "度假", "机票", "高铁票"
        )
    )

    private val incomeCategoryKeywords = mapOf(
        "income-salary" to listOf("工资", "薪水", "发工资"),
        "income-bonus" to listOf("奖金", "年终奖", "红包"),
        "income-invest" to listOf("理财", "基金", "股票", "收益", "利息", "分红"),
        "income-side" to listOf("副业", "兼职", "稿费", "外快", "私活")
    )

    fun parse(
        text: String,
        categories: List<Category>,
        today: LocalDate = LocalDate.now()
    ): VoiceParseResult {
        val normalized = text.trim()
        val type = if (incomeWords.any { normalized.contains(it) }) TxType.INCOME else TxType.EXPENSE
        val categoryId = findCategory(normalized, categories, type)
        val amount = extractAmount(normalized)
        val date = extractDate(normalized, today)
        return VoiceParseResult(normalized, type, amount, categoryId, date)
    }

    private fun findCategory(text: String, categories: List<Category>, type: TxType): String {
        val candidates = categories.filter { it.type == type }
        if (candidates.isEmpty()) return ""

        val custom = candidates
            .filter { it.custom && it.name.isNotBlank() && text.contains(it.name, ignoreCase = true) }
            .maxByOrNull { it.name.length }
        if (custom != null) return custom.id

        val keywords = if (type == TxType.INCOME) incomeCategoryKeywords else expenseCategoryKeywords
        var bestId: String? = null
        var bestLength = 0
        keywords.forEach { (categoryId, words) ->
            if (candidates.none { it.id == categoryId }) return@forEach
            val matched = words.filter { text.contains(it) }.maxOfOrNull { it.length } ?: 0
            if (matched > bestLength) {
                bestLength = matched
                bestId = categoryId
            }
        }
        if (bestId != null) return bestId!!

        val otherSuffix = if (type == TxType.INCOME) "income-other" else "expense-other"
        return candidates.firstOrNull { it.id == otherSuffix }?.id ?: candidates.first().id
    }

    private fun extractDate(text: String, today: LocalDate): LocalDate {
        return when {
            text.contains("大前天") -> today.minusDays(3)
            text.contains("前天") -> today.minusDays(2)
            text.contains("昨天") -> today.minusDays(1)
            else -> today
        }
    }

    private fun extractAmount(text: String): Double? {
        val cleaned = removeDateText(text)

        // 口语「三十五块五」「35块5」→ 35.5
        Regex("(\\d+(?:\\.\\d+)?)\\s*(?:块|元|圆)\\s*([0-9一二三四五六七八九])\\s*(?:毛|角)?")
            .find(cleaned)?.let { match ->
                val base = match.groupValues[1].toDoubleOrNull() ?: return@let
                val fraction = (digitValue(match.groupValues[2]) ?: 0) / 10.0
                if (base > 0) return roundMoney(base + fraction)
            }

        Regex("([零一二两三四五六七八九十百千万]+)\\s*(?:块|元|圆)\\s*([0-9一二三四五六七八九])\\s*(?:毛|角)?")
            .find(cleaned)?.let { match ->
                val base = parseChineseNumber(match.groupValues[1]) ?: return@let
                val fraction = (digitValue(match.groupValues[2]) ?: 0) / 10.0
                if (base > 0) return roundMoney(base + fraction)
            }

        // 带货币单位的阿拉伯数字
        val arabicUnit = Regex("(\\d+(?:\\.\\d+)?)\\s*(?:块钱|块|元|圆)")
        arabicUnit.findAll(cleaned)
            .mapNotNull { it.groupValues[1].toDoubleOrNull() }
            .maxOrNull()?.takeIf { it > 0 }?.let { return roundMoney(it) }

        // 带货币单位的中文数字
        val chineseUnit = Regex("([零一二两三四五六七八九十百千万点]+)\\s*(?:块钱|块|元|圆)")
        chineseUnit.findAll(cleaned)
            .mapNotNull { parseChineseNumber(it.groupValues[1]) }
            .filter { it > 0 }
            .maxOrNull()?.let { return roundMoney(it) }

        // 单独说「五毛」「三角」
        Regex("([0-9一二三四五六七八九])\\s*(?:毛|角)")
            .find(cleaned)?.let { match ->
                val value = digitValue(match.groupValues[1]) ?: return@let
                return roundMoney(value / 10.0)
            }

        // 没有单位时，优先取句子里最大的数字
        val arabicNumbers = Regex("\\d+(?:\\.\\d+)?")
            .findAll(cleaned)
            .mapNotNull { it.value.toDoubleOrNull() }
            .toList()
        if (arabicNumbers.isNotEmpty()) {
            return roundMoney(arabicNumbers.max())
        }

        val chineseNumbers = Regex("[零一二两三四五六七八九十百千万点]{2,}")
            .findAll(cleaned)
            .mapNotNull { parseChineseNumber(it.value) }
            .toList()
        if (chineseNumbers.isNotEmpty()) {
            return roundMoney(chineseNumbers.max())
        }
        return null
    }

    /** 去掉日期/时间信息，避免把「12月5日」里的数字当成金额 */
    private fun removeDateText(text: String): String {
        var result = text
        val patterns = listOf(
            Regex("\\d{4}\\s*年"),
            Regex("\\d{1,2}\\s*月\\s*\\d{1,2}\\s*[日号]?"),
            Regex("\\d{1,2}\\s*[日号]"),
            Regex("[一二三四五六七八九十]{1,3}\\s*月\\s*[一二三四五六七八九十]{1,3}\\s*[日号]?"),
            Regex("[一二三四五六七八九十]{1,3}\\s*[日号]"),
            Regex("\\d{1,2}\\s*点\\s*\\d{0,2}\\s*分?")
        )
        patterns.forEach { result = result.replace(it, " ") }
        return result
    }

    private fun digitValue(text: String): Int? {
        if (text.isEmpty()) return null
        val char = text[0]
        if (char.isDigit()) return char.digitToInt()
        return chineseDigit(char)
    }

    private fun parseChineseNumber(raw: String): Double? {
        val text = raw.trim()
        if (text.isEmpty()) return null
        val parts = text.split('点')
        val integerPart = if (parts[0].isEmpty()) 0 else parseChineseInteger(parts[0]) ?: return null
        var decimalPart = 0.0
        if (parts.size > 1) {
            val digits = parts[1].mapNotNull { char ->
                if (char.isDigit()) char.digitToInt() else chineseDigit(char)
            }
            if (digits.isEmpty()) return null
            var factor = 0.1
            digits.forEach { digit ->
                decimalPart += digit * factor
                factor /= 10
            }
        }
        return integerPart + decimalPart
    }

    private fun parseChineseInteger(raw: String): Int? {
        var total = 0
        var section = 0
        var number = 0
        var lastUnit = 0
        var sawZero = false
        for (char in raw) {
            val digit = chineseDigit(char)
            if (digit != null) {
                if (digit == 0) sawZero = true
                number = digit
                continue
            }
            val unit = when (char) {
                '十' -> 10
                '百' -> 100
                '千' -> 1000
                '万' -> 10_000
                '亿' -> 100_000_000
                else -> return null
            }
            if (unit >= 10_000) {
                section += number
                if (section == 0) section = 1
                total += section * unit
                section = 0
                lastUnit = unit
            } else {
                if (number == 0) number = 1
                section += number * unit
                lastUnit = unit
            }
            number = 0
            sawZero = false
        }
        if (number > 0) {
            if (lastUnit >= 100 && !sawZero) {
                section += number * (lastUnit / 10)
            } else {
                section += number
            }
        }
        return total + section
    }

    private fun chineseDigit(char: Char): Int? = when (char) {
        '零' -> 0
        '一' -> 1
        '二', '两', '俩' -> 2
        '三' -> 3
        '四' -> 4
        '五' -> 5
        '六' -> 6
        '七' -> 7
        '八' -> 8
        '九' -> 9
        else -> null
    }
}
