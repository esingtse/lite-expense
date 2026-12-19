package com.esing.jizhang.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.esing.jizhang.data.ChartScope
import com.esing.jizhang.data.LedgerState
import com.esing.jizhang.data.TxType
import com.esing.jizhang.ui.components.CategoryDonut
import com.esing.jizhang.ui.components.CategoryRankingRow
import com.esing.jizhang.ui.components.EmptyState
import com.esing.jizhang.ui.components.MonthPickerDialog
import com.esing.jizhang.ui.components.SegmentedControl
import com.esing.jizhang.ui.components.SoftCard
import com.esing.jizhang.ui.components.TrendLineChart
import com.esing.jizhang.ui.components.YearPickerDialog
import com.esing.jizhang.ui.theme.AppTheme
import com.esing.jizhang.util.Stats
import com.esing.jizhang.util.formatAmount
import com.esing.jizhang.util.monthTitle
import kotlinx.coroutines.launch
import java.time.YearMonth

@Composable
fun ChartsScreen(
    state: LedgerState,
    month: YearMonth,
    onMonthChange: (YearMonth) -> Unit,
    chartPage: Int,
    onChartPageChange: (Int) -> Unit,
    scope: ChartScope,
    onScopeChange: (ChartScope) -> Unit,
    onOpenCategory: (categoryId: String, scope: ChartScope) -> Unit
) {
    val palette = AppTheme.colors
    val today = remember { YearMonth.now() }
    val pagerState = rememberPagerState(
        initialPage = chartPage.coerceIn(0, 1),
        pageCount = { 2 }
    )
    LaunchedEffect(pagerState.currentPage) {
        onChartPageChange(pagerState.currentPage)
    }
    val coroutineScope = rememberCoroutineScope()
    var activeTrendMonth by remember { mutableStateOf<Int?>(null) }
    var showMonthPicker by remember { mutableStateOf(false) }
    var showYearPicker by remember { mutableStateOf(false) }
    var donutInteracting by remember { mutableStateOf(false) }

    val expenseSeries = remember(state.records, month.year) {
        Stats.monthlySeries(state.records, month.year, TxType.EXPENSE)
    }
    val incomeSeries = remember(state.records, month.year) {
        Stats.monthlySeries(state.records, month.year, TxType.INCOME)
    }

    LaunchedEffect(month, scope) {
        activeTrendMonth = null
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 22.dp, end = 22.dp, top = 18.dp, bottom = 2.dp)
        ) {
            Text("图表", style = MaterialTheme.typography.headlineSmall, color = palette.ink)
            Spacer(Modifier.height(4.dp))
            Text(
                if (pagerState.currentPage == 0) "看看钱都花在了哪里" else "收入来源一目了然",
                style = MaterialTheme.typography.bodySmall,
                color = palette.muted
            )
        }

        SoftCard(modifier = Modifier.padding(horizontal = 18.dp)) {
            SegmentedControl(
                options = listOf(ChartScope.MONTH, ChartScope.YEAR),
                selected = scope,
                onSelect = onScopeChange,
                label = { if (it == ChartScope.MONTH) "月度" else "年度" }
            )

            Spacer(Modifier.height(14.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                if (scope == ChartScope.MONTH) showMonthPicker = true else showYearPicker = true
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (scope == ChartScope.MONTH) monthTitle(month) else "${month.year}年",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.ink
                        )
                        Spacer(Modifier.width(2.dp))
                        Icon(
                            Icons.Filled.KeyboardArrowDown,
                            contentDescription = if (scope == ChartScope.MONTH) "快速选择月份" else "快速选择年份",
                            tint = palette.brand,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            val isCurrent = if (scope == ChartScope.MONTH) month == today else month.year == today.year
            if (!isCurrent) {
                Text(
                    text = if (scope == ChartScope.MONTH) "回到本月" else "回到今年",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.brand,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                        .clickable { onMonthChange(today) }
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 22.dp, end = 22.dp, top = 10.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TypeTab(
                label = "支出",
                active = pagerState.currentPage == 0,
                color = palette.expense
            ) {
                coroutineScope.launch { pagerState.animateScrollToPage(0) }
            }
            Spacer(Modifier.width(14.dp))
            TypeTab(
                label = "收入",
                active = pagerState.currentPage == 1,
                color = palette.income
            ) {
                coroutineScope.launch { pagerState.animateScrollToPage(1) }
            }
            Spacer(Modifier.weight(1f))
            Text(
                "← 左右滑动切换 →",
                style = MaterialTheme.typography.labelSmall,
                color = palette.muted
            )
        }

        HorizontalPager(
            state = pagerState,
            userScrollEnabled = !donutInteracting,
            modifier = Modifier.weight(1f)
        ) { page ->
            ChartsPageContent(
                state = state,
                month = month,
                scope = scope,
                type = if (page == 0) TxType.EXPENSE else TxType.INCOME,
                expenseSeries = expenseSeries,
                incomeSeries = incomeSeries,
                activeTrendMonth = activeTrendMonth,
                onTrendMonthSelected = { tapped ->
                    activeTrendMonth = tapped
                },
                onOpenCategory = { categoryId -> onOpenCategory(categoryId, scope) },
                onDonutInteraction = { donutInteracting = it }
            )
        }
    }

    if (showMonthPicker) {
        MonthPickerDialog(
            selected = month,
            onDismiss = { showMonthPicker = false },
            onSelect = { onMonthChange(it) }
        )
    }

    if (showYearPicker) {
        YearPickerDialog(
            selectedYear = month.year,
            onDismiss = { showYearPicker = false },
            onSelect = { onMonthChange(YearMonth.of(it, month.monthValue)) }
        )
    }
}

@Composable
private fun ChartsPageContent(
    state: LedgerState,
    month: YearMonth,
    scope: ChartScope,
    type: TxType,
    expenseSeries: List<Double>,
    incomeSeries: List<Double>,
    activeTrendMonth: Int?,
    onTrendMonthSelected: (Int) -> Unit,
    onOpenCategory: (categoryId: String) -> Unit,
    onDonutInteraction: (Boolean) -> Unit
) {
    val palette = AppTheme.colors
    val periodRecords = remember(state.records, month, scope) {
        if (scope == ChartScope.MONTH) Stats.inMonth(state.records, month)
        else Stats.inYear(state.records, month.year)
    }
    val stats = remember(periodRecords, state.categories, type) {
        Stats.categoryStats(periodRecords, state.categories, type)
    }
    val total = remember(stats) { stats.sumOf { it.amount } }
    val recordCount = remember(periodRecords, type) { periodRecords.count { it.type == type } }
    var selectedSlice by remember(stats) { mutableStateOf<Int?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 118.dp, top = 4.dp),
        verticalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        item(key = "donut-$type") {
            SoftCard(modifier = Modifier.padding(horizontal = 18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "分类占比",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.ink
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "${if (scope == ChartScope.MONTH) monthTitle(month) else "${month.year}年"} · ${type.label}",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.muted
                        )
                    }
                    Surface(
                        color = if (type == TxType.EXPENSE) palette.expense.copy(alpha = 0.08f) else palette.income.copy(alpha = 0.08f),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Text(
                            "$recordCount 笔",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (type == TxType.EXPENSE) palette.expense else palette.income,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
                CategoryDonut(
                    stats = stats,
                    total = total,
                    centerLabel = if (scope == ChartScope.MONTH) "本月${type.label}" else "全年${type.label}",
                    selectedIndex = selectedSlice,
                    onSelect = { selectedSlice = it },
                    onInteractionChanged = onDonutInteraction
                )
                Text(
                    text = if (selectedSlice != null) {
                        "按住圆环左右滑动，连续查看各分类；点击中心取消"
                    } else {
                        "按住圆环左右滑动，查看分类、金额和占比"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.muted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        item(key = "ranking-$type") {
            SoftCard(
                modifier = Modifier.padding(horizontal = 18.dp),
                contentPadding = PaddingValues(vertical = 16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "${type.label}排行榜",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.ink
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        "合计 ¥${formatAmount(total)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.muted
                    )
                }
                Spacer(Modifier.height(8.dp))
                if (stats.isEmpty()) {
                    EmptyState(
                        emoji = if (type == TxType.EXPENSE) "🍃" else "🌱",
                        title = "暂无${type.label}数据",
                        subtitle = "记录几笔账单后，这里会自动生成分类排行"
                    )
                } else {
                    stats.forEachIndexed { index, stat ->
                        if (index > 0) {
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 66.dp, end = 16.dp),
                                thickness = 0.6.dp,
                                color = palette.line
                            )
                        }
                        CategoryRankingRow(
                            rank = index + 1,
                            stat = stat,
                            total = total,
                            onClick = { onOpenCategory(stat.category.id) }
                        )
                    }
                }
            }
        }

        item(key = "trend-$type") {
            SoftCard(modifier = Modifier.padding(horizontal = 18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "${month.year}年收支走势",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.ink
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "支出 ¥${formatAmount(expenseSeries.sum())} · 收入 ¥${formatAmount(incomeSeries.sum())}",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.muted
                        )
                    }
                    Surface(
                        color = palette.brandSoft,
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Text(
                            "12 个月",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.brand,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                TrendLineChart(
                    expenseValues = expenseSeries,
                    incomeValues = incomeSeries,
                    activeMonth = activeTrendMonth,
                    onMonthSelect = onTrendMonthSelected
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "按住折线左右滑动，查看每月支出与收入金额",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.muted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun TypeTab(
    label: String,
    active: Boolean,
    color: Color,
    onClick: () -> Unit
) {
    val palette = AppTheme.colors
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            label,
            style = MaterialTheme.typography.titleSmall,
            color = if (active) color else palette.muted,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
        )
        Spacer(Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .height(3.dp)
                .width(if (active) 18.dp else 0.dp)
                .clip(CircleShape)
                .background(if (active) color else Color.Transparent)
        )
    }
}
