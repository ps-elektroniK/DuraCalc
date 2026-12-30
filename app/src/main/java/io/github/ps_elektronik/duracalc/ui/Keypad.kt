package io.github.ps_elektronik.duracalc.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.ps_elektronik.duracalc.AppState
import io.github.ps_elektronik.duracalc.R
import io.github.ps_elektronik.duracalc.core.CalcInput
import io.github.ps_elektronik.duracalc.core.CalcOp
import io.github.ps_elektronik.duracalc.core.CalcUnit
import io.github.ps_elektronik.duracalc.core.EntryKind
import io.github.ps_elektronik.duracalc.core.MonthDays
import io.github.ps_elektronik.duracalc.core.TimeEntry
import io.github.ps_elektronik.duracalc.core.clock
import io.github.ps_elektronik.duracalc.core.entryComplete
import io.github.ps_elektronik.duracalc.core.entryValue
import java.text.DecimalFormatSymbols
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale
import kotlinx.coroutines.delay

/** What the keypad needs to know about an input field. */
class FieldSpec(
    val kind: EntryKind,
    val max: Int,
    val now: Boolean,
    val next: String?,
    /** Removes the value; without it, the C key only clears the digits. */
    val clear: (() -> Unit)? = null,
    /** Closes the keypad after a complete input instead of going on to the next field. */
    val single: Boolean = false,
    val commit: (Int) -> Unit,
)

/** Connects the input fields with the keypad. Every digit takes effect immediately. */
class KeypadState {
    var active by mutableStateOf<String?>(null)
        private set
    var typed by mutableStateOf("")
        private set
    private val fields = HashMap<String, FieldSpec>()

    fun register(id: String, spec: FieldSpec) {
        fields[id] = spec
    }

    fun unregister(id: String) {
        fields.remove(id)
        if (active == id) close()
    }

    fun field(id: String?): FieldSpec? = fields[id]

    fun open(id: String) {
        active = id
        typed = ""
    }

    fun close() {
        active = null
        typed = ""
    }

    fun next() {
        val id = fields[active]?.next
        if (id != null) open(id) else close()
    }

    fun press(key: Char) {
        val field = fields[active] ?: return
        val limit = when (field.kind) {
            EntryKind.CLOCK -> 4
            EntryKind.HOURS -> 6
            EntryKind.NUMBER -> field.max.toString().length
        }
        val comma = key == ',' || key == '.'
        if (comma && (typed.isEmpty() || ',' in typed || '.' in typed)) return
        if (typed.length >= limit) return
        apply(field, if (typed == "0" && field.kind != EntryKind.CLOCK && !comma) key.toString() else typed + key)
    }

    fun erase() {
        val field = fields[active] ?: return
        val rest = typed.dropLast(1)
        if (rest.isEmpty()) typed = "" else apply(field, rest)
    }

    fun clear() {
        typed = ""
        fields[active]?.clear?.invoke()
    }

    fun set(value: Int) {
        fields[active]?.commit?.invoke(value)
        next()
    }

    private fun apply(field: FieldSpec, text: String) {
        typed = text
        entryValue(field.kind, text)?.let { field.commit(it.coerceIn(0, field.max)) }
        if (entryComplete(field.kind, text)) if (field.single) close() else next()
    }
}

val LocalKeypad = staticCompositionLocalOf { KeypadState() }

private val KeyShape = RoundedCornerShape(14.dp)

private fun decimalSeparator(): Char = DecimalFormatSymbols.getInstance().decimalSeparator

