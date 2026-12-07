package com.esing.jizhang.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.esing.jizhang.data.ThemeKey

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
    val income: Color = Color(0xFF149E72)
)

val MintPalette = AppPalette(
    key = ThemeKey.MINT,
    brand = Color(0xFF0E9F78),
    brandDeep = Color(0xFF077054),
    brandSoft = Color(0xFFE4F7F0),
    gradientStart = Color(0xFF0B8A67),
    gradientEnd = Color(0xFF3FCB9E)
)

val OceanPalette = AppPalette(
    key = ThemeKey.OCEAN,
    brand = Color(0xFF2563EB),
    brandDeep = Color(0xFF1746B4),
    brandSoft = Color(0xFFE8F0FF),
    gradientStart = Color(0xFF1F5AE0),
    gradientEnd = Color(0xFF62A4FA)
)

val VioletPalette = AppPalette(
    key = ThemeKey.VIOLET,
    brand = Color(0xFF7C5CFF),
    brandDeep = Color(0xFF593BD6),
    brandSoft = Color(0xFFF0ECFF),
    gradientStart = Color(0xFF6C49FF),
    gradientEnd = Color(0xFFB590FF)
)

val RosePalette = AppPalette(
    key = ThemeKey.ROSE,
    brand = Color(0xFFE8558F),
    brandDeep = Color(0xFFB92E69),
    brandSoft = Color(0xFFFDECF4),
    gradientStart = Color(0xFFE0437D),
    gradientEnd = Color(0xFFFFA1C5)
)

val SunsetPalette = AppPalette(
    key = ThemeKey.SUNSET,
    brand = Color(0xFFEF762B),
    brandDeep = Color(0xFFBF5412),
    brandSoft = Color(0xFFFFF1E5),
    gradientStart = Color(0xFFED6A1E),
    gradientEnd = Color(0xFFF9B93C)
)

val GraphitePalette = AppPalette(
    key = ThemeKey.GRAPHITE,
    brand = Color(0xFF3A4A60),
    brandDeep = Color(0xFF1F2B3C),
    brandSoft = Color(0xFFEEF2F7),
    gradientStart = Color(0xFF263344),
    gradientEnd = Color(0xFF687C95)
)

val AllPalettes = listOf(
    MintPalette,
    OceanPalette,
    VioletPalette,
    RosePalette,
    SunsetPalette,
    GraphitePalette
)

fun paletteOf(key: ThemeKey): AppPalette = AllPalettes.firstOrNull { it.key == key } ?: MintPalette

val LocalPalette = staticCompositionLocalOf { MintPalette }

object AppTheme {
    val colors: AppPalette
        @Composable get() = LocalPalette.current
}

val AppTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,
        letterSpacing = (-0.8).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        letterSpacing = (-0.3).sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp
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
    CompositionLocalProvider(LocalPalette provides palette) {
        MaterialTheme(
            colorScheme = scheme,
            typography = AppTypography,
            content = content
        )
    }
}
