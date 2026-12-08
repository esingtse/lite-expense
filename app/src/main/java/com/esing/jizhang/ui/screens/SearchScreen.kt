package com.esing.jizhang.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.esing.jizhang.data.LedgerRecord
import com.esing.jizhang.data.LedgerState
import com.esing.jizhang.data.TxType
import com.esing.jizhang.ui.components.CategoryAvatar
import com.esing.jizhang.ui.components.EmptyState
import com.esing.jizhang.ui.components.IconCircleButton
import com.esing.jizhang.ui.components.SwipeToDeleteRow
import com.esing.jizhang.ui.components.highlightText
import com.esing.jizhang.ui.theme.AppTheme
import com.esing.jizhang.util.FuzzySearch
import com.esing.jizhang.util.Stats
import com.esing.jizhang.util.formatAmount
import com.esing.jizhang.util.timeOf

@Composable
fun SearchScreen(
    state: LedgerState,
    onBack: () -> Unit,
    onEdit: (LedgerRecord) -> Unit,
    onDeleteRecord: (LedgerRecord) -> Unit,
    onToggleSelect: (String) -> Unit,
    selectedIds: Set<String> = emptySet(),
    onAmountClick: (LedgerRecord) -> Unit
) {
    val palette = AppTheme.colors
    var query by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val categories = remember(state.categories) { state.categories.associateBy { it.id } }
    val results = remember(state.records, state.categories, query) {
        FuzzySearch.search(state.records, state.categories, query)
    }
    val recent = remember(state.records) { Stats.sorted(state.records).take(8) }
    val displayRecords = if (query.isBlank()) recent else results

    BackHandler(onBack = onBack)
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .statusBarsPadding()
            .imePadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconCircleButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "返回",
                onClick = onBack
            )
            Spacer(Modifier.size(6.dp))
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Filled.Search,
                    contentDescription = null,
                    tint = palette.muted,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(Modifier.size(8.dp))
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = TextStyle(color = palette.ink, fontSize = 15.sp),
                    cursorBrush = Brush.verticalGradient(listOf(palette.brand, palette.brand)),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focusRequester),
                    decorationBox = { inner ->
                        Box {
                            if (query.isEmpty()) {
                                Text(
                                    "搜索备注、分类、金额或日期",
                                    color = palette.muted,
                                    fontSize = 14.sp
                                )
                            }
                            inner()
                        }
                    }
                )
                if (query.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFF2F4F7))
                            .clickable { query = "" },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = "清空",
                            tint = palette.muted,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }

        if (query.isBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("最近记录", style = MaterialTheme.typography.titleSmall, color = palette.ink)
                Spacer(Modifier.weight(1f))
                Text("试试搜索「餐饮」「房租」「12月」", style = MaterialTheme.typography.labelSmall, color = palette.muted)
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("搜索结果", style = MaterialTheme.typography.titleSmall, color = palette.ink)
                Spacer(Modifier.weight(1f))
                Text("共 ${results.size} 条", style = MaterialTheme.typography.labelSmall, color = palette.muted)
            }
        }

        if (query.isNotBlank() && results.isEmpty()) {
            EmptyState(
                emoji = "🔍",
                title = "没有找到相关记录",
                subtitle = "换个关键词试试，支持备注、分类、金额和日期的模糊搜索"
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 2.dp, bottom = 40.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                items(displayRecords, key = { it.id }) { record ->
                    val selectionMode = selectedIds.isNotEmpty()
                    val content: @Composable () -> Unit = {
                        SurfaceRow(
                            record = record,
                            categoryName = categories[record.categoryId]?.name ?: "未分类",
                            emoji = categories[record.categoryId]?.emoji ?: "🧾",
                            query = query,
                            selected = record.id in selectedIds,
                            onClick = {
                                if (selectionMode) onToggleSelect(record.id)
                                else onEdit(record)
                            },
                            onLongClick = { onToggleSelect(record.id) },
                            onAmountClick = {
                                if (selectionMode) onToggleSelect(record.id)
                                else onAmountClick(record)
                            }
                        )
                    }
                    if (selectionMode) {
                        content()
                    } else {
                        SwipeToDeleteRow(
                            onDelete = { onDeleteRecord(record) },
                            shape = RoundedCornerShape(16.dp),
                            stateKey = record.id
                        ) {
                            content()
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SurfaceRow(
    record: LedgerRecord,
    categoryName: String,
    emoji: String,
    query: String,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onAmountClick: () -> Unit
) {
    val palette = AppTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) palette.brandSoft else Color.Transparent)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CategoryAvatar(emoji)
        Spacer(Modifier.size(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = highlightText(categoryName, query, palette.brand),
                style = MaterialTheme.typography.titleSmall,
                color = palette.ink,
                maxLines = 1
            )
            if (record.note.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = highlightText(record.note, query, palette.brand),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.muted,
                    maxLines = 1
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = "${record.date.monthValue}月${record.date.dayOfMonth}日 · ${timeOf(record.createdAt)}",
                style = MaterialTheme.typography.labelSmall,
                color = palette.muted
            )
        }
        Spacer(Modifier.size(10.dp))
        if (selected) {
            Icon(
                Icons.Filled.CheckCircle,
                contentDescription = "已选择",
                tint = palette.brand,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.size(6.dp))
        }
        Text(
            text = (if (record.type == TxType.INCOME) "+" else "-") + "¥" + formatAmount(record.amount),
            style = MaterialTheme.typography.titleSmall,
            color = if (record.type == TxType.INCOME) palette.income else palette.expense,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .combinedClickable(
                    onClick = onAmountClick,
                    onLongClick = onLongClick
                )
                .padding(horizontal = 2.dp, vertical = 4.dp)
        )
    }
}