/** A value that is edited with the keypad. [next] is the field that follows after a complete input. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun KeypadField(id: String, label: String, shown: String, spec: FieldSpec, modifier: Modifier, size: Int, faint: Boolean = false) {
    val p = LocalPalette.current
    val keypad = LocalKeypad.current
    val focus = LocalFocusManager.current
    val requester = remember { BringIntoViewRequester() }
    SideEffect { keypad.register(id, spec) }
    DisposableEffect(id) { onDispose { keypad.unregister(id) } }

    val active = keypad.active == id
    LaunchedEffect(active) {
        if (active) {
            delay(80) // wait until the keypad has taken its space
            requester.bringIntoView()
        }
    }
    val typed = if (active) keypad.typed else ""
    val text = when {
        typed.isEmpty() -> shown
        spec.kind == EntryKind.CLOCK && typed.length > 2 -> typed.take(2) + ":" + typed.drop(2)
        else -> typed
    }
    Column(modifier.bringIntoViewRequester(requester), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (label.isNotEmpty()) Label(label, size = 14, color = p.muted)
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 54.dp)
                .clip(FieldShape)
                .background(p.surface)
                .border(if (active) 2.5.dp else 1.5.dp, if (active) p.accent else p.border, FieldShape)
                .clickable(onClickLabel = label, role = Role.Button) {
                    focus.clearFocus()
                    keypad.open(id)
                }
                .semantics { contentDescription = "$label $shown".trim() }
                .padding(horizontal = 6.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Label(
                text, size = size, weight = FontWeight.SemiBold, align = TextAlign.Center,
                color = if ((active || faint) && typed.isEmpty()) p.muted else p.text,
            )
        }
    }
}

/** Value that cannot be changed here. */
@Composable
fun FixedField(label: String, value: String, modifier: Modifier) {
    val p = LocalPalette.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Label(label, size = 14, color = p.muted)
        Box(
            Modifier.fillMaxWidth().heightIn(min = 54.dp).drawBehind {
                val line = 1.5.dp.toPx()
                drawRoundRect(
                    color = p.border,
                    topLeft = Offset(line / 2, line / 2),
                    size = Size(size.width - line, size.height - line),
                    cornerRadius = CornerRadius(12.dp.toPx()),
                    style = Stroke(line, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4 * line, 3 * line))),
                )
            },
            contentAlignment = Alignment.Center,
        ) { Label(value, size = 20, weight = FontWeight.SemiBold, color = p.muted) }
    }
}

/** Target of its own for this calculation; [value] is null as long as the profile applies. */
@Composable
fun OwnTargetField(id: String, label: String, none: String, value: Int?, modifier: Modifier, next: String?, onChange: (Int) -> Unit) = KeypadField(
    id, label, value?.let { clock(it) } ?: none, FieldSpec(EntryKind.CLOCK, 1439, false, next, commit = onChange), modifier, if (value == null) 17 else 20, value == null,
)

/** Clock time or duration as hh:mm. [now] offers a key for the current time. */
@Composable
fun ClockField(
    id: String, label: String, value: Int, modifier: Modifier = Modifier,
    size: Int = 20, now: Boolean = false, next: String? = null, onChange: (Int) -> Unit,
) = KeypadField(id, label, clock(value), FieldSpec(EntryKind.CLOCK, 1439, now, next, commit = onChange), modifier, size)

@Composable
fun NumberField(
    id: String, label: String, value: Int, modifier: Modifier = Modifier,
    size: Int = 20, max: Int = 9999, next: String? = null, onChange: (Int) -> Unit,
) = KeypadField(id, label, value.toString(), FieldSpec(EntryKind.NUMBER, max, false, next, commit = onChange), modifier, size)

/** Hours with decimals such as 38,5; the value is in minutes. */
@Composable
fun HoursField(id: String, label: String, value: Int, modifier: Modifier = Modifier, max: Int, next: String? = null, onChange: (Int) -> Unit) =
    KeypadField(id, label, decimal(value / 60.0, 0), FieldSpec(EntryKind.HOURS, max, false, next, commit = onChange), modifier, 20)

private enum class KeyStyle { PLAIN, OUTLINE, FILLED }

@Composable
private fun Key(
    text: String,
    modifier: Modifier,
    style: KeyStyle = KeyStyle.PLAIN,
    description: String? = null,
    icon: Int? = null,
    size: Int = 21,
    onClick: () -> Unit,
) {
    val p = LocalPalette.current
    val background = when (style) {
        KeyStyle.PLAIN -> p.key
        KeyStyle.OUTLINE -> Color.Transparent
        KeyStyle.FILLED -> p.accent
    }
    val color = when (style) {
        KeyStyle.PLAIN -> p.text
        KeyStyle.OUTLINE -> p.accent
        KeyStyle.FILLED -> p.onAccent
    }
    Box(
        modifier
            .height(48.dp)
            .clip(KeyShape)
            .background(background)
            .border(1.5.dp, if (style == KeyStyle.OUTLINE) p.accent else Color.Transparent, KeyShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { if (description != null) contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        if (icon != null) Icon(icon, color) else Label(text, size = size, weight = FontWeight.SemiBold, color = color, align = TextAlign.Center)
    }
}

@Composable
private fun KeyRows(content: @Composable () -> Unit) {
    val p = LocalPalette.current
    Box(Modifier.fillMaxWidth().background(p.keypad), contentAlignment = Alignment.Center) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) { content() }
    }
}

@Composable
private fun KeyRow(content: @Composable RowScope.() -> Unit) =
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), content = content)

