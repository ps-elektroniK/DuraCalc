package io.github.ps_elektronik.duracalc.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.ps_elektronik.duracalc.AppState
import io.github.ps_elektronik.duracalc.R
import io.github.ps_elektronik.duracalc.Screen
import io.github.ps_elektronik.duracalc.core.CalcError
import io.github.ps_elektronik.duracalc.core.CalcMoment
import io.github.ps_elektronik.duracalc.core.CalcLine
import io.github.ps_elektronik.duracalc.core.CalcOp
import io.github.ps_elektronik.duracalc.core.CalcResult
import io.github.ps_elektronik.duracalc.core.CalcToken
import io.github.ps_elektronik.duracalc.core.CalcUnit
import io.github.ps_elektronik.duracalc.core.ClockChange
import io.github.ps_elektronik.duracalc.core.DAY
import io.github.ps_elektronik.duracalc.core.MonthDays
import io.github.ps_elektronik.duracalc.core.Span
import io.github.ps_elektronik.duracalc.core.clock
import io.github.ps_elektronik.duracalc.core.duration
import io.github.ps_elektronik.duracalc.core.monthDays
import java.text.DecimalFormatSymbols
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.abs

internal const val MINUS = "\u2212"

internal fun decimal(value: Double, min: Int, max: Int = 2): String = NumberFormat.getNumberInstance().run {
    minimumFractionDigits = min
    maximumFractionDigits = max
    format(value)
}

private fun whole(value: Long): String = NumberFormat.getIntegerInstance().format(value)

private fun two(value: Int) = value.toString().padStart(2, '0')

/** 28.12.26; other centuries are written out. */
private fun dateText(date: LocalDate): String {
    val year = if (date.year in 2000..2099) two(date.year % 100) else date.year.toString()
    return two(date.dayOfMonth) + "." + two(date.monthValue) + "." + year
}

/** 17:45 28.12.26, or only the date. */
private fun momentText(moment: CalcMoment): String =
    listOfNotNull(moment.minute?.let { clock(it) }, dateText(moment.date)).joinToString("  ")

internal fun sign(op: CalcOp): String = when (op) {
    CalcOp.PLUS -> "+"
    CalcOp.MINUS -> MINUS
    CalcOp.TIMES -> "\u2022"
    CalcOp.DIVIDE -> "\u00F7"
    CalcOp.OPEN -> "("
    CalcOp.CLOSE -> ")"
}

@Composable
private fun amountText(part: CalcToken.Number): String {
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

/** Small switch next to the result: with days or hours only. */
@Composable
private fun DaysSwitch(withDays: Boolean, onChange: (Boolean) -> Unit) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(22.dp)
    Row(Modifier.clip(shape).border(1.5.dp, p.accent, shape)) {
        listOf(true to stringResource(R.string.with_days), false to stringResource(R.string.unit_hours)).forEach { (value, text) ->
            val active = value == withDays
            Box(
                Modifier
                    .background(if (active) p.accent else Color.Transparent)
                    .selectable(selected = active, role = Role.RadioButton) { onChange(value) }
                    .heightIn(min = 40.dp)
                    .padding(horizontal = 11.dp),
                contentAlignment = Alignment.Center,
            ) { Label(text, size = 13, weight = FontWeight.SemiBold, color = if (active) p.onAccent else p.accent) }
        }
    }
}

/** Result below the line; muted as long as the calculation is incomplete. */
@Composable
private fun CalcResultLine(state: AppState, result: CalcResult?, complete: Boolean) {
    val p = LocalPalette.current
    val value: String
    val detail: String
    var size = 42
    when (result) {
        is CalcResult.At -> {
            value = clock(result.time.hour * 60 + result.time.minute)
            detail = result.time.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL))
        }
        is CalcResult.Ratio -> {
            value = decimal(result.value, 0)
            detail = stringResource(R.string.ratio)
        }
        else -> {
            val length = result as? CalcResult.Length
            val total = length?.total ?: 0L
            val minutes = abs(total)
            // Between two moments, days follow the calendar.
            val days = length?.span?.days ?: (minutes / DAY)
            val rest = length?.span?.restMinutes?.toLong() ?: (minutes % DAY)
            val sign = if (total < 0) MINUS else ""
            value = sign + if (state.withDays && days > 0) stringResource(R.string.days_short, whole(days), duration(rest)) else duration(minutes)
            detail = sign + decimal(minutes / 60.0, 2) + " h"
            size = if (value.length > 16) 30 else 36
        }
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp)) {
        Box(Modifier.fillMaxWidth().height(2.5.dp).background(p.text))
        Column(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 10.dp).semantics { liveRegion = LiveRegionMode.Polite }) {
            Label(
                value, Modifier.fillMaxWidth(), size = size, weight = FontWeight.SemiBold,
                color = if (complete && state.calc.tokens.isNotEmpty()) p.accent else p.muted, align = TextAlign.End,
            )
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                if (result !is CalcResult.At && result !is CalcResult.Ratio) DaysSwitch(state.withDays) { state.withDays = it }
                Label(detail, Modifier.weight(1f), color = p.muted, align = TextAlign.End)
            }
        }
    }
}

