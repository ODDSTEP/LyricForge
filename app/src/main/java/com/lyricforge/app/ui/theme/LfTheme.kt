package com.lyricforge.app.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowInsetsControllerCompat

/**
 * 视觉令牌，逐项取自 SmartisanMusic-Revived 的 values/colors.xml、values-night/colors.xml
 * 与 values/smartisan_tokens.xml（见各字段注释的原始资源名），不自行发明色值。
 */
@Immutable
data class LfPalette(
    val pageBackground: Color,      // page_background
    val barBackground: Color,       // title_bar_background
    val cardSurface: Color,         // surface_card
    val cardBorder: Color,          // group_list_single_with_border stroke #14000000
    val surfaceSoft: Color,         // surface_raised
    val rowPressed: Color,          // list_selection_background
    val sectionHeaderBg: Color,     // smartlist_header_bg.png（浅 #FBFBFB / 夜 #292C31）
    val rowHighlight: Color,        // list_selection_background（选中行）
    val loopHighlight: Color,       // 自用：循环中区间高亮
    val titleColor: Color,          // title_color（顶栏标题）
    val sectionHeaderText: Color,   // title_text_color（分组标题文字）
    val sectionTitleColor: Color,   // setting_item_summary_text_color
    val textPrimary: Color,         // setting_item_text_color
    val textSecondary: Color,       // list_text_color_small
    val textTertiary: Color,        // text_tertiary
    val textPlaceholder: Color,     // text_placeholder
    val divider: Color,             // listview_divider_color
    val accentRed: Color,           // playing_red
    val actionBlue: Color,          // accent_blue / panel_action_text
    val disabled: Color,            // text_disabled_gray
    val waveformBar: Color,
    val inputBorder: Color,         // input_border
)

private val LightPalette = LfPalette(
    pageBackground = Color(0xFFFFFFFF),
    barBackground = Color(0xFFFFFFFF),
    cardSurface = Color(0xFFFFFFFF),
    cardBorder = Color(0x14000000),
    surfaceSoft = Color(0xFFF7F8F9),
    rowPressed = Color(0xFFE5EEFF),
    sectionHeaderBg = Color(0xFFFBFBFB),
    rowHighlight = Color(0xFFE5EEFF),
    loopHighlight = Color(0xFFFBECEC),
    titleColor = Color(0xFF99000000),
    sectionHeaderText = Color(0xFF9A000000),
    sectionTitleColor = Color(0x80000000),
    textPrimary = Color(0xFF353539),
    textSecondary = Color(0xFFA4A7AC),
    textTertiary = Color(0x66000000),
    textPlaceholder = Color(0xFFDBDBDB),
    divider = Color(0xFFEBEBEB),
    accentRed = Color(0xFFE64040),
    actionBlue = Color(0xFF4A69B3),
    disabled = Color(0xFFC8C8C8),
    waveformBar = Color(0xFFD3D5D8),
    inputBorder = Color(0xFFE2E2E2),
)

private val DarkPalette = LfPalette(
    pageBackground = Color(0xFF25282D),
    barBackground = Color(0xFF292C31),
    cardSurface = Color(0xFF34373C),
    cardBorder = Color(0x14FFFFFF),
    surfaceSoft = Color(0xFF41464D),
    rowPressed = Color(0xFF26384F),
    sectionHeaderBg = Color(0xFF292C31),
    rowHighlight = Color(0xFF26384F),
    loopHighlight = Color(0xFF4A3032),
    titleColor = Color(0xFFF2F2F2),
    sectionHeaderText = Color(0xFFF2F2F2),
    sectionTitleColor = Color(0xFF9FA1A4),
    textPrimary = Color(0xFFF2F2F2),
    textSecondary = Color(0xFF9FA1A4),
    textTertiary = Color(0xFF9FA1A4),
    textPlaceholder = Color(0xFF717377),
    divider = Color(0xFF3A3D42),
    accentRed = Color(0xFFE64040),
    actionBlue = Color(0xFF84A9F0),
    disabled = Color(0xFF717377),
    waveformBar = Color(0xFF555A62),
    inputBorder = Color(0xFF404348),
)

val LocalLfPalette = staticCompositionLocalOf { LightPalette }

object LfTheme {
    val palette: LfPalette
        @Composable get() = LocalLfPalette.current
}

@Suppress("DEPRECATION") // statusBarColor / navigationBarColor 在旧系统仍需显式设置
@Composable
fun LfTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val palette = if (dark) DarkPalette else LightPalette

    // 状态栏与顶栏同色（原版 title_bar_background），日间深色图标 / 夜间浅色图标，
    // 状态栏与顶栏之间没有色差分界；内容统一在状态栏下方绘制。
    val context = LocalContext.current
    val window = (context as? Activity)?.window
    LaunchedEffect(dark, palette, window) {
        if (window != null) {
            window.statusBarColor = palette.barBackground.toArgb()
            window.navigationBarColor = palette.barBackground.toArgb()
            WindowInsetsControllerCompat(window, window.decorView).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }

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