/** Keypad for clock times, numbers and hours. */
@Composable
fun EntryKeypad(state: KeypadState) {
    val field = state.field(state.active) ?: return
    val done = stringResource(R.string.done)
    KeyRows {
        KeyRow {
            val m = Modifier.weight(1f)
            for (c in "123") Key(c.toString(), m) { state.press(c) }
            Key("", m, icon = R.drawable.ic_erase, description = stringResource(R.string.erase)) { state.erase() }
        }
        KeyRow {
            val m = Modifier.weight(1f)
            for (c in "456") Key(c.toString(), m) { state.press(c) }
            when {
                field.now -> Key(stringResource(R.string.now), m, KeyStyle.OUTLINE, size = 16) {
                    val time = LocalTime.now()
                    state.set(time.hour * 60 + time.minute)
                }
                field.kind == EntryKind.HOURS -> Key(decimalSeparator().toString(), m) { state.press(decimalSeparator()) }
                else -> Key("C", m, description = stringResource(R.string.clear)) { state.clear() }
            }
        }
        KeyRow {
            val m = Modifier.weight(1f)
            for (c in "789") Key(c.toString(), m) { state.press(c) }
            Key(done, m, KeyStyle.OUTLINE, size = 16) { state.close() }
        }
        KeyRow {
            Key("0", Modifier.weight(1f)) { state.press('0') }
            Key(if (field.next != null) stringResource(R.string.next) else done, Modifier.weight(3.15f), KeyStyle.FILLED, size = 18) { state.next() }
        }
    }
}

/** Reacts differently to a tap and to holding. */
@OptIn(ExperimentalFoundationApi::class)
internal fun Modifier.holdable(label: String, onHold: () -> Unit, onClick: () -> Unit): Modifier =
    combinedClickable(role = Role.Button, onLongClickLabel = label, onLongClick = onHold, onClick = onClick)

/** Key for days with a separate arrow that offers longer units. Holding the key does the same. */
@Composable
private fun DaysKey(modifier: Modifier, filled: Boolean, onMore: () -> Unit, onClick: () -> Unit) {
    val p = LocalPalette.current
    val color = if (filled) p.onAccent else p.accent
    val more = stringResource(R.string.more_units)
    Row(
        modifier.height(48.dp).clip(KeyShape).background(if (filled) p.accent else Color.Transparent).border(1.5.dp, p.accent, KeyShape),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.weight(1f).height(48.dp).holdable(more, onMore, onClick),
            contentAlignment = Alignment.Center,
        ) { Label(stringResource(R.string.unit_days), size = 17, weight = FontWeight.SemiBold, color = color, align = TextAlign.Center) }
        Box(Modifier.size(1.5.dp, 48.dp).background(color))
        Box(
            Modifier.size(44.dp, 48.dp).clickable(role = Role.Button, onClick = onMore).semantics { contentDescription = more },
            contentAlignment = Alignment.Center,
        ) { Icon(R.drawable.ic_up, color) }
    }
}

/** Keypad for calculations with moments and durations. */
@Composable
fun CalcKeypad(state: AppState) {
    val zone = state.zone
    val input = state.calc
    val style = if (input.needsUnit) KeyStyle.FILLED else KeyStyle.OUTLINE
    fun set(value: CalcInput) {
        state.moreUnits = false
        state.calc = value
    }
    @Composable
    fun RowScope.Digits(digits: String) {
        for (c in digits) Key(c.toString(), Modifier.weight(1f)) { set(input.key(c, zone)) }
    }
    @Composable
    fun RowScope.Sign(op: CalcOp, label: Int, plain: Boolean = false, weight: Float = 1f) =
        Key(sign(op), Modifier.weight(weight), if (plain) KeyStyle.PLAIN else KeyStyle.FILLED, stringResource(label)) { set(input.op(op, zone)) }
    KeyRows {
        KeyRow {
            val m = Modifier.weight(1f)
            if (state.moreUnits) {
                Key(stringResource(R.string.unit_weeks), m, KeyStyle.FILLED, size = 15) { set(input.unit(CalcUnit.WEEKS, zone)) }
                Key(stringResource(R.string.unit_months), m, KeyStyle.FILLED, size = 15) { set(input.unit(CalcUnit.MONTHS, zone)) }
                Key(stringResource(R.string.unit_years), m, KeyStyle.FILLED, size = 15) { set(input.unit(CalcUnit.YEARS, zone)) }
                Key("", m, icon = R.drawable.ic_close, description = stringResource(R.string.close)) { state.moreUnits = false }
            } else {
                Key(stringResource(R.string.now), m, KeyStyle.OUTLINE, size = 18) { state.insertNow() }
                Key(stringResource(R.string.date), m, KeyStyle.OUTLINE, size = 18) { state.startDate() }
                Key("", m, icon = R.drawable.ic_erase, description = stringResource(R.string.erase)) { set(input.erase()) }
            }
        }
        KeyRow {
            val m = Modifier.weight(1f)
            DaysKey(m, input.needsUnit, { state.moreUnits = true }) { set(input.unit(CalcUnit.DAYS, zone)) }
            Key("h", m, style) { set(input.unit(CalcUnit.HOURS, zone)) }
            Key("min", m, style, size = 17) { set(input.unit(CalcUnit.MINUTES, zone)) }
        }
        KeyRow {
            Digits("789")
            Sign(CalcOp.DIVIDE, R.string.divide)
            Key("C", Modifier.weight(1f), description = stringResource(R.string.clear_all)) { set(CalcInput()) }
        }
        KeyRow {
            Digits("456")
            Sign(CalcOp.TIMES, R.string.multiply)
            Sign(CalcOp.OPEN, R.string.bracket_open, plain = true)
        }
        KeyRow {
            Digits("123")
            Sign(CalcOp.MINUS, R.string.subtract)
            Sign(CalcOp.CLOSE, R.string.bracket_close, plain = true)
        }
        KeyRow {
            Key("0", Modifier.weight(2.1f)) { set(input.key('0', zone)) }
            Key(decimalSeparator().toString(), Modifier.weight(1f)) { set(input.key('.', zone)) }
            Sign(CalcOp.PLUS, R.string.add, weight = 2.1f)
        }
    }
}

