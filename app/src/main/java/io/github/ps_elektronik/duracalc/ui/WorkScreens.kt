package io.github.ps_elektronik.duracalc.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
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
import io.github.ps_elektronik.duracalc.core.remaining
import io.github.ps_elektronik.duracalc.core.suggestPause
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

/** Working time per day that German law generally allows. */
private const val LEGAL_LIMIT = 600

/** 45 min, 10 h or 7 h 42 min. */
internal fun short(minutes: Int) = if (minutes < 60) "$minutes min" else duration(minutes).removeSuffix(" 0 min")

@Composable
private fun modes() = listOf(Mode.END to stringResource(R.string.mode_end), Mode.WORKED to stringResource(R.string.mode_worked))

@Composable
private fun deductions() = listOf(Deduct.INSIDE to stringResource(R.string.deduct_inside), Deduct.OUTSIDE to stringResource(R.string.deduct_outside))

@Composable
private fun onOff() = listOf(true to stringResource(R.string.on), false to stringResource(R.string.off))

@Composable
private fun Fields(content: @Composable RowScope.() -> Unit) =
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp), Alignment.Bottom, content)

@Composable
fun ColumnScope.WorkScreen(state: AppState) {
    val p = state.effective
    val target = state.target
    val input = state.pauseInput
    val start = state.start

    val found: EndResult? = if (p.mode == Mode.END) remember(p, start, input, target) { findEnd(p, start, input, target) } else null
    val end = found?.end ?: if (state.end < start) state.end + DAY else state.end
    val day = evaluate(p, start, end, input, target)
    val limitAt = if (found != null) remember(p, start, input, target) { findLimit(p, start, input, target) } else null

    val possible = found?.possible != false
    if (!possible) Result("--:--", stringResource(R.string.start_outside), 56)
    else if (found != null) {
        val left = remaining(start, end, state.nowMinute)
        val parts = listOfNotNull(
            stringResource(
                when {
                    found.limited -> R.string.limit_end
                    !found.fits -> R.string.frame_end
                    end >= DAY -> R.string.next_day
                    else -> R.string.mode_end
                },
                short(p.limit),
            ),
            if (state.countdown) stringResource(if (left >= 0) R.string.left else R.string.since, duration(left)) else null,
        )
        Result(
            clock(end), parts.joinToString(", "), 56,
            stringResource(if (state.countdown) R.string.tap_hide else R.string.tap_time_left), state::toggleCountdown,
        )
    } else {
        val difference = day.credited - target
        Result(duration(day.credited), stringResource(R.string.to_target, (if (difference < 0) MINUS else "+") + duration(difference)), 42)
    }

    Body {
        ProfileChips(state)
        Segments(modes(), p.mode) { state.modeNow = it }
        val last = if (p.manual) null else "pause"
        @Composable
        fun RowScope.TotalBreak() {
            if (!p.manual) NumberField("pause", stringResource(R.string.break_minutes), state.pauseTotal, Modifier.weight(1f), max = 999) { state.pauseTotal = it }
        }
        Fields {
            val m = Modifier.weight(1f)
            val next = if (found != null && state.hasProfile) last ?: "own" else "end"
            ClockField("start", stringResource(R.string.begin), start, m, now = true, next = next) { state.start = it }
            if (found == null) ClockField("end", stringResource(R.string.end), state.end, m, now = true, next = last) { state.end = it }
            else if (!state.hasProfile) ClockField("end", stringResource(R.string.target), target, m, next = last) { state.targetNow = it }
            TotalBreak()
        }
        if (found != null && state.hasProfile) Fields {
            val m = Modifier.weight(1f)
            FixedField(stringResource(R.string.profile_target), clock(state.profileTarget), m)
            OwnTargetField("own", stringResource(R.string.own_target), stringResource(R.string.no_own_target), state.targetNow, m, null) { state.targetNow = it }
            if (state.targetNow != null) DeleteButton(stringResource(R.string.delete_own_target)) {
                state.keypad.close()
                state.targetNow = null
            }
        }
        Segments(
            listOf(false to stringResource(R.string.breaks_auto_long), true to stringResource(R.string.breaks_manual_long)),
            p.manual,
        ) { state.manualNow = it }
        if (p.manual) PauseList(state) { suggestPause(p, start, if (found != null) null else end, it, target) }

        Warning(warnings(p, start, end, day, found))

        if (possible) {
            val toggle = { state.chart = !state.chart }
            val base = if (state.hasProfile) state.profileTarget else target
            // Without a profile, the target already is the end of work.
            val compare = found == null || state.hasProfile
            if (state.chart) DayChart(state, p, day, base, max(target, base), compare)
            else Values(values(p, target, base, end, day, found, limitAt, compare), stringResource(R.string.tap_chart), toggle)
            if (p.weekly) WeekButton(state, day.credited)
        }

        ActionButton(stringResource(if (state.adjust) R.string.hide_adjust else R.string.just_today)) { state.adjust = !state.adjust }
        if (state.adjust) {
            ClockField("limit", stringResource(R.string.limit_now), p.limit) { state.limitNow = it }
            if (p.frame) {
                Note(stringResource(R.string.deduct))
                Segments(deductions(), p.deduct) { state.deductNow = it }
            }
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
private fun PauseList(state: AppState, suggest: (List<Pause>) -> Int) {
    fun set(index: Int, change: Pause.() -> Pause) {
        state.pauses = state.pauses.mapIndexed { i, old -> if (i == index) old.change() else old }
    }
    state.pauses.forEachIndexed { i, pause ->
        Segments(
            listOf(true to stringResource(R.string.break_timed), false to stringResource(R.string.break_loose)),
            pause.timed,
        ) { timed ->
            val others = state.pauses.filterIndexed { j, _ -> j != i }
            set(i) { if (timed || !this.timed) copy(timed = timed) else copy(timed = false, minutes = suggest(others)) }
        }
        Fields {
            val m = Modifier.weight(1f)
            if (pause.timed) {
                ClockField("from$i", stringResource(R.string.from), pause.from, m, now = true, next = "to$i") { set(i) { copy(from = it) } }
                ClockField("to$i", stringResource(R.string.to), pause.to, m, now = true) { set(i) { copy(to = it) } }
            } else NumberField("minutes$i", stringResource(R.string.break_minutes), pause.minutes, m, max = 999) { set(i) { copy(minutes = it) } }
            DeleteButton(stringResource(R.string.delete_break)) { state.pauses = state.pauses.filterIndexed { j, _ -> j != i } }
        }
    }
    ActionButton(stringResource(R.string.add_break)) {
        state.pauses = state.pauses + Pause(timed = false, minutes = suggest(state.pauses))
    }
}

/** Explains every remark, so it is clear what happened and why. */
@Composable
private fun warnings(p: Profile, start: Int, end: Int, day: DayResult, found: EndResult?): List<String> = buildList {
    if (day.required > day.entered) {
        val what = when {
            day.pause <= day.entered -> stringResource(R.string.warn_break_short, day.required - day.entered)
            day.pause < day.required -> stringResource(R.string.warn_break_partly, day.pause)
            else -> stringResource(R.string.warn_break_raised, day.pause)
        }
        val why = stringResource(
            if (p.rule == Rule.CUSTOM) R.string.reason_break_custom else R.string.reason_break_legal,
            short(day.threshold), day.required,
        )
        add("$what $why")
    }
    val legal = stringResource(R.string.reason_limit_legal)
    if (found?.limited == true) {
        val text = stringResource(R.string.warn_limit_end, short(p.limit), short(found.missing))
        add(if (p.limit == LEGAL_LIMIT) "$text $legal" else text)
    }
    if (day.over > 0 || day.work > LEGAL_LIMIT) add(
        listOfNotNull(
            stringResource(R.string.warn_limit, duration(day.work)),
            if (day.over > 0 && p.limit != LEGAL_LIMIT) stringResource(R.string.reason_limit_custom, short(p.limit)) else null,
            if (day.work > LEGAL_LIMIT) legal else null,
            if (day.over > 0) stringResource(if (p.cap) R.string.warn_over_ignored else R.string.warn_over_counts, short(day.over)) else null,
        ).joinToString(" "),
    )
    val frame = clock(p.frameFrom) + "–" + clock(p.frameTo)
    val possible = found?.possible != false
    if (!possible) add(stringResource(R.string.warn_start_outside, frame, clock(start)))
    else if (found != null && !found.fits && !found.limited) add(stringResource(R.string.warn_frame, clock(p.frameTo), short(found.missing)))
    if (day.outside > 0) add(stringResource(R.string.warn_outside, short(day.outside), frame))
    if (p.core && possible) {
        val coreEnd = if (p.coreTo <= p.coreFrom) p.coreTo + DAY else p.coreTo
        if (start > p.coreFrom || end < coreEnd) add(stringResource(R.string.warn_core, clock(p.coreFrom), clock(p.coreTo)))
    }
    val night = nightMinutes(start, end)
    if (night > 0) add(stringResource(R.string.warn_night, short(night)))
}

/** Over 10 h (does not count) */
@Composable
private fun overLimit(p: Profile) = stringResource(if (p.cap) R.string.over_limit_ignored else R.string.over_limit_counts, short(p.limit))

/** The ring is full once [full] minutes are credited; everything above [base] is overtime. */
@Composable
private fun DayChart(state: AppState, p: Profile, day: DayResult, base: Int, full: Int, compare: Boolean) {
    val c = LocalPalette.current
    @Composable
    fun slice(label: String, amount: Int, part: ChartPart) = Slice(label, short(amount), amount, c.chart.getValue(part))
    val over = slice(overLimit(p), day.over, ChartPart.LIMIT)
    // Time beyond the limit has its own color, even if it counts.
    val inside = if (p.cap) day.credited else max(0, day.credited - day.over)
    val overtime = if (compare) max(0, inside - base) else 0
    val tooShort = day.required > day.entered
    val entered = minOf(day.entered, day.pause)
    val missing = max(0, full - day.credited)
    Donut(
        counted = listOfNotNull(
            slice(stringResource(R.string.credited), inside - overtime, ChartPart.CREDITED),
            slice(stringResource(R.string.overtime), overtime, ChartPart.OVERTIME),
            if (p.cap) null else over.copy(amount = minOf(day.over, day.credited)),
        ).filter { it.amount > 0 },
        missing = if (missing > 0) Slice(stringResource(R.string.missing), short(missing), missing, ChartColor(c.surface, c.border)) else null,
        other = listOfNotNull(
            if (tooShort) slice(stringResource(R.string.break_too_short), entered, ChartPart.SHORT)
            else slice(stringResource(R.string.break_label), entered, ChartPart.BREAK),
            slice(stringResource(R.string.break_added), day.pause - entered, ChartPart.ADDED),
            if (p.cap) over else null,
            slice(stringResource(R.string.outside_frame), day.outside, ChartPart.OUTSIDE),
        ).filter { it.amount > 0 },
        hint = stringResource(R.string.tap_values),
    ) { state.chart = false }
}

@Composable
private fun values(
    p: Profile, target: Int, base: Int, end: Int, day: DayResult, found: EndResult?, limitAt: Int?, compare: Boolean,
): List<Pair<String, String>> = buildList {
    @Composable
    fun later(minutes: Int) = if (minutes >= DAY) stringResource(R.string.following_day, clock(minutes)) else clock(minutes)

    if (found == null) add(stringResource(R.string.target) to duration(target))
    add(stringResource(R.string.attendance) to duration(day.attendance))
    add(stringResource(R.string.deducted_break) to "${day.pause} min")
    val more = day.credited - base
    if (compare && more != 0) add(stringResource(if (more > 0) R.string.overtime else R.string.below_target) to duration(abs(more)))
    if (day.over > 0) add(overLimit(p) to duration(day.over))
    if (day.outside > 0) add(stringResource(R.string.outside_frame) to duration(day.outside))
    if (limitAt != null) add(stringResource(R.string.limit_reached, short(p.limit)) to later(limitAt))
    add(stringResource(R.string.rest_until) to later(end + 660))
}

@Composable
fun ColumnScope.ProfileScreen(state: AppState) = Body {
    var advanced by remember { mutableStateOf(false) }
    Segments(listOf(false to stringResource(R.string.simple), true to stringResource(R.string.advanced)), advanced) { advanced = it }
    // Always changes the current profile, never an outdated copy.
    val set: (Profile.() -> Profile) -> Unit = { change -> state.update(state.profile.change()) }
    if (advanced) AdvancedProfile(state, state.profile, set) else SimpleProfile(state.profile, set)
}

@Composable
private fun SimpleProfile(p: Profile, set: (Profile.() -> Profile) -> Unit) {
    Question(stringResource(R.string.name), stringResource(R.string.info_name))
    NameField(stringResource(R.string.name), p.name) { set { copy(name = it) } }

    Question(stringResource(R.string.initial_view), stringResource(R.string.info_initial_view))
    Segments(modes(), p.mode) { set { copy(mode = it) } }

    Question(stringResource(R.string.target_question), stringResource(R.string.info_target))
    Segments(
        listOf(TargetKind.DAY to stringResource(R.string.per_day), TargetKind.WEEK to stringResource(R.string.per_week)),
        p.targetKind,
    ) { set { copy(targetKind = it) } }
    if (p.targetKind == TargetKind.DAY) ClockField("target", stringResource(R.string.day_hours), p.target) { set { copy(target = it) } }
    else WeekTarget(p, set)

    Question(stringResource(R.string.usual_break), stringResource(R.string.info_usual_break))
    NumberField("usual", stringResource(R.string.break_minutes), p.pause, max = 999) { set { copy(pause = it) } }

    Question(stringResource(R.string.week_sums), stringResource(R.string.info_week_sums))
    Segments(onOff(), p.weekly) { set { copy(weekly = it) } }
    if (p.weekly) Note(stringResource(R.string.week_sums_how))
}

@Composable
private fun WeekTarget(p: Profile, set: (Profile.() -> Profile) -> Unit) {
    HoursField("hours", stringResource(R.string.week_hours), p.week, max = 5 * (DAY - 1)) { set { copy(week = it, days = distribute(it)) } }
    for (line in listOf(0..3, 4..6)) Fields {
        val m = Modifier.weight(1f)
        for (i in line) {
            val name = DayOfWeek.of(i + 1).getDisplayName(TextStyle.SHORT, Locale.getDefault())
            ClockField("day$i", name, p.days[i], m, size = 17, next = if (i < 6) "day${i + 1}" else null) { value ->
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
private fun AdvancedProfile(state: AppState, p: Profile, set: (Profile.() -> Profile) -> Unit) {
    Question(stringResource(R.string.enter_breaks), stringResource(R.string.info_enter_breaks))
    Segments(
        listOf(false to stringResource(R.string.breaks_auto), true to stringResource(R.string.breaks_manual)),
        p.manual,
    ) { set { copy(manual = it) } }

    Question(stringResource(R.string.break_rule), stringResource(R.string.info_break_rule))
    Segments(
        listOf(
            Rule.NONE to stringResource(R.string.rule_none),
            Rule.LEGAL to stringResource(R.string.rule_legal),
            Rule.CUSTOM to stringResource(R.string.rule_custom),
        ),
        p.rule,
    ) { set { copy(rule = it) } }
    if (p.rule == Rule.CUSTOM) Steps(p, set)
    if (p.rule != Rule.NONE) {
        val short = listOf(Short.RULE to stringResource(R.string.short_rule), Short.ENTERED to stringResource(R.string.short_entered))
        Question(stringResource(R.string.basis), stringResource(R.string.info_basis))
        Segments(
            listOf(Basis.WORKED to stringResource(R.string.mode_worked), Basis.TARGET to stringResource(R.string.basis_target)),
            p.basis,
        ) { set { copy(basis = it) } }
        Question(stringResource(R.string.short_auto), stringResource(R.string.info_short))
        Segments(short, p.shortAuto) { set { copy(shortAuto = it) } }
        Question(stringResource(R.string.short_manual), stringResource(R.string.info_short))
        Segments(short, p.shortManual) { set { copy(shortManual = it) } }
        if (p.basis == Basis.WORKED) {
            Question(stringResource(R.string.transition), stringResource(R.string.info_transition))
            Segments(
                listOf(
                    Transition.SLIDING to stringResource(R.string.transition_sliding),
                    Transition.FULL to stringResource(R.string.transition_full),
                ),
                p.transition,
            ) { set { copy(transition = it) } }
        }
    }

    Question(stringResource(R.string.frame), stringResource(R.string.info_frame))
    Segments(onOff(), p.frame) { set { copy(frame = it) } }
    if (p.frame) {
        Fields {
            val m = Modifier.weight(1f)
            ClockField("frameFrom", stringResource(R.string.from), p.frameFrom, m, next = "frameTo") { set { copy(frameFrom = it) } }
            ClockField("frameTo", stringResource(R.string.to), p.frameTo, m) { set { copy(frameTo = it) } }
        }
        if (nightMinutes(p.frameFrom, if (p.frameTo <= p.frameFrom) p.frameTo + DAY else p.frameTo) > 0) {
            Warning(listOf(stringResource(R.string.warn_night_frame)))
        }
        Question(stringResource(R.string.outside), stringResource(R.string.info_outside))
        Segments(
            listOf(true to stringResource(R.string.outside_count), false to stringResource(R.string.outside_ignore)),
            p.outsideCounts,
        ) { set { copy(outsideCounts = it) } }
        Question(stringResource(R.string.deduct), stringResource(R.string.info_deduct))
        Segments(deductions(), p.deduct) { set { copy(deduct = it) } }
    }

    Question(stringResource(R.string.core), stringResource(R.string.info_core))
    Segments(onOff(), p.core) { set { copy(core = it) } }
    if (p.core) Fields {
        val m = Modifier.weight(1f)
        ClockField("coreFrom", stringResource(R.string.from), p.coreFrom, m, next = "coreTo") { set { copy(coreFrom = it) } }
        ClockField("coreTo", stringResource(R.string.to), p.coreTo, m) { set { copy(coreTo = it) } }
    }

    Question(stringResource(R.string.limit), stringResource(R.string.info_limit))
    Segments(onOff(), p.limit > 0) { set { copy(limit = if (it) 600 else 0) } }
    if (p.limit > 0) {
        ClockField("limit", stringResource(R.string.limit_per_day), p.limit) { set { copy(limit = it.coerceAtLeast(1)) } }
        Question(stringResource(R.string.time_over_limit), stringResource(R.string.info_over_limit))
        Segments(
            listOf(true to stringResource(R.string.over_ignored), false to stringResource(R.string.over_counts)),
            p.cap,
        ) { set { copy(cap = it) } }
    }

    var asked by remember { mutableStateOf(false) }
    ActionButton(stringResource(if (asked) R.string.delete_confirm else R.string.delete_profile)) {
        if (asked) state.deleteProfile() else asked = true
    }
}

@Composable
private fun Steps(p: Profile, set: (Profile.() -> Profile) -> Unit) {
    fun change(index: Int, edit: Step.() -> Step) = set { copy(steps = steps.mapIndexed { i, s -> if (i == index) s.edit() else s }) }
    p.steps.forEachIndexed { i, step ->
        Fields {
            val m = Modifier.weight(1f)
            ClockField("above$i", stringResource(R.string.step_above), step.above, m, next = "rest$i") { change(i) { copy(above = it) } }
            NumberField("rest$i", stringResource(R.string.break_minutes), step.pause, m, max = 999) { change(i) { copy(pause = it) } }
            DeleteButton(stringResource(R.string.delete_step)) { set { copy(steps = steps.filterIndexed { j, _ -> j != i }) } }
        }
    }
    ActionButton(stringResource(R.string.add_step)) { set { copy(steps = steps + Step(540, 45)) } }
}
