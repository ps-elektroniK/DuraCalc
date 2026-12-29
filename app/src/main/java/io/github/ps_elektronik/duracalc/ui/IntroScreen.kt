package io.github.ps_elektronik.duracalc.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.ps_elektronik.duracalc.AppState
import io.github.ps_elektronik.duracalc.R

/** A line of text. With [x] and [y] in percent, its number is also shown in the picture. */
private class Hint(val text: Int, val x: Float = -1f, val y: Float = -1f) {
    val marked get() = x >= 0
}

private class Slide(val title: Int, val dark: Int, val light: Int, vararg val hints: Hint)

/** Pictures exist for both designs and for every language (drawable-nodpi, drawable-de-nodpi). */
private val SLIDES = listOf(
    Slide(
        R.string.intro_welcome, 0, 0,
        Hint(R.string.slogan), Hint(R.string.intro_calc), Hint(R.string.intro_work), Hint(R.string.intro_privacy),
    ),
    Slide(
        R.string.intro_when, R.drawable.intro_when_dark, R.drawable.intro_when_light,
        Hint(R.string.intro_now, 6f, 41.5f), Hint(R.string.intro_sign, 78f, 57.5f), Hint(R.string.intro_unit, 40f, 49.5f),
    ),
    Slide(
        R.string.intro_until, R.drawable.intro_until_dark, R.drawable.intro_until_light,
        Hint(R.string.intro_date, 38f, 41.5f), Hint(R.string.intro_minus, 78f, 65.7f), Hint(R.string.intro_more, 33.5f, 49.5f),
    ),
    Slide(
        R.string.intro_end, R.drawable.intro_end_dark, R.drawable.intro_end_light,
        Hint(R.string.intro_start, 6f, 52f), Hint(R.string.intro_result, 6f, 10.5f), Hint(R.string.intro_values, 6f, 71.5f),
    ),
    Slide(
        R.string.intro_profile, R.drawable.intro_profile_dark, R.drawable.intro_profile_light,
        Hint(R.string.intro_new), Hint(R.string.intro_name, 6f, 27f), Hint(R.string.intro_target, 6f, 61f), Hint(R.string.intro_done, 73f, 4.5f),
    ),
    Slide(
        R.string.intro_help, R.drawable.intro_help_dark, R.drawable.intro_help_light,
        Hint(R.string.intro_info, 82f, 45.5f), Hint(R.string.intro_again, 6f, 68f),
    ),
)

private const val WIDTH = 256
private const val HEIGHT = 440

private fun turn(state: AppState, step: Int) {
    val next = state.slide + step
    if (next > SLIDES.lastIndex) state.back() else if (next >= 0) state.slide = next
}

@Composable
private fun Number(value: Int, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    Box(
        modifier.size(26.dp).background(p.background, CircleShape).padding(2.dp).background(p.chartAdded, CircleShape),
        contentAlignment = Alignment.Center,
    ) { Label(value.toString(), size = 13, weight = FontWeight.Bold, color = Color.Black) }
}

@Composable
private fun Picture(slide: Slide) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(20.dp)
    if (slide.dark == 0) Box(
        Modifier.padding(top = 40.dp, bottom = 10.dp).size(150.dp).clip(RoundedCornerShape(38.dp)).background(Color(0xFF262B2F)),
        contentAlignment = Alignment.Center,
    ) { Image(painterResource(R.drawable.ic_launcher_foreground), contentDescription = null, modifier = Modifier.requiredSize(225.dp)) }
    else Box(Modifier.size(WIDTH.dp, HEIGHT.dp)) {
        val description = stringResource(slide.title)
        Image(
            painterResource(if (p.dark) slide.dark else slide.light), contentDescription = description,
            modifier = Modifier.size(WIDTH.dp, HEIGHT.dp).clip(shape).border(1.5.dp, p.border, shape),
        )
        slide.hints.filter { it.marked }.forEachIndexed { i, hint ->
            Number(i + 1, Modifier.offset((WIDTH * hint.x / 100 - 13).dp, (HEIGHT * hint.y / 100 - 13).dp))
        }
    }
}

/** Short tour through the app. Swiping or the buttons below change the slide. */
@Composable
fun ColumnScope.IntroScreen(state: AppState) {
    val slide = SLIDES[state.slide.coerceIn(0, SLIDES.lastIndex)]
    // Every slide starts at the top.
    key(state.slide) {
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(Unit) {
                    var moved = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { moved = 0f },
                        onDragEnd = {
                            val far = 56.dp.toPx()
                            if (moved < -far && state.slide < SLIDES.lastIndex) turn(state, 1) else if (moved > far) turn(state, -1)
                        },
                    ) { change, amount ->
                        change.consume()
                        moved += amount
                    }
                }
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Picture(slide)
            Label(stringResource(slide.title), Modifier.fillMaxWidth().semantics { heading() }, size = 20, weight = FontWeight.SemiBold)
            var number = 0
            slide.hints.forEach {
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                    if (it.marked) Number(++number)
                    Label(stringResource(it.text), Modifier.weight(1f).padding(top = 3.dp), size = 15)
                }
            }
        }
    }
}

@Composable
private fun BarButton(text: String, filled: Boolean, visible: Boolean = true, onClick: () -> Unit) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(14.dp)
    if (!visible) Box(Modifier.size(110.dp, 48.dp))
    else Box(
        Modifier
            .widthIn(min = 110.dp)
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(if (filled) p.accent else Color.Transparent)
            .border(1.5.dp, p.accent, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) { Label(text, weight = FontWeight.SemiBold, color = if (filled) p.onAccent else p.accent) }
}

@Composable
fun IntroBar(state: AppState) {
    val p = LocalPalette.current
    val last = state.slide >= SLIDES.lastIndex
    Box(Modifier.fillMaxWidth().heightIn(min = 1.dp).background(p.line))
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
        Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
    ) {
        BarButton(stringResource(R.string.back), filled = false, visible = state.slide > 0) { turn(state, -1) }
        Label(
            stringResource(R.string.intro_progress, state.slide + 1, SLIDES.size), Modifier.weight(1f),
            size = 15, color = p.muted, align = TextAlign.Center,
        )
        BarButton(stringResource(if (last) R.string.go else R.string.next), filled = true) { turn(state, 1) }
    }
}
