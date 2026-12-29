package com.zenkit.video.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.common.designsystem.ZenKitColors
import com.zenkit.common.designsystem.ZenKitTheme

/**
 * 视频应用自己的调色板：沿用 ZenKit 共享色与相册的视觉语言，
 * 补充 tonal 层次（surfaceAlt / surfaceHigh）、柔和强调底色、危险色底、缩略图占位与高光等。
 */
data class VideoPalette(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceAlt: Color,
    val surfaceHigh: Color,
    val text: Color,
    val muted: Color,
    val accent: Color,
    val onAccent: Color,
    val accentSoft: Color,
    val onAccentSoft: Color,
    val danger: Color,
    val dangerSoft: Color,
    val thumbPlaceholder: Color,
    val thumbHighlight: Color,
    val hairline: Color,
)

fun lightVideoPalette(): VideoPalette = VideoPalette(
    isDark = false,
    background = ZenKitColors.LightBackground,
    surface = ZenKitColors.LightSurface,
    surfaceAlt = Color(0xFFF0F1F3),
    surfaceHigh = Color(0xFFFFFFFF),
    text = ZenKitColors.LightText,
    muted = Color(0xFF8B8C90),
    accent = ZenKitColors.Accent,
    onAccent = ZenKitColors.OnAccent,
    accentSoft = Color(0xFFFFF0E1),
    onAccentSoft = Color(0xFFA44E00),
    danger = Color(0xFFD9483F),
    dangerSoft = Color(0xFFFFECEA),
    thumbPlaceholder = Color(0xFFD9DADD),
    thumbHighlight = Color(0xFFECEDEF),
    hairline = Color(0x12000000),
)

fun darkVideoPalette(): VideoPalette = VideoPalette(
    isDark = true,
    background = ZenKitColors.DarkBackground,
    surface = ZenKitColors.DarkSurface,
    surfaceAlt = Color(0xFF343438),
    surfaceHigh = Color(0xFF313135),
    text = ZenKitColors.DarkText,
    muted = ZenKitColors.DarkMuted,
    accent = ZenKitColors.DarkAccent,
    onAccent = ZenKitColors.OnAccent,
    accentSoft = Color(0xFF3D2A1B),
    onAccentSoft = Color(0xFFFFB26B),
    danger = Color(0xFFFF6B61),
    dangerSoft = Color(0xFF3D2523),
    thumbPlaceholder = Color(0xFF2C2C30),
    thumbHighlight = Color(0xFF3B3B40),
    hairline = Color(0x1AFFFFFF),
)

val LocalVideoPalette = staticCompositionLocalOf { lightVideoPalette() }

private fun VideoPalette.toColorScheme(): ColorScheme {
    val base = if (isDark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = accent,
        onPrimary = onAccent,
        primaryContainer = accentSoft,
        onPrimaryContainer = onAccentSoft,
        secondary = accent,
        onSecondary = onAccent,
        secondaryContainer = accentSoft,
        onSecondaryContainer = onAccentSoft,
        background = background,
        onBackground = text,
        surface = surface,
        onSurface = text,
        surfaceVariant = surfaceAlt,
        onSurfaceVariant = muted,
        surfaceContainerLowest = background,
        surfaceContainerLow = surface,
        surfaceContainer = surface,
        surfaceContainerHigh = surfaceHigh,
        surfaceContainerHighest = surfaceHigh,
        outline = muted.copy(alpha = 0.6f),
        outlineVariant = hairline,
        error = danger,
        onError = Color.White,
        errorContainer = dangerSoft,
        onErrorContainer = danger,
    )
}

object VideoShapes {
    val Pill = RoundedCornerShape(50)
    val Badge = Pill
    val Thumb = RoundedCornerShape(14.dp)

    /** 底部面板 / 列表里的行条目（倍速、队列、关闭字幕等）。 */
    val Tile = RoundedCornerShape(14.dp)

    /** 面板内的说明卡片、内嵌操作块。 */
    val Inset = RoundedCornerShape(16.dp)
    val Cover = RoundedCornerShape(18.dp)
    val Card = RoundedCornerShape(20.dp)
    val Sheet = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
}

private val VideoTypography = Typography(
    headlineLarge = TextStyle(fontSize = 30.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    titleLarge = TextStyle(fontSize = 20.sp, lineHeight = 27.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontSize = 14.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 23.sp, fontWeight = FontWeight.Normal),
    bodyMedium = TextStyle(fontSize = 13.sp, lineHeight = 20.sp, fontWeight = FontWeight.Normal),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 17.sp, fontWeight = FontWeight.Normal),
    labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 15.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.2.sp),
)

@Composable
fun VideoTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    ZenKitTheme(darkTheme = darkTheme) {
        val palette = if (darkTheme) darkVideoPalette() else lightVideoPalette()
        MaterialTheme(
            colorScheme = palette.toColorScheme(),
            typography = VideoTypography,
        ) {
            CompositionLocalProvider(
                LocalVideoPalette provides palette,
                content = content,
            )
        }
    }
}
