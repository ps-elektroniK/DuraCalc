package io.github.ps_elektronik.duracalc.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import io.github.ps_elektronik.duracalc.BuildConfig
import io.github.ps_elektronik.duracalc.R
import io.github.ps_elektronik.duracalc.Screen
import io.github.ps_elektronik.duracalc.core.DAY
import io.github.ps_elektronik.duracalc.core.SumPart
import io.github.ps_elektronik.duracalc.core.SumUnit
import io.github.ps_elektronik.duracalc.core.clock
import io.github.ps_elektronik.duracalc.core.duration
import io.github.ps_elektronik.duracalc.core.spanBetween
import java.text.DecimalFormatSymbols
import java.text.NumberFormat
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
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

private fun moment(date: LocalDate, minutes: Int): ZonedDateTime =
    ZonedDateTime.of(date, LocalTime.of(minutes / 60, minutes % 60), ZoneId.systemDefault())

@Composable
private fun FromInput(state: AppState, title: String, next: String) {
    Heading(title, stringResource(R.string.now), state.live, state::toggleLive)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        DateField(stringResource(R.string.date), state.fromDate, Modifier.weight(1.5f)) { state.setFrom(date = it) }
        ClockField("from", stringResource(R.string.time), state.fromTime, Modifier.weight(1f), now = true, next = next) { state.setFrom(time = it) }
    }
}

@Composable
fun ColumnScope.MomentScreen(state: AppState) {
    val sign = if (state.negative) -1L else 1L
    // Days follow the calendar, hours and minutes are exact, also when the clocks change.
    val result = moment(state.fromDate, state.fromTime)
        .plusDays(sign * state.days).plusHours(sign * state.hours).plusMinutes(sign * state.minutes)
    Result(clock(result.hour * 60 + result.minute), result.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)), 56)
    Body {
        FromInput(state, stringResource(R.string.start), next = "days")
        Heading(stringResource(R.string.duration))
        Segments(
            listOf(false to "+ " + stringResource(R.string.add), true to MINUS + " " + stringResource(R.string.subtract)),
            state.negative,
        ) { state.negative = it }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val m = Modifier.weight(1f)
            NumberField("days", stringResource(R.string.unit_days), state.days, m, 26, max = 99999, next = "hours") { state.days = it }
            NumberField("hours", stringResource(R.string.unit_hours), state.hours, m, 26, next = "minutes") { state.hours = it }
            NumberField("minutes", stringResource(R.string.unit_minutes), state.minutes, m, 26) { state.minutes = it }
        }
    }
}

@Composable
fun ColumnScope.CountdownScreen(state: AppState) {
    val span = spanBetween(moment(state.fromDate, state.fromTime), moment(state.toDate, state.toTime))
    val rest = duration(span.restMinutes)
    Result(
        pluralStringResource(R.plurals.days, span.days.toInt(), whole(span.days)),
        if (span.past) stringResource(R.string.ago, rest) else rest, 46,
    )
    Body {
        FromInput(state, stringResource(R.string.from), next = "to")
        Heading(stringResource(R.string.to))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DateField(stringResource(R.string.date), state.toDate, Modifier.weight(1.5f)) { state.toDate = it }
            ClockField("to", stringResource(R.string.time), state.toTime, Modifier.weight(1f)) { state.toTime = it }
        }
        val parts = buildList {
            if (span.years > 0) add(pluralStringResource(R.plurals.years, span.years, span.years))
            if (span.months > 0) add(pluralStringResource(R.plurals.months, span.months, span.months))
            add(pluralStringResource(R.plurals.days, span.restDays, span.restDays.toString()))
        }
        Values(
            listOf(
                stringResource(R.string.years_months) to parts.joinToString(" "),
                stringResource(R.string.weeks) to stringResource(R.string.weeks_value, whole(span.days / 7), (span.days % 7).toInt()),
                stringResource(R.string.only_hours) to whole(span.totalMinutes / 60) + " h",
                stringResource(R.string.only_minutes) to whole(span.totalMinutes) + " min",
            ),
        )
    }
}

@Composable
private fun partText(part: SumPart): String {
    val digits = part.digits.replace('.', DecimalFormatSymbols.getInstance().decimalSeparator)
    return when (part.unit) {
        null -> digits
        SumUnit.DAYS -> pluralStringResource(R.plurals.days, if (part.digits == "1") 1 else 2, digits)
        SumUnit.HOURS -> "$digits h"
        SumUnit.MINUTES -> "$digits min"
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
fun ColumnScope.SumScreen(state: AppState) {
    val p = LocalPalette.current
    val total = state.sum.total
    val sign = if (total < 0) MINUS else ""
    val size = abs(total)
    val text = if (state.withDays && size >= DAY) stringResource(R.string.days_short, (size / DAY).toInt(), duration(size % DAY)) else duration(size)
    Result(sign + text, sign + decimal(size / 60.0, 2) + " h", 36) { DaysSwitch(state.withDays) { state.withDays = it } }

    Column(
        Modifier.weight(1f).fillMaxWidth().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .background(p.surface, FieldShape)
                .border(2.dp, p.accent, FieldShape)
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.CenterEnd,
        ) {
            // Reversed, so the end of a long calculation stays visible.
            Row(
                Modifier.horizontalScroll(rememberScrollState(), reverseScrolling = true),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                state.sum.terms.forEachIndexed { i, term ->
                    if (i > 0 || term.negative) Label(if (term.negative) MINUS else "+", size = 24, color = p.accent)
                    term.parts.forEach { Label(partText(it), size = 24, color = if (it.unit == null) p.pending else p.text) }
                }
                Box(Modifier.width(2.dp).height(28.dp).background(p.accent))
            }
        }
        val hint = when {
            state.sum.needsUnit -> stringResource(R.string.hint_unit)
            state.sum.terms.isEmpty() -> stringResource(R.string.hint_example)
            else -> ""
        }
        Label(hint, Modifier.fillMaxWidth(), size = 15, color = if (state.sum.needsUnit) p.pending else p.muted, align = TextAlign.End)
    }
}

@Composable
fun ColumnScope.SettingsScreen(state: AppState) = Body {
    Heading(stringResource(R.string.design))
    Segments(ThemeMode.values().map { it to stringResource(it.label) }, state.theme) { state.choose(it) }
    Heading(stringResource(R.string.accent))
    ActionButton(stringResource(R.string.choose_accent)) { state.open(Screen.ACCENT) }
    Heading(stringResource(R.string.about))
    Note(stringResource(R.string.about_text))
    Note(stringResource(R.string.version, BuildConfig.VERSION_NAME))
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
