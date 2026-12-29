package io.github.ps_elektronik.duracalc.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.ps_elektronik.duracalc.AppState
import io.github.ps_elektronik.duracalc.R
import io.github.ps_elektronik.duracalc.Screen
import io.github.ps_elektronik.duracalc.core.CalcError
import io.github.ps_elektronik.duracalc.core.CalcInput
import io.github.ps_elektronik.duracalc.core.CalcMoment
import io.github.ps_elektronik.duracalc.core.CalcPart
import io.github.ps_elektronik.duracalc.core.CalcResult
import io.github.ps_elektronik.duracalc.core.CalcUnit
import io.github.ps_elektronik.duracalc.core.DAY
import io.github.ps_elektronik.duracalc.core.Span
import io.github.ps_elektronik.duracalc.core.clock
import io.github.ps_elektronik.duracalc.core.duration
import java.text.DecimalFormatSymbols
import java.text.NumberFormat
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.abs

internal const val MINUS = "\u2212"

internal fun decimal(value: Double, digits: Int): String = NumberFormat.getNumberInstance().run {
    minimumFractionDigits = digits
    maximumFractionDigits = 2
    format(value)
}

private fun whole(value: Long): String = NumberFormat.getIntegerInstance().format(value)

private fun two(value: Int) = value.toString().padStart(2, '0')

/** 17:45 28.12.26; other centuries are written out. */
private fun momentText(moment: CalcMoment): String {
    val year = moment.date.year
    val short = if (year in 2000..2099) two(year % 100) else year.toString()
    return clock(moment.minute) + " " + two(moment.date.dayOfMonth) + "." + two(moment.date.monthValue) + "." + short
}

@Composable
private fun partText(part: CalcPart): String {
    val digits = part.digits.replace('.', DecimalFormatSymbols.getInstance().decimalSeparator)
    val count = if (part.digits == "1") 1 else 2
    return when (part.unit) {
        null -> digits
        CalcUnit.MINUTES -> "$digits min"
        CalcUnit.HOURS -> "$digits h"
        CalcUnit.DAYS -> pluralStringResource(R.plurals.days, count, digits)
        CalcUnit.WEEKS -> pluralStringResource(R.plurals.weeks, count, digits)
        CalcUnit.MONTHS -> pluralStringResource(R.plurals.months, count, digits)
        CalcUnit.YEARS -> pluralStringResource(R.plurals.years, count, digits)
    }
}

/** Small switch inside the result tile: with days or hours only. */
@Composable
private fun DaysSwitch(withDays: Boolean, onChange: (Boolean) -> Unit) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(22.dp)
    Row(Modifier.clip(shape).border(1.5.dp, p.resultText, shape)) {
        listOf(true to stringResource(R.string.with_days), false to stringResource(R.string.unit_hours)).forEach { (value, text) ->
            val active = value == withDays
            Box(
                Modifier
                    .background(if (active) p.resultText else Color.Transparent)
                    .selectable(selected = active, role = Role.RadioButton) { onChange(value) }
                    .heightIn(min = 44.dp)
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) { Label(text, size = 14, weight = FontWeight.SemiBold, color = if (active) p.resultBackground else p.resultText) }
        }
    }
}

@Composable
private fun CalcResultTile(state: AppState, result: CalcResult?) {
    if (result is CalcResult.At) {
        val time = result.time
        Result(clock(time.hour * 60 + time.minute), time.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)), 48)
        return
    }
    val length = result as? CalcResult.Length
    val total = length?.total ?: 0L
    val size = abs(total)
    // Between two moments, days follow the calendar.
    val days = length?.span?.days ?: (size / DAY)
    val rest = length?.span?.restMinutes?.toLong() ?: (size % DAY)
    val sign = if (total < 0) MINUS else ""
    val text = if (state.withDays && days > 0) stringResource(R.string.days_short, whole(days), duration(rest)) else duration(size)
    Result(sign + text, sign + decimal(size / 60.0, 2) + " h", if (text.length > 16) 30 else 36) {
        DaysSwitch(state.withDays) { state.withDays = it }
    }
}

@Composable
private fun CalcLine(input: CalcInput) {
    val p = LocalPalette.current
    val size = if (input.terms.count { it.moment != null } > 1) 17 else 21
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .background(p.surface, FieldShape)
            .border(2.dp, p.accent, FieldShape)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterEnd,
    ) {
        // Reversed, so the end of a long calculation stays visible.
        Row(
            Modifier.horizontalScroll(rememberScrollState(), reverseScrolling = true),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            input.terms.forEachIndexed { i, term ->
                if (i > 0 || term.negative) Label(if (term.negative) MINUS else "+", size = size, color = p.accent)
                term.moment?.let {
                    Label(momentText(it), Modifier.background(p.tip, RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 5.dp), size = size)
                }
                term.parts.forEach { Label(partText(it), size = size, color = if (it.unit == null) p.pending else p.text) }
            }
            Box(Modifier.width(2.dp).height(26.dp).background(p.accent))
        }
    }
}

