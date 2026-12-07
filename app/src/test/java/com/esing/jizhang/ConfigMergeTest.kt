package com.esing.jizhang

import com.esing.jizhang.data.Category
import com.esing.jizhang.data.ConfigMerge
import com.esing.jizhang.data.Frequency
import com.esing.jizhang.data.RecurringRule
import com.esing.jizhang.data.TxType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ConfigMergeTest {

    private fun rule(
        id: String,
        amount: Double = 10.0,
        updatedAt: Long = 1_000L,
        enabled: Boolean = true
    ) = RecurringRule(
        id = id,
        type = TxType.EXPENSE,
        amount = amount,
        categoryId = "cat",
        note = "",
        frequency = Frequency.MONTHLY,
        monthlyDay = 1,
        startDate = LocalDate.of(2026, 1, 1),
        enabled = enabled,
        updatedAt = updatedAt
    )

    private fun category(id: String, updatedAt: Long = 1_000L, custom: Boolean = true) = Category(
        id = id,
        name = id,
        emoji = "🧾",
        type = TxType.EXPENSE,
        custom = custom,
        createdAt = 1_000L,
        updatedAt = updatedAt
    )

    @Test
    fun `不同设备的定时规则都会保留`() {
        val merged = ConfigMerge.merge(
            localRules = listOf(rule("a")),
            localRulesDeleted = emptyMap(),
            remoteRules = listOf(rule("b")),
            remoteRulesDeleted = emptyMap(),
            localCategories = emptyList(),
            localCategoriesDeleted = emptyMap(),
            remoteCategories = emptyList(),
            remoteCategoriesDeleted = emptyMap()
        )
        assertEquals(setOf("a", "b"), merged.rules.map { it.id }.toSet())
    }

    @Test
    fun `同一条规则取最后修改的版本`() {
        val merged = ConfigMerge.merge(
            localRules = listOf(rule("a", amount = 10.0, updatedAt = 1_000L)),
            localRulesDeleted = emptyMap(),
            remoteRules = listOf(rule("a", amount = 20.0, updatedAt = 2_000L)),
            remoteRulesDeleted = emptyMap(),
            localCategories = emptyList(),
            localCategoriesDeleted = emptyMap(),
            remoteCategories = emptyList(),
            remoteCategoriesDeleted = emptyMap()
        )
        assertEquals(1, merged.rules.size)
        assertEquals(20.0, merged.rules.first().amount, 0.001)
    }

    @Test
    fun `规则删除墓碑能阻止旧设备带回`() {
        val merged = ConfigMerge.merge(
            localRules = emptyList(),
            localRulesDeleted = mapOf("a" to 5_000L),
            remoteRules = listOf(rule("a", updatedAt = 1_000L)),
            remoteRulesDeleted = emptyMap(),
            localCategories = emptyList(),
            localCategoriesDeleted = emptyMap(),
            remoteCategories = emptyList(),
            remoteCategoriesDeleted = emptyMap()
        )
        assertTrue(merged.rules.isEmpty())
    }

    @Test
    fun `只合并自定义分类`() {
        val merged = ConfigMerge.merge(
            localRules = emptyList(),
            localRulesDeleted = emptyMap(),
            remoteRules = emptyList(),
            remoteRulesDeleted = emptyMap(),
            localCategories = listOf(category("custom-a")),
            localCategoriesDeleted = emptyMap(),
            remoteCategories = listOf(category("built-in", custom = false)),
            remoteCategoriesDeleted = emptyMap()
        )
        assertEquals(listOf("custom-a"), merged.categories.map { it.id })
    }

    @Test
    fun `分类删除后不会再出现`() {
        val merged = ConfigMerge.merge(
            localRules = emptyList(),
            localRulesDeleted = emptyMap(),
            remoteRules = emptyList(),
            remoteRulesDeleted = emptyMap(),
            localCategories = emptyList(),
            localCategoriesDeleted = mapOf("custom-a" to 5_000L),
            remoteCategories = listOf(category("custom-a", updatedAt = 1_000L)),
            remoteCategoriesDeleted = emptyMap()
        )
        assertTrue(merged.categories.isEmpty())
    }
}
