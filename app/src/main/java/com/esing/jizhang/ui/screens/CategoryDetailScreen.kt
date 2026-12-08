package com.esing.jizhang.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.esing.jizhang.data.ChartScope
import com.esing.jizhang.data.LedgerRecord
import com.esing.jizhang.data.LedgerState
import com.esing.jizhang.ui.components.AppTopBar
import com.esing.jizhang.ui.components.CategoryAvatar
import com.esing.jizhang.ui.components.DayHeader
import com.esing.jizhang.ui.components.EmptyState
import com.esing.jizhang.ui.components.RecordRow
import com.esing.jizhang.ui.components.SoftCard
import com.esing.jizhang.ui.components.SwipeToDeleteRow
import com.esing.jizhang.ui.theme.AppTheme
import com.esing.jizhang.util.Stats
import com.esing.jizhang.util.formatAmount
import com.esing.jizhang.util.monthTitle
import java.time.YearMonth

@Composable
fun CategoryDetailScreen(
    state: LedgerState,
    categoryId: String,
    scope: ChartScope,
    month: YearMonth,
    onBack: () -> Unit,
    onEdit: (LedgerRecord) -> Unit,
    onDeleteRecord: (LedgerRecord) -> Unit,
    onToggleSelect: (String) -> Unit,
    selectedIds: Set<String> = emptySet(),
    onAmountClick: (LedgerRecord) -> Unit
) {
    val palette = AppTheme.colors
    val category = state.categories.firstOrNull { it.id == categoryId }
    val periodRecords = remember(state.records, categoryId, scope, month) {
        val base = if (scope == ChartScope.MONTH) Stats.inMonth(state.records, month)
        else Stats.inYear(state.records, month.year)
        Stats.sorted(base.filter { it.categoryId == categoryId })
    }
    val total = remember(periodRecords) { periodRecords.sumOf { it.amount } }
    val groups = remember(periodRecords) { periodRecords.groupBy { it.date } }
    val categories = remember(state.categories) { state.categories.associateBy { it.id } }
    val periodText = if (scope == ChartScope.MONTH) monthTitle(month) else "${month.year}年"

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(bottom = 118.dp),
        verticalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        item(key = "topbar") {
            AppTopBar(
                title = category?.name ?: "分类详情",
                subtitle = periodText,
                onBack = onBack
            )
        }

        item(key = "summary") {
            SoftCard(modifier = Modifier.padding(horizontal = 18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CategoryAvatar(emoji = category?.emoji ?: "🧾", size = 56.dp)
                    Spacer(Modifier.size(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "${periodText}${category?.name ?: ""}",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.muted
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                "¥",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.ink,
                                modifier = Modifier.padding(bottom = 3.dp)
                            )
                            Text(
                                formatAmount(total),
                                style = MaterialTheme.typography.headlineSmall,
                                color = palette.ink,
                                fontSize = 27.sp
                            )
                        }
                    }
                    Surface(
                        color = palette.brandSoft,
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Text(
                            "${periodRecords.size} 笔",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.brandDeep,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }

        if (periodRecords.isEmpty()) {
            item(key = "empty") {
                SoftCard(
                    modifier = Modifier.padding(horizontal = 18.dp),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    EmptyState(
                        emoji = category?.emoji ?: "🧾",
                        title = "这段时间没有记录",
                        subtitle = "换个时间看看，或者去记一笔"
                    )
                }
            }
        } else {
            item(key = "list-title") {
                Text(
                    "全部明细",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.ink,
                    modifier = Modifier.padding(horizontal = 22.dp)
                )
            }
            items(groups.entries.toList(), key = { it.key.toString() }) { (date, records) ->
                val summary = Stats.summary(records)
                SoftCard(
                    modifier = Modifier.padding(horizontal = 18.dp),
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    DayHeader(date, summary.income, summary.expense)
                    records.forEachIndexed { index, record ->
                        if (index > 0) {
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 70.dp, end = 18.dp),
                                thickness = 0.6.dp,
                                color = Color(0xFFEDF0F4)
                            )
                        }
                        key(record.id) {
                            val selectionMode = selectedIds.isNotEmpty()
                            val row: @Composable () -> Unit = {
                                RecordRow(
                                    record = record,
                                    category = categories[record.categoryId],
                                    selected = record.id in selectedIds,
                                    onClick = {
                                        if (selectionMode) onToggleSelect(record.id)
                                        else onEdit(record)
                                    },
                                    onAmountClick = {
                                        if (selectionMode) onToggleSelect(record.id)
                                        else onAmountClick(record)
                                    },
                                    onLongClick = { onToggleSelect(record.id) }
                                )
                            }
                            if (selectionMode) {
                                row()
                            } else {
                                SwipeToDeleteRow(
                                    onDelete = { onDeleteRecord(record) },
                                    stateKey = record.id
                                ) {
                                    row()
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
