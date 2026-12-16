package com.esing.jizhang.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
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
            HeroPattern.MIST -> {
                // 三层横向雾带 + 底部山脊，模拟清晨山林
                val band = white.copy(alpha = 0.06f)
                drawOval(band, topLeft = Offset(-w * 0.1f, h * 0.42f), size = Size(w * 0.8f, 18.dp.toPx()))
                drawOval(band, topLeft = Offset(w * 0.35f, h * 0.58f), size = Size(w * 0.75f, 14.dp.toPx()))
                drawOval(band, topLeft = Offset(w * 0.05f, h * 0.78f), size = Size(w * 0.6f, 10.dp.toPx()))
                val ridge = Path().apply {
                    moveTo(0f, h)
                    cubicTo(w * 0.16f, h * 0.62f, w * 0.3f, h * 0.78f, w * 0.46f, h * 0.84f)
                    cubicTo(w * 0.62f, h * 0.9f, w * 0.8f, h * 0.7f, w, h * 0.8f)
                    lineTo(w, h)
                    close()
                }
                drawPath(ridge, white.copy(alpha = 0.08f))
                drawCircle(white.copy(alpha = 0.14f), radius = 16.dp.toPx(), center = Offset(w * 0.8f, h * 0.24f))
            }
            HeroPattern.AURORA -> {
                // 斜向光带模拟极光
                val ribbons = listOf(
                    Triple(0.05f, 0.75f, 0.16f),
                    Triple(0.3f, 0.55f, 0.12f),
                    Triple(0.55f, 0.35f, 0.09f)
                )
                ribbons.forEach { (startY, ctrlY, alpha) ->
                    val path = Path().apply {
                        moveTo(-w * 0.1f, h * startY)
                        cubicTo(w * 0.3f, h * ctrlY, w * 0.62f, h * (ctrlY - 0.22f), w * 1.1f, h * (startY - 0.4f))
                    }
                    drawPath(path, white.copy(alpha = alpha), style = Stroke(width = 16.dp.toPx(), cap = StrokeCap.Round))
                }
                drawCircle(white.copy(alpha = 0.08f), radius = 90.dp.toPx(), center = Offset(w * 0.15f, h * 0.12f))
            }
            HeroPattern.PEAKS -> {
                // 双层山峰剪影，顶部留一点雪色
                val back = Path().apply {
                    moveTo(0f, h)
                    lineTo(w * 0.24f, h * 0.18f)
                    lineTo(w * 0.46f, h * 0.72f)
                    lineTo(w * 0.7f, h * 0.26f)
                    lineTo(w, h * 0.66f)
                    lineTo(w, h)
                    close()
                }
                drawPath(back, white.copy(alpha = 0.07f))
                val front = Path().apply {
                    moveTo(0f, h)
                    lineTo(w * 0.34f, h * 0.5f)
                    lineTo(w * 0.58f, h * 0.86f)
                    lineTo(w * 0.82f, h * 0.56f)
                    lineTo(w, h * 0.82f)
                    lineTo(w, h)
                    close()
                }
                drawPath(front, white.copy(alpha = 0.1f))
                val snow = Path().apply {
                    moveTo(w * 0.2f, h * 0.26f)
                    lineTo(w * 0.24f, h * 0.18f)
                    lineTo(w * 0.29f, h * 0.28f)
                    lineTo(w * 0.26f, h * 0.24f)
                    lineTo(w * 0.24f, h * 0.3f)
                    close()
                }
                drawPath(snow, white.copy(alpha = 0.35f))
                drawCircle(white.copy(alpha = 0.16f), radius = 13.dp.toPx(), center = Offset(w * 0.78f, h * 0.16f))
            }
            HeroPattern.STARS -> {
                // 随机散点星空 + 十字星芒
                val stars = listOf(
                    0.08f to 0.22f, 0.22f to 0.5f, 0.3f to 0.14f, 0.4f to 0.4f,
                    0.5f to 0.2f, 0.58f to 0.62f, 0.66f to 0.3f, 0.72f to 0.7f,
                    0.8f to 0.18f, 0.88f to 0.46f, 0.94f to 0.26f, 0.12f to 0.72f,
                    0.36f to 0.78f, 0.64f to 0.86f, 0.86f to 0.88f
                )
                stars.forEachIndexed { index, (x, y) ->
                    drawCircle(
                        white.copy(alpha = if (index % 3 == 0) 0.5f else 0.28f),
                        radius = if (index % 4 == 0) 2.4.dp.toPx() else 1.4.dp.toPx(),
                        center = Offset(w * x, h * y)
                    )
                }
                listOf(Offset(w * 0.74f, h * 0.2f), Offset(w * 0.14f, h * 0.62f)).forEach { star ->
                    val arm = 6.dp.toPx()
                    drawLine(white.copy(alpha = 0.45f), Offset(star.x - arm, star.y), Offset(star.x + arm, star.y), strokeWidth = 1.dp.toPx())
                    drawLine(white.copy(alpha = 0.45f), Offset(star.x, star.y - arm), Offset(star.x, star.y + arm), strokeWidth = 1.dp.toPx())
                }
                drawCircle(white.copy(alpha = 0.16f), radius = 120.dp.toPx(), center = Offset(w * 0.92f, h * 0.1f))
            }
            HeroPattern.NEON -> {
                // 扫描线 + 两团霓虹光斑
                var sy = 0f
                while (sy <= h) {
                    drawLine(white.copy(alpha = 0.045f), Offset(0f, sy), Offset(w, sy), strokeWidth = 1.dp.toPx())
                    sy += 12.dp.toPx()
                }
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF22D3EE).copy(alpha = 0.35f), Color.Transparent),
                        center = Offset(w * 0.82f, h * 0.18f),
                        radius = 140.dp.toPx()
                    )
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(white.copy(alpha = 0.16f), Color.Transparent),
                        center = Offset(w * 0.2f, h * 0.85f),
                        radius = 160.dp.toPx()
                    )
                )
                val slash = white.copy(alpha = 0.22f)
                drawLine(slash, Offset(w * 0.62f, h * 0.3f), Offset(w * 0.9f, h * 0.44f), strokeWidth = 2.dp.toPx())
                drawLine(slash.copy(alpha = 0.12f), Offset(w * 0.7f, h * 0.42f), Offset(w * 0.94f, h * 0.52f), strokeWidth = 1.dp.toPx())
            }
            HeroPattern.CLOUDS -> {
                // 三簇云朵，圆叠出蓬松感
                fun cloud(cx: Float, cy: Float, scale: Float, alpha: Float) {
                    val color = white.copy(alpha = alpha)
                    drawCircle(color, radius = 16.dp.toPx() * scale, center = Offset(cx, cy))
                    drawCircle(color, radius = 22.dp.toPx() * scale, center = Offset(cx + 22.dp.toPx() * scale, cy - 5.dp.toPx() * scale))
                    drawCircle(color, radius = 14.dp.toPx() * scale, center = Offset(cx + 44.dp.toPx() * scale, cy + 2.dp.toPx() * scale))
                    drawOval(
                        color,
                        topLeft = Offset(cx - 6.dp.toPx() * scale, cy + 6.dp.toPx() * scale),
                        size = Size(58.dp.toPx() * scale, 18.dp.toPx() * scale)
                    )
                }
                cloud(w * 0.05f, h * 0.3f, 1f, 0.10f)
                cloud(w * 0.55f, h * 0.16f, 0.8f, 0.08f)
                cloud(w * 0.66f, h * 0.66f, 1.15f, 0.07f)
                drawCircle(white.copy(alpha = 0.18f), radius = 18.dp.toPx(), center = Offset(w * 0.26f, h * 0.2f))
            }
        }
    }
}
