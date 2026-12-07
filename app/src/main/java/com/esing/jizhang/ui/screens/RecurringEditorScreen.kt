package com.esing.jizhang.ui.screens

import android.app.DatePickerDialog
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.esing.jizhang.data.Category
import com.esing.jizhang.data.Frequency
import com.esing.jizhang.data.RecurringRule
import com.esing.jizhang.data.TxType
import com.esing.jizhang.ui.components.AppTopBar
import com.esing.jizhang.ui.components.CalculatorPad
import com.esing.jizhang.ui.components.SegmentedControl
import com.esing.jizhang.ui.components.SoftCard
import com.esing.jizhang.ui.theme.AppTheme
import com.esing.jizhang.util.Calculator
import com.esing.jizhang.util.editableAmount
import com.esing.jizhang.util.formatAmount
import com.esing.jizhang.util.fullDateTitle
import com.esing.jizhang.util.roundMoney
import java.time.LocalDate
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecurringEditorScreen(
    categories: List<Category>,
    initial: RecurringRule?,
    onBack: () -> Unit,
    onSave: (RecurringRule) -> Unit
) {
    val palette = AppTheme.colors
    val context = LocalContext.current
    val today = remember { LocalDate.now() }
    var type by remember { mutableStateOf(initial?.type ?: TxType.EXPENSE) }
    var amountText by remember {
        mutableStateOf(initial?.amount?.let { formatAmountForInput(it) } ?: "")
    }
    var categoryId by remember {
        mutableStateOf(
            initial?.categoryId
                ?: categories.firstOrNull { it.type == (initial?.type ?: TxType.EXPENSE) }?.id
                ?: ""
        )
    }
    var note by remember { mutableStateOf(initial?.note ?: "") }
    var frequency by remember { mutableStateOf(initial?.frequency ?: Frequency.MONTHLY) }
    var monthlyDay by remember { mutableIntStateOf(initial?.monthlyDay ?: minOf(today.dayOfMonth, 28)) }
    var weeklyDay by remember { mutableIntStateOf(initial?.weeklyDay ?: today.dayOfWeek.value) }
    var startDate by remember { mutableStateOf(initial?.startDate ?: today) }
    var error by remember { mutableStateOf<String?>(null) }
    var showAmountPad by remember { mutableStateOf(false) }
    var pageSwipeX by remember { mutableFloatStateOf(0f) }
    val pageSwipeThreshold = with(LocalDensity.current) { 48.dp.toPx() }

    BackHandler(onBack = onBack)

    val visibleCategories = remember(categories, type) { categories.filter { it.type == type } }
    val selectedCategory = visibleCategories.firstOrNull { it.id == categoryId }

    fun changeType(next: TxType) {
        type = next
        if (categories.firstOrNull { it.id == categoryId }?.type != next) {
            categoryId = categories.firstOrNull { it.type == next }?.id ?: ""
        }
        error = null
    }

    fun buildRule(): RecurringRule? {
        val amount = amountText.trim().toDoubleOrNull()
        if (amount == null || amount <= 0) {
            error = "请输入大于 0 的金额"
            return null
        }
        if (categoryId.isBlank()) {
            error = "请选择一个分类"
            return null
        }
        return RecurringRule(
            id = initial?.id ?: "rule-" + UUID.randomUUID().toString().take(10),
            type = type,
            amount = roundMoney(amount),
            categoryId = categoryId,
            note = note.trim().ifBlank { selectedCategory?.name ?: "定时记账" },
            frequency = frequency,
            monthlyDay = monthlyDay.coerceIn(1, 31),
            weeklyDay = weeklyDay.coerceIn(1, 7),
            startDate = startDate,
            enabled = initial?.enabled ?: true,
            lastGenerated = initial?.lastGenerated
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .statusBarsPadding()
            .imePadding()
            .pointerInput(type) {
                detectHorizontalDragGestures(
                    onDragStart = { pageSwipeX = 0f },
                    onHorizontalDrag = { change, amount ->
                        change.consume()
                        pageSwipeX += amount
                    },
                    onDragEnd = {
                        if (pageSwipeX <= -pageSwipeThreshold) {
                            changeType(TxType.INCOME)
                        } else if (pageSwipeX >= pageSwipeThreshold) {
                            changeType(TxType.EXPENSE)
                        }
                        pageSwipeX = 0f
                    },
                    onDragCancel = { pageSwipeX = 0f }
                )
            }
    ) {
        AppTopBar(
            title = if (initial == null) "新建定时记账" else "编辑定时记账",
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = palette.brandSoft,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = palette.brand,
                        modifier = Modifier.size(42.dp)
                    ) {
                        Icon(
                            Icons.Filled.Repeat,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            "固定账单自动记",
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.brandDeep
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "适合房租、订阅、工资等周期性收支，到期自动补记",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.brandDeep.copy(alpha = 0.72f)
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Text("类型", style = MaterialTheme.typography.labelMedium, color = palette.muted)
            Spacer(Modifier.height(7.dp))
            SwipeTypeSelector(selected = type, onSelect = ::changeType)

            Spacer(Modifier.height(16.dp))
            Text("金额", style = MaterialTheme.typography.labelMedium, color = palette.muted)
            Spacer(Modifier.height(7.dp))
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .clickable { showAmountPad = true },
                shape = RoundedCornerShape(14.dp),
                color = Color.White,
                border = BorderStroke(1.dp, Color(0xFFE7EBF0))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("¥", color = palette.muted, fontSize = 18.sp)
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = amountText.toDoubleOrNull()?.let { formatAmount(it) } ?: "0.00",
                        color = palette.ink,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    Text("数字键盘", style = MaterialTheme.typography.labelSmall, color = palette.brand)
                }
            }

            Spacer(Modifier.height(16.dp))
            Text("分类", style = MaterialTheme.typography.labelMedium, color = palette.muted)
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                visibleCategories.forEach { category ->
                    val selected = category.id == categoryId
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (selected) palette.brandSoft else Color.White)
                            .border(
                                width = if (selected) 1.4.dp else 1.dp,
                                color = if (selected) palette.brand else Color(0xFFEDF0F4),
                                shape = RoundedCornerShape(20.dp)
                            )
                            .clickable {
                                categoryId = category.id
                                error = null
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(category.emoji, fontSize = 14.sp)
                        Spacer(Modifier.width(5.dp))
                        Text(
                            category.name,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) palette.brandDeep else palette.ink
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = note,
                onValueChange = { if (it.length <= 40) note = it },
                label = { Text("备注") },
                placeholder = { Text("例如：每月房租") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(16.dp))
            Text("重复频率", style = MaterialTheme.typography.labelMedium, color = palette.muted)
            Spacer(Modifier.height(7.dp))
            SegmentedControl(
                options = listOf(Frequency.DAILY, Frequency.WEEKLY, Frequency.MONTHLY),
                selected = frequency,
                onSelect = { frequency = it },
                label = { it.label }
            )

            Spacer(Modifier.height(12.dp))
            when (frequency) {
                Frequency.MONTHLY -> {
                    DropdownField(
                        label = "每月几号",
                        valueText = "$monthlyDay 日",
                        options = (1..31).toList(),
                        optionLabel = { "$it 日" },
                        selected = monthlyDay,
                        onSelect = { monthlyDay = it }
                    )
                    Spacer(Modifier.height(7.dp))
                    Text(
                        "若当月没有 $monthlyDay 日，将自动记在当月最后一天",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.muted
                    )
                }
                Frequency.WEEKLY -> {
                    DropdownField(
                        label = "每周几",
                        valueText = weekdayName(weeklyDay),
                        options = (1..7).toList(),
                        optionLabel = { weekdayName(it) },
                        selected = weeklyDay,
                        onSelect = { weeklyDay = it }
                    )
                }
                Frequency.DAILY -> {
                    SoftCard(contentPadding = androidx.compose.foundation.layout.PaddingValues(14.dp)) {
                        Text(
                            "每天自动记一笔，适合早餐、通勤等固定小额支出",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.muted
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Text("开始日期", style = MaterialTheme.typography.labelMedium, color = palette.muted)
            Spacer(Modifier.height(7.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White)
                    .clickable {
                        DatePickerDialog(
                            context,
                            { _, year, month, day ->
                                startDate = LocalDate.of(year, month + 1, day)
                            },
                            startDate.year,
                            startDate.monthValue - 1,
                            startDate.dayOfMonth
                        ).show()
                    }
            ) {
                Text(
                    text = fullDateTitle(startDate),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.ink,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.Center)
                        .padding(horizontal = 56.dp)
                )
                Icon(
                    Icons.Filled.CalendarMonth,
                    contentDescription = null,
                    tint = palette.muted,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 14.dp)
                        .size(19.dp)
                )
                Text(
                    "修改",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.brand,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 14.dp)
                )
            }

            Spacer(Modifier.height(10.dp))
            Text(
                "保存后会补记从开始日期到今天已到期的账目；之后 App 打开或后台检查时会自动记账。",
                style = MaterialTheme.typography.labelSmall,
                color = palette.muted
            )

            if (error != null) {
                Spacer(Modifier.height(10.dp))
                Text(error!!, style = MaterialTheme.typography.bodySmall, color = palette.expense)
            }

            Spacer(Modifier.height(24.dp))
        }

        Button(
            onClick = {
                val rule = buildRule() ?: return@Button
                onSave(rule)
                onBack()
            },
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 12.dp)
                .height(52.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = palette.brand)
        ) {
            Text(
                if (initial == null) "保存定时记账" else "保存修改",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }

    if (showAmountPad) {
        RecurringAmountDialog(
            initial = amountText,
            onDismiss = { showAmountPad = false },
            onConfirm = {
                amountText = it
                error = null
            }
        )
    }
}

@Composable
private fun RecurringAmountDialog(
    initial: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val palette = AppTheme.colors
    var expression by remember {
        mutableStateOf(initial.toDoubleOrNull()?.let { formatAmountForInput(it) } ?: "")
    }
    var justEvaluated by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    val preview = Calculator.evaluate(Calculator.trimTrailingOperators(expression))
    val hasOperator = expression.any { it in "+-*/×÷" }

    fun appendDigit(digit: String) {
        if (justEvaluated) {
            expression = ""
            justEvaluated = false
        }
        if (expression.length >= 28) return
        val current = expression.split(Regex("[+\\-*/]")).lastOrNull() ?: ""
        val integerPart = current.substringBefore('.')
        if (current.contains('.')) {
            if (current.substringAfter('.').length >= 2) return
        } else if (integerPart.length >= 8 && digit != "0") {
            return
        }
        expression = if (current == "0") expression.dropLast(1) + digit else expression + digit
        error = null
    }

    fun appendDot() {
        if (justEvaluated) {
            expression = ""
            justEvaluated = false
        }
        val current = expression.split(Regex("[+\\-*/]")).lastOrNull() ?: ""
        if (current.contains('.')) return
        expression += if (current.isEmpty()) "0." else "."
        error = null
    }

    fun appendOperator(operator: String) {
        if (expression.isBlank()) return
        if (justEvaluated) justEvaluated = false
        val trimmed = expression.trimEnd('.')
        expression = if (trimmed.last() in "+-*/×÷") {
            trimmed.dropLast(1) + operator
        } else {
            trimmed + operator
        }
        error = null
    }

    fun evaluateNow() {
        val value = Calculator.evaluate(Calculator.trimTrailingOperators(expression))
        if (value != null && value > 0) {
            expression = editableAmount(value)
            justEvaluated = true
            error = null
        } else {
            error = "请输入有效的金额"
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 380.dp),
                shape = RoundedCornerShape(26.dp),
                color = Color.White,
                shadowElevation = 24.dp
            ) {
                Column(Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "输入金额",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.ink,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFFF2F4F7))
                                .clickable(onClick = onDismiss),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = "关闭",
                                tint = palette.muted,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            "¥",
                            color = palette.ink.copy(alpha = 0.55f),
                            fontSize = 20.sp,
                            modifier = Modifier.padding(end = 5.dp, bottom = 6.dp)
                        )
                        Text(
                            text = expression.ifEmpty { "0" },
                            color = palette.ink,
                            fontSize = 36.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.5).sp,
                            maxLines = 1,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (hasOperator && preview != null) "= ¥${formatAmount(preview)}" else "支持加减乘除",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.muted,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }

                    if (error != null) {
                        Text(
                            error ?: "",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.expense,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    CalculatorPad(
                        onKey = { key ->
                            when (key) {
                                "⌫" -> {
                                    expression = expression.dropLast(1)
                                    justEvaluated = false
                                    error = null
                                }
                                "C" -> {
                                    expression = ""
                                    justEvaluated = false
                                    error = null
                                }
                                "=" -> evaluateNow()
                                "+", "-" -> appendOperator(key)
                                "." -> appendDot()
                                else -> appendDigit(key)
                            }
                        }
                    )

                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            val value = Calculator.evaluate(Calculator.trimTrailingOperators(expression))
                            if (value == null || value <= 0) {
                                error = "请输入大于 0 的金额"
                            } else {
                                onConfirm(editableAmount(value))
                                onDismiss()
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.brand)
                    ) {
                        Text("确定", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun SwipeTypeSelector(
    selected: TxType,
    onSelect: (TxType) -> Unit
) {
    val palette = AppTheme.colors

    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFFF1F3F6))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            TypeOption(
                label = "支出",
                active = selected == TxType.EXPENSE,
                activeColor = palette.expense,
                modifier = Modifier.weight(1f)
            ) { onSelect(TxType.EXPENSE) }
            TypeOption(
                label = "收入",
                active = selected == TxType.INCOME,
                activeColor = palette.income,
                modifier = Modifier.weight(1f)
            ) { onSelect(TxType.INCOME) }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "← 左右滑动切换 →",
            style = MaterialTheme.typography.labelSmall,
            color = palette.muted,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun TypeOption(
    label: String,
    active: Boolean,
    activeColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val palette = AppTheme.colors
    Box(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (active) Color.White else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            style = MaterialTheme.typography.titleSmall,
            color = if (active) activeColor else palette.muted,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
            fontSize = 15.sp
        )
    }
}

@Composable
private fun <T> DropdownField(
    label: String,
    valueText: String,
    options: List<T>,
    optionLabel: (T) -> String,
    selected: T,
    onSelect: (T) -> Unit
) {
    val palette = AppTheme.colors
    var expanded by remember { mutableStateOf(false) }
    val menuScroll = rememberScrollState()

    Box(Modifier.fillMaxWidth()) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = true },
            shape = RoundedCornerShape(14.dp),
            color = Color.White,
            border = BorderStroke(1.dp, Color(0xFFE7EBF0))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 11.dp)
            ) {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.muted,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        valueText,
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.ink,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                }
                Icon(
                    Icons.Filled.KeyboardArrowDown,
                    contentDescription = "展开选项",
                    tint = palette.brand,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .size(20.dp)
                )
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .width(190.dp)
        ) {
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier.width(190.dp),
                shape = RoundedCornerShape(14.dp),
                containerColor = Color.White,
                tonalElevation = 0.dp,
                shadowElevation = 8.dp
            ) {
                Column(
                    modifier = Modifier
                        .heightIn(max = 320.dp)
                        .verticalScroll(menuScroll)
                        .padding(vertical = 4.dp)
                ) {
                    options.forEach { option ->
                        val active = option == selected
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelect(option)
                                    expanded = false
                                }
                                .background(if (active) palette.brandSoft else Color.Transparent)
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                optionLabel(option),
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (active) palette.brandDeep else palette.ink,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (active) {
                                Icon(
                                    Icons.Filled.Check,
                                    contentDescription = null,
                                    tint = palette.brand,
                                    modifier = Modifier
                                        .align(Alignment.CenterEnd)
                                        .size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun weekdayName(value: Int): String {
    val names = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
    return names[value.coerceIn(1, 7) - 1]
}

private fun formatAmountForInput(amount: Double): String {
    val rounded = roundMoney(amount)
    return if (rounded % 1.0 == 0.0) rounded.toLong().toString()
    else java.math.BigDecimal.valueOf(rounded).stripTrailingZeros().toPlainString()
}
