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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.esing.jizhang.data.FamilyCategories
import com.esing.jizhang.data.FamilyRecord
import com.esing.jizhang.data.LedgerState
import com.esing.jizhang.data.TxType
import com.esing.jizhang.ui.components.AppTopBar
import com.esing.jizhang.ui.components.CategoryAvatar
import com.esing.jizhang.ui.components.ConfirmDialog
import com.esing.jizhang.ui.components.EmptyState
import com.esing.jizhang.ui.components.FamilyTrendChart
import com.esing.jizhang.ui.components.HeroBackdrop
import com.esing.jizhang.ui.components.SectionHeader
import com.esing.jizhang.ui.components.SegmentedControl
import com.esing.jizhang.ui.components.SheetCloseButton
import com.esing.jizhang.ui.components.SoftCard
import com.esing.jizhang.ui.components.SwipeToDeleteRow
import com.esing.jizhang.ui.components.TrendLegend
import com.esing.jizhang.ui.components.TrendSeries
import com.esing.jizhang.ui.components.YearPickerDialog
import com.esing.jizhang.ui.theme.AppTheme
import com.esing.jizhang.util.editableAmount
import com.esing.jizhang.util.formatAmount
import java.time.LocalDate
import java.time.Year

@Composable
fun FamilyLedgerScreen(
    state: LedgerState,
    onBack: () -> Unit,
    onAdd: (TxType, Double, String, String, LocalDate) -> Unit,
    onUpdate: (FamilyRecord) -> Unit,
    onDelete: (String) -> Unit
) {
    val palette = AppTheme.colors
    val initialYear = remember {
        val current = Year.now().value
        val years = state.familyRecords.map { it.date.year }
        if (current in years) current else years.maxOrNull() ?: current
    }
    var year by remember { mutableIntStateOf(initialYear) }
    var showYearPicker by remember { mutableStateOf(false) }
    var editorTarget by remember { mutableStateOf<FamilyRecord?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<FamilyRecord?>(null) }
    var chartType by remember { mutableStateOf(TxType.EXPENSE) }

    val yearRecords = remember(state.familyRecords, year) {
        state.familyRecords
            .filter { it.date.year == year }
            .sortedByDescending { it.createdAt }
    }
    val totalIncome = remember(yearRecords) {
        yearRecords.filter { it.type == TxType.INCOME }.sumOf { it.amount }
    }
    val totalExpense = remember(yearRecords) {
        yearRecords.filter { it.type == TxType.EXPENSE }.sumOf { it.amount }
    }
    val balance = totalIncome - totalExpense

    val allRecords = state.familyRecords
    val recordYears = remember(allRecords) { allRecords.map { it.date.year } }
    val currentYear = remember { Year.now().value }
    val endYear = maxOf(currentYear, year, recordYears.maxOrNull() ?: year)
    val startYear = minOf(recordYears.minOrNull() ?: year, year, endYear - 4)
    val trendYears = remember(startYear, endYear) { (startYear..endYear).toList() }

    val categorySeries = remember(allRecords, trendYears, chartType) {
        FamilyCategories.of(chartType).mapNotNull { category ->
            val values = trendYears.map { totalFor(allRecords, it, chartType, category) }
            if (values.any { it > 0.001 }) {
                TrendSeries(category, familyCategoryColor(category), values)
            } else {
                null
            }
        }
    }
    val lifeValues = remember(allRecords, trendYears) {
        trendYears.map { totalFor(allRecords, it, TxType.EXPENSE, "生活费用") }
    }
    val lifeTotal = remember(allRecords, year) {
        totalFor(allRecords, year, TxType.EXPENSE, "生活费用")
    }
    val savingsValues = remember(allRecords, trendYears) {
        trendYears.map { totalFor(allRecords, it, TxType.INCOME) - totalFor(allRecords, it, TxType.EXPENSE) }
    }
    val savingsSeries = listOf(TrendSeries("存款", palette.brand, savingsValues))

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(13.dp)
        ) {
            item(key = "bar") {
                AppTopBar(
                    title = "家庭账本",
                    subtitle = "记录家庭大额收支",
                    onBack = onBack,
                    actions = {
                        IconButton(onClick = {
                            editorTarget = null
                            showEditor = true
                        }) {
                            Icon(Icons.Filled.Add, contentDescription = "记一笔", tint = palette.brand)
                        }
                    }
                )
            }

            item(key = "hero") {
                Box(
                    modifier = Modifier
                        .padding(horizontal = 18.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(palette.heroRadius))
                        .background(
                            Brush.linearGradient(listOf(palette.gradientStart, palette.gradientEnd))
                        )
                ) {
                    HeroBackdrop(palette.heroPattern, Modifier.matchParentSize())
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
                                    contentDescription = "切换年份",
                                    tint = Color.White.copy(alpha = 0.72f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Spacer(Modifier.weight(1f))
                            Surface(
                                color = Color.White.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier.clickable {
                                    editorTarget = null
                                    showEditor = true
                                }
                            ) {
                                Text(
                                    "记一笔",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }

                        Spacer(Modifier.height(16.dp))
                        Text(
                            "年度结余",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.72f)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            (if (balance < 0) "-¥" else "¥") + formatAmount(balance),
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            letterSpacing = (-0.5).sp
                        )

                        Spacer(Modifier.height(18.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            FamilyStat("年度总收入", totalIncome, Modifier.weight(1f))
                            FamilyStat("年度总支出", totalExpense, Modifier.weight(1f))
                        }
                    }
                }
            }

            item(key = "trend-category") {
                SoftCard(modifier = Modifier.padding(horizontal = 18.dp)) {
                    SectionHeader("类目走势")
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "按年度对比各类目金额，左右拖动查看数值",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.muted
                    )
                    Spacer(Modifier.height(12.dp))
                    SegmentedControl(
                        options = listOf(TxType.EXPENSE, TxType.INCOME),
                        selected = chartType,
                        onSelect = { chartType = it },
                        label = { it.label },
                        selectedColor = {
                            if (it == TxType.EXPENSE) palette.expense else palette.income
                        }
                    )
                    Spacer(Modifier.height(12.dp))
                    if (categorySeries.isNotEmpty()) {
                        TrendLegend(categorySeries)
                        Spacer(Modifier.height(4.dp))
                    }
                    FamilyTrendChart(
                        years = trendYears,
                        series = categorySeries,
                        highlightYear = year
                    )
                }
            }

            item(key = "trend-life") {
                SoftCard(modifier = Modifier.padding(horizontal = 18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "生活支出走势",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.ink
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                "支出 · 生活费用类目的年度总额，左右拖动查看数值",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.muted
                            )
                        }
                        Text(
                            "¥${formatAmount(lifeTotal)}",
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.expense,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    FamilyTrendChart(
                        years = trendYears,
                        series = listOf(
                            TrendSeries("生活费用", familyCategoryColor("生活费用"), lifeValues)
                        ),
                        highlightYear = year
                    )
                }
            }

            item(key = "trend-savings") {
                SoftCard(modifier = Modifier.padding(horizontal = 18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "存款走势",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.ink
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                "年度总收入 - 年度总支出，左右拖动查看数值",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.muted
                            )
                        }
                        Text(
                            (if (balance < 0) "-¥" else "¥") + formatAmount(balance),
                            style = MaterialTheme.typography.titleSmall,
                            color = if (balance < 0) palette.expense else palette.income,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    FamilyTrendChart(
                        years = trendYears,
                        series = savingsSeries,
                        highlightYear = year
                    )
                }
            }

            item(key = "list-title") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("账目明细", style = MaterialTheme.typography.titleMedium, color = palette.ink)
                    Spacer(Modifier.weight(1f))
                    Text("${yearRecords.size} 笔", style = MaterialTheme.typography.labelSmall, color = palette.muted)
                }
            }

            item(key = "list") {
                SoftCard(
                    modifier = Modifier.padding(horizontal = 18.dp),
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    if (yearRecords.isEmpty()) {
                        EmptyState(
                            emoji = "🏠",
                            title = "还没有家庭账目",
                            subtitle = "记录一笔大额收入或支出，按年查看家庭收支全貌。",
                            actionLabel = "记一笔",
                            onAction = {
                                editorTarget = null
                                showEditor = true
                            }
                        )
                    } else {
                        yearRecords.forEachIndexed { index, record ->
                            if (index > 0) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(start = 66.dp, end = 16.dp),
                                    thickness = 0.6.dp,
                                    color = palette.line
                                )
                            }
                            SwipeToDeleteRow(
                                onDelete = { onDelete(record.id) },
                                stateKey = record.id
                            ) {
                                FamilyRow(
                                    record = record,
                                    onClick = {
                                        editorTarget = record
                                        showEditor = true
                                    }
                                )
                            }
                        }
                    }
                }
            }

            item(key = "tip") {
                Text(
                    "日期只记年度，类目从固定选项中选择；家庭账本独立于个人账本，也会随每日同步一起备份。左滑账目可删除。",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.muted,
                    modifier = Modifier.padding(horizontal = 24.dp)
                )
            }
        }
    }

    if (showYearPicker) {
        YearPickerDialog(
            selectedYear = year,
            onDismiss = { showYearPicker = false },
            onSelect = { year = it }
        )
    }

    if (showEditor) {
        FamilyEditorDialog(
            initial = editorTarget,
            onDismiss = { showEditor = false },
            onSave = { type, amount, category, note, date ->
                val target = editorTarget
                if (target == null) {
                    onAdd(type, amount, category, note, date)
                } else {
                    onUpdate(
                        target.copy(
                            type = type,
                            amount = amount,
                            category = category,
                            note = note,
                            date = date
                        )
                    )
                }
                showEditor = false
            },
            onDelete = editorTarget?.let { target ->
                {
                    deleteTarget = target
                    showEditor = false
                }
            }
        )
    }

    deleteTarget?.let { target ->
        ConfirmDialog(
            title = "删除这条家庭账目？",
            message = "删除后不可恢复。",
            confirmLabel = "删除",
            danger = true,
            onDismiss = { deleteTarget = null },
            onConfirm = { onDelete(target.id) }
        )
    }
}

