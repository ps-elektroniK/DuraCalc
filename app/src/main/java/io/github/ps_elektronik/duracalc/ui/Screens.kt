package io.github.ps_elektronik.duracalc.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.ps_elektronik.duracalc.AppState
import io.github.ps_elektronik.duracalc.BuildConfig
import io.github.ps_elektronik.duracalc.R
import io.github.ps_elektronik.duracalc.SumRow
import io.github.ps_elektronik.duracalc.core.DAY
import io.github.ps_elektronik.duracalc.core.clock
import io.github.ps_elektronik.duracalc.core.duration
import io.github.ps_elektronik.duracalc.core.spanBetween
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
private fun FromInput(state: AppState, title: String, last: Boolean) {
    Heading(title, stringResource(R.string.now), state.live, state::toggleLive)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        DateField(stringResource(R.string.date), state.fromDate, Modifier.weight(1.5f)) { state.setFrom(date = it) }
        ClockField(stringResource(R.string.time), state.fromTime, Modifier.weight(1f), last = last) { state.setFrom(time = it) }
    }
}

@Composable
fun MomentScreen(state: AppState) {
    val sign = if (state.negative) -1L else 1L
    // Days follow the calendar, hours and minutes are exact, also when the clocks change.
    val result = moment(state.fromDate, state.fromTime)
        .plusDays(sign * state.days).plusHours(sign * state.hours).plusMinutes(sign * state.minutes)
    Result(clock(result.hour * 60 + result.minute), result.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)), 64)

    FromInput(state, stringResource(R.string.start), last = false)
    Heading(stringResource(R.string.duration))
    Segments(
        listOf(false to "+ " + stringResource(R.string.add), true to MINUS + " " + stringResource(R.string.subtract)),
        state.negative,
    ) { state.negative = it }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        val m = Modifier.weight(1f)
        NumberField(stringResource(R.string.unit_days), state.days, m, max = 99999, size = 26) { state.days = it }
        NumberField(stringResource(R.string.unit_hours), state.hours, m, size = 26) { state.hours = it }
        NumberField(stringResource(R.string.unit_minutes), state.minutes, m, size = 26, last = true) { state.minutes = it }
    }
}

@Composable
fun CountdownScreen(state: AppState) {
    val span = spanBetween(moment(state.fromDate, state.fromTime), moment(state.toDate, state.toTime))
    val rest = duration(span.restMinutes)
    Result(
        pluralStringResource(R.plurals.days, span.days.toInt(), whole(span.days)),
        if (span.past) stringResource(R.string.ago, rest) else rest, 50,
    )
    FromInput(state, stringResource(R.string.from), last = true)
    Heading(stringResource(R.string.to))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        DateField(stringResource(R.string.date), state.toDate, Modifier.weight(1.5f)) { state.toDate = it }
        ClockField(stringResource(R.string.time), state.toTime, Modifier.weight(1f), last = true) { state.toTime = it }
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

@Composable
fun SumScreen(state: AppState) {
    val total = state.rows.sumOf { (it.hours * 60 + it.minutes) * if (it.negative) -1 else 1 }
    val sign = if (total < 0) MINUS else ""
    val size = abs(total)
    val text = if (state.withDays && size >= DAY) stringResource(R.string.days_short, size / DAY, duration(size % DAY)) else duration(size)
    Result(sign + text, sign + decimal(size / 60.0, 2) + " h", 40)
    Segments(
        listOf(true to stringResource(R.string.with_days), false to stringResource(R.string.hours_only)),
        state.withDays,
    ) { state.withDays = it }

    fun set(index: Int, row: SumRow) {
        state.rows = state.rows.mapIndexed { i, old -> if (i == index) row else old }
    }
    state.rows.forEachIndexed { i, row ->
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            SquareButton(null, if (row.negative) MINUS else "+", stringResource(R.string.toggle_sign), row.negative) {
                set(i, state.rows[i].copy(negative = !row.negative))
            }
            NumberField("", row.hours, Modifier.weight(1f), size = 22) { set(i, state.rows[i].copy(hours = it)) }
            Label("h", size = 15, color = LocalPalette.current.muted)
            NumberField("", row.minutes, Modifier.weight(1f), size = 22, last = i == state.rows.lastIndex) {
                set(i, state.rows[i].copy(minutes = it))
            }
            Label("min", size = 15, color = LocalPalette.current.muted)
            SquareButton(R.drawable.ic_close, "", stringResource(R.string.delete_row), false) {
                state.rows = state.rows.filterIndexed { j, _ -> j != i }
            }
        }
    }
    ActionButton(stringResource(R.string.add_row)) { state.rows = state.rows + SumRow() }
}

@Composable
fun SettingsScreen(state: AppState) {
    val dark = LocalPalette.current.dark
    Heading(stringResource(R.string.design))
    Segments(ThemeMode.values().map { it to stringResource(it.label) }, state.theme) { state.choose(it) }
    Heading(stringResource(R.string.accent))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Accent.values().forEach {
            Swatch(stringResource(it.label), if (dark) it.dark else it.light, it == state.accent, Modifier.weight(1f)) { state.choose(it) }
        }
    }
    Heading(stringResource(R.string.about))
    Note(stringResource(R.string.about_text))
    Note(stringResource(R.string.version, BuildConfig.VERSION_NAME))
}
