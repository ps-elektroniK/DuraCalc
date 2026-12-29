package io.github.ps_elektronik.duracalc.ui

import android.app.DatePickerDialog
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.ps_elektronik.duracalc.AppState
import io.github.ps_elektronik.duracalc.R
import io.github.ps_elektronik.duracalc.core.CalcInput
import io.github.ps_elektronik.duracalc.core.CalcUnit
import io.github.ps_elektronik.duracalc.core.EntryKind
import io.github.ps_elektronik.duracalc.core.clock
import io.github.ps_elektronik.duracalc.core.entryComplete
import io.github.ps_elektronik.duracalc.core.entryValue
import java.text.DecimalFormatSymbols
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.delay

/** What the keypad needs to know about an input field. */
class FieldSpec(
    val kind: EntryKind,
    val max: Int,
    val now: Boolean,
    val next: String?,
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
    }

    fun set(value: Int) {
        fields[active]?.commit?.invoke(value)
        next()
    }

    private fun apply(field: FieldSpec, text: String) {
        typed = text
        entryValue(field.kind, text)?.let { field.commit(it.coerceIn(0, field.max)) }
        if (entryComplete(field.kind, text)) next()
    }
}

val LocalKeypad = staticCompositionLocalOf { KeypadState() }

private val KeyShape = RoundedCornerShape(14.dp)

private fun decimalSeparator(): Char = DecimalFormatSymbols.getInstance().decimalSeparator

/** A value that is edited with the keypad. [next] is the field that follows after a complete input. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun KeypadField(id: String, label: String, shown: String, spec: FieldSpec, modifier: Modifier, size: Int) {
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
                color = if (active && typed.isEmpty()) p.muted else p.text,
            )
        }
    }
}

/** Clock time or duration as hh:mm. [now] offers a key for the current time. */
@Composable
fun ClockField(
    id: String, label: String, value: Int, modifier: Modifier = Modifier,
    size: Int = 20, now: Boolean = false, next: String? = null, onChange: (Int) -> Unit,
) = KeypadField(id, label, clock(value), FieldSpec(EntryKind.CLOCK, 1439, now, next, onChange), modifier, size)

@Composable
fun NumberField(
    id: String, label: String, value: Int, modifier: Modifier = Modifier,
    size: Int = 20, max: Int = 9999, next: String? = null, onChange: (Int) -> Unit,
) = KeypadField(id, label, value.toString(), FieldSpec(EntryKind.NUMBER, max, false, next, onChange), modifier, size)

/** Hours with decimals such as 38,5; the value is in minutes. */
@Composable
fun HoursField(id: String, label: String, value: Int, modifier: Modifier = Modifier, max: Int, next: String? = null, onChange: (Int) -> Unit) =
    KeypadField(id, label, decimal(value / 60.0, 0), FieldSpec(EntryKind.HOURS, max, false, next, onChange), modifier, 20)

private enum class KeyStyle { PLAIN, OUTLINE, FILLED }

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Key(
    text: String,
    modifier: Modifier,
    style: KeyStyle = KeyStyle.PLAIN,
    description: String? = null,
    icon: Int? = null,
    size: Int = 21,
    onHold: (() -> Unit)? = null,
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
            .combinedClickable(role = Role.Button, onLongClick = onHold, onClick = onClick)
            .semantics { if (description != null) contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        if (icon != null) Icon(icon, color) else Label(text, size = size, weight = FontWeight.SemiBold, color = color, align = TextAlign.Center)
        // A dot shows that the key offers more when held.
        if (onHold != null) Box(Modifier.align(Alignment.TopEnd).padding(7.dp).size(6.dp).background(color, CircleShape))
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
private fun KeyRow(content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) =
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

/** Keypad for calculations with moments and durations. Holding the days key offers longer units. */
@Composable
fun CalcKeypad(state: AppState) {
    val p = LocalPalette.current
    val context = LocalContext.current
    val zone = ZoneId.systemDefault()
    val input = state.calc
    val style = if (input.needsUnit) KeyStyle.FILLED else KeyStyle.OUTLINE
    fun set(value: CalcInput) {
        state.moreUnits = false
        state.calc = value
    }
    fun pickDate() {
        val today = LocalDate.now()
        val theme = if (p.dark) android.R.style.Theme_DeviceDefault_Dialog_Alert else android.R.style.Theme_DeviceDefault_Light_Dialog_Alert
        DatePickerDialog(
            context, theme,
            { _, year, month, day -> state.insertDate(LocalDate.of(year, month + 1, day)) },
            today.year, today.monthValue - 1, today.dayOfMonth,
        ).show()
    }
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
                Key(stringResource(R.string.date), m, KeyStyle.OUTLINE, size = 18) { pickDate() }
            }
        }
        KeyRow {
            val m = Modifier.weight(1f)
            Key(
                stringResource(R.string.unit_days), m, style, size = 17,
                description = stringResource(R.string.days_key), onHold = { state.moreUnits = true },
            ) { set(input.unit(CalcUnit.DAYS, zone)) }
            Key("h", m, style) { set(input.unit(CalcUnit.HOURS, zone)) }
            Key("min", m, style, size = 17) { set(input.unit(CalcUnit.MINUTES, zone)) }
            Key("", m, icon = R.drawable.ic_erase, description = stringResource(R.string.erase)) { set(input.erase()) }
        }
        KeyRow {
            val m = Modifier.weight(1f)
            for (c in "789") Key(c.toString(), m) { set(input.key(c)) }
            Key("+", m, KeyStyle.FILLED, description = stringResource(R.string.add)) { set(input.sign(false)) }
        }
        KeyRow {
            val m = Modifier.weight(1f)
            for (c in "456") Key(c.toString(), m) { set(input.key(c)) }
            Key(MINUS, m, KeyStyle.FILLED, description = stringResource(R.string.subtract)) { set(input.sign(true)) }
        }
        KeyRow {
            val m = Modifier.weight(1f)
            for (c in "123") Key(c.toString(), m) { set(input.key(c)) }
            Key("C", m, description = stringResource(R.string.clear)) { set(CalcInput()) }
        }
        KeyRow {
            Key("0", Modifier.weight(3.15f)) { set(input.key('0')) }
            Key(decimalSeparator().toString(), Modifier.weight(1f)) { set(input.key('.')) }
        }
    }
}
