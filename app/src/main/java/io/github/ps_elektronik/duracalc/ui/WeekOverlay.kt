package io.github.ps_elektronik.duracalc.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.ps_elektronik.duracalc.AppState
import io.github.ps_elektronik.duracalc.R
import io.github.ps_elektronik.duracalc.WeekNotice
import io.github.ps_elektronik.duracalc.core.DAY
import io.github.ps_elektronik.duracalc.core.EntryKind
import io.github.ps_elektronik.duracalc.core.clock
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.delay

private fun dayName(weekday: Int) = DayOfWeek.of(weekday + 1).getDisplayName(TextStyle.SHORT, Locale.getDefault()).trimEnd('.')

/** Hours of a whole week, which can be more than a day: 38:30. */
private fun total(minutes: Int) = "%d:%02d".format(Locale.ROOT, minutes / 60, minutes % 60)

/** Target and time worked for the seven days of this week. Tapping a day opens the keypad. */
@Composable
fun WeekOverlay(state: AppState) {
    val p = LocalPalette.current
    val profile = state.profile
    val shape = RoundedCornerShape(20.dp)
    val close = stringResource(R.string.close)
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.68f)).clickable(onClickLabel = close) { state.closeWeek() })
    Column(Modifier.fillMaxSize().safeDrawingPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.weight(1f).widthIn(max = 560.dp).fillMaxWidth().padding(14.dp), contentAlignment = Alignment.Center) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(p.tip)
                    .border(1.5.dp, p.accent, shape)
                    // Taps on the card do not close it.
                    .pointerInput(Unit) {}
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Label(stringResource(R.string.this_week), Modifier.weight(1f).semantics { heading() }, size = 18, weight = FontWeight.SemiBold)
                    Box(
                        Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button) { state.closeWeek() }.semantics { contentDescription = close },
                        contentAlignment = Alignment.Center,
                    ) { Icon(R.drawable.ic_close, p.accent) }
                }
                Columns(stringResource(R.string.day), stringResource(R.string.target), stringResource(R.string.worked), 13, p.muted, p.muted)
                for (day in 0..6) Day(state, day, profile.plannedOn(day), profile.done[day])
                Box(Modifier.fillMaxWidth().height(2.dp).background(p.text))
                Columns(
                    stringResource(R.string.week), total((0..6).sumOf { profile.plannedOn(it) }), total(profile.done.sumOf { it ?: 0 }),
                    17, p.muted, p.accent, FontWeight.SemiBold,
                )
            }
        }
        if (state.keypad.active != null) EntryKeypad(state.keypad)
    }
}

@Composable
private fun Columns(a: String, b: String, c: String, size: Int, second: Color, third: Color, weight: FontWeight = FontWeight.Normal) =
    Row(Modifier.fillMaxWidth().padding(vertical = if (size > 13) 8.dp else 3.dp)) {
        Label(a, Modifier.weight(1f), size = size, weight = weight, color = if (size > 13) LocalPalette.current.text else second)
        Label(b, Modifier.weight(1f), size = size, color = second, align = TextAlign.End)
        Label(c, Modifier.weight(1f), size = size, weight = weight, color = third, align = TextAlign.End)
    }

@Composable
private fun Day(state: AppState, day: Int, target: Int, value: Int?) {
    val p = LocalPalette.current
    val keypad = state.keypad
    val id = "week$day"
    val spec = FieldSpec(
        EntryKind.CLOCK, DAY - 1, now = false, next = if (day < 6) "week${day + 1}" else null,
        clear = { state.setDay(day, null) }, single = true,
    ) { state.setDay(day, it) }
    SideEffect { keypad.register(id, spec) }
    DisposableEffect(id) { onDispose { keypad.unregister(id) } }

    val active = keypad.active == id
    val typed = if (active) keypad.typed else ""
    val shown = value?.let { clock(it) } ?: "--:--"
    val text = if (typed.isEmpty()) shown else if (typed.length > 2) typed.take(2) + ":" + typed.drop(2) else typed
    val name = dayName(day)
    val shape = RoundedCornerShape(9.dp)
    Box(Modifier.fillMaxWidth().height(1.dp).background(p.line))
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = if (keypad.active != null) 38.dp else 46.dp)
            .clickable(role = Role.Button) { keypad.open(id) }
            .semantics { contentDescription = "$name $shown" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Label(name, Modifier.weight(1f))
        Label(clock(target), Modifier.weight(1f), color = p.muted, align = TextAlign.End)
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            Label(
                text,
                if (active) Modifier.border(2.5.dp, p.accent, shape).padding(horizontal = 8.dp, vertical = 2.dp) else Modifier,
                weight = FontWeight.SemiBold, color = if (active || value == null) p.accent else p.text,
            )
        }
    }
}

/** Opens the overview of the week; holding the button adds today's result. */
@Composable
fun WeekButton(state: AppState, minutes: Int?) {
    val p = LocalPalette.current
    val sum = state.profile.done.sumOf { it ?: 0 }
    val hold = stringResource(R.string.hold_for_today)
    val open = leaving { state.openWeek() }
    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .clip(FieldShape)
            .border(1.5.dp, p.accent, FieldShape)
            .holdable(hold, onHold = { if (minutes != null) state.addToday(minutes) }, onClick = open)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Label(stringResource(R.string.week_sum, decimal(sum / 60.0, 0, 1)), size = 17, weight = FontWeight.SemiBold, color = p.accent)
        Label(hold, size = 13, color = p.muted, align = TextAlign.Center)
    }
}

/** Confirms that today was added, with the chance to undo it. */
@Composable
fun NoticeBar(state: AppState, notice: WeekNotice) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(14.dp)
    LaunchedEffect(notice) {
        delay(6_000)
        state.notice = null
    }
    Box(Modifier.fillMaxWidth().safeDrawingPadding().padding(horizontal = 14.dp, vertical = 6.dp), contentAlignment = Alignment.Center) {
        Row(
            Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .background(p.tip, shape)
                .border(1.5.dp, p.border, shape)
                .padding(start = 14.dp, end = 6.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Label(stringResource(R.string.today_added, dayName(notice.weekday), clock(notice.minutes)), Modifier.weight(1f).padding(vertical = 8.dp), size = 15)
            Box(
                Modifier.heightIn(min = 48.dp).clip(shape).clickable(role = Role.Button) { state.undoToday() }.padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) { Label(stringResource(R.string.undo), size = 15, weight = FontWeight.SemiBold, color = p.accent) }
        }
    }
}