/** One line of the calculation. Tapping it selects it for changes. */
@Composable
private fun CalcLineRow(state: AppState, index: Int, line: CalcLine, active: Boolean, alone: Boolean) {
    val p = LocalPalette.current
    val input = state.calc
    val selected = input.line == index
    val part = input.tokens.subList(line.from, line.to)
    val texts = part.map {
        when (it) {
            is CalcToken.Number -> amountText(it)
            is CalcToken.Moment -> momentText(it.moment)
            is CalcToken.Sign -> sign(it.op)
        }
    }
    val length = texts.sumOf { it.length + 1 }
    val size = if (length > 35) 15 else if (length > 26) 17 else 20
    val text = buildAnnotatedString {
        part.forEachIndexed { i, token ->
            val op = (token as? CalcToken.Sign)?.op
            val afterOpen = (part.getOrNull(i - 1) as? CalcToken.Sign)?.op == CalcOp.OPEN
            if (i > 0 && !afterOpen && op != CalcOp.CLOSE) append(" ")
            val bracket = op == CalcOp.OPEN || op == CalcOp.CLOSE
            // Lines break between amounts, never inside of one.
            withStyle(SpanStyle(color = if (op == null || bracket) p.text else p.accent)) { append(texts[i].replace(' ', '\u00A0')) }
        }
    }
    val between = if (alone) null else input.lineResult(line, state.zone) as? CalcResult.Length
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 38.dp)
            .background(if (selected) p.tip else Color.Transparent)
            .clickable(onClickLabel = stringResource(R.string.change_line)) {
                state.moreUnits = false
                state.calc = input.select(index)
            }
            .padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val op = line.sign ?: if (index > 0) CalcOp.PLUS else null
        Label(op?.let { sign(it) }.orEmpty(), Modifier.width(22.dp), size = 21, weight = FontWeight.SemiBold, color = p.accent)
        if (selected) Box(
            Modifier
                .heightIn(min = 34.dp)
                .clip(RoundedCornerShape(17.dp))
                .background(p.surface)
                .border(1.5.dp, p.accent, RoundedCornerShape(17.dp))
                .clickable(role = Role.Button) { state.calc = input.removeLine(index, state.zone) }
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center,
        ) { Label(stringResource(R.string.remove), size = 14, weight = FontWeight.SemiBold, color = p.accent) }
        BasicText(
            text = text,
            modifier = Modifier.weight(1f),
            style = TextStyle(
                color = p.text, fontSize = size.sp, lineHeight = (size * 1.3f).sp,
                fontWeight = FontWeight.Medium, textAlign = TextAlign.End, fontFeatureSettings = "tnum",
            ),
        )
        if (active) Box(Modifier.width(2.dp).height(24.dp).background(p.accent))
        if (between != null) Label(
            "= " + (if (between.total < 0) MINUS else "") + short(abs(between.total).toInt()), size = 15, color = p.muted,
        )
    }
}

/** The calculation as on paper: one line per value, a rule and the result. */
@Composable
private fun CalcSheet(state: AppState, result: CalcResult?, complete: Boolean) {
    val p = LocalPalette.current
    val input = state.calc
    val lines = input.lines
    Column(Modifier.fillMaxWidth().clip(FieldShape).background(p.surface).border(2.dp, p.accent, FieldShape)) {
        // Reversed, so the end of a long calculation stays visible.
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(max = 190.dp)
                .verticalScroll(rememberScrollState(), reverseScrolling = true)
                .padding(vertical = 5.dp),
        ) {
            lines.forEachIndexed { i, line -> CalcLineRow(state, i, line, i == (input.line ?: lines.lastIndex), lines.size == 1) }
        }
        CalcResultLine(state, result, complete)
    }
}

private fun message(error: CalcError): Int = when (error) {
    CalcError.ADD_MOMENTS -> R.string.error_add_moments
    CalcError.SUBTRACT_MOMENT -> R.string.error_subtract_moment
    CalcError.MULTIPLY_MOMENT -> R.string.error_multiply_moment
    CalcError.MULTIPLY_TIMES -> R.string.error_multiply_times
    CalcError.DIVIDE_BY_TIME -> R.string.error_divide_by_time
    CalcError.DIVIDE_BY_ZERO -> R.string.error_divide_by_zero
    CalcError.NEEDS_SIGN -> R.string.error_needs_sign
    CalcError.NEEDS_UNIT -> R.string.error_needs_unit
    CalcError.NEEDS_NUMBER -> R.string.error_needs_number
    CalcError.NEEDS_MOMENT -> R.string.error_needs_moment
    CalcError.WHOLE_ONLY -> R.string.error_whole_only
    CalcError.NO_BRACKET -> R.string.error_no_bracket
    CalcError.EMPTY_BRACKET, CalcError.INCOMPLETE -> R.string.error_empty_bracket
}

