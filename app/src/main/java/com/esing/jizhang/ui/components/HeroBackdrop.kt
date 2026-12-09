package com.esing.jizhang.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.esing.jizhang.ui.theme.HeroPattern

/** 按主题在渐变头图上绘制不同的淡色纹理，统一淡化处理避免影响文字可读性 */
@Composable
fun HeroBackdrop(pattern: HeroPattern, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val white = Color.White
        when (pattern) {
            HeroPattern.BUBBLES -> {
                drawCircle(white.copy(alpha = 0.08f), radius = 150.dp.toPx(), center = Offset(w + 20.dp.toPx(), 10.dp.toPx()))
                drawCircle(white.copy(alpha = 0.05f), radius = 90.dp.toPx(), center = Offset(w * 0.18f, h + 40.dp.toPx()))
                drawCircle(white.copy(alpha = 0.10f), radius = 5.dp.toPx(), center = Offset(w * 0.62f, h * 0.22f))
                drawCircle(white.copy(alpha = 0.08f), radius = 3.dp.toPx(), center = Offset(w * 0.78f, h * 0.55f))
            }
            HeroPattern.WAVES -> {
                repeat(3) { i ->
                    val inset = (26 + i * 26).dp.toPx()
                    drawArc(
                        color = white.copy(alpha = 0.09f),
                        startAngle = 180f,
                        sweepAngle = 90f,
                        useCenter = false,
                        topLeft = Offset(w - inset * 2, h - inset * 2),
                        size = Size(inset * 2, inset * 2),
                        style = Stroke(width = 1.5.dp.toPx())
                    )
                }
                drawCircle(white.copy(alpha = 0.07f), radius = 70.dp.toPx(), center = Offset(w * 0.9f, h * 0.1f))
            }
            HeroPattern.GLOW -> {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(white.copy(alpha = 0.22f), Color.Transparent),
                        center = Offset(w * 0.82f, h * 0.12f),
                        radius = w * 0.72f
                    )
                )
                drawCircle(white.copy(alpha = 0.06f), radius = 120.dp.toPx(), center = Offset(w * 0.12f, h * 1.05f))
            }
            HeroPattern.PETALS -> {
                val petals = listOf(
                    Triple(0.78f, 0.18f, -24f),
                    Triple(0.62f, 0.62f, 18f),
                    Triple(0.9f, 0.72f, 42f),
                    Triple(0.3f, 0.2f, -12f),
                    Triple(0.18f, 0.78f, 30f),
                    Triple(0.48f, 0.12f, 8f)
                )
                petals.forEachIndexed { index, (x, y, angle) ->
                    rotate(angle, pivot = Offset(w * x, h * y)) {
                        drawOval(
                            color = white.copy(alpha = if (index % 2 == 0) 0.13f else 0.07f),
                            topLeft = Offset(w * x - 13.dp.toPx(), h * y - 6.dp.toPx()),
                            size = Size(26.dp.toPx(), 12.dp.toPx())
                        )
                    }
                }
            }
            HeroPattern.STRIPES -> {
                val step = 30.dp.toPx()
                var x = -h
                while (x < w + h) {
                    drawLine(
                        color = white.copy(alpha = 0.055f),
                        start = Offset(x, 0f),
                        end = Offset(x + h, h),
                        strokeWidth = 12.dp.toPx()
                    )
                    x += step
                }
                drawCircle(
                    color = white.copy(alpha = 0.14f),
                    radius = 46.dp.toPx(),
                    center = Offset(w - 34.dp.toPx(), h * 0.24f),
                    style = Stroke(width = 2.dp.toPx())
                )
            }
            HeroPattern.GRID -> {
                val step = 26.dp.toPx()
                val line = white.copy(alpha = 0.06f)
                var gx = 0f
                while (gx <= w) {
                    drawLine(line, Offset(gx, 0f), Offset(gx, h), strokeWidth = 1.dp.toPx())
                    gx += step
                }
                var gy = 0f
                while (gy <= h) {
                    drawLine(line, Offset(0f, gy), Offset(w, gy), strokeWidth = 1.dp.toPx())
                    gy += step
                }
                drawRect(
                    color = white.copy(alpha = 0.12f),
                    topLeft = Offset(w - 64.dp.toPx(), 16.dp.toPx()),
                    size = Size(40.dp.toPx(), 40.dp.toPx()),
                    style = Stroke(width = 1.5.dp.toPx())
                )
            }
        }
    }
}
