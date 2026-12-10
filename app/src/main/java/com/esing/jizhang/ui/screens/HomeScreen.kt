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
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.esing.jizhang.data.Category
import com.esing.jizhang.data.LedgerRecord
import com.esing.jizhang.data.LedgerState
import com.esing.jizhang.data.NoteTagPrefs
import com.esing.jizhang.data.RecordSort
import com.esing.jizhang.data.SyncStatus
import com.esing.jizhang.data.TxType
import com.esing.jizhang.ui.components.DayHeader
import com.esing.jizhang.ui.components.EmptyState
import com.esing.jizhang.ui.components.HeroBackdrop
import com.esing.jizhang.ui.components.MonthPickerDialog
import com.esing.jizhang.ui.components.NoteEditorDialog
import com.esing.jizhang.ui.components.RecordRow
import com.esing.jizhang.ui.components.SoftCard
import com.esing.jizhang.ui.components.SwipeToDeleteRow
import com.esing.jizhang.ui.theme.AppTheme
import com.esing.jizhang.util.Stats
import com.esing.jizhang.util.formatAmount
import com.esing.jizhang.util.monthTitle
import java.time.YearMonth

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: LedgerState,
    month: YearMonth,
    sort: RecordSort = RecordSort.DATE,
    onSortChange: (RecordSort) -> Unit = {},
    onMonthChange: (YearMonth) -> Unit,
    onSearch: () -> Unit,
    onAdd: () -> Unit,
    onEdit: (LedgerRecord) -> Unit,
    onDeleteRecord: (LedgerRecord) -> Unit,
    onUpdateRecord: (LedgerRecord) -> Unit = {},
    onToggleSelect: (String) -> Unit,
    selectedIds: Set<String> = emptySet(),
    onAmountClick: (LedgerRecord) -> Unit,
    showBackToMonthly: Boolean = false,
    onBackToMonthly: () -> Unit = {},
    onStatusBarWhiteChange: (Boolean) -> Unit = {},
    syncStatus: SyncStatus = SyncStatus(),
    onSyncNow: () -> Unit = {}
) {
    val palette = AppTheme.colors
    val currentMonth = YearMonth.now()
    val categories = remember(state.categories) { state.categories.associateBy { it.id } }
    val monthRecords = remember(state.records, month) { Stats.inMonth(state.records, month) }
    val sortedRecords = remember(monthRecords, sort) {
        when (sort) {
            RecordSort.DATE -> Stats.sorted(monthRecords)
            RecordSort.AMOUNT -> monthRecords.sortedWith(
                compareByDescending<LedgerRecord> { it.amount }.thenByDescending { it.createdAt }
            )
        }
    }
    val summary = remember(monthRecords) { Stats.summary(monthRecords) }
    val groups = remember(sortedRecords) { sortedRecords.groupBy { it.date } }
    val listState = rememberLazyListState()
    var headerHeightPx by remember { mutableIntStateOf(0) }
    val headerCoversStatusBar by remember {
        derivedStateOf {
            headerHeightPx > 0 &&
                listState.firstVisibleItemIndex == 0 &&
                listState.firstVisibleItemScrollOffset < headerHeightPx * 0.62f
        }
    }
    val latestStatusBarCallback by rememberUpdatedState(onStatusBarWhiteChange)
    LaunchedEffect(headerCoversStatusBar) {
        latestStatusBarCallback(headerCoversStatusBar)
    }
    var showMonthPicker by remember { mutableStateOf(false) }
    var openRecordKey by remember { mutableStateOf<Any?>(null) }
    var noteEditing by remember { mutableStateOf<LedgerRecord?>(null) }
    var pullRefreshing by remember { mutableStateOf(false) }
    // 同步结束后收起下拉指示器
    LaunchedEffect(syncStatus.syncing, syncStatus.lastSyncAt) {
        if (pullRefreshing && !syncStatus.syncing) pullRefreshing = false
    }

    Box(Modifier.fillMaxSize()) {
        PullToRefreshBox(
            isRefreshing = pullRefreshing,
            onRefresh = {
                pullRefreshing = true
                onSyncNow()
            },
            modifier = Modifier.fillMaxSize()
        ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(openRecordKey) {
                    if (openRecordKey != null) {
                        detectTapGestures { openRecordKey = null }
                    }
                },
            state = listState,
            contentPadding = PaddingValues(bottom = 118.dp),
            verticalArrangement = Arrangement.spacedBy(13.dp)
        ) {
            item(key = "header") {
                HomeHeader(
                    modifier = Modifier.onGloballyPositioned { headerHeightPx = it.size.height },
                    month = month,
                    summary = summary,
                    isCurrentMonth = month == currentMonth,
                    recordCount = monthRecords.size,
                    onMonthChange = onMonthChange,
                    onOpenMonthPicker = {
                        openRecordKey = null
                        showMonthPicker = true
                    },
                    onSearch = {
                        openRecordKey = null
                        onSearch()
                    },
                    showBackToMonthly = showBackToMonthly,
                    onBackToMonthly = onBackToMonthly
                )
            }

            if (monthRecords.isEmpty()) {
                item(key = "empty") {
                    SoftCard(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        EmptyState(
                            emoji = "🧾",
                            title = "这个月还没有账单",
                            subtitle = "点击底部的 + 号，记录第一笔收支",
                            actionLabel = "记第一笔",
                            onAction = onAdd
                        )
                    }
                }
            } else {
                item(key = "list-title") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 22.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "本月账单",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.ink
                        )
                        Spacer(Modifier.size(8.dp))
                        Text(
                            "共 ${monthRecords.size} 笔",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.muted
                        )
                        Spacer(Modifier.weight(1f))
                        SortChips(selected = sort, onSelect = onSortChange)
                    }
                }

                if (sort == RecordSort.DATE) {
                    items(groups.entries.toList(), key = { it.key.toString() }) { (date, records) ->
                        val daySummary = Stats.summary(records)
                        SoftCard(
                            modifier = Modifier.padding(horizontal = 18.dp),
                            contentPadding = PaddingValues(vertical = 4.dp)
                        ) {
                            DayHeader(date, daySummary.income, daySummary.expense)
                            records.forEachIndexed { index, record ->
                                if (index > 0) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(start = 70.dp, end = 18.dp),
                                        thickness = 0.6.dp,
                                        color = palette.line
                                    )
                                }
                                key(record.id) {
                                    HomeRecordRow(
                                        record = record,
                                        category = categories[record.categoryId],
                                        isOpen = selectedIds.isEmpty() && openRecordKey == record.id,
                                        onOpenChanged = { opened ->
                                            if (selectedIds.isEmpty()) {
                                                openRecordKey = if (opened) record.id else null
                                            }
                                        },
                                        onClick = {
                                            openRecordKey = null
                                            if (selectedIds.isEmpty()) onEdit(record)
                                            else onToggleSelect(record.id)
                                        },
                                        onAmountClick = {
                                            openRecordKey = null
                                            if (selectedIds.isEmpty()) onAmountClick(record)
                                            else onToggleSelect(record.id)
                                        },
                                        onLongClick = {
                                            openRecordKey = null
                                            onToggleSelect(record.id)
                                        },
                                        onNoteClick = {
                                            openRecordKey = null
                                            if (selectedIds.isEmpty()) noteEditing = record
                                        },
                                        onDelete = {
                                            openRecordKey = null
                                            onDeleteRecord(record)
                                        },
                                        selectionMode = selectedIds.isNotEmpty(),
                                        selected = record.id in selectedIds
                                    )
                                }
                            }
                        }
                    }
                } else {
                    item(key = "amount-list") {
                        SoftCard(
                            modifier = Modifier.padding(horizontal = 18.dp),
                            contentPadding = PaddingValues(vertical = 4.dp)
                        ) {
                            sortedRecords.forEachIndexed { index, record ->
                                if (index > 0) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(start = 70.dp, end = 18.dp),
                                        thickness = 0.6.dp,
                                        color = palette.line
                                    )
                                }
                                key(record.id) {
                                    HomeRecordRow(
                                        record = record,
                                        category = categories[record.categoryId],
                                        isOpen = selectedIds.isEmpty() && openRecordKey == record.id,
                                        onOpenChanged = { opened ->
                                            if (selectedIds.isEmpty()) {
                                                openRecordKey = if (opened) record.id else null
                                            }
                                        },
                                        onClick = {
                                            openRecordKey = null
                                            if (selectedIds.isEmpty()) onEdit(record)
                                            else onToggleSelect(record.id)
                                        },
                                        onAmountClick = {
                                            openRecordKey = null
                                            if (selectedIds.isEmpty()) onAmountClick(record)
                                            else onToggleSelect(record.id)
                                        },
                                        onLongClick = {
                                            openRecordKey = null
                                            onToggleSelect(record.id)
                                        },
                                        onNoteClick = {
                                            openRecordKey = null
                                            if (selectedIds.isEmpty()) noteEditing = record
                                        },
                                        onDelete = {
                                            openRecordKey = null
                                            onDeleteRecord(record)
                                        },
                                        selectionMode = selectedIds.isNotEmpty(),
                                        selected = record.id in selectedIds,
                                        showDate = true
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "footer") {
                    Text(
                        text = "本月共 ${monthRecords.size} 笔记录",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.muted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                    )
                }
            }
        }
        }
    }

    if (showMonthPicker) {
        MonthPickerDialog(
            selected = month,
            onDismiss = { showMonthPicker = false },
            onSelect = { onMonthChange(it) }
        )
    }

    noteEditing?.let { record ->
        val context = LocalContext.current
        val suggestions = remember(record.categoryId, state.records) {
            val hidden = NoteTagPrefs.hidden(context, record.categoryId)
            state.records.asSequence()
                .filter { it.categoryId == record.categoryId && it.note.isNotBlank() }
                .map { it.note.trim() }
                .filter { it !in hidden }
                .groupingBy { it }
                .eachCount()
                .entries
                .sortedWith(
                    compareByDescending<Map.Entry<String, Int>> { it.value }
                        .thenByDescending { it.key }
                )
                .take(10)
                .map { it.key }
                .toList()
        }
        NoteEditorDialog(
            initialNote = record.note,
            placeholder = categories[record.categoryId]?.name ?: "备注",
            suggestions = suggestions,
            onSave = { newNote ->
                val trimmed = newNote.trim()
                if (trimmed != record.note) onUpdateRecord(record.copy(note = trimmed))
            },
            onDismiss = { noteEditing = null }
        )
    }
}

