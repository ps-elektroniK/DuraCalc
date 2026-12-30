package io.github.ps_elektronik.duracalc.ui

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import io.github.ps_elektronik.duracalc.R

enum class ThemeMode(val label: Int) {
    SYSTEM(R.string.theme_system),
    LIGHT(R.string.theme_light),
    DARK(R.string.theme_dark),
}

/** Accent color as hue, saturation and lightness, so it can be adjusted freely. */
data class Accent(val hue: Int, val saturation: Int, val lightness: Int) {
    val color: Color get() = Color.hsl(hue.toFloat(), saturation / 100f, lightness / 100f)

    fun encode() = "$hue,$saturation,$lightness"

    companion object {
        fun decode(text: String?): Accent? {
            val v = text.orEmpty().split(',').mapNotNull { it.toIntOrNull() }
            return if (v.size == 3 && v[0] in 0..359 && v[1] in 0..100 && v[2] in 0..100) Accent(v[0], v[1], v[2]) else null
        }
    }
}

/** Presets for the light and dark design; the first one is the default. */
val LIGHT_ACCENTS = listOf(
    R.string.accent_petrol to Accent(184, 77, 19), R.string.accent_teal to Accent(175, 81, 22),
    R.string.accent_green to Accent(127, 47, 27), R.string.accent_lilac to Accent(256, 45, 45),
)
val DARK_ACCENTS = listOf(
    R.string.accent_ice to Accent(209, 100, 77), R.string.accent_teal to Accent(174, 58, 57),
    R.string.accent_green to Accent(120, 60, 72), R.string.accent_lilac to Accent(254, 100, 85),
)

/** Contrast ratio according to WCAG. */
fun contrast(a: Color, b: Color): Float {
    val x = a.luminance()
    val y = b.luminance()
    return (maxOf(x, y) + 0.05f) / (minOf(x, y) + 0.05f)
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
    val keypad: Color,
    val key: Color,
    val tip: Color,
    val pending: Color,
    /** Background of the numbers in the introduction. */
    val mark: Color,
    val chart: Map<ChartPart, ChartColor>,
)

/** Black or white, whichever is easier to read on [color]. */
private fun onColor(color: Color) = if (color.luminance() > 0.18f) Color.Black else Color.White

/** The dark palette uses pure black surfaces to save power on OLED displays. */
fun palette(dark: Boolean, choice: Accent, chart: Map<ChartPart, Accent> = emptyMap()): Palette {
    val accent = choice.color
    val surface = Color(if (dark) 0xFF000000 else 0xFFFFFFFF)
    val colors = (chartDefaults(dark, choice) + chart).mapValues { (_, value) -> chartColor(value, dark, surface) }
    return if (dark) darkPalette(accent, surface, colors) else lightPalette(accent, surface, colors)
}

private fun darkPalette(accent: Color, surface: Color, chart: Map<ChartPart, ChartColor>) = Palette(
    dark = true,
    background = Color(0xFF000000),
    surface = surface,
    text = Color(0xFFEEF3F2),
    muted = Color(0xFFA9B7B4),
    border = Color(0xFF5A6864),
    line = Color(0xFF2B3533),
    accent = accent,
    onAccent = onColor(accent),
    resultBackground = Color(0xFF000000),
    resultText = accent,
    resultMuted = Color(0xFFC3CECC),
    warnBackground = Color(0xFF000000),
    warnText = Color(0xFFFFC65C),
    warnBorder = Color(0xFFFFC65C),
    keypad = Color(0xFF0B0F0E),
    key = Color(0xFF1B2221),
    tip = Color(0xFF161D1C),
    pending = Color(0xFFFFC65C),
    mark = Color(0xFFFFC65C),
    chart = chart,
)

private fun lightPalette(accent: Color, surface: Color, chart: Map<ChartPart, ChartColor>) = Palette(
    dark = false,
    background = Color(0xFFEDF1F0),
    surface = surface,
    text = Color(0xFF13201F),
    muted = Color(0xFF40524F),
    border = Color(0xFF7F918E),
    line = Color(0xFFCDD8D6),
    accent = accent,
    onAccent = onColor(accent),
    resultBackground = accent,
    resultText = onColor(accent),
    resultMuted = onColor(accent),
    warnBackground = Color(0xFFFBE3B5),
    warnText = Color(0xFF4A3000),
    warnBorder = Color(0xFFFBE3B5),
    keypad = Color(0xFFDDE4E3),
    key = Color(0xFFFFFFFF),
    tip = Color(0xFFDDE8E7),
    pending = Color(0xFF6B4500),
    mark = Color(0xFFE8A317),
    chart = chart,
)

val LocalPalette = staticCompositionLocalOf { palette(false, LIGHT_ACCENTS.first().second) }