@Composable
private fun FamilyStat(label: String, value: Double, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(15.dp),
        color = Color.White.copy(alpha = 0.14f)
    ) {
        Column(Modifier.padding(horizontal = 13.dp, vertical = 10.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.68f))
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
private fun FamilyRow(record: FamilyRecord, onClick: () -> Unit) {
    val palette = AppTheme.colors
    val category = FamilyCategories.normalize(record.type, record.category)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CategoryAvatar(emoji = familyEmoji(category), size = 42.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                category,
                style = MaterialTheme.typography.titleSmall,
                color = palette.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(3.dp))
            Text(
                buildString {
                    if (record.note.isNotBlank()) {
                        append(record.note)
                        append(" · ")
                    }
                    append("${record.date.year}年")
                },
                style = MaterialTheme.typography.bodySmall,
                color = palette.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            (if (record.type == TxType.INCOME) "+" else "-") + "¥" + formatAmount(record.amount),
            style = MaterialTheme.typography.titleSmall,
            color = if (record.type == TxType.INCOME) palette.income else palette.expense,
            fontWeight = FontWeight.SemiBold
        )
    }
}

private fun familyEmoji(category: String): String = when (category) {
    "工资" -> "💰"
    "房贷" -> "🏠"
    "生活费用" -> "🛒"
    "娃" -> "🧸"
    else -> "🧾"
}

