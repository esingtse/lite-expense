package com.esing.jizhang.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.esing.jizhang.data.Category
import com.esing.jizhang.data.Defaults
import com.esing.jizhang.data.LedgerRecord
import com.esing.jizhang.data.TxType
import com.esing.jizhang.ui.theme.AppTheme
import com.esing.jizhang.util.FuzzySearch
import com.esing.jizhang.util.formatAmount
import com.esing.jizhang.util.timeOf
import java.time.LocalDate

@Composable
fun SoftCard(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = AppTheme.colors
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(palette.cardRadius),
        color = palette.card,
        shadowElevation = palette.cardElevation
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

@Composable
fun <T> SegmentedControl(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: (T) -> String,
    modifier: Modifier = Modifier,
    selectedColor: ((T) -> Color)? = null
) {
    val palette = AppTheme.colors
    val colorOf = selectedColor ?: { palette.brand }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFFF1F3F6))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        options.forEach { option ->
            val active = option == selected
            val textColor by animateColorAsState(
                targetValue = if (active) colorOf(option) else palette.muted,
                label = "segmentedText"
            )
            val background by animateColorAsState(
                targetValue = if (active) Color.White else Color.Transparent,
                label = "segmentedBg"
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(36.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(background)
                    .clickable { onSelect(option) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label(option),
                    style = MaterialTheme.typography.labelLarge,
                    color = textColor,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                )
            }
        }
    }
}

@Composable
fun AppTopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val palette = AppTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "返回",
                    tint = palette.ink
                )
            }
        } else {
            Spacer(Modifier.size(8.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = palette.ink)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = palette.muted)
            }
        }
        actions()
    }
}

@Composable
fun IconCircleButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    tint: Color = AppTheme.colors.ink,
    background: Color = Color.Transparent,
    size: Dp = 40.dp
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(background)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(22.dp))
    }
}

@Composable
fun CategoryAvatar(
    emoji: String,
    size: Dp = 42.dp,
    background: Color = AppTheme.colors.brandSoft,
    selected: Boolean = false
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(size * AppTheme.colors.avatarRatio))
            .background(if (selected) AppTheme.colors.brand else background),
        contentAlignment = Alignment.Center
    ) {
        Text(emoji, fontSize = (size.value * 0.46f).sp)
    }
}

@Composable
fun SectionHeader(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = AppTheme.colors.ink,
            modifier = Modifier.weight(1f)
        )
        if (actionLabel != null && onAction != null) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelLarge,
                color = AppTheme.colors.brand,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
fun EmptyState(
    emoji: String,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp, vertical = 42.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(76.dp)
                .clip(CircleShape)
                .background(AppTheme.colors.brandSoft),
            contentAlignment = Alignment.Center
        ) {
            Text(emoji, fontSize = 34.sp)
        }
        Spacer(Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, color = AppTheme.colors.ink)
        Spacer(Modifier.height(6.dp))
        Text(
            subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = AppTheme.colors.muted,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(18.dp))
            Button(
                onClick = onAction,
                shape = RoundedCornerShape(AppTheme.colors.buttonRadius),
                colors = ButtonDefaults.buttonColors(containerColor = AppTheme.colors.brand)
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(6.dp))
                Text(actionLabel)
            }
        }
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String = "确定",
    danger: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            TextButton(onClick = {
                onConfirm()
                onDismiss()
            }) {
                Text(
                    confirmLabel,
                    color = if (danger) AppTheme.colors.expense else AppTheme.colors.brand,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", color = AppTheme.colors.muted)
            }
        },
        containerColor = Color.White
    )
}

