package com.esing.jizhang.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.esing.jizhang.ui.theme.AppTheme
import com.esing.jizhang.util.formatAmount
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt

data class TrendSeries(
    val name: String,
    val color: Color,
    val values: List<Double>
)

/**
 * 家庭账本用的多系列年度走势图。
 * 支持负值（存款走势）；在图上左右拖动会跟随显示对应年份的数值。
 */
@Composable
fun FamilyTrendChart(
    years: List<Int>,
    series: List<TrendSeries>,
    modifier: Modifier = Modifier,
    height: Dp = 176.dp,
    highlightYear: Int? = null
) {
    val palette = AppTheme.colors
    val allValues = series.flatMap { it.values }
    val hasData = allValues.any { abs(it) > 0.0001 }

    if (years.isEmpty() || series.isEmpty() || !hasData) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(64.dp),
            contentAlignment = Alignment.Center
        ) {
            Text("暂无可对比的数据", style = MaterialTheme.typography.bodySmall, color = palette.muted)
        }
        return
    }

    val maxValue = (allValues + 0.0).maxOrNull() ?: 0.0
    val minValue = (allValues + 0.0).minOrNull() ?: 0.0
    val range = (maxValue - minValue).coerceAtLeast(1.0)
    val padding = range * 0.12
    val topValue = maxValue + padding
    val bottomValue = if (minValue < 0.0) minValue - padding else 0.0
    val span = (topValue - bottomValue).coerceAtLeast(1.0)

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val left = 44.dp
        val right = 10.dp
        val top = 16.dp
        val bottom = 24.dp
        val chartWidthDp = (maxWidth - left - right).coerceAtLeast(1.dp)
        var scrubIndex by remember(years) { mutableStateOf<Int?>(null) }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .pointerInput(years) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)

                        fun indexAt(x: Float): Int {
                            val leftPx = left.toPx()
                            val rightPx = size.width - right.toPx()
                            return if (years.size == 1) {
                                0
                            } else {
                                val step = (rightPx - leftPx) / (years.size - 1)
                                ((x - leftPx) / step).roundToInt().coerceIn(0, years.lastIndex)
                            }
                        }

                        val startX = down.position.x
                        val startY = down.position.y
                        val initial = indexAt(startX)
                        if (scrubIndex != initial) scrubIndex = initial

                        var horizontal = false
                        var vertical = false
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            val dx = change.position.x - startX
                            val dy = change.position.y - startY
                            if (!horizontal && !vertical) {
                                if (abs(dx) > viewConfiguration.touchSlop && abs(dx) > abs(dy)) {
                                    horizontal = true
                                } else if (abs(dy) > viewConfiguration.touchSlop && abs(dy) > abs(dx)) {
                                    vertical = true
                                    scrubIndex = null
                                }
                            }
                            if (horizontal) {
                                change.consume()
                                val index = indexAt(change.position.x)
                                if (scrubIndex != index) scrubIndex = index
                            }
                            if (!change.pressed) break
                        }
                    }
                }
        ) {
            val leftPx = left.toPx()
            val rightPx = size.width - right.toPx()
            val topPx = top.toPx()
            val bottomPx = size.height - bottom.toPx()
            val chartHeight = bottomPx - topPx
            val chartWidth = rightPx - leftPx
            val chartSpan = span.toFloat()

            fun xOf(index: Int): Float =
                if (years.size == 1) (leftPx + rightPx) / 2f
                else leftPx + chartWidth * index / (years.size - 1)

            fun yOf(value: Double): Float =
                bottomPx - ((value - bottomValue) / chartSpan).toFloat() * chartHeight

            for (i in 0..3) {
                val value = topValue - (topValue - bottomValue) * i / 3.0
                val y = yOf(value)
                drawLine(
                    color = palette.line,
                    start = Offset(leftPx, y),
                    end = Offset(rightPx, y),
                    strokeWidth = 1.dp.toPx()
                )
                if (bottomValue < 0.0 && abs(value) < span * 0.08) {
                    continue
                }
                drawIntoCanvas { canvas ->
                    val paint = android.graphics.Paint().apply {
                        isAntiAlias = true
                        color = android.graphics.Color.parseColor("#9AA4B2")
                        textSize = 9.dp.toPx()
                        textAlign = android.graphics.Paint.Align.RIGHT
                    }
                    canvas.nativeCanvas.drawText(
                        compactAmount(value),
                        leftPx - 6.dp.toPx(),
                        y + 3.dp.toPx(),
                        paint
                    )
                }
            }

            if (bottomValue < 0.0) {
                val zeroY = yOf(0.0)
                drawLine(
                    color = palette.muted.copy(alpha = 0.55f),
                    start = Offset(leftPx, zeroY),
                    end = Offset(rightPx, zeroY),
                    strokeWidth = 1.2.dp.toPx()
                )
                drawIntoCanvas { canvas ->
                    val paint = android.graphics.Paint().apply {
                        isAntiAlias = true
                        color = android.graphics.Color.parseColor("#9AA4B2")
                        textSize = 9.dp.toPx()
                        textAlign = android.graphics.Paint.Align.RIGHT
                    }
                    canvas.nativeCanvas.drawText(
                        "0",
                        leftPx - 6.dp.toPx(),
                        zeroY + 3.dp.toPx(),
                        paint
                    )
                }
            }

            highlightYear?.let { year ->
                val index = years.indexOf(year)
                if (index >= 0) {
                    drawLine(
                        color = palette.brand.copy(alpha = 0.14f),
                        start = Offset(xOf(index), topPx),
                        end = Offset(xOf(index), bottomPx),
                        strokeWidth = 8.dp.toPx()
                    )
                }
            }

            scrubIndex?.let { index ->
                val safeIndex = index.coerceIn(0, years.lastIndex)
                drawLine(
                    color = palette.ink.copy(alpha = 0.28f),
                    start = Offset(xOf(safeIndex), topPx),
                    end = Offset(xOf(safeIndex), bottomPx),
                    strokeWidth = 1.2.dp.toPx()
                )
            }

            series.forEach { item ->
                val path = Path()
                item.values.forEachIndexed { index, value ->
                    val point = Offset(xOf(index), yOf(value))
                    if (index == 0) path.moveTo(point.x, point.y) else path.lineTo(point.x, point.y)
                }
                if (series.size == 1) {
                    val area = Path().apply {
                        addPath(path)
                        lineTo(xOf(years.lastIndex), bottomPx)
                        lineTo(xOf(0), bottomPx)
                        close()
                    }
                    drawPath(
                        path = area,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                item.color.copy(alpha = 0.20f),
                                item.color.copy(alpha = 0.01f)
                            ),
                            startY = topPx,
                            endY = bottomPx
                        )
                    )
                }
                drawPath(
                    path = path,
                    color = item.color,
                    style = Stroke(
                        width = 2.2.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
                item.values.forEachIndexed { index, value ->
                    val point = Offset(xOf(index), yOf(value))
                    val active = scrubIndex == index ||
                        (scrubIndex == null && highlightYear == years[index])
                    drawCircle(
                        color = Color.White,
                        radius = if (active) 5.dp.toPx() else 4.dp.toPx(),
                        center = point
                    )
                    drawCircle(
                        color = item.color,
                        radius = if (active) 3.2.dp.toPx() else 2.5.dp.toPx(),
                        center = point
                    )
                }
            }

            val labelStep = ceil(years.size / 6.0).toInt().coerceAtLeast(1)
            drawIntoCanvas { canvas ->
                val paint = android.graphics.Paint().apply {
                    isAntiAlias = true
                    color = android.graphics.Color.parseColor("#9AA4B2")
                    textSize = 9.dp.toPx()
                    textAlign = android.graphics.Paint.Align.CENTER
                }
                years.forEachIndexed { index, year ->
                    if (index % labelStep == 0 || index == years.lastIndex) {
                        canvas.nativeCanvas.drawText(
                            "$year",
                            xOf(index),
                            size.height - 6.dp.toPx(),
                            paint
                        )
                    }
                }
            }
        }

        scrubIndex?.let { index ->
            val safeIndex = index.coerceIn(0, years.lastIndex)
            val pointX = if (years.size == 1) {
                left + chartWidthDp / 2
            } else {
                left + chartWidthDp * (safeIndex.toFloat() / (years.size - 1).toFloat())
            }
            val tipWidth = 172.dp
            val tipX = if (pointX < maxWidth / 2) {
                (maxWidth - tipWidth - 4.dp).coerceAtLeast(4.dp)
            } else {
                4.dp
            }
            Surface(
                modifier = Modifier
                    .offset(x = tipX, y = 2.dp)
                    .width(tipWidth),
                shape = RoundedCornerShape(12.dp),
                color = Color.White,
                shadowElevation = 8.dp
            ) {
                Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                    Text(
                        "${years[safeIndex]}年",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.ink,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(4.dp))
                    series.forEach { item ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(item.color)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                item.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.muted,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                signedAmount(item.values.getOrElse(safeIndex) { 0.0 }),
                                style = MaterialTheme.typography.labelSmall,
                                color = item.color,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun TrendLegend(series: List<TrendSeries>, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        series.forEach { item ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(item.color)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    item.name,
                    style = MaterialTheme.typography.labelSmall,
                    color = AppTheme.colors.muted
                )
            }
        }
    }
}

private fun compactAmount(value: Double): String {
    val absValue = abs(value)
    val sign = if (value < 0) "-" else ""
    return when {
        absValue >= 10000 -> sign + String.format(Locale.CHINA, "%.1f", absValue / 10000) + "万"
        absValue >= 1000 -> sign + String.format(Locale.CHINA, "%.1f", absValue / 1000) + "k"
        else -> sign + String.format(Locale.CHINA, "%.0f", absValue)
    }
}

private fun signedAmount(value: Double): String =
    (if (value < 0) "-¥" else "¥") + formatAmount(value)
