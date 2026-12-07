package com.esing.jizhang.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.esing.jizhang.data.TxType
import com.esing.jizhang.ui.theme.AppTheme
import com.esing.jizhang.util.CategoryStat
import com.esing.jizhang.util.formatAmount
import com.esing.jizhang.util.percentText
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.roundToInt

val chartColors = listOf(
    Color(0xFF5B8FF9),
    Color(0xFF36C7A0),
    Color(0xFFF6BD16),
    Color(0xFFE8684A),
    Color(0xFF6DC8EC),
    Color(0xFF9270CA),
    Color(0xFFFF9D4D),
    Color(0xFF269A99),
    Color(0xFFFF99C3),
    Color(0xFF9FBB58),
    Color(0xFF7C93B5),
    Color(0xFFD48F6C)
)

@Composable
fun CategoryDonut(
    stats: List<CategoryStat>,
    total: Double,
    centerLabel: String,
    selectedIndex: Int? = null,
    onSelect: (Int?) -> Unit = {},
    onInteractionChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = AppTheme.colors
    val totalAmount = stats.sumOf { it.amount }
    val selected = selectedIndex?.let { stats.getOrNull(it) }
    val density = LocalDensity.current
    val latestSelected by rememberUpdatedState(selectedIndex)
    val latestOnSelect by rememberUpdatedState(onSelect)
    val latestOnInteraction by rememberUpdatedState(onInteractionChanged)

    fun hitIndexAt(tap: Offset, boxSize: IntSize): Int? {
        if (totalAmount <= 0) return null
        val outer = with(density) { 95.dp.toPx() }
        val inner = outer - with(density) { 27.dp.toPx() } - with(density) { 2.dp.toPx() }
        val center = Offset(boxSize.width / 2f, boxSize.height / 2f)
        val dx = tap.x - center.x
        val dy = tap.y - center.y
        val distance = hypot(dx, dy)
        if (distance < inner - with(density) { 4.dp.toPx() }) return null
        if (distance > outer + with(density) { 12.dp.toPx() }) return null
        var angle = (atan2(dy.toDouble(), dx.toDouble()) * 180 / PI).toFloat() + 90f
        if (angle < 0f) angle += 360f
        var cumulative = 0f
        stats.forEachIndexed { index, stat ->
            val sweep = (stat.amount / totalAmount * 360f).toFloat()
            if (angle >= cumulative && angle < cumulative + sweep) {
                return index
            }
            cumulative += sweep
        }
        return null
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(222.dp)
            .pointerInput(stats) {
                awaitEachGesture {
                    if (stats.isEmpty() || totalAmount <= 0) return@awaitEachGesture
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    latestOnInteraction(true)
                    try {
                        val initialIndex = hitIndexAt(down.position, size) ?: (latestSelected ?: 0)
                        latestOnSelect(initialIndex)
                        val baseIndex = initialIndex
                        val stepPx = with(density) { 36.dp.toPx() }
                        val startX = down.position.x
                        val startY = down.position.y
                        var lastSteps = 0
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            val dx = change.position.x - startX
                            val dy = change.position.y - startY
                            if (abs(dx) >= abs(dy)) {
                                val steps = floor(dx / stepPx).toInt()
                                if (steps != lastSteps) {
                                    val target = ((baseIndex - steps) % stats.size + stats.size) % stats.size
                                    latestOnSelect(target)
                                    lastSteps = steps
                                }
                            }
                            change.consume()
                        }
                    } finally {
                        latestOnInteraction(false)
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        if (stats.isEmpty() || totalAmount <= 0) {
            Canvas(Modifier.size(180.dp)) {
                drawCircle(
                    color = palette.line,
                    style = Stroke(width = 26.dp.toPx())
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(centerLabel, style = MaterialTheme.typography.bodySmall, color = palette.muted)
                Spacer(Modifier.height(4.dp))
                Text("暂无数据", style = MaterialTheme.typography.titleMedium, color = palette.muted)
            }
        } else {
            Canvas(
                modifier = Modifier.size(190.dp)
            ) {
                val stroke = 27.dp.toPx()
                var startAngle = -90f
                stats.forEachIndexed { index, stat ->
                    val sweep = (stat.amount / totalAmount * 360f).toFloat()
                    val gap = if (stats.size > 1) minOf(1.8f, sweep * 0.22f) else 0f
                    val isSelected = selectedIndex == index
                    val color = if (selectedIndex != null && !isSelected) {
                        chartColors[index % chartColors.size].copy(alpha = 0.3f)
                    } else {
                        chartColors[index % chartColors.size]
                    }
                    drawArc(
                        color = color,
                        startAngle = startAngle + gap / 2,
                        sweepAngle = (sweep - gap).coerceAtLeast(0.5f),
                        useCenter = false,
                        topLeft = Offset(stroke / 2, stroke / 2),
                        size = Size(size.width - stroke, size.height - stroke),
                        style = Stroke(
                            width = if (isSelected) stroke + 3.dp.toPx() else stroke,
                            cap = StrokeCap.Butt
                        )
                    )
                    startAngle += sweep
                }
                drawCircle(
                    color = Color.White,
                    radius = (size.minDimension / 2) - stroke - 2.dp.toPx()
                )
            }
            if (selected != null) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "${selected.category.emoji} ${selected.category.name}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.muted,
                        maxLines = 1
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "¥${formatAmount(selected.amount)}",
                        style = MaterialTheme.typography.headlineSmall,
                        color = palette.ink,
                        fontSize = 23.sp,
                        maxLines = 1
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        "占比 ${percentText(selected.amount, totalAmount)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = chartColors[(selectedIndex ?: 0) % chartColors.size],
                        fontWeight = FontWeight.SemiBold
                    )
                }
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(centerLabel, style = MaterialTheme.typography.bodySmall, color = palette.muted)
                    Spacer(Modifier.height(5.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            "¥",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.ink,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                        Text(
                            formatAmount(total),
                            style = MaterialTheme.typography.headlineSmall,
                            color = palette.ink,
                            fontSize = 25.sp
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "共 ${stats.sumOf { it.count }} 笔",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.muted
                    )
                }
            }
        }
    }
}

@Composable
fun CategoryRankingRow(
    rank: Int,
    stat: CategoryStat,
    total: Double,
    onClick: () -> Unit
) {
    val palette = AppTheme.colors
    val color = chartColors[(rank - 1) % chartColors.size]
    val fraction = if (total <= 0) 0f else (stat.amount / total).toFloat().coerceIn(0f, 1f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "${rank}",
            style = MaterialTheme.typography.labelMedium,
            color = if (rank <= 3) color else palette.muted,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.width(18.dp)
        )
        CategoryAvatar(stat.category.emoji, size = 38.dp, background = color.copy(alpha = 0.12f))
        Spacer(Modifier.size(10.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stat.category.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    "¥" + formatAmount(stat.amount),
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.ink,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(Modifier.height(7.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(Color(0xFFF1F3F6))
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(fraction)
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(color)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    percentText(stat.amount, total),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.muted,
                    modifier = Modifier.width(40.dp)
                )
            }
        }
        Spacer(Modifier.width(4.dp))
        Icon(
            Icons.Filled.ChevronRight,
            contentDescription = null,
            tint = Color(0xFFC4CBD4),
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
fun TrendLineChart(
    expenseValues: List<Double>,
    incomeValues: List<Double>,
    activeMonth: Int?,
    onMonthSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = AppTheme.colors
    val maxValue = (expenseValues + incomeValues).maxOrNull() ?: 0.0

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TrendLegend("支出", palette.expense)
            TrendLegend("收入", palette.income)
            Spacer(Modifier.weight(1f))
            Text(
                "按住左右滑动",
                style = MaterialTheme.typography.labelSmall,
                color = palette.muted
            )
        }

        Spacer(Modifier.height(6.dp))

        if (maxValue <= 0) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(168.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("这一年还没有收支记录", color = palette.muted, style = MaterialTheme.typography.bodySmall)
            }
        } else {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(172.dp)
                        .pointerInput(expenseValues, incomeValues) {
                            detectTapGestures { offset ->
                                val left = 8.dp.toPx()
                                val right = size.width - 8.dp.toPx()
                                val step = (right - left) / 11f
                                val index = ((offset.x - left) / step).roundToInt().coerceIn(0, 11)
                                onMonthSelect(index + 1)
                            }
                        }
                        .pointerInput(expenseValues, incomeValues) {
                            detectHorizontalDragGestures(
                                onDragStart = { offset ->
                                    val left = 8.dp.toPx()
                                    val right = size.width - 8.dp.toPx()
                                    val step = (right - left) / 11f
                                    val index = ((offset.x - left) / step).roundToInt().coerceIn(0, 11)
                                    onMonthSelect(index + 1)
                                },
                                onHorizontalDrag = { change, _ ->
                                    change.consume()
                                    val left = 8.dp.toPx()
                                    val right = size.width - 8.dp.toPx()
                                    val step = (right - left) / 11f
                                    val index = ((change.position.x - left) / step).roundToInt().coerceIn(0, 11)
                                    onMonthSelect(index + 1)
                                }
                            )
                        }
                ) {
                    val left = 8.dp.toPx()
                    val right = size.width - 8.dp.toPx()
                    val top = 14.dp.toPx()
                    val bottom = size.height - 10.dp.toPx()
                    val chartHeight = bottom - top
                    val max = maxValue.toFloat().coerceAtLeast(1f)
                    val stepX = (right - left) / 11f

                    fun point(index: Int, value: Double): Offset {
                        return Offset(
                            x = left + stepX * index,
                            y = bottom - (value.toFloat() / max) * chartHeight
                        )
                    }

                    // 横向网格线
                    for (i in 0..3) {
                        val y = top + chartHeight / 3f * i
                        drawLine(
                            color = palette.line,
                            start = Offset(left, y),
                            end = Offset(right, y),
                            strokeWidth = 1.dp.toPx()
                        )
                    }

                    if (activeMonth != null) {
                        val x = left + stepX * (activeMonth - 1)
                        drawLine(
                            color = palette.brand.copy(alpha = 0.24f),
                            start = Offset(x, top),
                            end = Offset(x, bottom),
                            strokeWidth = 1.5.dp.toPx()
                        )
                    }

                    fun drawSeries(values: List<Double>, color: Color) {
                        val linePath = Path()
                        values.forEachIndexed { index, value ->
                            val p = point(index, value)
                            if (index == 0) linePath.moveTo(p.x, p.y) else linePath.lineTo(p.x, p.y)
                        }
                        val areaPath = Path().apply {
                            addPath(linePath)
                            lineTo(right, bottom)
                            lineTo(left, bottom)
                            close()
                        }
                        drawPath(
                            path = areaPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(color.copy(alpha = 0.18f), color.copy(alpha = 0.01f)),
                                startY = top,
                                endY = bottom
                            )
                        )
                        drawPath(
                            path = linePath,
                            color = color,
                            style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
                        )
                        values.forEachIndexed { index, value ->
                            val p = point(index, value)
                            val active = activeMonth == index + 1
                            if (value > 0 || active) {
                                drawCircle(
                                    color = Color.White,
                                    radius = if (active) 6.dp.toPx() else 4.dp.toPx(),
                                    center = p
                                )
                                drawCircle(
                                    color = color,
                                    radius = if (active) 4.dp.toPx() else 2.6.dp.toPx(),
                                    center = p
                                )
                            }
                        }
                    }

                    drawSeries(expenseValues, palette.expense)
                    drawSeries(incomeValues, palette.income)

                    // 绘制左侧金额参考线（最大值）
                    drawIntoCanvas { canvas ->
                        val paint = android.graphics.Paint().apply {
                            isAntiAlias = true
                            color = android.graphics.Color.parseColor("#9AA4B2")
                            textSize = 9.dp.toPx()
                        }
                        val text = "¥" + formatAmount(maxValue)
                        canvas.nativeCanvas.drawText(text, left, top - 3.dp.toPx(), paint)
                    }
                }

                if (activeMonth != null) {
                    val monthIndex = (activeMonth - 1).coerceIn(0, 11)
                    val expense = expenseValues.getOrElse(monthIndex) { 0.0 }
                    val income = incomeValues.getOrElse(monthIndex) { 0.0 }
                    val tooltipWidth = 172.dp
                    val tooltipHeight = 66.dp
                    val left = 8.dp
                    val right = maxWidth - 8.dp
                    val top = 14.dp
                    val bottom = 172.dp - 10.dp
                    val x = left + (right - left) * (monthIndex / 11f)
                    val max = maxValue.toFloat().coerceAtLeast(1f)
                    val expenseFraction = (expense / max).toFloat().coerceIn(0f, 1f)
                    val incomeFraction = (income / max).toFloat().coerceIn(0f, 1f)
                    val expenseY = bottom - (bottom - top) * expenseFraction
                    val incomeY = bottom - (bottom - top) * incomeFraction
                    val anchorY = minOf(expenseY, incomeY)
                    val tipX = (x - tooltipWidth / 2)
                        .coerceIn(0.dp, (maxWidth - tooltipWidth).coerceAtLeast(0.dp))
                    val tipY = if (anchorY > tooltipHeight + 12.dp) {
                        anchorY - tooltipHeight - 8.dp
                    } else {
                        (anchorY + 12.dp).coerceAtMost(172.dp - tooltipHeight)
                    }
                    Surface(
                        modifier = Modifier
                            .offset(x = tipX, y = tipY)
                            .width(tooltipWidth),
                        shape = RoundedCornerShape(11.dp),
                        color = Color.White,
                        shadowElevation = 8.dp
                    ) {
                        Column(Modifier.padding(horizontal = 11.dp, vertical = 8.dp)) {
                            Text(
                                "${activeMonth}月",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.muted,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                "支出 ¥${formatAmount(expense)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.expense,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "收入 ¥${formatAmount(income)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.income,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth()) {
            for (index in 0 until 12) {
                val active = activeMonth == index + 1
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onMonthSelect(index + 1) }
                        .padding(vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${index + 1}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (active) palette.brand else palette.muted,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        }
    }
}

@Composable
private fun TrendLegend(label: String, color: Color) {
    val palette = AppTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .width(14.dp)
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(color)
        )
        Spacer(Modifier.width(5.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = palette.muted)
    }
}
