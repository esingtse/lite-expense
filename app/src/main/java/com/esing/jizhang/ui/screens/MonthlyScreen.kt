package com.esing.jizhang.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.esing.jizhang.data.LedgerState
import com.esing.jizhang.ui.components.SoftCard
import com.esing.jizhang.ui.components.YearPickerDialog
import com.esing.jizhang.ui.theme.AppTheme
import com.esing.jizhang.util.Stats
import com.esing.jizhang.util.formatAmount
import java.time.YearMonth
import kotlin.math.max

@Composable
fun MonthlyScreen(
    state: LedgerState,
    month: YearMonth,
    onMonthChange: (YearMonth) -> Unit,
    onSelectMonth: (YearMonth) -> Unit,
    listState: LazyListState = rememberLazyListState()
) {
    val palette = AppTheme.colors
    val year = month.year
    val today = remember { YearMonth.now() }
    var showYearPicker by remember { mutableStateOf(false) }
    val yearRecords = remember(state.records, year) { Stats.inYear(state.records, year) }
    val yearSummary = remember(yearRecords) { Stats.summary(yearRecords) }
    val monthly = remember(yearRecords) {
        (1..12).map { value ->
            val ym = YearMonth.of(year, value)
            val records = Stats.inMonth(yearRecords, ym)
            Triple(ym, Stats.summary(records), records.size)
        }
    }
    val maxExpense = remember(monthly) { monthly.maxOfOrNull { it.second.expense } ?: 0.0 }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        state = listState,
        contentPadding = PaddingValues(bottom = 118.dp),
        verticalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        item(key = "title") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 22.dp, end = 22.dp, top = 18.dp, bottom = 2.dp)
            ) {
                Text("月账单", style = MaterialTheme.typography.headlineSmall, color = palette.ink)
                Spacer(Modifier.height(4.dp))
                Text(
                    "按月回顾，掌握全年收支节奏",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.muted
                )
            }
        }

        item(key = "hero") {
            Box(
                modifier = Modifier
                    .padding(horizontal = 18.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(
                        Brush.linearGradient(listOf(palette.gradientStart, palette.gradientEnd))
                    )
            ) {
                Canvas(Modifier.matchParentSize()) {
                    drawCircle(
                        color = Color.White.copy(alpha = 0.07f),
                        radius = 130.dp.toPx(),
                        center = androidx.compose.ui.geometry.Offset(size.width + 30.dp.toPx(), 10.dp.toPx())
                    )
                }
                Column(Modifier.padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { showYearPicker = true }
                                .padding(horizontal = 5.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "${year}年",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White
                            )
                            Spacer(Modifier.size(2.dp))
                            Icon(
                                Icons.Filled.KeyboardArrowDown,
                                contentDescription = "快速选择年份",
                                tint = Color.White.copy(alpha = 0.7f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        if (year != today.year) {
                            Surface(
                                color = Color.White.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier.clickable { onMonthChange(today) }
                            ) {
                                Text(
                                    "回到今年",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        } else {
                            Text(
                                "${yearRecords.size} 笔",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.72f)
                            )
                        }
                    }

                    Spacer(Modifier.height(18.dp))
                    Text(
                        "年度结余",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.72f)
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        (if (yearSummary.balance < 0) "-¥" else "¥") + formatAmount(yearSummary.balance),
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        letterSpacing = (-0.5).sp
                    )

                    Spacer(Modifier.height(18.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        YearStat("年收入", yearSummary.income, Modifier.weight(1f))
                        YearStat("年支出", yearSummary.expense, Modifier.weight(1f))
                    }
                }
            }
        }

        item(key = "months-title") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("逐月明细", style = MaterialTheme.typography.titleMedium, color = palette.ink)
                Spacer(Modifier.weight(1f))
                Text("点击月份查看账单", style = MaterialTheme.typography.labelSmall, color = palette.muted)
            }
        }

        item(key = "months") {
            SoftCard(
                modifier = Modifier.padding(horizontal = 18.dp),
                contentPadding = PaddingValues(vertical = 4.dp)
            ) {
                monthly.forEachIndexed { index, (ym, summary, count) ->
                    if (index > 0) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 18.dp, end = 18.dp),
                            thickness = 0.6.dp,
                            color = palette.line
                        )
                    }
                    MonthRow(
                        month = ym,
                        summary = summary,
                        count = count,
                        maxExpense = maxExpense,
                        isCurrent = ym == today,
                        onClick = { onSelectMonth(ym) }
                    )
                }
            }
        }

        item(key = "footer") {
            Text(
                "年收入 ¥${formatAmount(yearSummary.income)} · 年支出 ¥${formatAmount(yearSummary.expense)} · 年结余 ¥${formatAmount(yearSummary.balance)}",
                style = MaterialTheme.typography.labelSmall,
                color = palette.muted,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp)
            )
        }
    }

    if (showYearPicker) {
        YearPickerDialog(
            selectedYear = year,
            onDismiss = { showYearPicker = false },
            onSelect = { onMonthChange(YearMonth.of(it, month.monthValue)) }
        )
    }
}

@Composable
private fun YearStat(label: String, value: Double, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(15.dp),
        color = Color.White.copy(alpha = 0.14f)
    ) {
        Column(Modifier.padding(horizontal = 13.dp, vertical = 10.dp)) {
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.68f)
            )
            Spacer(Modifier.height(3.dp))
            Text(
                "¥${formatAmount(value)}",
                style = MaterialTheme.typography.titleSmall,
                color = Color.White,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun MonthRow(
    month: YearMonth,
    summary: com.esing.jizhang.util.Summary,
    count: Int,
    maxExpense: Double,
    isCurrent: Boolean,
    onClick: () -> Unit
) {
    val palette = AppTheme.colors
    val fraction = if (maxExpense <= 0) 0f else (summary.expense / max(maxExpense, 0.01)).toFloat().coerceIn(0f, 1f)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${month.monthValue}月",
                style = MaterialTheme.typography.titleSmall,
                color = if (isCurrent) palette.brand else palette.ink,
                fontWeight = FontWeight.SemiBold
            )
            if (isCurrent) {
                Spacer(Modifier.size(6.dp))
                Surface(color = palette.brandSoft, shape = RoundedCornerShape(8.dp)) {
                    Text(
                        "本月",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.brandDeep,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            Text(
                (if (summary.balance < 0) "-¥" else "¥") + formatAmount(summary.balance),
                style = MaterialTheme.typography.titleSmall,
                color = if (summary.balance < 0) palette.expense else palette.ink,
                fontWeight = FontWeight.SemiBold
            )
            Icon(
                Icons.Filled.ChevronRight,
                contentDescription = null,
                tint = Color(0xFFC4CBD4),
                modifier = Modifier
                    .padding(start = 4.dp)
                    .size(17.dp)
            )
        }
        Spacer(Modifier.height(5.dp))
        Row {
            Text(
                "收入 ¥${formatAmount(summary.income)}",
                style = MaterialTheme.typography.labelSmall,
                color = palette.muted
            )
            Text(
                "  支出 ¥${formatAmount(summary.expense)}",
                style = MaterialTheme.typography.labelSmall,
                color = palette.muted
            )
            if (count > 0) {
                Spacer(Modifier.weight(1f))
                Text(
                    "$count 笔",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.muted
                )
            }
        }
        Spacer(Modifier.height(7.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Color(0xFFF2F4F7))
        ) {
            if (fraction > 0) {
                Box(
                    Modifier
                        .fillMaxWidth(fraction)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (isCurrent) palette.brand else palette.expense.copy(alpha = 0.65f))
                )
            }
        }
    }
}
