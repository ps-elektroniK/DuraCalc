package io.github.ps_elektronik.duracalc.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.ps_elektronik.duracalc.AppState
import io.github.ps_elektronik.duracalc.R
import io.github.ps_elektronik.duracalc.Screen
import io.github.ps_elektronik.duracalc.core.Basis
import io.github.ps_elektronik.duracalc.core.DAY
import io.github.ps_elektronik.duracalc.core.DayResult
import io.github.ps_elektronik.duracalc.core.Deduct
import io.github.ps_elektronik.duracalc.core.EndResult
import io.github.ps_elektronik.duracalc.core.Mode
import io.github.ps_elektronik.duracalc.core.Pause
import io.github.ps_elektronik.duracalc.core.Profile
import io.github.ps_elektronik.duracalc.core.Rule
import io.github.ps_elektronik.duracalc.core.Short
import io.github.ps_elektronik.duracalc.core.Step
import io.github.ps_elektronik.duracalc.core.TargetKind
import io.github.ps_elektronik.duracalc.core.Transition
import io.github.ps_elektronik.duracalc.core.clock
import io.github.ps_elektronik.duracalc.core.distribute
import io.github.ps_elektronik.duracalc.core.duration
import io.github.ps_elektronik.duracalc.core.evaluate
import io.github.ps_elektronik.duracalc.core.findEnd
import io.github.ps_elektronik.duracalc.core.findLimit
import io.github.ps_elektronik.duracalc.core.nightMinutes
import io.github.ps_elektronik.duracalc.core.parseHours
import io.github.ps_elektronik.duracalc.core.remaining
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

/** Full hours without " 0 min". */
private fun short(minutes: Int) = duration(minutes).removeSuffix(" 0 min")

private fun hoursText(minutes: Int) = decimal(minutes / 60.0, 0)

@Composable
private fun modes() = listOf(Mode.END to stringResource(R.string.mode_end), Mode.WORKED to stringResource(R.string.mode_worked))

@Composable
private fun breakModes() = listOf(false to stringResource(R.string.breaks_auto), true to stringResource(R.string.breaks_manual))

@Composable
private fun deductions() = listOf(Deduct.INSIDE to stringResource(R.string.deduct_inside), Deduct.OUTSIDE to stringResource(R.string.deduct_outside))

@Composable
private fun Fields(content: @Composable RowScope.() -> Unit) =
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp), Alignment.Top, content)

@Composable
fun WorkScreen(state: AppState) {
    val p = state.effective
    val target = state.target
    val input = state.pauseInput
    val start = state.start

    val found: EndResult? = if (p.mode == Mode.END) remember(p, start, input, target) { findEnd(p, start, input, target) } else null
    val end = found?.end ?: if (state.end < start) state.end + DAY else state.end
    val day = evaluate(p, start, end, input, target)
    val limitAt = if (found != null) remember(p, start, input, target) { findLimit(p, start, input, target) } else null

    if (found != null) {
        val left = remaining(start, end, state.nowMinute)
        val parts = listOfNotNull(
            stringResource(if (end >= DAY) R.string.next_day else R.string.mode_end),
            if (state.countdown) stringResource(if (left >= 0) R.string.left else R.string.since, duration(left)) else null,
        )
        Result(clock(end), parts.joinToString(", "), 64)
    } else {
        val difference = day.credited - target
        Result(duration(day.credited), stringResource(R.string.to_target, (if (difference < 0) MINUS else "+") + duration(difference)), 44)
    }

    ProfileChips(state)
    Segments(modes(), p.mode) { state.modeNow = it }
    Fields {
        val m = Modifier.weight(1f)
        ClockField(stringResource(R.string.begin), start, m) { state.start = it }
        if (found != null) ClockField(stringResource(R.string.target), target, m, last = p.manual) { state.targetNow = it }
        else ClockField(stringResource(R.string.end), state.end, m, last = p.manual) { state.end = it }
        if (!p.manual) NumberField(stringResource(R.string.break_minutes), state.pauseTotal, m, max = 999, last = true) { state.pauseTotal = it }
    }
    Segments(breakModes(), p.manual) { state.manualNow = it }
    if (p.manual) PauseList(state)
    if (p.targetKind == TargetKind.WEEK) {
        HoursField(stringResource(R.string.week_done), hoursText(state.weekDone), last = true, parse = ::parseHours) { state.weekDone = it }
    }

    Warning(warnings(p, start, end, day, found))

    val toggle = { state.chart = !state.chart }
    if (state.chart) Donut(slices(day), stringResource(R.string.show_values), toggle)
    else Values(values(state, p, target, end, day, found, limitAt), stringResource(R.string.show_chart), toggle)

    val options = buildList {
        add("chart" to stringResource(if (state.chart) R.string.show_values else R.string.show_chart))
        if (found != null) add("left" to stringResource(R.string.rest_from_now))
    }
    Segments(options, if (state.countdown && found != null) "left" else null) {
        if (it == "chart") toggle() else state.toggleCountdown()
    }

    Toggle(stringResource(R.string.just_today), state.adjust) { state.adjust = it }
    if (state.adjust) {
        ClockField(stringResource(R.string.warn_above), p.limit, last = true) { state.limitNow = it }
        if (p.frame) {
            Note(stringResource(R.string.deduct))
            Segments(deductions(), p.deduct) { state.deductNow = it }
        }
    }
}

