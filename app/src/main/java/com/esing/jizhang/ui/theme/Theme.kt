package com.esing.jizhang.ui.theme

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.esing.jizhang.data.ThemeKey

/** 每个主题除配色外的装饰纹理，绘制在渐变头图上 */
enum class HeroPattern {
    BUBBLES,
    WAVES,
    GLOW,
    PETALS,
    STRIPES,
    GRID,
    MIST,
    AURORA,
    PEAKS,
    STARS,
    NEON,
    CLOUDS
}

data class AppPalette(
    val key: ThemeKey,
    val brand: Color,
    val brandDeep: Color,
    val brandSoft: Color,
    val gradientStart: Color,
    val gradientEnd: Color,
    val background: Color = Color(0xFFF3F5F7),
    val card: Color = Color.White,
    val ink: Color = Color(0xFF1B2430),
    val muted: Color = Color(0xFF8A94A6),
    val line: Color = Color(0xFFEDF0F4),
    val expense: Color = Color(0xFFE5484D),
    val income: Color = Color(0xFF149E72),
    // 以下为风格差异：圆角、头像比例、字重与头图纹理
    val cardRadius: Dp = 22.dp,
    val heroRadius: Dp = 30.dp,
    val buttonRadius: Dp = 16.dp,
    val avatarRatio: Float = 0.38f,
    val cardElevation: Dp = 1.dp,
    val titleWeight: FontWeight = FontWeight.SemiBold,
    val titleSpacing: Float = 0f,
    val heroPattern: HeroPattern = HeroPattern.BUBBLES
)

val MintPalette = AppPalette(
    key = ThemeKey.MINT,
    brand = Color(0xFF0E9F78),
    brandDeep = Color(0xFF077054),
    brandSoft = Color(0xFFE4F7F0),
    gradientStart = Color(0xFF0B8A67),
    gradientEnd = Color(0xFF3FCB9E),
    background = Color(0xFFF2F7F4),
    cardRadius = 24.dp,
    heroRadius = 30.dp,
    buttonRadius = 16.dp,
    avatarRatio = 0.5f,
    cardElevation = 1.dp,
    titleWeight = FontWeight.SemiBold,
    heroPattern = HeroPattern.BUBBLES
)

val OceanPalette = AppPalette(
    key = ThemeKey.OCEAN,
    brand = Color(0xFF2563EB),
    brandDeep = Color(0xFF1746B4),
    brandSoft = Color(0xFFE8F0FF),
    gradientStart = Color(0xFF1F5AE0),
    gradientEnd = Color(0xFF62A4FA),
    background = Color(0xFFF1F4FA),
    cardRadius = 18.dp,
    heroRadius = 22.dp,
    buttonRadius = 14.dp,
    avatarRatio = 0.34f,
    cardElevation = 1.dp,
    titleWeight = FontWeight.SemiBold,
    titleSpacing = -0.1f,
    heroPattern = HeroPattern.WAVES
)

val VioletPalette = AppPalette(
    key = ThemeKey.VIOLET,
    brand = Color(0xFF7C5CFF),
    brandDeep = Color(0xFF593BD6),
    brandSoft = Color(0xFFF0ECFF),
    gradientStart = Color(0xFF6C49FF),
    gradientEnd = Color(0xFFB590FF),
    background = Color(0xFFF5F3FB),
    cardRadius = 26.dp,
    heroRadius = 34.dp,
    buttonRadius = 22.dp,
    avatarRatio = 0.5f,
    cardElevation = 2.dp,
    titleWeight = FontWeight.SemiBold,
    titleSpacing = 0.2f,
    heroPattern = HeroPattern.GLOW
)

val RosePalette = AppPalette(
    key = ThemeKey.ROSE,
    brand = Color(0xFFE8558F),
    brandDeep = Color(0xFFB92E69),
    brandSoft = Color(0xFFFDECF4),
    gradientStart = Color(0xFFE0437D),
    gradientEnd = Color(0xFFFFA1C5),
    background = Color(0xFFFDF4F7),
    cardRadius = 26.dp,
    heroRadius = 34.dp,
    buttonRadius = 26.dp,
    avatarRatio = 0.5f,
    cardElevation = 2.dp,
    titleWeight = FontWeight.Medium,
    titleSpacing = 0.3f,
    heroPattern = HeroPattern.PETALS
)

