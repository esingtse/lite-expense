package com.esing.jizhang.data

/** 家庭账本的固定类目，数据与下拉选项共用，避免出现无法归类的手填文本。 */
object FamilyCategories {
    val income = listOf("工资", "其他")
    val expense = listOf("房贷", "生活费用", "娃", "其他")

    fun of(type: TxType): List<String> = if (type == TxType.INCOME) income else expense

    fun normalize(type: TxType, category: String): String {
        val trimmed = category.trim()
        val options = of(type)
        return if (trimmed in options) trimmed else "其他"
    }
}