@Composable
private fun SortChips(selected: RecordSort, onSelect: (RecordSort) -> Unit) {
    val palette = AppTheme.colors
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFFF1F3F6))
            .padding(2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RecordSort.entries.forEach { option ->
            val active = option == selected
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (active) Color.White else Color.Transparent)
                    .clickable { onSelect(option) }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    option.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (active) palette.brand else palette.muted,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                )
            }
        }
    }
}

@Composable
private fun HomeRecordRow(
    record: LedgerRecord,
    category: Category?,
    isOpen: Boolean,
    onOpenChanged: (Boolean) -> Unit,
    onClick: () -> Unit,
    onAmountClick: () -> Unit,
    onLongClick: () -> Unit,
    onNoteClick: (() -> Unit)? = null,
    onDelete: () -> Unit,
    selectionMode: Boolean = false,
    selected: Boolean = false,
    showDate: Boolean = false
) {
    if (selectionMode) {
        RecordRow(
            record = record,
            category = category,
            onClick = onClick,
            onAmountClick = onAmountClick,
            onLongClick = onLongClick,
            showDate = showDate,
            selected = selected
        )
        return
    }
    SwipeToDeleteRow(
        onDelete = onDelete,
        stateKey = record.id,
        controlledOpen = isOpen,
        onOpenChanged = onOpenChanged
    ) {
        RecordRow(
            record = record,
            category = category,
            onClick = onClick,
            onAmountClick = onAmountClick,
            onLongClick = onLongClick,
            onNoteClick = onNoteClick,
            showDate = showDate,
            selected = selected
        )
    }
}

