package io.github.ps_elektronik.duracalc.ui

import android.app.DatePickerDialog
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.ps_elektronik.duracalc.core.clock
import io.github.ps_elektronik.duracalc.core.parseClock
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private val FieldShape = RoundedCornerShape(12.dp)
private val CardShape = RoundedCornerShape(16.dp)
private val PillShape = RoundedCornerShape(22.dp)

@Composable
fun Label(
    text: String,
    modifier: Modifier = Modifier,
    size: Int = 16,
    weight: FontWeight = FontWeight.Normal,
    color: Color = LocalPalette.current.text,
    align: TextAlign = TextAlign.Start,
) = BasicText(
    text = text,
    modifier = modifier,
    style = TextStyle(
        color = color, fontSize = size.sp, lineHeight = (size * 1.3f).sp,
        fontWeight = weight, textAlign = align, fontFeatureSettings = "tnum",
    ),
)

/** Runs [action] after leaving the current input field, so a half-typed value is applied first. */
@Composable
internal fun leaving(action: () -> Unit): () -> Unit {
    val focus = LocalFocusManager.current
    return {
        focus.clearFocus()
        action()
    }
}

@Composable
fun Icon(id: Int, color: Color, modifier: Modifier = Modifier) =
    Image(painterResource(id), contentDescription = null, modifier = modifier.size(24.dp), colorFilter = ColorFilter.tint(color))

@Composable
fun Heading(text: String, action: String? = null, active: Boolean = false, onAction: () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 44.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Label(text, Modifier.weight(1f).semantics { heading() }, weight = FontWeight.SemiBold)
        if (action != null) Pill(action, active, onClick = onAction)
    }
}

@Composable
fun Pill(text: String, active: Boolean, outlined: Boolean = true, onClick: () -> Unit) {
    val p = LocalPalette.current
    Box(
        Modifier
            .heightIn(min = 44.dp)
            .clip(PillShape)
            .background(if (active) p.accent else Color.Transparent)
            .border(1.5.dp, if (outlined) p.accent else Color.Transparent, PillShape)
            .selectable(selected = active, role = Role.Button, onClick = leaving(onClick))
            .padding(horizontal = if (outlined) 14.dp else 8.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) { Label(text, size = 15, weight = FontWeight.SemiBold, color = if (active) p.onAccent else p.accent) }
}

@Composable
fun <T> Segments(options: List<Pair<T, String>>, selected: T?, onSelect: (T) -> Unit) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth().clip(FieldShape).border(1.5.dp, p.accent, FieldShape)) {
        options.forEach { (value, text) ->
            val active = value == selected
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .background(if (active) p.accent else Color.Transparent)
                    .selectable(selected = active, role = Role.RadioButton, onClick = leaving { onSelect(value) })
                    .padding(horizontal = 6.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Label(
                    text, size = 15, weight = FontWeight.SemiBold,
                    color = if (active) p.onAccent else p.accent, align = TextAlign.Center,
                )
            }
        }
    }
}

/**
 * Input that shows its value and starts empty when tapped, so digits can be typed right away.
 * Leaving it empty keeps the previous value.
 */
