package com.fitshape.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// 品牌色：墨黑打底 + 薄荷主色。浅色模式走 Apple 式暖白 + 纯白卡片，
// 强调色只在「关键数字 / 主操作 / 进度」出现，其余保持中性灰。
val Ink = Color(0xFF0B0F0E)
val InkSurface = Color(0xFF141A18)
val InkSurface2 = Color(0xFF1E2724)
val Mint = Color(0xFF34D0A8)
val Lime = Color(0xFFD8FF6A)
val Peach = Color(0xFFFFB27A)
val Sky = Color(0xFF8EC5FF)
val Rose = Color(0xFFFF8080)

/** 浅色：暖白底 + 纯白卡 + Apple 灰阶 */
val Paper = Color(0xFFFBFAF7)
val PaperSurface = Color(0xFFFFFFFF)
val PaperSurface2 = Color(0xFFF4F2ED)

@Immutable
data class FsPalette(
    val accent: Color,
    val accentOn: Color,
    val lime: Color,
    val peach: Color,
    val sky: Color,
    val danger: Color,
    val track: Color,
    val fat: Color,
    val carb: Color,
    val protein: Color,
    val muscle: Color,
)

private val DarkPalette = FsPalette(
    accent = Mint,
    accentOn = Color(0xFF04241C),
    lime = Lime,
    peach = Peach,
    sky = Sky,
    danger = Rose,
    track = Color(0xFF263230),
    fat = Color(0xFFFFC978),
    carb = Color(0xFF8EC5FF),
    protein = Mint,
    muscle = Color(0xFFE08079),
)

private val LightPalette = FsPalette(
    accent = Color(0xFF0E7C66),
    accentOn = Color.White,
    lime = Color(0xFF5F7800),
    peach = Color(0xFFA85820),
    sky = Color(0xFF2F6FA8),
    danger = Color(0xFFC0392B),
    track = Color(0xFFE8E6E0),
    fat = Color(0xFFB0761A),
    carb = Color(0xFF2F6FA8),
    protein = Color(0xFF0E7C66),
    muscle = Color(0xFFB0433C),
)

/** 圆角系统：Apple 式大圆角，收敛为 4 档 + 胶囊 */
object FsRadius {
    val xs = 10.dp
    val sm = 14.dp
    val md = 20.dp
    val lg = 28.dp
    const val pill = 50
}

/** 间距系统：4 的倍数，整体比上一版更宽松 */
object FsSpace {
    val xxs = 4.dp
    val xs = 8.dp
    val sm = 12.dp
    val md = 16.dp
    val lg = 20.dp
    val xl = 28.dp
    val xxl = 36.dp
    /** 页面左右边距：Apple 风格给足呼吸 */
    val page = 22.dp
}

/** 动效：统一的缓动曲线，避免各处自定义导致节奏不一 */
object FsMotion {
    /** 标准强调曲线（Apple 常用的 ease-out 手感） */
    val easing = CubicBezierEasing(0.22f, 0.61f, 0.36f, 1f)
    /** 数值/进度变化 */
    fun value(duration: Int = 520) = tween<Float>(durationMillis = duration, easing = easing)
    /** 位移动画 */
    fun move(duration: Int = 320) = tween<androidx.compose.ui.unit.Dp>(durationMillis = duration, easing = easing)
    /** 弹性（按钮/卡片的「回应感」） */
    fun <T> springy() = spring<T>(
        dampingRatio = Spring.DampingRatioLowBouncy,
        stiffness = Spring.StiffnessMediumLow,
    )
}

val LocalFsPalette = staticCompositionLocalOf { DarkPalette }

private val DarkScheme = darkColorScheme(
    primary = Mint,
    onPrimary = Color(0xFF04241C),
    primaryContainer = Color(0xFF123A31),
    onPrimaryContainer = Color(0xFFB9F3E2),
    secondary = Lime,
    onSecondary = Color(0xFF1A2400),
    secondaryContainer = Color(0xFF2B3A00),
    onSecondaryContainer = Color(0xFFE7FFA3),
    tertiary = Peach,
    onTertiary = Color(0xFF3A1D00),
    background = Ink,
    onBackground = Color(0xFFF2F2F7),
    surface = Ink,
    onSurface = Color(0xFFF2F2F7),
    surfaceVariant = InkSurface,
    onSurfaceVariant = Color(0xFF9A9AA0),
    surfaceContainer = InkSurface,
    surfaceContainerHigh = InkSurface2,
    surfaceContainerHighest = Color(0xFF27332F),
    outline = Color(0xFF4E5F58),
    outlineVariant = Color(0xFF25322E),
    error = Rose,
    onError = Color(0xFF3A0000),
    errorContainer = Color(0xFF4A1212),
    onErrorContainer = Color(0xFFFFD9D9),
)

private val LightScheme = lightColorScheme(
    primary = Color(0xFF0E7C66),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD9F2EA),
    onPrimaryContainer = Color(0xFF00281F),
    secondary = Color(0xFF4E6B00),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE9F2C4),
    onSecondaryContainer = Color(0xFF131F00),
    tertiary = Color(0xFF8F4A18),
    onTertiary = Color.White,
    background = Paper,
    onBackground = Color(0xFF1C1C1E),
    surface = PaperSurface,
    onSurface = Color(0xFF1C1C1E),
    surfaceVariant = PaperSurface2,
    onSurfaceVariant = Color(0xFF6E6E73),
    surfaceContainer = PaperSurface,
    surfaceContainerHigh = Color(0xFFF7F5F1),
    surfaceContainerHighest = Color(0xFFEFEDE6),
    outline = Color(0xFFC7C7CC),
    outlineVariant = Color(0xFFE5E5EA),
    error = Color(0xFFC0392B),
    onError = Color.White,
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
)

/**
 * 字阶：参考 Apple HIG 的层级对比——大标题更大更紧，正文 15–17sp，说明 11–12sp。
 * 层级靠「字号 + 字距 + 颜色」三者拉开，而不是靠加粗一切。
 */
private val FsTypography = Typography(
    displayLarge = TextStyle(fontSize = 56.sp, lineHeight = 60.sp, fontWeight = FontWeight.Bold, letterSpacing = (-2.2).sp),
    displayMedium = TextStyle(fontSize = 44.sp, lineHeight = 48.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1.6).sp),
    displaySmall = TextStyle(fontSize = 36.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1.1).sp),
    headlineLarge = TextStyle(fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.8).sp),
    headlineMedium = TextStyle(fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.5).sp),
    headlineSmall = TextStyle(fontSize = 21.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp),
    titleLarge = TextStyle(fontSize = 19.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.1).sp),
    titleSmall = TextStyle(fontSize = 14.sp, lineHeight = 19.sp, fontWeight = FontWeight.Medium),
    bodyLarge = TextStyle(fontSize = 17.sp, lineHeight = 24.sp, fontWeight = FontWeight.Normal, letterSpacing = (-0.1).sp),
    bodyMedium = TextStyle(fontSize = 15.sp, lineHeight = 21.sp, fontWeight = FontWeight.Normal),
    bodySmall = TextStyle(fontSize = 13.sp, lineHeight = 19.sp, fontWeight = FontWeight.Normal),
    labelLarge = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
    labelMedium = TextStyle(fontSize = 13.sp, lineHeight = 17.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 15.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.8.sp),
)

@Composable
fun FitShapeTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val scheme = if (darkTheme) DarkScheme else LightScheme
    val palette = if (darkTheme) DarkPalette else LightPalette
    CompositionLocalProvider(LocalFsPalette provides palette) {
        MaterialTheme(colorScheme = scheme, typography = FsTypography, content = content)
    }
}