@Composable
fun CategoryEditorDialog(
    type: TxType,
    onDismiss: () -> Unit,
    onConfirm: (name: String, emoji: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var emoji by remember { mutableStateOf("🍜") }
    val palette = AppTheme.colors

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("添加${type.label}分类") },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 8) name = it },
                    label = { Text("分类名称") },
                    placeholder = { Text("例如：宠物、咖啡") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(14.dp))
                Text("选择图标", style = MaterialTheme.typography.labelMedium, color = palette.muted)
                Spacer(Modifier.height(8.dp))
                LazyVerticalGrid(
                    columns = GridCells.Fixed(7),
                    modifier = Modifier.height(158.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(Defaults.emojis) { item ->
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (item == emoji) palette.brandSoft else Color.Transparent)
                                .border(
                                    width = if (item == emoji) 1.5.dp else 0.dp,
                                    color = if (item == emoji) palette.brand else Color.Transparent,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable { emoji = item },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(item, fontSize = 20.sp)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(name, emoji) },
                enabled = name.isNotBlank()
            ) {
                Text("添加", color = if (name.isNotBlank()) palette.brand else palette.muted)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消", color = palette.muted) }
        },
        containerColor = Color.White
    )
}

@Composable
fun EmojiPickerDialog(
    title: String,
    current: String,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit
) {
    var selected by remember { mutableStateOf(current) }
    val palette = AppTheme.colors

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            LazyVerticalGrid(
                columns = GridCells.Fixed(7),
                modifier = Modifier.height(158.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(Defaults.emojis) { item ->
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (item == selected) palette.brandSoft else Color.Transparent)
                            .border(
                                width = if (item == selected) 1.5.dp else 0.dp,
                                color = if (item == selected) palette.brand else Color.Transparent,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable { selected = item },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(item, fontSize = 20.sp)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSelect(selected)
                onDismiss()
            }) {
                Text("保存", color = palette.brand)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消", color = palette.muted) }
        },
        containerColor = Color.White
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RecordRow(
    record: LedgerRecord,
    category: Category?,
    onClick: () -> Unit,
    onAmountClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    onNoteClick: (() -> Unit)? = null,
    showDate: Boolean = false,
    highlight: String = "",
    selected: Boolean = false
) {
    val palette = AppTheme.colors
    val title = record.note.ifBlank { category?.name ?: "未分类" }
    val time = timeOf(record.createdAt)
    val subtitleParts = buildList {
        if (showDate) {
            add("${record.date.monthValue}月${record.date.dayOfMonth}日")
        }
        add(time)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (selected) palette.brandSoft else Color.Transparent)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CategoryAvatar(category?.emoji ?: "🧾")
        Spacer(Modifier.size(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = highlightText(title, highlight, palette.brand),
                style = MaterialTheme.typography.titleSmall,
                color = palette.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = if (onNoteClick != null) {
                    Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onNoteClick)
                        .padding(vertical = 2.dp)
                } else {
                    Modifier
                }
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = subtitleParts.joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = palette.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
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
                    onClick = { onAmountClick?.invoke() ?: onClick() },
                    onLongClick = onLongClick
                )
                .padding(horizontal = 2.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun highlightText(text: String, query: String, color: Color): androidx.compose.ui.text.AnnotatedString {    if (query.isBlank()) return buildAnnotatedString { append(text) }
    val ranges = FuzzySearch.highlightRanges(text, query)
    if (ranges.isEmpty()) return buildAnnotatedString { append(text) }
    return buildAnnotatedString {
        var index = 0
        ranges.sortedBy { it.first }.forEach { range ->
            if (range.first > index) append(text.substring(index, range.first))
            val start = range.first.coerceAtLeast(index)
            val end = (range.last + 1).coerceAtMost(text.length)
            if (end > start) {
                withStyle(SpanStyle(color = color, fontWeight = FontWeight.SemiBold)) {
                    append(text.substring(start, end))
                }
            }
            index = end
        }
        if (index < text.length) append(text.substring(index))
    }
}

@Composable
fun DayHeader(date: LocalDate, income: Double, expense: Double) {
    val palette = AppTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = com.esing.jizhang.util.dateWithWeekday(date),
            style = MaterialTheme.typography.labelLarge,
            color = palette.muted,
            fontWeight = FontWeight.Medium
        )
        Spacer(Modifier.weight(1f))
        if (expense > 0) {
            Text(
                "支出 ¥${formatAmount(expense)}",
                style = MaterialTheme.typography.labelSmall,
                color = palette.muted
            )
        }
        if (income > 0) {
            if (expense > 0) Text("  ·  ", style = MaterialTheme.typography.labelSmall, color = palette.muted)
            Text(
                "收入 ¥${formatAmount(income)}",
                style = MaterialTheme.typography.labelSmall,
                color = palette.muted
            )
        }
    }
}

@Composable
fun AddTile(onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFFF4F6F9)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Filled.Add,
                contentDescription = "添加分类",
                tint = AppTheme.colors.muted,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.height(5.dp))
        Text("添加", style = MaterialTheme.typography.labelSmall, color = AppTheme.colors.muted)
    }
}

