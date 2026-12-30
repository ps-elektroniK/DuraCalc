package io.github.ps_elektronik.duracalc.ui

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
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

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
fun Heading(text: String) = Label(
    text, Modifier.fillMaxWidth().padding(top = 10.dp).semantics { heading() }, weight = FontWeight.SemiBold,
)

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
fun Result(value: String, detail: String, size: Int, hint: String? = null, onClick: (() -> Unit)? = null) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(20.dp)
    Column(
        Modifier
            .padding(start = 20.dp, end = 20.dp, bottom = 14.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(p.resultBackground)
            .border(1.5.dp, p.accent, shape)
            .then(if (onClick != null) Modifier.clickable(onClickLabel = hint, onClick = leaving(onClick)) else Modifier)
            .padding(horizontal = 20.dp, vertical = 13.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
            Label(value, Modifier.weight(1f), size = size, weight = FontWeight.SemiBold, color = p.resultText)
            if (hint != null) Label(hint, size = 13, color = p.resultMuted, align = TextAlign.End)
        }
        Label(detail, size = 17, color = p.resultMuted)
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

/** Line at the bottom of a card that says what a tap does. */
@Composable
private fun TapHint(text: String) {
    val p = LocalPalette.current
    Box(Modifier.fillMaxWidth().height(1.dp).background(p.line))
    Label(text, Modifier.fillMaxWidth().padding(vertical = 8.dp), size = 13, weight = FontWeight.SemiBold, color = p.accent, align = TextAlign.Center)
}

/** Key and value rows. With [onClick], the whole card reacts to a tap; [onInfo] adds an info button to the first row. */
@Composable
fun Values(
    rows: List<Pair<String, String>>,
    hint: String? = null, onClick: (() -> Unit)? = null,
    infoLabel: String = "", onInfo: (() -> Unit)? = null,
) {
    val p = LocalPalette.current
    Column(
        Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(p.surface)
            .border(1.dp, p.line, CardShape)
            .then(if (onClick != null) Modifier.clickable(onClickLabel = hint, onClick = leaving(onClick)) else Modifier)
            .padding(horizontal = 16.dp, vertical = 2.dp),
    ) {
        rows.forEachIndexed { i, (key, value) ->
            if (i > 0) Box(Modifier.fillMaxWidth().heightIn(min = 1.dp).background(p.line))
            Row(
                Modifier.fillMaxWidth().heightIn(min = 42.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Label(key, Modifier.weight(1f).padding(vertical = 6.dp), color = p.muted)
                Label(value, Modifier.padding(vertical = 6.dp), weight = FontWeight.SemiBold, align = TextAlign.End)
                if (i == 0 && onInfo != null) Box(
                    Modifier.size(44.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onInfo).semantics { contentDescription = infoLabel },
                    contentAlignment = Alignment.Center,
                ) { Icon(R.drawable.ic_info, p.accent) }
            }
        }
        if (hint != null) TapHint(hint)
    }
}

data class Slice(val label: String, val value: String, val amount: Int, val color: ChartColor)

/**
 * Ring in which everything that does not count is pulled out. The rest is full once the target is reached;
 * until then, [missing] leaves a gap.
 */
@Composable
fun Ring(counted: List<Slice>, missing: Int, other: List<Slice>, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val pulled = other.sumOf { it.amount }
    val total = (counted.sumOf { it.amount } + missing + pulled).coerceAtLeast(1)
    Canvas(modifier.size(144.dp)) {
        val unit = size.width / 160
        val width = 24 * unit
        val radius = 52 * unit
        var angle = -90f
        fun slice(amount: Int, color: ChartColor, shift: Offset) {
            val sweep = 360f * amount / total
            fun arc(paint: Color, inset: Float, stroke: Float) = drawArc(
                color = paint,
                startAngle = angle + GAP / 2 + inset,
                sweepAngle = (sweep - GAP - 2 * inset).coerceIn(if (inset > 0) 0.4f else 1f, 357f),
                useCenter = false,
                topLeft = Offset(size.width / 2 - radius + shift.x, size.height / 2 - radius + shift.y),
                size = Size(2 * radius, 2 * radius),
                style = Stroke(stroke),
            )
            arc(color.edge, 0f, width)
            if (color.edge != color.fill) arc(color.fill, minOf(2f, sweep / 4), width - 4 * unit)
            angle += sweep
        }
        val still = Offset(0f, 0f)
        counted.forEach { slice(it.amount, it.color, still) }
        if (missing > 0) slice(missing, ChartColor(p.surface, p.border), still)
        val middle = (angle + 180f * pulled / total) * PI.toFloat() / 180
        val shift = Offset(13 * unit * cos(middle), 13 * unit * sin(middle))
        other.forEach { slice(it.amount, it.color, shift) }
    }
}

/** Space between two slices in degrees. */
private const val GAP = 2.5f

@Composable
private fun Legend(title: String, slices: List<Slice>) {
    val p = LocalPalette.current
    if (slices.isEmpty()) return
    Label(title, size = 14, weight = FontWeight.SemiBold)
    Box(Modifier.fillMaxWidth().height(1.dp).background(p.line))
    slices.forEach {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val shape = RoundedCornerShape(3.dp)
            Box(Modifier.padding(top = 3.dp).size(13.dp).background(it.color.fill, shape).border(2.dp, it.color.edge, shape))
            Column {
                Label(it.label, size = 14, color = p.muted)
                Label(it.value, weight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun Donut(counted: List<Slice>, missing: Slice?, other: List<Slice>, hint: String, onClick: () -> Unit) {
    val p = LocalPalette.current
    Column(
        Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(p.surface)
            .border(1.dp, p.line, CardShape)
            .clickable(onClickLabel = hint, onClick = leaving(onClick))
            .padding(start = 14.dp, top = 14.dp, end = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Ring(counted, missing?.amount ?: 0, other)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Legend(stringResource(R.string.counted), counted + listOfNotNull(missing))
                Legend(stringResource(R.string.not_counted), other)
            }
        }
        Column { TapHint(hint) }
    }
}

/** Name of a color with a sample; [note] explains where it comes from. */
@Composable
fun ColorRow(text: String, note: String, color: ChartColor, onClick: (() -> Unit)? = null) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(9.dp)
    Box(Modifier.fillMaxWidth().height(1.dp).background(p.line))
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Label(text)
            if (note.isNotEmpty()) Label(note, size = 13, color = p.muted)
        }
        Box(Modifier.size(28.dp).background(color.fill, shape).border(2.5.dp, color.edge, shape))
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
