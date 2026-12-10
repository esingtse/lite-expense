package com.esing.jizhang.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.esing.jizhang.data.Category
import com.esing.jizhang.data.LedgerRecord
import com.esing.jizhang.data.TxType
import com.esing.jizhang.ui.theme.AppTheme
import com.esing.jizhang.util.Calculator
import com.esing.jizhang.util.editableAmount
import com.esing.jizhang.util.formatAmount
import com.esing.jizhang.util.roundMoney
import com.esing.jizhang.util.timeOf
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/**
 * 点击账单金额后的快速改金额面板。
 * 背景整层压暗，中间保留当前账单信息，底部弹出支持加减的键盘。
 */
@Composable
fun QuickAmountEditor(
    record: LedgerRecord,
    category: Category?,
    onDismiss: () -> Unit,
    onSave: (Double) -> Unit,
    onOpenFullEdit: () -> Unit
) {
    val palette = AppTheme.colors
    var expression by remember { mutableStateOf(editableAmount(record.amount)) }
    var justEvaluated by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    val preview = Calculator.evaluate(Calculator.trimTrailingOperators(expression))
    val hasOperator = expression.any { it in "+-*/×÷" }
    val accent = if (record.type == TxType.INCOME) palette.income else palette.expense
    val cardInteraction = remember { MutableInteractionSource() }

    // 面板高度不超过一屏，用屏高作离场距离，保证完全滑出可视区
    val offscreen = with(LocalDensity.current) { 900.dp.toPx() }
    val offsetY = remember { Animatable(offscreen) }
    val scope = rememberCoroutineScope()
    var closing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        offsetY.animateTo(0f, tween(durationMillis = 280, easing = FastOutSlowInEasing))
    }

    fun closeAnimated(after: () -> Unit) {
        if (closing) return
        closing = true
        scope.launch {
            offsetY.animateTo(offscreen, tween(durationMillis = 220, easing = FastOutSlowInEasing))
            after()
        }
    }

    BackHandler(onBack = { closeAnimated(onDismiss) })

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

    fun save() {
        val value = Calculator.evaluate(Calculator.trimTrailingOperators(expression))
        if (value == null || value <= 0) {
            error = "请输入大于 0 的金额"
            return
        }
        closeAnimated { onSave(roundMoney(value)) }
    }

    Box(Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = 0.48f * ((offscreen - offsetY.value) / offscreen).coerceIn(0f, 1f) }
                .background(Color.Black)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { closeAnimated(onDismiss) }
                )
        )

        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .offset { IntOffset(0, offsetY.value.roundToInt()) }
                .fillMaxWidth()
                .clickable(
                    interactionSource = cardInteraction,
                    indication = null,
                    onClick = {}
                ),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = Color.White,
            shadowElevation = 24.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(38.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color(0xFFE4E8ED))
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "快速修改金额",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.ink,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFFF2F4F7))
                            .clickable { closeAnimated(onDismiss) },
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

                Spacer(Modifier.height(12.dp))

                Surface(
                    color = palette.brandSoft.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CategoryAvatar(category?.emoji ?: "🧾", size = 40.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                (category?.name ?: "未分类") + if (record.note.isNotBlank()) " · ${record.note}" else "",
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.ink,
                                maxLines = 1
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                "${record.date.monthValue}月${record.date.dayOfMonth}日 · ${timeOf(record.createdAt)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.muted
                            )
                        }
                        Text(
                            record.type.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(accent.copy(alpha = 0.08f))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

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
                        if (hasOperator && preview != null) "= ¥${formatAmount(preview)}" else "点击数字直接替换",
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
                    onClick = ::save,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(palette.buttonRadius),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.brand)
                ) {
                    Text(
                        if (preview != null && preview > 0) "保存 · ¥${formatAmount(preview)}" else "保存",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                        .clickable { closeAnimated(onOpenFullEdit) }
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Filled.EditNote,
                        contentDescription = null,
                        tint = palette.brand,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        "编辑分类、备注或日期",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.brand
                    )
                }
            }
        }
    }
}
