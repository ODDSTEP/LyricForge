package com.lyricforge.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * 视觉令牌，对齐 SmartisanMusic-Revived 的配色：
 * 日间白底 + #cc000000 主文字 + #e64040 品牌红 + #4a69b3 操作蓝 + #e9e9e9 细分隔线；
 * 夜间炭灰底（#25282d 页底 / #34373c 表面 / #f2f2f2 主文字），保持同一套层级。
 */
@Immutable
data class LfPalette(
    val pageBackground: Color,
    val barBackground: Color,
    val surfaceSoft: Color,
    val rowHighlight: Color,
    val loopHighlight: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val textPlaceholder: Color,
    val divider: Color,
    val accentRed: Color,
    val actionBlue: Color,
    val disabled: Color,
    val waveformBar: Color,
    val inputBorder: Color,
)

private val LightPalette = LfPalette(
    pageBackground = Color(0xFFFFFFFF),
    barBackground = Color(0xFFFFFFFF),
    surfaceSoft = Color(0xFFF7F8F9),
    rowHighlight = Color(0xFFF2F4F7),
    loopHighlight = Color(0xFFFBECEC),
    textPrimary = Color(0xCC000000),
    textSecondary = Color(0x66000000),
    textTertiary = Color(0x99000000),
    textPlaceholder = Color(0xFFDBDBDB),
    divider = Color(0xFFE9E9E9),
    accentRed = Color(0xFFE64040),
    actionBlue = Color(0xFF4A69B3),
    disabled = Color(0xFFC8C8C8),
    waveformBar = Color(0xFFD3D5D8),
    inputBorder = Color(0xFFE2E2E2),
)

private val DarkPalette = LfPalette(
    pageBackground = Color(0xFF25282D),
    barBackground = Color(0xFF292C31),
    surfaceSoft = Color(0xFF34373C),
    rowHighlight = Color(0xFF34373C),
    loopHighlight = Color(0xFF4A3032),
    textPrimary = Color(0xFFF2F2F2),
    textSecondary = Color(0xFF9FA1A4),
    textTertiary = Color(0xFFBFC1C4),
    textPlaceholder = Color(0xFF717377),
    divider = Color(0xFF3A3D42),
    accentRed = Color(0xFFE64040),
    actionBlue = Color(0xFF84A9F0),
    disabled = Color(0xFF717377),
    waveformBar = Color(0xFF4A4E55),
    inputBorder = Color(0xFF404348),
)

val LocalLfPalette = staticCompositionLocalOf { LightPalette }

object LfTheme {
    val palette: LfPalette
        @Composable get() = LocalLfPalette.current
}

@Composable
fun LfTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val palette = if (dark) DarkPalette else LightPalette
    val scheme = if (dark) {
        darkColorScheme(
            primary = palette.accentRed,
            onPrimary = Color.White,
            background = palette.pageBackground,
            onBackground = palette.textPrimary,
            surface = palette.pageBackground,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceSoft,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.divider,
        )
    } else {
        lightColorScheme(
            primary = palette.accentRed,
            onPrimary = Color.White,
            background = palette.pageBackground,
            onBackground = palette.textPrimary,
            surface = palette.pageBackground,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceSoft,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.divider,
        )
    }
    CompositionLocalProvider(LocalLfPalette provides palette) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