@Composable
fun ColumnScope.CalcScreen(state: AppState) {
    val p = LocalPalette.current
    val input = state.calc
    val outcome = input.outcome(state.zone)
    val result = outcome.result
    Body {
        CalcSheet(state, result, outcome.complete)
        val error = input.error
        val problem = outcome.problem.takeIf { it != CalcError.INCOMPLETE }
        val pending = error != null || input.needsUnit || input.openBrackets > 0
        val hint = when {
            error != null -> message(error)
            input.needsUnit -> if (state.moreUnits) R.string.hint_unit_short else R.string.hint_unit
            input.line != null && input.fresh -> R.string.hint_change
            input.tokens.isEmpty() -> R.string.hint_example
            input.openBrackets > 0 -> R.string.hint_bracket
            problem != null -> message(problem)
            else -> null
        }
        if (hint != null) {
            val text = stringResource(hint)
            Label(
                if (input.refused) stringResource(R.string.error_remove, text) else text, Modifier.fillMaxWidth(), size = 15,
                color = if (pending) p.pending else p.muted, align = TextAlign.End,
            )
        }
        clockChangeText(result)?.let { Warning(listOf(it)) }
        CalcValues((result as? CalcResult.Length)?.span, monthsOf(result)) { state.monthList = true }
    }
}

internal fun monthsOf(result: CalcResult?): List<MonthDays> {
    val pair = when (result) {
        is CalcResult.At -> result.months
        is CalcResult.Length -> result.months
        else -> null
    }
    return if (pair == null) emptyList() else monthDays(pair.first, pair.second)
}

/** Explains a result that is shifted because the clocks change; null if they do not matter. */
@Composable
private fun clockChangeText(result: CalcResult?): String? {
    val change: ClockChange = when (result) {
        is CalcResult.At -> result.change
        is CalcResult.Length -> result.change
        else -> null
    } ?: return null
    val size = abs(change.shift).let { if (it % 60 == 0) "${it / 60} h" else "$it min" }
    val date = change.date
    val what = if (date == null) stringResource(R.string.clocks_between)
    else stringResource(if (change.forward) R.string.clocks_forward else R.string.clocks_back, dateText(date), size)
    val effect = if (result is CalcResult.At) {
        val shown = result.time.toLocalDateTime()
        val plain = shown.minusMinutes(change.shift.toLong())
        stringResource(R.string.clocks_instead, clock(shown.hour * 60 + shown.minute), clock(plain.hour * 60 + plain.minute))
    } else stringResource(if (change.forward) R.string.clocks_less else R.string.clocks_more, size)
    return "$what $effect"
}

@Composable
private fun CalcValues(span: Span?, months: List<MonthDays>, onInfo: () -> Unit) {
    val total = months.sumOf { it.days }
    val rows = buildList {
        if (months.isNotEmpty()) add(stringResource(R.string.days_total) to pluralStringResource(R.plurals.days, total, whole(total.toLong())))
        if (span != null) addAll(spanValues(span))
    }
    if (rows.isNotEmpty()) Values(
        rows, infoLabel = stringResource(R.string.show_months), onInfo = if (months.isEmpty()) null else onInfo,
    )
}

@Composable
private fun spanValues(span: Span): List<Pair<String, String>> {
    val parts = buildList {
        if (span.years > 0) add(pluralStringResource(R.plurals.years, span.years, span.years.toString()))
        if (span.months > 0) add(pluralStringResource(R.plurals.months, span.months, span.months.toString()))
        add(pluralStringResource(R.plurals.days, span.restDays, span.restDays.toString()))
    }
    return listOf(
        stringResource(R.string.years_months) to parts.joinToString(" "),
        stringResource(R.string.unit_weeks) to stringResource(R.string.weeks_value, whole(span.days / 7), (span.days % 7).toInt()),
        stringResource(R.string.only_minutes) to whole(span.totalMinutes) + " min",
    )
}

