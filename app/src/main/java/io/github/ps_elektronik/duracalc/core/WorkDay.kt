package io.github.ps_elektronik.duracalc.core

import kotlin.math.max
import kotlin.math.min

/** Minutes per day. All times and durations in this package are whole minutes. */
const val DAY = 1440

enum class Mode { END, WORKED }
enum class TargetKind { DAY, WEEK }
enum class Rule { NONE, LEGAL, CUSTOM }
enum class Basis { WORKED, TARGET }
enum class Transition { SLIDING, FULL }

/** What counts if the entered break is shorter than the rule demands. */
enum class Short { RULE, ENTERED }

/** Where breaks without a clock time are deducted first. */
enum class Deduct { INSIDE, OUTSIDE }

/** More than [above] minutes of work require [pause] minutes of break. */
data class Step(val above: Int, val pause: Int)

/** Statutory breaks in Germany (section 4 ArbZG). */
val LEGAL_STEPS = listOf(Step(360, 30), Step(540, 45))

data class Profile(
    val name: String = "",
    val mode: Mode = Mode.END,
    val targetKind: TargetKind = TargetKind.DAY,
    val target: Int = 480,
    val week: Int = 2400,
    val days: List<Int> = distribute(2400),
    val manual: Boolean = false,
    val pause: Int = 30,
    val rule: Rule = Rule.LEGAL,
    val steps: List<Step> = listOf(Step(240, 15), Step(360, 30)),
    val basis: Basis = Basis.WORKED,
    val transition: Transition = Transition.SLIDING,
    val shortAuto: Short = Short.RULE,
    val shortManual: Short = Short.ENTERED,
    val deduct: Deduct = Deduct.INSIDE,
    val limit: Int = 600,
    val frame: Boolean = true,
    val frameFrom: Int = 360,
    val frameTo: Int = 1260,
    val outsideCounts: Boolean = true,
    val core: Boolean = false,
    val coreFrom: Int = 540,
    val coreTo: Int = 900,
) {
    /** Target for a weekday, 0 = Monday. */
    fun targetOn(weekday: Int): Int = if (targetKind == TargetKind.WEEK) days[weekday] else target
}

/** A manual break: either from/to as clock times or only a duration. */
data class Pause(val timed: Boolean = true, val from: Int = 720, val to: Int = 750, val minutes: Int = 15)

/** Breaks as entered: a total in automatic mode, single entries in manual mode. */
data class PauseInput(val manual: Boolean, val total: Int = 0, val entries: List<Pause> = emptyList())

data class DayResult(
    val attendance: Int,
    /** Work outside the working time frame; not credited. */
    val outside: Int,
    /** Break that was deducted, including minutes added by the rule. */
    val pause: Int,
    val entered: Int,
    val required: Int,
    /** Work credited towards the target. */
    val credited: Int,
    /** Work relevant for breaks and the daily limit. */
    val work: Int,
    /** Working time above which [required] applies, 0 if no break is required. */
    val threshold: Int,
)

data class EndResult(val end: Int, val fits: Boolean, val missing: Int = 0)

/** Spreads weekly minutes evenly over Monday to Friday; the first days take the remainder. */
fun distribute(week: Int): List<Int> =
    List(7) { if (it < 5) min(DAY - 1, week / 5 + if (it < week % 5) 1 else 0) else 0 }

private fun overlap(a: Int, b: Int, c: Int, d: Int) = max(0, min(b, d) - max(a, c))

/** A daily window repeated for the previous, current and following days. */
private fun windows(from: Int, to: Int): List<IntRange> {
    val end = if (to <= from) to + DAY else to
    return (-1..3).map { (from + it * DAY)..(end + it * DAY) }
}

private fun inWindows(a: Int, b: Int, w: List<IntRange>) = w.sumOf { overlap(a, b, it.first, it.last) }

/** Minutes between [start] and [end] that fall into the German night period, 23:00 to 06:00. */
fun nightMinutes(start: Int, end: Int) = inWindows(start, end, windows(1380, 360))

private fun Profile.stepFor(work: Int): Step? = when (rule) {
    Rule.NONE -> emptyList()
    Rule.LEGAL -> LEGAL_STEPS
    Rule.CUSTOM -> steps
}.filter { work > it.above }.maxByOrNull { it.pause }

private fun Profile.requiredFor(work: Int): Int = stepFor(work)?.pause ?: 0

