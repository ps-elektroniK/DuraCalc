package io.github.ps_elektronik.duracalc.ui

import androidx.compose.ui.graphics.Color
import io.github.ps_elektronik.duracalc.R
import kotlin.math.cbrt
import kotlin.math.pow
import kotlin.math.sqrt

/** Everything that has its own color in the chart. */
enum class ChartPart(val label: Int) {
    CREDITED(R.string.credited),
    OVERTIME(R.string.overtime),
    BREAK(R.string.break_label),
    SHORT(R.string.break_too_short),
    ADDED(R.string.break_added),
    LIMIT(R.string.over_limit),
    OUTSIDE(R.string.outside_frame),
}

/** Color of a slice; the [edge] keeps colors visible that hardly differ from the background. */
data class ChartColor(val fill: Color, val edge: Color)

internal fun chartColor(value: Accent, dark: Boolean, surface: Color): ChartColor {
    val fill = value.color
    val faint = contrast(fill, surface) < if (dark) 2.6f else 1.5f
    return ChartColor(fill, if (faint) value.copy(lightness = if (dark) 73 else 30).color else fill)
}

/** Perceived difference of two colors (distance in OKLab). */
internal fun difference(a: Color, b: Color): Double {
    fun lab(color: Color): DoubleArray {
        fun linear(v: Float) = if (v <= 0.04045f) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
        val r = linear(color.red)
        val g = linear(color.green)
        val blue = linear(color.blue)
        val l = cbrt(0.4122 * r + 0.5363 * g + 0.0515 * blue)
        val m = cbrt(0.2119 * r + 0.6807 * g + 0.1074 * blue)
        val s = cbrt(0.0883 * r + 0.2817 * g + 0.6300 * blue)
        return doubleArrayOf(
            0.2105 * l + 0.7936 * m - 0.0041 * s,
            1.9780 * l - 2.4286 * m + 0.4506 * s,
            0.0259 * l + 0.7828 * m - 0.8087 * s,
        )
    }
    val x = lab(a)
    val y = lab(b)
    return sqrt(x.indices.sumOf { (x[it] - y[it]).pow(2) })
}

/** Below this difference, two chart colors are hard to tell apart. */
internal const val SIMILAR = 0.09

/** Default colors. Overtime and the daily limit use another color if the accent is too similar. */
internal fun chartDefaults(dark: Boolean, accent: Accent): Map<ChartPart, Accent> {
    fun pick(vararg colors: Accent) = colors.firstOrNull { difference(it.color, accent.color) > 0.15 } ?: colors.last()
    val overtime = if (dark) pick(Accent(115, 62, 71), Accent(74, 84, 68), Accent(60, 82, 68))
    else pick(Accent(111, 51, 63), Accent(70, 75, 45), Accent(48, 90, 50))
    return if (dark) mapOf(
        ChartPart.CREDITED to accent,
        ChartPart.OVERTIME to overtime,
        ChartPart.BREAK to Accent(164, 7, 45),
        ChartPart.SHORT to Accent(4, 100, 67),
        ChartPart.ADDED to if (overtime.hue < 70) Accent(30, 100, 62) else Accent(40, 100, 68),
        ChartPart.LIMIT to pick(Accent(265, 100, 71), Accent(274, 69, 51)),
        ChartPart.OUTSIDE to Accent(0, 75, 32),
    ) else mapOf(
        ChartPart.CREDITED to accent,
        ChartPart.OVERTIME to overtime,
        ChartPart.BREAK to Accent(170, 10, 48),
        ChartPart.SHORT to Accent(3, 71, 41),
        ChartPart.ADDED to Accent(39, 81, 50),
        ChartPart.LIMIT to pick(Accent(269, 52, 51), Accent(315, 65, 42)),
        ChartPart.OUTSIDE to Accent(0, 77, 27),
    )
}

internal fun encodeChart(colors: Map<ChartPart, Accent>): String =
    colors.entries.joinToString(";") { (part, value) -> part.name + "=" + value.encode() }

internal fun decodeChart(text: String): Map<ChartPart, Accent> = text.split(';').mapNotNull { entry ->
    val part = ChartPart.values().firstOrNull { it.name == entry.substringBefore('=') }
    val value = Accent.decode(entry.substringAfter('=', ""))
    if (part != null && value != null) part to value else null
}.toMap()