@Composable
fun ColumnScope.SettingsScreen(state: AppState) = Body {
    Heading(stringResource(R.string.design))
    Segments(ThemeMode.values().map { it to stringResource(it.label) }, state.theme) { state.choose(it) }
    Heading(stringResource(R.string.accent))
    ActionButton(stringResource(R.string.choose_accent)) { state.open(Screen.ACCENT) }
    Heading(stringResource(R.string.chart))
    ActionButton(stringResource(R.string.choose_chart_colors)) { state.open(Screen.CHART) }
    Question(stringResource(R.string.clock_change), stringResource(R.string.info_clock_change))
    Segments(
        listOf(true to stringResource(R.string.breaks_auto), false to stringResource(R.string.off)),
        state.clockChange,
    ) { state.followClockChange(it) }
    Heading(stringResource(R.string.help))
    ActionButton(stringResource(R.string.show_intro)) { state.showIntro() }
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
        DesignSwitch(state)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            (if (dark) DARK_ACCENTS else LIGHT_ACCENTS).forEach { (label, preset) ->
                Swatch(stringResource(label), preset.color, preset == accent, Modifier.weight(1f)) { set(preset) }
            }
        }
        ColorSliders(accent) { set(it) }
        if (contrast(p.accent, p.surface) >= 4.5f) Note(stringResource(R.string.contrast_good))
        else Warning(listOf(stringResource(if (dark) R.string.contrast_dark else R.string.contrast_light)))
    }
}

/** Switches the design, because every design has colors of its own. */
@Composable
private fun DesignSwitch(state: AppState) = Segments(
    listOf(ThemeMode.LIGHT to stringResource(R.string.for_light), ThemeMode.DARK to stringResource(R.string.for_dark)),
    if (LocalPalette.current.dark) ThemeMode.DARK else ThemeMode.LIGHT,
) { state.choose(it) }

@Composable
private fun ColorSliders(value: Accent, onChange: (Accent) -> Unit) {
    ColorSlider(stringResource(R.string.hue), value.hue, 359, (0..359 step 30).map { Accent(it, 80, 55).color } + Accent(359, 80, 55).color) {
        onChange(value.copy(hue = it))
    }
    ColorSlider(stringResource(R.string.saturation), value.saturation, 100, listOf(value.copy(saturation = 0).color, value.copy(saturation = 100).color)) {
        onChange(value.copy(saturation = it))
    }
    ColorSlider(stringResource(R.string.lightness), value.lightness, 100, listOf(Color.Black, value.copy(lightness = 50).color, Color.White)) {
        onChange(value.copy(lightness = it))
    }
}

/** Example that contains every color. */
@Composable
private fun SampleRing() {
    val colors = LocalPalette.current.chart
    fun slices(vararg parts: Pair<ChartPart, Int>) = parts.map { (part, amount) -> Slice("", "", amount, colors.getValue(part)) }
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Ring(
            slices(ChartPart.CREDITED to 462, ChartPart.OVERTIME to 100), 0,
            slices(ChartPart.BREAK to 32, ChartPart.SHORT to 26, ChartPart.ADDED to 26, ChartPart.LIMIT to 60, ChartPart.OUTSIDE to 48),
        )
    }
}

@Composable
private fun chartNote(state: AppState, part: ChartPart): String {
    val chosen = if (LocalPalette.current.dark) state.darkChart else state.lightChart
    return if (part == ChartPart.CREDITED && part !in chosen) stringResource(R.string.like_accent) else ""
}

@Composable
fun ColumnScope.ChartScreen(state: AppState) {
    val p = LocalPalette.current
    Body {
        SampleRing()
        DesignSwitch(state)
        Column {
            ChartPart.values().forEach { part ->
                ColorRow(stringResource(part.label), chartNote(state, part), p.chart.getValue(part)) { state.editChart(part) }
            }
        }
        ActionButton(stringResource(R.string.default_colors)) { state.resetChart(p.dark) }
    }
}

/** Edits one chart color of the design that is currently shown. */
@Composable
fun ColumnScope.ChartColorScreen(state: AppState) {
    val p = LocalPalette.current
    val part = state.chartPart
    val value = (if (p.dark) state.darkChart else state.lightChart)[part]
        ?: chartDefaults(p.dark, if (p.dark) state.darkAccent else state.lightAccent).getValue(part)
    val fill = p.chart.getValue(part).fill
    val similar = ChartPart.values().filter { it != part && difference(p.chart.getValue(it).fill, fill) < SIMILAR }
    val names = similar.map { stringResource(R.string.quoted, stringResource(it.label)) }
    Body {
        SampleRing()
        Column { ColorRow(stringResource(part.label), chartNote(state, part), p.chart.getValue(part)) }
        ColorSliders(value) { state.chooseChart(part, it, p.dark) }
        if (names.isNotEmpty()) Warning(listOf(stringResource(R.string.similar_to, names.joinToString(stringResource(R.string.and)))))
        ActionButton(stringResource(R.string.default_color)) { state.chooseChart(part, null, p.dark) }
    }
}