@Composable
fun SheetCloseButton(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(Color(0xFFF2F4F7))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(Icons.Filled.Close, contentDescription = "关闭", tint = AppTheme.colors.ink, modifier = Modifier.size(19.dp))
    }
}

@Composable
fun NoteEditorDialog(
    initialNote: String,
    placeholder: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
    suggestions: List<String> = emptyList()
) {
    var text by remember(initialNote) { mutableStateOf("") }
    // 用户主动清空原备注时才真正保存空值，否则无操作按原备注保存
    var clearedOriginal by remember(initialNote) { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val backgroundNote = initialNote.ifBlank { placeholder }

    fun submit() {
        val result = when {
            text.isNotEmpty() -> text
            clearedOriginal -> ""
            else -> initialNote
        }
        onSave(result)
        onDismiss()
    }

    BackHandler(onBack = { submit() })
    // 用页面内浮层而不是 Dialog 窗口，才能复用主窗口准确的 IME inset，贴紧键盘上方
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.32f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { submit() }
            .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
            .padding(horizontal = 22.dp, vertical = 12.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color.White,
                shadowElevation = 8.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
            ) {
                Column(Modifier.padding(20.dp)) {
                    val keyboard = LocalSoftwareKeyboardController.current
                    LaunchedEffect(Unit) {
                        focusRequester.requestFocus()
                        keyboard?.show()
                    }
                    Text(
                        "修改备注",
                        style = MaterialTheme.typography.titleMedium,
                        color = AppTheme.colors.ink
                    )
                    Spacer(Modifier.height(14.dp))
                    OutlinedTextField(
                        value = text,
                        onValueChange = { if (it.length <= 60) text = it },
                        singleLine = true,
                        placeholder = {
                            Text(
                                if (clearedOriginal) placeholder else backgroundNote,
                                color = AppTheme.colors.muted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        trailingIcon = when {
                            text.isNotEmpty() -> {
                                {
                                    IconButton(onClick = { text = "" }) {
                                        Icon(
                                            Icons.Filled.Close,
                                            contentDescription = "清空输入",
                                            tint = AppTheme.colors.muted,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                            !clearedOriginal && initialNote.isNotBlank() -> {
                                {
                                    IconButton(onClick = { clearedOriginal = true }) {
                                        Icon(
                                            Icons.Filled.Close,
                                            contentDescription = "清空原备注",
                                            tint = AppTheme.colors.muted,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                            else -> null
                        },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { submit() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                    )
                    Spacer(Modifier.height(10.dp))
                    if (suggestions.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            suggestions.forEach { tag ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(AppTheme.colors.brandSoft)
                                        .clickable {
                                            text = tag
                                            clearedOriginal = false
                                        }
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        tag,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = AppTheme.colors.brandDeep,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                    }
                    Text(
                        "点击输入框外任意位置保存",
                        style = MaterialTheme.typography.labelSmall,
                        color = AppTheme.colors.muted
                    )
                }
            }
    }
}