/** Asks for the time after a date was picked. */
@Composable
fun TimeKeypad(state: AppState, entry: TimeEntry) {
    val p = LocalPalette.current
    val date = entry.date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
    val change = stringResource(R.string.change_date, date)
    var missing by remember(entry) { mutableStateOf(false) }
    fun set(value: TimeEntry) {
        state.time = value
    }
    KeyRows {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            Label(stringResource(R.string.add_time), Modifier.weight(1f).semantics { heading() }, size = 17, weight = FontWeight.SemiBold)
            Box(
                Modifier.heightIn(min = 44.dp).clip(KeyShape).border(1.5.dp, p.accent, KeyShape)
                    .clickable(role = Role.Button) { state.changeDate() }
                    .semantics { contentDescription = change }
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) { Label("\u2039 $date", size = 15, weight = FontWeight.SemiBold, color = p.accent) }
        }
        Label(
            entry.text, Modifier.fillMaxWidth(), size = 44, weight = FontWeight.SemiBold,
            color = if (entry.typed.isEmpty()) p.muted else p.text, align = TextAlign.Center,
        )
        val problem = entry.invalid || missing
        Label(
            stringResource(
                when {
                    entry.invalid -> R.string.error_no_such_time
                    missing -> R.string.error_time_missing
                    entry.typed.isEmpty() -> R.string.hint_time
                    else -> R.string.hint_time_ok
                },
            ),
            Modifier.fillMaxWidth(), size = 15, color = if (problem) p.pending else p.muted, align = TextAlign.Center,
        )
        KeyRow {
            val m = Modifier.weight(1f)
            for (c in "123") Key(c.toString(), m) { set(entry.key(c)) }
            Key("", m, icon = R.drawable.ic_erase, description = stringResource(R.string.erase)) { set(entry.erase()) }
        }
        KeyRow {
            val m = Modifier.weight(1f)
            for (c in "456") Key(c.toString(), m) { set(entry.key(c)) }
            Key(stringResource(R.string.now), m, KeyStyle.OUTLINE, size = 16) {
                val time = LocalTime.now()
                state.finishDate(time.hour * 60 + time.minute)
            }
        }
        KeyRow {
            val m = Modifier.weight(1f)
            for (c in "7890") Key(c.toString(), m) { set(entry.key(c)) }
        }
        KeyRow {
            val m = Modifier.weight(1f)
            Key(stringResource(R.string.without_time), m, KeyStyle.OUTLINE, size = 16) { state.finishDate(null) }
            Key(stringResource(R.string.ok), m, KeyStyle.FILLED, size = 18) {
                val minute = entry.minute
                if (minute == null) missing = true else state.finishDate(minute)
            }
        }
    }
}