@Composable
private fun ProfileChips(state: AppState) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
        state.profiles.forEachIndexed { i, profile ->
            val name = if (i == 0) stringResource(R.string.no_profile) else profile.name.ifBlank { stringResource(R.string.profile_number, i) }
            Pill(name, i == state.selected) { state.select(i) }
        }
        if (state.selected > 0) Pill(stringResource(R.string.edit_profile), false, outlined = false) { state.open(Screen.PROFILE) }
        val name = stringResource(R.string.profile_number, state.profiles.size)
        Pill(stringResource(R.string.new_profile), false, outlined = false) { state.addProfile(name) }
    }
}

@Composable
private fun PauseList(state: AppState) {
    fun set(index: Int, pause: Pause) {
        state.pauses = state.pauses.mapIndexed { i, old -> if (i == index) pause else old }
    }
    state.pauses.forEachIndexed { i, pause ->
        Segments(
            listOf(true to stringResource(R.string.break_timed), false to stringResource(R.string.break_loose)),
            pause.timed,
        ) { set(i, state.pauses[i].copy(timed = it)) }
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp), Alignment.Bottom) {
            val m = Modifier.weight(1f)
            if (pause.timed) {
                ClockField(stringResource(R.string.from), pause.from, m) { set(i, state.pauses[i].copy(from = it)) }
                ClockField(stringResource(R.string.to), pause.to, m, last = true) { set(i, state.pauses[i].copy(to = it)) }
            } else NumberField(stringResource(R.string.break_minutes), pause.minutes, m, max = 999, last = true) {
                set(i, state.pauses[i].copy(minutes = it))
            }
            SquareButton(R.drawable.ic_close, "", stringResource(R.string.delete_row), false) {
                state.pauses = state.pauses.filterIndexed { j, _ -> j != i }
            }
        }
    }
    ActionButton(stringResource(R.string.add_break)) { state.pauses = state.pauses + Pause(timed = false) }
}

@Composable
private fun warnings(p: Profile, start: Int, end: Int, day: DayResult, found: EndResult?): List<String> = buildList {
    if (day.required > day.entered) add(
        if (day.pause > day.entered) stringResource(R.string.warn_rule_applied, day.pause, day.entered)
        else stringResource(R.string.warn_rule_short, day.required, day.entered),
    )
    if (p.limit > 0 && day.work > p.limit) add(stringResource(R.string.warn_limit, duration(day.work), short(p.limit)))
    if (found != null && !found.fits) add(stringResource(R.string.warn_frame, duration(found.missing)))
    if (p.core) {
        val coreEnd = if (p.coreTo <= p.coreFrom) p.coreTo + DAY else p.coreTo
        if (start > p.coreFrom || end < coreEnd) add(stringResource(R.string.warn_core, clock(p.coreFrom), clock(p.coreTo)))
    }
    val night = nightMinutes(start, end)
    if (night > 0) add(stringResource(R.string.warn_night, duration(night)))
}

