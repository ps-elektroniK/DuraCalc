package io.github.ps_elektronik.duracalc.ui

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import io.github.ps_elektronik.duracalc.R

enum class ThemeMode(val label: Int) {
    SYSTEM(R.string.theme_system),
    LIGHT(R.string.theme_light),
    DARK(R.string.theme_dark),
}

enum class Accent(val light: Color, val dark: Color, val label: Int) {
    STANDARD(Color(0xFF0B4F54), Color(0xFF8CC8FF), R.string.accent_standard),
    TEAL(Color(0xFF0B665E), Color(0xFF4FD1C5), R.string.accent_teal),
    GREEN(Color(0xFF24642B), Color(0xFF8BE28B), R.string.accent_green),
    LILAC(Color(0xFF5B3FA6), Color(0xFFC3B1FF), R.string.accent_lilac),
}

data class Palette(
    val dark: Boolean,
    val background: Color,
    val surface: Color,
    val text: Color,
    val muted: Color,
    val border: Color,
    val line: Color,
    val accent: Color,
    val onAccent: Color,
    val resultBackground: Color,
    val resultText: Color,
    val resultMuted: Color,
    val warnBackground: Color,
    val warnText: Color,
    val warnBorder: Color,
    val chartBreak: Color,
    val chartOutside: Color,
)

/** The dark palette uses pure black surfaces to save power on OLED displays. */
fun palette(dark: Boolean, accent: Accent): Palette = if (dark) Palette(
    dark = true,
    background = Color(0xFF000000),
    surface = Color(0xFF000000),
    text = Color(0xFFEEF3F2),
    muted = Color(0xFFA9B7B4),
    border = Color(0xFF5A6864),
    line = Color(0xFF2B3533),
    accent = accent.dark,
    onAccent = Color(0xFF000000),
    resultBackground = Color(0xFF000000),
    resultText = accent.dark,
    resultMuted = Color(0xFFC3CECC),
    warnBackground = Color(0xFF000000),
    warnText = Color(0xFFFFC65C),
    warnBorder = Color(0xFFFFC65C),
    chartBreak = Color(0xFF6A7975),
    chartOutside = Color(0xFFE9EFED),
) else Palette(
    dark = false,
    background = Color(0xFFEDF1F0),
    surface = Color(0xFFFFFFFF),
    text = Color(0xFF13201F),
    muted = Color(0xFF40524F),
    border = Color(0xFF7F918E),
    line = Color(0xFFCDD8D6),
    accent = accent.light,
    onAccent = Color(0xFFFFFFFF),
    resultBackground = accent.light,
    resultText = Color(0xFFFFFFFF),
    resultMuted = Color(0xFFE3EDEC),
    warnBackground = Color(0xFFFBE3B5),
    warnText = Color(0xFF4A3000),
    warnBorder = Color(0xFFFBE3B5),
    chartBreak = Color(0xFF6F8783),
    chartOutside = Color(0xFFB4D0E2),
)

val LocalPalette = staticCompositionLocalOf { palette(false, Accent.STANDARD) }