/** Calendar that takes the place of the keypad. */
@Composable
fun CalendarPanel(state: AppState, month: YearMonth) {
    val p = LocalPalette.current
    val locale = Locale.getDefault()
    val today = LocalDate.now()
    val first = WeekFields.of(locale).firstDayOfWeek
    val day = DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)
    KeyRows {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Turn("\u00AB", R.string.previous_year) { state.month = month.minusYears(1) }
            Turn("\u2039", R.string.previous_month) { state.month = month.minusMonths(1) }
            Label(
                month.format(DateTimeFormatter.ofPattern("LLLL yyyy", locale)), Modifier.weight(1f).semantics { heading() },
                size = 17, weight = FontWeight.SemiBold, align = TextAlign.Center,
            )
            Turn("\u203A", R.string.next_month) { state.month = month.plusMonths(1) }
            Turn("\u00BB", R.string.next_year) { state.month = month.plusYears(1) }
        }
        Column {
            Row(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
                for (i in 0L..6L) Label(
                    first.plus(i).getDisplayName(TextStyle.SHORT_STANDALONE, locale).trimEnd('.'),
                    Modifier.weight(1f), size = 13, weight = FontWeight.SemiBold, color = p.muted, align = TextAlign.Center,
                )
            }
            val offset = (month.atDay(1).dayOfWeek.value - first.value + 7) % 7
            for (row in 0 until (offset + month.lengthOfMonth() + 6) / 7) Row(Modifier.fillMaxWidth()) {
                for (column in 0..6) {
                    val number = row * 7 + column - offset + 1
                    if (number < 1 || number > month.lengthOfMonth()) Box(Modifier.weight(1f).height(42.dp))
                    else {
                        val date = month.atDay(number)
                        val description = date.format(day)
                        Box(
                            Modifier.weight(1f).height(42.dp).clip(KeyShape)
                                .border(1.5.dp, if (date == today) p.accent else Color.Transparent, KeyShape)
                                .clickable(role = Role.Button) { state.pickDay(date) }
                                .semantics { contentDescription = description },
                            contentAlignment = Alignment.Center,
                        ) { Label(number.toString(), weight = FontWeight.SemiBold, color = if (date == today) p.accent else p.text) }
                    }
                }
            }
        }
        KeyRow { Key(stringResource(R.string.cancel), Modifier.weight(1f), KeyStyle.OUTLINE, size = 16) { state.month = null } }
    }
}

@Composable
private fun Turn(sign: String, label: Int, onClick: () -> Unit) {
    val description = stringResource(label)
    Box(
        Modifier.size(44.dp).clip(KeyShape).clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) { Label(sign, size = 24, color = LocalPalette.current.accent) }
}

/** Lists the days used for every month. Long periods are summed up by year first. */
@Composable
fun MonthPanel(state: AppState, months: List<MonthDays>) {
    val p = LocalPalette.current
    val long = months.size > 13
    var all by remember { mutableStateOf(false) }
    val years = months.map { it.month.year }.distinct().size > 1
    val name = DateTimeFormatter.ofPattern(if (years) "LLLL yyyy" else "LLLL", Locale.getDefault())
    val rows = if (long && !all) months.groupBy { it.month.year }.map { (year, list) ->
        val days = list.sumOf { it.days }
        Triple(year.toString(), days, days < 365)
    } else months.map { Triple(it.month.format(name), it.days, it.partial) }
    KeyRows {
        Column(Modifier.fillMaxWidth().heightIn(max = 400.dp).verticalScroll(rememberScrollState()).padding(horizontal = 8.dp)) {
            Label(stringResource(R.string.months_title), Modifier.padding(bottom = 8.dp).semantics { heading() }, weight = FontWeight.SemiBold)
            rows.forEach { (label, days, partial) -> MonthRow(if (partial) "($label" else label, days, if (partial) ")" else "", if (partial) p.muted else p.text) }
            Box(Modifier.fillMaxWidth().padding(vertical = 4.dp).height(1.dp).background(p.line))
            MonthRow(stringResource(R.string.months_total), months.sumOf { it.days }, "", p.text, FontWeight.SemiBold)
            Label(stringResource(R.string.months_partial), Modifier.padding(top = 6.dp), size = 14, color = p.muted)
        }
        KeyRow {
            val m = Modifier.weight(1f)
            if (long) Key(stringResource(if (all) R.string.by_year else R.string.all_months), m, KeyStyle.OUTLINE, size = 16) { all = !all }
            Key(stringResource(R.string.close), m, KeyStyle.OUTLINE, size = 16) { state.monthList = false }
        }
    }
}

@Composable
private fun MonthRow(label: String, days: Int, suffix: String, color: Color, weight: FontWeight = FontWeight.Normal) =
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), Arrangement.spacedBy(12.dp)) {
        Label(label, Modifier.weight(1f), color = color, weight = weight)
        Label(pluralStringResource(R.plurals.days, days, days.toString()) + suffix, color = color, weight = weight)
    }