/** Timed breaks as absolute, merged intervals clipped to the working day. */
private fun intervals(start: Int, end: Int, entries: List<Pause>): List<Pair<Int, Int>> {
    val out = mutableListOf<Pair<Int, Int>>()
    entries.filter { it.timed }.map {
        var a = it.from
        while (a < start) a += DAY
        a to a + (it.to - it.from + DAY) % DAY
    }.map { max(it.first, start) to min(it.second, end) }
        .filter { it.second > it.first }
        .sortedBy { it.first }
        .forEach {
            val last = out.lastOrNull()
            if (last != null && it.first <= last.second) out[out.size - 1] = last.first to max(last.second, it.second)
            else out += it
        }
    return out
}

/** Evaluates one working day. [end] is absolute and may lie beyond midnight (> [DAY]). */
fun evaluate(p: Profile, start: Int, end: Int, input: PauseInput, target: Int): DayResult {
    val attendance = max(0, end - start)
    val frame = if (p.frame) windows(p.frameFrom, p.frameTo) else null
    fun inside(a: Int, b: Int) = if (frame == null) b - a else inWindows(a, b, frame)

    val insideGross = inside(start, start + attendance)
    val timed = if (input.manual) intervals(start, end, input.entries) else emptyList()
    val timedAll = timed.sumOf { it.second - it.first }
    val timedInside = timed.sumOf { inside(it.first, it.second) }
    val loose = if (input.manual) input.entries.filter { !it.timed }.sumOf { it.minutes } else input.total

    val base = if (p.outsideCounts) attendance else insideGross
    val timedBase = if (p.outsideCounts) timedAll else timedInside
    val entered = timedBase + loose
    val step = p.stepFor(if (p.basis == Basis.TARGET) target else base - entered)
    val required = step?.pause ?: 0

    var pause = entered
    if (required > entered && (if (input.manual) p.shortManual else p.shortAuto) == Short.RULE) {
        if (p.basis == Basis.TARGET || p.transition == Transition.FULL) pause = required
        else while (p.requiredFor(base - pause) > pause) pause++
    }
    // Everything beyond the timed breaks has no clock time and is assigned by the profile setting.
    val free = min(pause - timedBase, attendance - timedAll)
    val insideLeft = insideGross - timedInside
    val outsideLeft = attendance - insideGross - (timedAll - timedInside)
    val fromInside = if (p.deduct == Deduct.INSIDE || !p.outsideCounts) min(free, insideLeft) else free - min(free, outsideLeft)
    val credited = insideLeft - fromInside
    val outside = outsideLeft - (free - fromInside)
    return DayResult(
        attendance = attendance,
        outside = outside,
        pause = timedAll + free,
        entered = entered,
        required = required,
        credited = credited,
        work = if (p.outsideCounts) credited + outside else credited,
        threshold = step?.above ?: 0,
    )
}

/** Longest wait for the frame to open that still counts as the same working day. */
private const val MAX_WAIT = 240

/** First minute at which [target] is reached. If the frame closes earlier, it is ignored and [EndResult.missing] is set. */
fun findEnd(p: Profile, start: Int, input: PauseInput, target: Int): EndResult {
    val last = start + 2 * DAY
    val frame = if (p.frame) windows(p.frameFrom, p.frameTo).first { it.last > start } else null
    val reachable = frame == null || frame.first - start <= MAX_WAIT
    val close = if (frame == null) last else min(last, frame.last)
    if (reachable) {
        for (e in start..close) if (evaluate(p, start, e, input, target).credited >= target) return EndResult(e, true)
    }
    val open = p.copy(frame = false)
    val end = (start..last).firstOrNull { evaluate(open, start, it, input, target).credited >= target } ?: last
    val got = if (reachable) evaluate(p, start, close, input, target).credited else 0
    return EndResult(end, false, target - got)
}

/** Clock time at which the daily limit is reached, or null if there is no limit. */
fun findLimit(p: Profile, start: Int, input: PauseInput, target: Int): Int? =
    if (p.limit <= 0) null
    else (start..start + 2 * DAY).firstOrNull { evaluate(p, start, it, input, target).work >= p.limit }

/** Minutes from [now] (clock time) to [end]; negative once [end] has passed. */
fun remaining(start: Int, end: Int, now: Int): Int = end - (if (now < start - DAY / 2) now + DAY else now)

/** Suggested length for another manual break: whatever is missing to the required break, otherwise 15 minutes. */
fun suggestPause(p: Profile, start: Int, end: Int?, entries: List<Pause>, target: Int): Int {
    val input = PauseInput(true, entries = entries)
    val day = evaluate(p, start, end ?: findEnd(p, start, input, target).end, input, target)
    return (day.required - day.entered).takeIf { it > 0 } ?: 15
}