val SunsetPalette = AppPalette(
    key = ThemeKey.SUNSET,
    brand = Color(0xFFEF762B),
    brandDeep = Color(0xFFBF5412),
    brandSoft = Color(0xFFFFF1E5),
    gradientStart = Color(0xFFED6A1E),
    gradientEnd = Color(0xFFF9B93C),
    background = Color(0xFFFBF4EE),
    cardRadius = 20.dp,
    heroRadius = 26.dp,
    buttonRadius = 16.dp,
    avatarRatio = 0.42f,
    cardElevation = 1.dp,
    titleWeight = FontWeight.Bold,
    titleSpacing = -0.2f,
    heroPattern = HeroPattern.STRIPES
)

val GraphitePalette = AppPalette(
    key = ThemeKey.GRAPHITE,
    brand = Color(0xFF3A4A60),
    brandDeep = Color(0xFF1F2B3C),
    brandSoft = Color(0xFFEEF2F7),
    gradientStart = Color(0xFF263344),
    gradientEnd = Color(0xFF687C95),
    background = Color(0xFFF0F1F3),
    cardRadius = 12.dp,
    heroRadius = 16.dp,
    buttonRadius = 8.dp,
    avatarRatio = 0.24f,
    cardElevation = 0.dp,
    titleWeight = FontWeight.Bold,
    titleSpacing = -0.5f,
    heroPattern = HeroPattern.GRID
)

val ForestPalette = AppPalette(
    key = ThemeKey.FOREST,
    brand = Color(0xFF2E7D58),
    brandDeep = Color(0xFF1B5A3E),
    brandSoft = Color(0xFFE6F4EC),
    gradientStart = Color(0xFF1E6349),
    gradientEnd = Color(0xFF74B98C),
    background = Color(0xFFF1F6F1),
    cardRadius = 22.dp,
    heroRadius = 28.dp,
    buttonRadius = 16.dp,
    avatarRatio = 0.45f,
    cardElevation = 1.dp,
    titleWeight = FontWeight.Medium,
    titleSpacing = 0.1f,
    heroPattern = HeroPattern.MIST
)

val AuroraPalette = AppPalette(
    key = ThemeKey.AURORA,
    brand = Color(0xFF128C9E),
    brandDeep = Color(0xFF0B6273),
    brandSoft = Color(0xFFE2F4F5),
    gradientStart = Color(0xFF0C6E82),
    gradientEnd = Color(0xFF9B8CF2),
    background = Color(0xFFF0F7F8),
    cardRadius = 24.dp,
    heroRadius = 32.dp,
    buttonRadius = 18.dp,
    avatarRatio = 0.5f,
    cardElevation = 2.dp,
    titleWeight = FontWeight.SemiBold,
    titleSpacing = 0.1f,
    heroPattern = HeroPattern.AURORA
)

val SnowPalette = AppPalette(
    key = ThemeKey.SNOW,
    brand = Color(0xFF4A6FA5),
    brandDeep = Color(0xFF2F4E7A),
    brandSoft = Color(0xFFE9F0FA),
    gradientStart = Color(0xFF3B5B8C),
    gradientEnd = Color(0xFFA9C6E8),
    background = Color(0xFFF2F5FA),
    cardRadius = 16.dp,
    heroRadius = 20.dp,
    buttonRadius = 12.dp,
    avatarRatio = 0.32f,
    cardElevation = 1.dp,
    titleWeight = FontWeight.SemiBold,
    titleSpacing = -0.2f,
    heroPattern = HeroPattern.PEAKS
)

val StarryPalette = AppPalette(
    key = ThemeKey.STARRY,
    brand = Color(0xFF5668D6),
    brandDeep = Color(0xFF3A47A8),
    brandSoft = Color(0xFFECEEFB),
    gradientStart = Color(0xFF232F7A),
    gradientEnd = Color(0xFF7C89F0),
    background = Color(0xFFF3F4FE),
    cardRadius = 26.dp,
    heroRadius = 34.dp,
    buttonRadius = 22.dp,
    avatarRatio = 0.5f,
    cardElevation = 2.dp,
    titleWeight = FontWeight.Medium,
    titleSpacing = 0.2f,
    heroPattern = HeroPattern.STARS
)