private fun message(error: CalcError): Int = when (error) {
    CalcError.ADD_MOMENTS -> R.string.error_add_moments
    CalcError.SUBTRACT_MOMENT -> R.string.error_subtract_moment
    CalcError.NEEDS_SIGN -> R.string.error_needs_sign
    CalcError.NEEDS_UNIT -> R.string.error_needs_unit
    CalcError.NEEDS_NUMBER -> R.string.error_needs_number
    CalcError.NEEDS_MOMENT -> R.string.error_needs_moment
    CalcError.WHOLE_ONLY -> R.string.error_whole_only
    CalcError.NO_SUCH_TIME -> R.string.error_no_such_time
}

@Composable
fun ColumnScope.CalcScreen(state: AppState) {
    val p = LocalPalette.current
    val input = state.calc
    val result = input.evaluate(ZoneId.systemDefault())
    CalcResultTile(state, result)
    Body {
        CalcLine(input)
        val error = input.error
        val hint = when {
            error != null -> message(error)
            input.needsUnit -> if (state.moreUnits) R.string.hint_unit_short else R.string.hint_unit
            input.terms.isEmpty() -> R.string.hint_example
            input.needsTime -> R.string.hint_time
            else -> null
        }
        if (hint != null) Label(
            stringResource(hint), Modifier.fillMaxWidth(), size = 15,
            color = if (error != null || input.needsUnit) p.pending else p.muted, align = TextAlign.End,
        )
        val span = (result as? CalcResult.Length)?.span
        if (span != null) SpanValues(span)
    }
}

@Composable
private fun SpanValues(span: Span) {
    val parts = buildList {
        if (span.years > 0) add(pluralStringResource(R.plurals.years, span.years, span.years.toString()))
        if (span.months > 0) add(pluralStringResource(R.plurals.months, span.months, span.months.toString()))
        add(pluralStringResource(R.plurals.days, span.restDays, span.restDays.toString()))
    }
    Values(
        listOf(
            stringResource(R.string.years_months) to parts.joinToString(" "),
            stringResource(R.string.unit_weeks) to stringResource(R.string.weeks_value, whole(span.days / 7), (span.days % 7).toInt()),
            stringResource(R.string.only_minutes) to whole(span.totalMinutes) + " min",
        ),
    )
}

@Composable
fun ColumnScope.SettingsScreen(state: AppState) = Body {
    Heading(stringResource(R.string.design))
    Segments(ThemeMode.values().map { it to stringResource(it.label) }, state.theme) { state.choose(it) }
    Heading(stringResource(R.string.accent))
    ActionButton(stringResource(R.string.choose_accent)) { state.open(Screen.ACCENT) }
    Heading(stringResource(R.string.info))
    ActionButton(stringResource(R.string.about)) { state.open(Screen.ABOUT) }
}

/** Edits the accent of the design that is currently shown; switching the design switches the accent as well. */
@Composable
fun ColumnScope.AccentScreen(state: AppState) {
    val p = LocalPalette.current
    val dark = p.dark
    val accent = if (dark) state.darkAccent else state.lightAccent
    fun set(value: Accent) = state.choose(value, dark)
    Result(clock(930), stringResource(R.string.accent_sample), 46)
    Body {
        Segments(
            listOf(ThemeMode.LIGHT to stringResource(R.string.for_light), ThemeMode.DARK to stringResource(R.string.for_dark)),
            if (dark) ThemeMode.DARK else ThemeMode.LIGHT,
        ) { state.choose(it) }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            (if (dark) DARK_ACCENTS else LIGHT_ACCENTS).forEach { (label, preset) ->
                Swatch(stringResource(label), preset.color, preset == accent, Modifier.weight(1f)) { set(preset) }
            }
        }
        ColorSlider(stringResource(R.string.hue), accent.hue, 359, (0..359 step 30).map { Accent(it, 80, 55).color } + Accent(359, 80, 55).color) {
            set(accent.copy(hue = it))
        }
        ColorSlider(stringResource(R.string.saturation), accent.saturation, 100, listOf(accent.copy(saturation = 0).color, accent.copy(saturation = 100).color)) {
            set(accent.copy(saturation = it))
        }
        ColorSlider(stringResource(R.string.lightness), accent.lightness, 100, listOf(Color.Black, accent.copy(lightness = 50).color, Color.White)) {
            set(accent.copy(lightness = it))
        }
        if (contrast(p.accent, p.surface) >= 4.5f) Note(stringResource(R.string.contrast_good))
        else Warning(listOf(stringResource(if (dark) R.string.contrast_dark else R.string.contrast_light)))
    }
}
