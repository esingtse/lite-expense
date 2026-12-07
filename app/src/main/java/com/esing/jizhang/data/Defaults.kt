package com.esing.jizhang.data

import java.util.UUID

object Defaults {
    val categories: List<Category> = listOf(
        Category("expense-food", "餐饮", "🍜", TxType.EXPENSE),
        Category("expense-shopping", "购物", "🛍️", TxType.EXPENSE),
        Category("expense-home", "住房", "🏠", TxType.EXPENSE),
        Category("expense-transport", "交通", "🚕", TxType.EXPENSE),
        Category("expense-telecom", "通讯", "📱", TxType.EXPENSE),
        Category("expense-sport", "运动", "🏃", TxType.EXPENSE),
        Category("expense-kids", "孩子", "🧸", TxType.EXPENSE),
        Category("expense-travel", "旅行", "✈️", TxType.EXPENSE),
        Category("expense-other", "其他", "🧾", TxType.EXPENSE),
        Category("income-salary", "工资", "💰", TxType.INCOME),
        Category("income-bonus", "奖金", "🎁", TxType.INCOME),
        Category("income-invest", "理财", "📈", TxType.INCOME),
        Category("income-side", "副业", "💼", TxType.INCOME),
        Category("income-other", "其他", "🧾", TxType.INCOME)
    )

    val emojis: List<String> = listOf(
        "🍜", "☕", "🍰", "🛒", "🛍️", "👗", "💄", "🏠", "🛋️", "💡",
        "🚕", "🚇", "⛽", "📱", "💻", "🏃", "🏋️", "🧸", "📚", "✈️",
        "🏨", "🎮", "🎬", "🎵", "💊", "🐱", "🎁", "💰", "📈", "💼",
        "🧾", "🌷", "🎂", "🍺", "🚗", "🏖️", "🎨", "🔧"
    )

    fun newCategory(name: String, emoji: String, type: TxType): Category {
        val now = System.currentTimeMillis()
        return Category(
            id = "custom-" + UUID.randomUUID().toString().take(8),
            name = name,
            emoji = emoji,
            type = type,
            custom = true,
            createdAt = now,
            updatedAt = now
        )
    }
}