@Composable
private fun HomeHeader(
    modifier: Modifier = Modifier,
    month: YearMonth,
    summary: com.esing.jizhang.util.Summary,
    isCurrentMonth: Boolean,
    recordCount: Int,
    onMonthChange: (YearMonth) -> Unit,
    onOpenMonthPicker: () -> Unit,
    onSearch: () -> Unit,
    showBackToMonthly: Boolean,
    onBackToMonthly: () -> Unit
) {
    val palette = AppTheme.colors
    val shape = RoundedCornerShape(bottomStart = palette.heroRadius, bottomEnd = palette.heroRadius)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0f to palette.gradientStart,
                        0.45f to palette.gradientStart,
                        1f to palette.gradientEnd
                    )
                )
            )
    ) {
        HeroBackdrop(palette.heroPattern, Modifier.matchParentSize())

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 22.dp, end = 22.dp, top = 14.dp, bottom = 24.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (showBackToMonthly) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.16f))
                            .clickable(onClick = onBackToMonthly),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "返回月账单",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(Modifier.size(10.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        "轻记账",
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        fontSize = 22.sp
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        "把每一笔都记清楚",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.76f),
                        fontSize = 11.sp
                    )
                }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                        .clickable(onClick = onSearch),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Filled.Search,
                        contentDescription = "搜索",
                        tint = Color.White,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }

            Spacer(Modifier.height(22.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenMonthPicker)
                        .padding(horizontal = 5.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = monthTitle(month),
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White
                    )
                    Spacer(Modifier.size(2.dp))
                    Icon(
                        Icons.Filled.KeyboardArrowDown,
                        contentDescription = "快速选择月份",
                        tint = Color.White.copy(alpha = 0.7f),
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(Modifier.weight(1f))
                if (isCurrentMonth) {
                    Text(
                        "$recordCount 笔",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.72f)
                    )
                } else {
                    Surface(
                        color = Color.White.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.clickable { onMonthChange(YearMonth.now()) }
                    ) {
                        Text(
                            "回到本月",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Text(
                "本月支出",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.72f),
                fontSize = 12.sp
            )
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    "¥",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.padding(bottom = 6.dp)
                )
                Spacer(Modifier.size(3.dp))
                Text(
                    formatAmount(summary.expense),
                    color = Color.White,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp
                )
            }

            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HeaderStat(
                    label = "本月收入",
                    amount = summary.income,
                    modifier = Modifier.weight(1f)
                )
                HeaderStat(
                    label = "本月结余",
                    amount = summary.balance,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun HeaderStat(label: String, amount: Double, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(15.dp),
        color = Color.White.copy(alpha = 0.14f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    label,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.68f)
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    (if (amount < 0) "-¥" else "¥") + formatAmount(amount),
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