@Composable
private fun slices(day: DayResult): List<Slice> {
    val c = LocalPalette.current
    return listOf(
        Slice(stringResource(R.string.credited), duration(day.credited), day.credited, c.accent),
        Slice(stringResource(R.string.break_label), duration(day.pause), day.pause, c.chartBreak),
        Slice(stringResource(R.string.outside_frame), duration(day.outside), day.outside, c.chartOutside),
    ).filter { it.amount > 0 }
}

@Composable
private fun values(
    state: AppState, p: Profile, target: Int, end: Int, day: DayResult, found: EndResult?, limitAt: Int?,
): List<Pair<String, String>> = buildList {
    @Composable
    fun later(minutes: Int) = if (minutes >= DAY) stringResource(R.string.following_day, clock(minutes)) else clock(minutes)

    if (found == null) add(stringResource(R.string.target) to duration(target))
    add(stringResource(R.string.attendance) to duration(day.attendance))
    add(stringResource(R.string.deducted_break) to "${day.pause} min")
    if (day.outside > 0) add(stringResource(R.string.outside_frame) to duration(day.outside))
    if (limitAt != null) add(stringResource(R.string.limit_reached, short(p.limit)) to later(limitAt))
    add(stringResource(R.string.rest_until) to later(end + 660))
    if (p.targetKind == TargetKind.WEEK) {
        add(stringResource(R.string.week_left) to duration((p.week - state.weekDone - day.credited).coerceAtLeast(0)))
    }
}

@Composable
fun ProfileScreen(state: AppState) {
    val p = state.profile
    // Reads the profile again when a field is left, so changes made in between are kept.
    fun set(change: Profile.() -> Profile) = state.update(state.profile.change())

    NameField(stringResource(R.string.name), p.name) { set { copy(name = it) } }
    Heading(stringResource(R.string.initial_view))
    Segments(modes(), p.mode) { set { copy(mode = it) } }

    Heading(stringResource(R.string.target))
    Segments(
        listOf(TargetKind.DAY to stringResource(R.string.per_day), TargetKind.WEEK to stringResource(R.string.per_week)),
        p.targetKind,
    ) { set { copy(targetKind = it) } }
    if (p.targetKind == TargetKind.DAY) {
        ClockField(stringResource(R.string.target_time), p.target, last = true) { set { copy(target = it) } }
    } else WeekTarget(p, ::set)

    Heading(stringResource(R.string.breaks))
    Segments(breakModes(), p.manual) { set { copy(manual = it) } }
    NumberField(stringResource(R.string.break_minutes), p.pause, max = 999, last = true) { set { copy(pause = it) } }

    Heading(stringResource(R.string.break_rule))
    Segments(
        listOf(
            Rule.NONE to stringResource(R.string.rule_none),
            Rule.LEGAL to stringResource(R.string.rule_legal),
            Rule.CUSTOM to stringResource(R.string.rule_custom),
        ),
        p.rule,
    ) { set { copy(rule = it) } }
    if (p.rule == Rule.LEGAL) Note(stringResource(R.string.rule_legal_info))
    if (p.rule == Rule.CUSTOM) Steps(p, ::set)
    if (p.rule != Rule.NONE) {
        val short = listOf(Short.RULE to stringResource(R.string.short_rule), Short.ENTERED to stringResource(R.string.short_entered))
        Note(stringResource(R.string.basis))
        Segments(
            listOf(Basis.WORKED to stringResource(R.string.basis_worked), Basis.TARGET to stringResource(R.string.basis_target)),
            p.basis,
        ) { set { copy(basis = it) } }
        Note(stringResource(R.string.short_auto))
        Segments(short, p.shortAuto) { set { copy(shortAuto = it) } }
        Note(stringResource(R.string.short_manual))
        Segments(short, p.shortManual) { set { copy(shortManual = it) } }
        if (p.basis == Basis.WORKED) {
            Note(stringResource(R.string.transition))
            Segments(
                listOf(
                    Transition.SLIDING to stringResource(R.string.transition_sliding),
                    Transition.FULL to stringResource(R.string.transition_full),
                ),
                p.transition,
            ) { set { copy(transition = it) } }
        }
    }

    Heading(stringResource(R.string.time_frames))
    Toggle(stringResource(R.string.frame), p.frame) { set { copy(frame = it) } }
    if (p.frame) {
        Fields {
            val m = Modifier.weight(1f)
            ClockField(stringResource(R.string.from), p.frameFrom, m) { set { copy(frameFrom = it) } }
            ClockField(stringResource(R.string.to), p.frameTo, m, last = true) { set { copy(frameTo = it) } }
        }
        if (nightMinutes(p.frameFrom, if (p.frameTo <= p.frameFrom) p.frameTo + DAY else p.frameTo) > 0) {
            Warning(listOf(stringResource(R.string.warn_night_frame)))
        }
        Toggle(stringResource(R.string.outside_counts), p.outsideCounts) { set { copy(outsideCounts = it) } }
        Note(stringResource(R.string.deduct))
        Segments(deductions(), p.deduct) { set { copy(deduct = it) } }
    }
    Toggle(stringResource(R.string.core), p.core) { set { copy(core = it) } }
    if (p.core) Fields {
        val m = Modifier.weight(1f)
        ClockField(stringResource(R.string.from), p.coreFrom, m) { set { copy(coreFrom = it) } }
        ClockField(stringResource(R.string.to), p.coreTo, m, last = true) { set { copy(coreTo = it) } }
    }
    Toggle(stringResource(R.string.limit_warning), p.limit > 0) { set { copy(limit = if (it) 600 else 0) } }
    if (p.limit > 0) ClockField(stringResource(R.string.warn_above), p.limit, last = true) { set { copy(limit = it) } }

    var asked by remember { mutableStateOf(false) }
    ActionButton(stringResource(if (asked) R.string.delete_confirm else R.string.delete_profile)) {
        if (asked) state.deleteProfile() else asked = true
    }
}