private fun familyCategoryColor(category: String): Color = when (category) {
    "工资" -> Color(0xFF2563EB)
    "房贷" -> Color(0xFFE5484D)
    "生活费用" -> Color(0xFF0E9F78)
    "娃" -> Color(0xFF7C5CFF)
    else -> Color(0xFF8A94A6)
}

private fun totalFor(
    records: List<FamilyRecord>,
    year: Int,
    type: TxType,
    category: String? = null
): Double = records.sumOf { record ->
    if (record.date.year != year || record.type != type) {
        return@sumOf 0.0
    }
    if (category != null && FamilyCategories.normalize(record.type, record.category) != category) {
        return@sumOf 0.0
    }
    record.amount
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FamilyEditorDialog(
    initial: FamilyRecord?,
    onDismiss: () -> Unit,
    onSave: (TxType, Double, String, String, LocalDate) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val palette = AppTheme.colors
    val initialType = initial?.type ?: TxType.EXPENSE
    var type by remember { mutableStateOf(initialType) }
    var amountText by remember { mutableStateOf(initial?.let { editableAmount(it.amount) } ?: "") }
    var category by remember {
        mutableStateOf(
            initial?.let { FamilyCategories.normalize(it.type, it.category) }
                ?: FamilyCategories.of(initialType).first()
        )
    }
    var note by remember { mutableStateOf(initial?.note ?: "") }
    var selectedYear by remember { mutableIntStateOf(initial?.date?.year ?: Year.now().value) }
    var showCategoryMenu by remember { mutableStateOf(false) }
    var showYearPicker by remember { mutableStateOf(false) }

    val amount = amountText.toDoubleOrNull()
    val valid = amount != null && amount > 0 && category.isNotBlank()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 36.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(26.dp),
                color = Color.White,
                shadowElevation = 24.dp
            ) {
                Column(
                    modifier = Modifier
                        .heightIn(max = 640.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (initial == null) "记一笔家庭账目" else "编辑家庭账目",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.ink,
                            modifier = Modifier.weight(1f)
                        )
                        SheetCloseButton(onClick = onDismiss)
                    }

                    Spacer(Modifier.height(14.dp))
                    SegmentedControl(
                        options = listOf(TxType.EXPENSE, TxType.INCOME),
                        selected = type,
                        onSelect = { newType ->
                            type = newType
                            if (category !in FamilyCategories.of(newType)) {
                                category = FamilyCategories.of(newType).first()
                            }
                        },
                        label = { it.label },
                        selectedColor = {
                            if (it == TxType.EXPENSE) palette.expense else palette.income
                        }
                    )

                    Spacer(Modifier.height(14.dp))
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { text ->
                            if (text.length <= 12 && text.all { it.isDigit() || it == '.' }) {
                                amountText = text
                            }
                        },
                        label = { Text("金额") },
                        prefix = { Text("¥ ", color = palette.muted) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(12.dp))
                    ExposedDropdownMenuBox(
                        expanded = showCategoryMenu,
                        onExpandedChange = { showCategoryMenu = it },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFFF8F9FB))
                                .clickable { showCategoryMenu = true }
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("类目", style = MaterialTheme.typography.bodyMedium, color = palette.muted)
                            Spacer(Modifier.weight(1f))
                            Text(
                                category,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.ink,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                Icons.Filled.KeyboardArrowDown,
                                contentDescription = "选择类目",
                                tint = palette.muted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        ExposedDropdownMenu(
                            expanded = showCategoryMenu,
                            onDismissRequest = { showCategoryMenu = false }
                        ) {
                            FamilyCategories.of(type).forEach { option ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            option,
                                            modifier = Modifier.fillMaxWidth(),
                                            textAlign = TextAlign.Center,
                                            color = if (option == category) palette.brand else palette.ink,
                                            fontWeight = if (option == category) {
                                                FontWeight.SemiBold
                                            } else {
                                                FontWeight.Normal
                                            }
                                        )
                                    },
                                    onClick = {
                                        category = option
                                        showCategoryMenu = false
                                    }
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = note,
                        onValueChange = { if (it.length <= 60) note = it },
                        label = { Text("备注（可选）") },
                        placeholder = { Text("补充说明") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFF8F9FB))
                            .clickable { showYearPicker = true }
                            .padding(horizontal = 14.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.CalendarMonth,
                            contentDescription = null,
                            tint = palette.brand,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "${selectedYear}年",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.ink,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "修改",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.brand
                        )
                    }

                    Spacer(Modifier.height(18.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (onDelete != null) {
                            TextButton(onClick = onDelete) {
                                Text("删除", color = palette.expense)
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        Button(
                            onClick = {
                                val value = amount ?: return@Button
                                onSave(
                                    type,
                                    value,
                                    category,
                                    note.trim(),
                                    LocalDate.of(selectedYear, 1, 1)
                                )
                            },
                            enabled = valid,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (type == TxType.INCOME) palette.income else palette.brand,
                                disabledContainerColor = Color(0xFFE3E7EC),
                                disabledContentColor = Color(0xFF9AA4B2)
                            )
                        ) {
                            Text(if (initial == null) "保存" else "保存修改")
                        }
                    }
                }
            }
        }
    }

    if (showYearPicker) {
        YearPickerDialog(
            selectedYear = selectedYear,
            onDismiss = { showYearPicker = false },
            onSelect = {
                selectedYear = it
                showYearPicker = false
            }
        )
    }
}