@Composable
private fun EntryField(
    label: String,
    shown: String,
    modifier: Modifier,
    size: Int,
    last: Boolean,
    keyboard: KeyboardType,
    clean: (String) -> String,
    complete: (String) -> Boolean,
    invalid: (String) -> Boolean,
    commitWhileTyping: Boolean,
    commit: (String) -> Unit,
) {
    val p = LocalPalette.current
    val focus = LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }
    var typed by remember { mutableStateOf(TextFieldValue("")) }
    val style = TextStyle(
        color = p.text, fontSize = size.sp, fontWeight = FontWeight.SemiBold,
        textAlign = TextAlign.Center, fontFeatureSettings = "tnum",
    )
    fun leave() {
        if (last || !focus.moveFocus(FocusDirection.Next)) focus.clearFocus()
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (label.isNotEmpty()) Label(label, size = 14, color = p.muted)
        BasicTextField(
            value = if (focused) typed else TextFieldValue(shown),
            onValueChange = { value ->
                if (focused) {
                    val before = typed.text
                    val text = clean(value.text)
                    typed = TextFieldValue(text, TextRange(text.length))
                    if (text != before && text.isNotEmpty()) {
                        if (complete(text)) {
                            commit(text)
                            leave()
                        } else if (commitWhileTyping) commit(text)
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = label }
                .onFocusChanged {
                    if (it.isFocused && !focused) {
                        typed = TextFieldValue("")
                        focused = true
                    } else if (!it.isFocused && focused) {
                        focused = false
                        if (typed.text.isNotEmpty()) commit(typed.text)
                    }
                },
            textStyle = style,
            singleLine = true,
            cursorBrush = SolidColor(p.accent),
            keyboardOptions = KeyboardOptions(keyboardType = keyboard, imeAction = if (last) ImeAction.Done else ImeAction.Next),
            keyboardActions = KeyboardActions(onNext = { leave() }, onDone = { focus.clearFocus() }),
            decorationBox = { inner ->
                val line = if (focused && invalid(typed.text)) p.warnText else if (focused) p.accent else p.border
                Box(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                        .background(p.surface, FieldShape)
                        .border(if (focused) 2.dp else 1.5.dp, line, FieldShape)
                        .padding(horizontal = 6.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (focused && typed.text.isEmpty()) {
                        BasicText(shown, style = style.copy(color = p.muted, fontWeight = FontWeight.Normal))
                    }
                    inner()
                }
            },
        )
    }
}

/** Clock time or duration as hh:mm. Typing 0730 or 730 gives 07:30 and moves on to the next field. */
@Composable
fun ClockField(label: String, value: Int, modifier: Modifier = Modifier, size: Int = 20, last: Boolean = false, onChange: (Int) -> Unit) =
    EntryField(
        label = label, shown = clock(value), modifier = modifier, size = size, last = last, keyboard = KeyboardType.Number,
        clean = { raw ->
            val d = raw.filter { it in '0'..'9' }.take(4)
            if (d.length > 2) d.take(2) + ":" + d.drop(2) else d
        },
        complete = { text ->
            val d = text.filter { it != ':' }
            parseClock(d) != null && (d.length == 4 || d.length == 3 && d.take(2).toInt() > 23)
        },
        invalid = { text -> text.length == 5 && parseClock(text) == null },
        commitWhileTyping = false,
        commit = { text -> parseClock(text)?.let(onChange) },
    )

@Composable
fun NumberField(label: String, value: Int, modifier: Modifier = Modifier, max: Int = 9999, size: Int = 20, last: Boolean = false, onChange: (Int) -> Unit) =
    EntryField(
        label = label, shown = value.toString(), modifier = modifier, size = size, last = last, keyboard = KeyboardType.Number,
        clean = { raw -> raw.filter { it in '0'..'9' }.take(max.toString().length) },
        complete = { false },
        invalid = { text -> (text.toIntOrNull() ?: 0) > max },
        commitWhileTyping = true,
        commit = { text -> text.toIntOrNull()?.let { onChange(it.coerceIn(0, max)) } },
    )

/** Hours with decimals, for example 38,5. */
@Composable
fun HoursField(label: String, value: String, modifier: Modifier = Modifier, last: Boolean = false, parse: (String) -> Int?, onChange: (Int) -> Unit) =
    EntryField(
        label = label, shown = value, modifier = modifier, size = 20, last = last, keyboard = KeyboardType.Decimal,
        clean = { raw -> raw.filter { it in '0'..'9' || it == ',' || it == '.' || it == ':' }.take(6) },
        complete = { false },
        invalid = { text -> text.isNotEmpty() && parse(text) == null },
        commitWhileTyping = false,
        commit = { text -> parse(text)?.let(onChange) },
    )

@Composable
fun NameField(label: String, value: String, onChange: (String) -> Unit) {
    val p = LocalPalette.current
    val focus = LocalFocusManager.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Label(label, size = 14, color = p.muted)
        BasicTextField(
            value = value,
            onValueChange = { onChange(it.take(20)) },
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
            textStyle = TextStyle(color = p.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
            singleLine = true,
            cursorBrush = SolidColor(p.accent),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
            decorationBox = { inner ->
                Box(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                        .background(p.surface, FieldShape)
                        .border(1.5.dp, p.border, FieldShape)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    contentAlignment = Alignment.CenterStart,
                ) { inner() }
            },
        )
    }
}

@Composable
fun DateField(label: String, value: LocalDate, modifier: Modifier = Modifier, onChange: (LocalDate) -> Unit) {
    val p = LocalPalette.current
    val context = LocalContext.current
    val theme = if (p.dark) android.R.style.Theme_DeviceDefault_Dialog_Alert else android.R.style.Theme_DeviceDefault_Light_Dialog_Alert
    val pick = leaving {
        DatePickerDialog(
            context, theme,
            { _, year, month, day -> onChange(LocalDate.of(year, month + 1, day)) },
            value.year, value.monthValue - 1, value.dayOfMonth,
        ).show()
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Label(label, size = 14, color = p.muted)
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 54.dp)
                .clip(FieldShape)
                .background(p.surface)
                .border(1.5.dp, p.border, FieldShape)
                .clickable(onClickLabel = label, role = Role.Button, onClick = pick)
                .padding(horizontal = 6.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Label(
                value.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)),
                size = 18, weight = FontWeight.SemiBold, align = TextAlign.Center,
            )
        }
    }
}

@Composable
fun Result(value: String, detail: String, size: Int) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(20.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .background(p.resultBackground, shape)
            .border(1.5.dp, p.accent, shape)
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        Label(value, size = size, weight = FontWeight.SemiBold, color = p.resultText)
        Label(detail, size = 17, color = p.resultMuted)
    }
}