@Composable
private fun WeekTarget(p: Profile, set: (Profile.() -> Profile) -> Unit) {
    HoursField(stringResource(R.string.week_hours), hoursText(p.week), last = true, parse = { parseHours(it)?.takeIf { v -> v <= 5 * (DAY - 1) } }) {
        set { copy(week = it, days = distribute(it)) }
    }
    for (line in listOf(0..3, 4..6)) Fields {
        val m = Modifier.weight(1f)
        for (i in line) {
            val name = DayOfWeek.of(i + 1).getDisplayName(TextStyle.SHORT, Locale.getDefault())
            ClockField(name, p.days[i], m, size = 17, last = i == 6) { value ->
                set { copy(days = days.mapIndexed { j, old -> if (j == i) value else old }) }
            }
        }
        if (line.last == 6) Spacer(m)
    }
    val sum = p.days.sum()
    if (sum != p.week) {
        Warning(listOf(stringResource(R.string.warn_distributed, duration(sum), duration(p.week))))
        ActionButton(stringResource(R.string.distribute_evenly)) { set { copy(days = distribute(week)) } }
    }
    if (p.week > 48 * 60) Warning(listOf(stringResource(R.string.warn_week)))
}

@Composable
private fun Steps(p: Profile, set: (Profile.() -> Profile) -> Unit) {
    fun change(index: Int, edit: Step.() -> Step) = set { copy(steps = steps.mapIndexed { i, s -> if (i == index) s.edit() else s }) }
    p.steps.forEachIndexed { i, step ->
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp), Alignment.Bottom) {
            val m = Modifier.weight(1f)
            ClockField(stringResource(R.string.step_above), step.above, m) { change(i) { copy(above = it) } }
            NumberField(stringResource(R.string.break_minutes), step.pause, m, max = 999, last = true) { change(i) { copy(pause = it) } }
            SquareButton(R.drawable.ic_close, "", stringResource(R.string.delete_row), false) {
                set { copy(steps = steps.filterIndexed { j, _ -> j != i }) }
            }
        }
    }
    ActionButton(stringResource(R.string.add_step)) { set { copy(steps = steps + Step(540, 45)) } }
}
