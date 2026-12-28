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
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.ps_elektronik.duracalc.R
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.roundToInt

internal val FieldShape = RoundedCornerShape(12.dp)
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

/** Runs [action] after leaving the current input field and closing the keypad. */
@Composable
internal fun leaving(action: () -> Unit): () -> Unit {
    val focus = LocalFocusManager.current
    val keypad = LocalKeypad.current
    return {
        focus.clearFocus()
        keypad.close()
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

@Composable
fun NameField(label: String, value: String, onChange: (String) -> Unit) {
    val p = LocalPalette.current
    val focus = LocalFocusManager.current
    val keypad = LocalKeypad.current
    Column {
        BasicTextField(
            value = value,
            onValueChange = { onChange(it.take(20)) },
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = label }.onFocusChanged { if (it.isFocused) keypad.close() },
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
fun Result(value: String, detail: String, size: Int, extra: @Composable () -> Unit = {}) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(20.dp)
    Column(
        Modifier
            .padding(start = 20.dp, end = 20.dp, bottom = 14.dp)
            .fillMaxWidth()
            .background(p.resultBackground, shape)
            .border(1.5.dp, p.accent, shape)
            .padding(horizontal = 20.dp, vertical = 13.dp),
    ) {
        Label(value, size = size, weight = FontWeight.SemiBold, color = p.resultText)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Label(detail, Modifier.weight(1f), size = 17, color = p.resultMuted)
            extra()
        }
    }
}

@Composable
fun Warning(lines: List<String>) {
    if (lines.isEmpty()) return
    val p = LocalPalette.current
    Column(
        Modifier
            .fillMaxWidth()
            .background(p.warnBackground, FieldShape)
            .border(1.5.dp, p.warnBorder, FieldShape)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) { lines.forEach { Label(it, size = 15, color = p.warnText) } }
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
fun DeleteButton(description: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(44.dp, 54.dp)
            .clip(FieldShape)
            .clickable(role = Role.Button, onClick = leaving(onClick))
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) { Icon(R.drawable.ic_close, LocalPalette.current.muted) }
}

/** Heading with an info button that unfolds an explanation. */
@Composable
fun Question(text: String, info: String) {
    val p = LocalPalette.current
    var open by remember { mutableStateOf(false) }
    val description = stringResource(R.string.explain, text)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
            Label(text, Modifier.weight(1f).semantics { heading() }, weight = FontWeight.SemiBold)
            Box(
                Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .toggleable(value = open, role = Role.Button, onValueChange = { open = it })
                    .semantics { contentDescription = description },
                contentAlignment = Alignment.Center,
            ) { Icon(R.drawable.ic_info, p.accent) }
        }
        if (open) Label(info, Modifier.fillMaxWidth().background(p.tip, FieldShape).padding(horizontal = 14.dp, vertical = 12.dp), size = 15)
    }
}

/** Slider with a colored track. */
@Composable
fun ColorSlider(text: String, value: Int, max: Int, track: List<Color>, onChange: (Int) -> Unit) {
    val p = LocalPalette.current
    val change by rememberUpdatedState(onChange)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Label(text, size = 15, weight = FontWeight.SemiBold)
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(44.dp)
                .semantics {
                    contentDescription = text
                    progressBarRangeInfo = ProgressBarRangeInfo(value.toFloat(), 0f..max.toFloat())
                    setProgress { target ->
                        change(target.roundToInt().coerceIn(0, max))
                        true
                    }
                }
                .pointerInput(max) {
                    fun at(x: Float) = change((x / size.width * max).roundToInt().coerceIn(0, max))
                    detectTapGestures { at(it.x) }
                }
                .pointerInput(max) {
                    fun at(x: Float) = change((x / size.width * max).roundToInt().coerceIn(0, max))
                    detectHorizontalDragGestures { position, _ ->
                        position.consume()
                        at(position.position.x)
                    }
                },
        ) {
            val radius = 13.dp.toPx()
            val bar = 14.dp.toPx()
            val y = size.height / 2
            drawRoundRect(
                brush = Brush.horizontalGradient(track),
                topLeft = Offset(0f, y - bar / 2), size = Size(size.width, bar), cornerRadius = CornerRadius(bar / 2),
            )
            val x = radius + (size.width - 2 * radius) * value / max
            drawCircle(p.text, radius, Offset(x, y))
            drawCircle(p.accent, radius - 3.dp.toPx(), Offset(x, y))
        }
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
