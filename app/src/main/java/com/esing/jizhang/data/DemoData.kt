package com.esing.jizhang.data

import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.util.UUID
import kotlin.random.Random

/** 生成一组分布自然的示例账单，方便体验图表和统计功能 */
object DemoData {

    fun generate(today: LocalDate = LocalDate.now()): List<LedgerRecord> {
        val random = Random(today.year * 100 + today.monthValue + 7)
        val records = mutableListOf<LedgerRecord>()
        val now = System.currentTimeMillis()
        var sequence = 0

        fun add(
            date: LocalDate,
            type: TxType,
            categoryId: String,
            amount: Double,
            note: String
        ) {
            val hour = 8 + random.nextInt(13)
            val minute = random.nextInt(60)
            val createdAt = if (date == today) {
                now - random.nextLong(0, 8 * 60 * 60 * 1000L) + sequence
            } else {
                date.atTime(LocalTime.of(hour, minute))
                    .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() + sequence
            }
            sequence++
            records += LedgerRecord(
                id = "demo-" + UUID.randomUUID().toString().take(10),
                type = type,
                amount = round(amount),
                categoryId = categoryId,
                note = note,
                date = date,
                createdAt = createdAt
            )
        }

        for (monthValue in 1..12) {
            val month = YearMonth.of(today.year, monthValue)
            if (month.isAfter(YearMonth.from(today))) break
            val maxDay = if (monthValue == today.monthValue) today.dayOfMonth else month.lengthOfMonth()
            fun day(value: Int): LocalDate = month.atDay(value.coerceIn(1, maxDay))
            fun randomDay(from: Int): LocalDate {
                val upper = maxDay.coerceAtLeast(1)
                val lower = from.coerceAtMost(upper)
                return day(lower + random.nextInt(0, upper - lower + 1))
            }

            if (maxDay >= 10) {
                add(day(10), TxType.INCOME, "income-salary", 15800.0 + random.nextInt(0, 1200), "月度工资")
            }
            if (monthValue % 3 == 0 && maxDay >= 15) {
                add(day(15), TxType.INCOME, "income-bonus", 1200.0 + random.nextInt(0, 1800), "季度奖金")
            }
            if (maxDay >= 20 && random.nextBoolean()) {
                add(day(20), TxType.INCOME, "income-invest", 120.0 + random.nextInt(0, 680), "基金收益")
            }

            add(day(1), TxType.EXPENSE, "expense-home", 3600.0, "房租")
            if (maxDay >= 6) {
                add(day(6), TxType.EXPENSE, "expense-home", 160.0 + random.nextInt(0, 180), "水电燃气")
            }
            if (maxDay >= 8) {
                add(day(8), TxType.EXPENSE, "expense-telecom", 59.0 + random.nextInt(0, 60), "手机套餐")
            }

            val foodNotes = listOf("午餐", "晚餐", "咖啡", "周末早午餐", "外卖", "水果零食")
            repeat(5) {
                add(
                    randomDay(2),
                    TxType.EXPENSE,
                    "expense-food",
                    18.0 + random.nextInt(0, 92),
                    foodNotes.random(random)
                )
            }

            val shoppingNotes = listOf("超市采购", "日用品", "网购", "换季衣物", "家居小物")
            repeat(2) {
                add(
                    randomDay(3),
                    TxType.EXPENSE,
                    "expense-shopping",
                    45.0 + random.nextInt(0, 360),
                    shoppingNotes.random(random)
                )
            }

            val transportNotes = listOf("地铁通勤", "打车", "加油", "共享单车月卡")
            repeat(2) {
                add(
                    randomDay(2),
                    TxType.EXPENSE,
                    "expense-transport",
                    6.0 + random.nextInt(0, 120),
                    transportNotes.random(random)
                )
            }

            add(
                randomDay(4),
                TxType.EXPENSE,
                "expense-sport",
                39.0 + random.nextInt(0, 160),
                listOf("健身房月卡", "羽毛球场地", "运动装备").random(random)
            )

            add(
                randomDay(5),
                TxType.EXPENSE,
                "expense-kids",
                69.0 + random.nextInt(0, 330),
                listOf("绘本", "亲子课", "儿童玩具", "周末游乐场").random(random)
            )

            if (monthValue % 3 == 0) {
                add(
                    randomDay(12),
                    TxType.EXPENSE,
                    "expense-travel",
                    380.0 + random.nextInt(0, 1600),
                    listOf("周末短途旅行", "高铁票", "民宿").random(random)
                )
            }
        }

        return records
    }

    private fun round(value: Double): Double = Math.round(value * 100) / 100.0
}