val NeonPalette = AppPalette(
    key = ThemeKey.NEON,
    brand = Color(0xFFC026D3),
    brandDeep = Color(0xFF8E1BA3),
    brandSoft = Color(0xFFF9E9FC),
    gradientStart = Color(0xFF7C3AED),
    gradientEnd = Color(0xFF22D3EE),
    background = Color(0xFFF7F2FB),
    cardRadius = 20.dp,
    heroRadius = 26.dp,
    buttonRadius = 14.dp,
    avatarRatio = 0.4f,
    cardElevation = 1.dp,
    titleWeight = FontWeight.Bold,
    titleSpacing = -0.1f,
    heroPattern = HeroPattern.NEON
)

val SkyPalette = AppPalette(
    key = ThemeKey.SKY,
    brand = Color(0xFF2E8BE6),
    brandDeep = Color(0xFF1B66B4),
    brandSoft = Color(0xFFE6F3FD),
    gradientStart = Color(0xFF3AA0F0),
    gradientEnd = Color(0xFFBFE3FF),
    background = Color(0xFFF2F8FD),
    cardRadius = 24.dp,
    heroRadius = 32.dp,
    buttonRadius = 20.dp,
    avatarRatio = 0.5f,
    cardElevation = 1.dp,
    titleWeight = FontWeight.SemiBold,
    titleSpacing = 0.1f,
    heroPattern = HeroPattern.CLOUDS
)

val AllPalettes = listOf(
    MintPalette,
    OceanPalette,
    VioletPalette,
    RosePalette,
    SunsetPalette,
    GraphitePalette,
    ForestPalette,
    AuroraPalette,
    SnowPalette,
    StarryPalette,
    NeonPalette,
    SkyPalette
)

fun paletteOf(key: ThemeKey): AppPalette = AllPalettes.firstOrNull { it.key == key } ?: MintPalette

val LocalPalette = staticCompositionLocalOf { MintPalette }

object AppTheme {
    val colors: AppPalette
        @Composable get() = LocalPalette.current
}

fun appTypography(palette: AppPalette): Typography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,
        letterSpacing = (-0.8f + palette.titleSpacing).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        letterSpacing = (-0.3f + palette.titleSpacing).sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = palette.titleWeight,
        fontSize = 19.sp,
        letterSpacing = palette.titleSpacing.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = palette.titleWeight,
        fontSize = 16.sp,
        letterSpacing = palette.titleSpacing.sp
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = palette.titleWeight,
        fontSize = 14.sp,
        letterSpacing = palette.titleSpacing.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontSize = 16.sp,
        lineHeight = 23.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontSize = 12.sp,
        lineHeight = 17.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontSize = 10.sp,
        letterSpacing = 0.2.sp
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JizhangTheme(themeKey: ThemeKey, content: @Composable () -> Unit) {
    val palette = paletteOf(themeKey)
    val scheme = lightColorScheme(
        primary = palette.brand,
        onPrimary = Color.White,
        primaryContainer = palette.brandSoft,
        onPrimaryContainer = palette.brandDeep,
        secondary = palette.brandDeep,
        onSecondary = Color.White,
        background = palette.background,
        onBackground = palette.ink,
        surface = palette.card,
        onSurface = palette.ink,
        surfaceVariant = Color(0xFFF4F6F9),
        onSurfaceVariant = palette.muted,
        outline = Color(0xFFE1E6EC),
        outlineVariant = palette.line,
        error = palette.expense,
        onError = Color.White
    )
    val shapes = Shapes(
        extraSmall = RoundedCornerShape((palette.buttonRadius.value - 6f).coerceAtLeast(2f).dp),
        small = RoundedCornerShape(palette.buttonRadius),
        medium = RoundedCornerShape(palette.cardRadius),
        large = RoundedCornerShape((palette.cardRadius.value + 2f).dp),
        extraLarge = RoundedCornerShape(palette.heroRadius)
    )
    // 全局关闭水波纹：点击反馈只保留颜色/选中态变化，避免行内出现灰色矩形闪动
    CompositionLocalProvider(
        LocalPalette provides palette,
        LocalRippleConfiguration provides null
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = appTypography(palette),
            shapes = shapes,
            content = content
        )
    }
}