@Composable
fun Warning(lines: List<String>) {
    if (lines.isEmpty()) return
    val p = LocalPalette.current
    Label(
        lines.joinToString("\n"),
        Modifier
            .fillMaxWidth()
            .background(p.warnBackground, FieldShape)
            .border(1.5.dp, p.warnBorder, FieldShape)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        size = 15, color = p.warnText,
    )
}

@Composable
fun Note(text: String) = Label(text, Modifier.fillMaxWidth(), size = 15, color = LocalPalette.current.muted)

@Composable
fun Toggle(text: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val p = LocalPalette.current
    val focus = LocalFocusManager.current
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = {
                focus.clearFocus()
                onChange(it)
            }),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Label(text, Modifier.weight(1f))
        Box(
            Modifier
                .width(52.dp)
                .background(if (checked) p.accent else Color.Transparent, CircleShape)
                .border(1.5.dp, if (checked) p.accent else p.border, CircleShape)
                .padding(4.dp),
            contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
        ) { Box(Modifier.size(21.dp).background(if (checked) p.onAccent else p.border, CircleShape)) }
    }
}

@Composable
fun ActionButton(text: String, onClick: () -> Unit) {
    val p = LocalPalette.current
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(FieldShape)
            .border(1.5.dp, p.accent, FieldShape)
            .clickable(role = Role.Button, onClick = leaving(onClick))
            .padding(horizontal = 12.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) { Label(text, weight = FontWeight.SemiBold, color = p.accent, align = TextAlign.Center) }
}

@Composable
fun SquareButton(icon: Int?, text: String, description: String, filled: Boolean, onClick: () -> Unit) {
    val p = LocalPalette.current
    Box(
        Modifier
            .size(48.dp, 54.dp)
            .clip(FieldShape)
            .background(if (filled) p.accent else Color.Transparent)
            .border(1.5.dp, if (icon == null) p.accent else Color.Transparent, FieldShape)
            .clickable(role = Role.Button, onClick = leaving(onClick))
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        if (icon != null) Icon(icon, p.muted)
        else Label(text, size = 24, weight = FontWeight.SemiBold, color = if (filled) p.onAccent else p.accent)
    }
}

/** Key and value rows. With [onClick], the whole card reacts to a tap. */
@Composable
fun Values(rows: List<Pair<String, String>>, clickLabel: String? = null, onClick: (() -> Unit)? = null) {
    val p = LocalPalette.current
    Column(
        Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(p.surface)
            .border(1.dp, p.line, CardShape)
            .then(if (onClick != null) Modifier.clickable(onClickLabel = clickLabel, onClick = leaving(onClick)) else Modifier)
            .padding(horizontal = 16.dp, vertical = 2.dp),
    ) {
        rows.forEachIndexed { i, (key, value) ->
            if (i > 0) Box(Modifier.fillMaxWidth().heightIn(min = 1.dp).background(p.line))
            Row(
                Modifier.fillMaxWidth().heightIn(min = 42.dp).padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Label(key, Modifier.weight(1f), color = p.muted)
                Label(value, weight = FontWeight.SemiBold, align = TextAlign.End)
            }
        }
    }
}

data class Slice(val label: String, val value: String, val amount: Int, val color: Color)

@Composable
fun Donut(slices: List<Slice>, clickLabel: String, onClick: () -> Unit) {
    val p = LocalPalette.current
    val total = slices.sumOf { it.amount }.coerceAtLeast(1)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(p.surface)
            .border(1.dp, p.line, CardShape)
            .clickable(onClickLabel = clickLabel, onClick = leaving(onClick))
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(Modifier.size(116.dp)) {
            val width = 22.dp.toPx()
            val gap = if (slices.size > 1) 2.5f else 0f
            var angle = -90f
            slices.forEach {
                val sweep = 360f * it.amount / total
                drawArc(
                    color = it.color,
                    startAngle = angle + gap / 2,
                    sweepAngle = (sweep - gap).coerceAtLeast(1f),
                    useCenter = false,
                    topLeft = Offset(width / 2, width / 2),
                    size = Size(size.width - width, size.height - width),
                    style = Stroke(width),
                )
                angle += sweep
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            slices.forEach {
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    Box(Modifier.padding(top = 3.dp).size(13.dp).background(it.color, RoundedCornerShape(3.dp)))
                    Column {
                        Label(it.label, size = 14, color = p.muted)
                        Label(it.value, weight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
fun Swatch(text: String, color: Color, active: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val p = LocalPalette.current
    Column(
        modifier
            .clip(FieldShape)
            .background(p.surface)
            .border(2.dp, if (active) p.accent else p.line, FieldShape)
            .selectable(selected = active, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.size(36.dp).background(color, CircleShape))
        Label(text, size = 14, align = TextAlign.Center)
    }
}

@Composable
fun NavItem(icon: Int, text: String, active: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val p = LocalPalette.current
    val color = if (active) p.accent else p.muted
    Column(
        modifier
            .selectable(selected = active, role = Role.Tab, onClick = leaving(onClick))
            .padding(horizontal = 2.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(icon, color)
        Label(text, size = 13, weight = FontWeight.SemiBold, color = color, align = TextAlign.Center)
    }
}
