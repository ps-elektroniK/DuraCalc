package io.github.ps_elektronik.duracalc.core

import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.roundToLong

/** Units of the time calculator. Months and years only work together with a date. */
enum class CalcUnit(val calendar: Boolean = false) {
    MINUTES, HOURS, DAYS, WEEKS, MONTHS(true), YEARS(true)
}

enum class CalcOp { PLUS, MINUS, TIMES, DIVIDE, OPEN, CLOSE }

/** A point in time. Without a [minute] of the day it is only a date and counts from midnight. */
data class CalcMoment(val date: LocalDate, val minute: Int? = null) {
    fun at(zone: ZoneId): ZonedDateTime {
        val m = minute ?: 0
        return ZonedDateTime.of(date, LocalTime.of(m / 60, m % 60), zone)
    }
}

/** What a calculation is made of. A number without a unit is a factor or still incomplete. */
sealed interface CalcToken {
    data class Number(val digits: String, val unit: CalcUnit? = null) : CalcToken {
        val value: Double get() = digits.toDoubleOrNull() ?: 0.0
    }
    data class Moment(val moment: CalcMoment) : CalcToken
    data class Sign(val op: CalcOp) : CalcToken
}

/** Why a key had no effect or why a calculation has no result yet. */
enum class CalcError {
    ADD_MOMENTS, SUBTRACT_MOMENT, MULTIPLY_MOMENT, MULTIPLY_TIMES, DIVIDE_BY_TIME, DIVIDE_BY_ZERO,
    NEEDS_SIGN, NEEDS_UNIT, NEEDS_NUMBER, NEEDS_MOMENT, WHOLE_ONLY, NO_BRACKET, EMPTY_BRACKET, INCOMPLETE,
}

sealed interface CalcResult {
    /** [change] is set if hours or minutes crossed a change of the clocks, [months] if months or years were added. */
    data class At(
        val time: ZonedDateTime,
        val change: ClockChange? = null,
        val months: Pair<ZonedDateTime, ZonedDateTime>? = null,
    ) : CalcResult

    /** [span], [months] and [change] are set if the result is exactly the distance between two moments. */
    data class Length(
        val days: Long,
        val minutes: Double,
        val span: Span? = null,
        val months: Pair<ZonedDateTime, ZonedDateTime>? = null,
        val change: ClockChange? = null,
    ) : CalcResult {
        val total: Long get() = (days * DAY + minutes).roundToLong()
    }

    /** How often one duration fits into another. */
    data class Ratio(val value: Double) : CalcResult
}

/** Minute of the day for a time that is being typed; null if there is no such time. */
fun typedMinute(typed: String): Int? {
    if (typed.isEmpty()) return 0
    val digits = typed.map { it - '0' }
    // 73 can only become 7:3x, whereas 18 is an hour.
    val short = typed.length > 1 && typed.take(2).toInt() > 23
    val hour = if (typed.length == 1 || short) digits[0] else typed.take(2).toInt()
    val rest = typed.drop(if (typed.length == 1 || short) 1 else 2)
    val minute = when (rest.length) {
        0 -> 0
        1 -> digits.last() * 10
        2 -> rest.toInt()
        else -> return null
    }
    return if (minute > 59) null else hour * 60 + minute
}

/** The time of a date while it is being typed. [invalid] marks a digit that was rejected. */
data class TimeEntry(val date: LocalDate, val typed: String = "", val invalid: Boolean = false) {
    val minute: Int? get() = if (typed.isEmpty()) null else typedMinute(typed)

    fun key(digit: Char): TimeEntry = when {
        typed.length == 4 -> this
        typedMinute(typed + digit) == null -> copy(invalid = true)
        else -> TimeEntry(date, typed + digit)
    }

    fun erase() = TimeEntry(date, typed.dropLast(1))

    /** For example --:--, 18:-- or 07:3-. */
    val text: String
        get() {
            val short = typed.length > 1 && typed.take(2).toInt() > 23
            return when {
                typed.isEmpty() -> "--:--"
                short -> "0" + typed[0] + ":" + typed.drop(1).padEnd(2, '-')
                else -> typed.take(2) + ":" + typed.drop(2).padEnd(2, '-')
            }
        }
}

/** [complete] is false if [result] only covers the beginning of the calculation; [problem] says what is missing. */
data class CalcOutcome(val result: CalcResult?, val complete: Boolean, val problem: CalcError? = null)

/** A part of the calculation between signs outside of brackets; [from] until [to] is its content without the [sign]. */
data class CalcLine(val sign: CalcOp?, val from: Int, val to: Int)

/**
 * A calculation entered key by key. New input goes to the [cursor]. While a [line] is selected and still [fresh],
 * the next digit replaces its content, and plus and minus change its sign.
 */
data class CalcInput(
    val tokens: List<CalcToken> = emptyList(),
    val cursor: Int = tokens.size,
    val line: Int? = null,
    val fresh: Boolean = false,
    val error: CalcError? = null,
    /** True if the [error] is about a line that cannot be removed. */
    val refused: Boolean = false,
) {
    private val last get() = tokens.getOrNull(cursor - 1)
    private val before get() = tokens.getOrNull(cursor - 2)
    private val open get() = (last as? CalcToken.Number)?.takeIf { it.unit == null }
    private val factor get() = before.isOp(CalcOp.TIMES, CalcOp.DIVIDE)

    /** The last number has no unit yet and is no factor either. */
    val needsUnit get() = open != null && !factor

    /** Number of brackets that are not closed yet. */
    val openBrackets get() = depth(tokens)

    /** Lines are separated by plus and minus outside of brackets. */
    val lines: List<CalcLine>
        get() {
            val out = mutableListOf(CalcLine(null, 0, 0))
            var depth = 0
            tokens.forEachIndexed { i, token ->
                if (token.isOp(CalcOp.OPEN)) depth++
                if (token.isOp(CalcOp.CLOSE)) depth--
                if (depth == 0 && token.isOp(CalcOp.PLUS, CalcOp.MINUS)) {
                    val line = CalcLine((token as CalcToken.Sign).op, i + 1, i + 1)
                    if (i == 0) out[0] = line else out += line
                } else out[out.lastIndex] = out.last().copy(to = i + 1)
            }
            return out
        }

    private fun fail(error: CalcError) = copy(error = error, refused = false)

    /** Replaces everything before the cursor, unless the result can never become valid. */
    private fun put(left: List<CalcToken>, zone: ZoneId?): CalcInput {
        val all = left + tokens.drop(cursor)
        if (zone != null) conflict(all, zone)?.let { return fail(it) }
        val next = CalcInput(all, left.size)
        return if (line == null) next else next.copy(line = next.lines.indexOfFirst { left.size in it.from..it.to }.takeIf { it >= 0 })
    }

    private fun left() = tokens.take(cursor)
    private fun change(token: CalcToken, zone: ZoneId?) = put(left().dropLast(1) + token, zone)
    private fun append(vararg token: CalcToken, zone: ZoneId?) = put(left() + token, zone)

    /** The first new value for a selected line removes the old content. */
    private fun emptied(): CalcInput {
        val selected = line?.takeIf { fresh }?.let { lines.getOrNull(it) } ?: return this
        return copy(tokens = tokens.take(selected.from) + tokens.drop(selected.to), cursor = selected.from, fresh = false)
    }

    /** Keeps what was there before if a key was rejected. */
    private fun CalcInput.orKeep(): CalcInput = if (error != null) this@CalcInput.fail(error) else this

    fun key(char: Char, zone: ZoneId): CalcInput = emptied().digit(char, zone).orKeep()

    private fun digit(char: Char, zone: ZoneId): CalcInput {
        if (last is CalcToken.Moment || last.isOp(CalcOp.CLOSE)) return fail(CalcError.NEEDS_SIGN)
        val fresh = CalcToken.Number(if (char == '.') "0." else char.toString())
        val part = open ?: return append(fresh, zone = zone)
        return when {
            part.digits.length >= 6 || char == '.' && '.' in part.digits -> copy(error = null)
            part.digits == "0" && char != '.' -> change(fresh, zone)
            else -> change(CalcToken.Number(part.digits + char), zone)
        }
    }

    fun unit(unit: CalcUnit, zone: ZoneId): CalcInput {
        val part = open ?: return fail(CalcError.NEEDS_NUMBER)
        if (unit.calendar) {
            if (tokens.none { it is CalcToken.Moment }) return fail(CalcError.NEEDS_MOMENT)
            if ('.' in part.digits) return fail(CalcError.WHOLE_ONLY)
        }
        return change(part.copy(unit = unit), zone)
    }

    /** Plus, minus, times, divided by and brackets. */
    fun op(op: CalcOp, zone: ZoneId): CalcInput = when (op) {
        CalcOp.PLUS, CalcOp.MINUS -> if (line != null && fresh) changeSign(op, zone) else sign(op, zone)
        CalcOp.TIMES, CalcOp.DIVIDE -> multiply(op, zone)
        CalcOp.OPEN -> emptied().openBracket(zone).orKeep()
        CalcOp.CLOSE -> closeBracket(zone)
    }

    private fun sign(op: CalcOp, zone: ZoneId): CalcInput {
        val sign = CalcToken.Sign(op)
        return when {
            needsUnit -> fail(CalcError.NEEDS_UNIT)
            last == null || last.isOp(CalcOp.OPEN) -> if (op == CalcOp.MINUS) append(sign, zone = zone) else copy(error = null)
            last is CalcToken.Sign && !last.isOp(CalcOp.CLOSE) -> change(sign, zone)
            else -> append(sign, zone = zone)
        }
    }

    private fun changeSign(op: CalcOp, zone: ZoneId): CalcInput {
        val index = line ?: return this
        val selected = lines.getOrNull(index) ?: return this
        val sign = CalcToken.Sign(op)
        val all = when {
            index == 0 && op == CalcOp.PLUS -> tokens.drop(selected.from)
            selected.sign == null -> listOf(sign) + tokens
            else -> tokens.mapIndexed { i, old -> if (i == selected.from - 1) sign else old }
        }
        conflict(all, zone)?.let { return fail(it) }
        return CalcInput(all).select(index)
    }

    private fun multiply(op: CalcOp, zone: ZoneId): CalcInput = when {
        last == null || last.isOp(CalcOp.PLUS, CalcOp.MINUS, CalcOp.OPEN) -> fail(CalcError.NEEDS_NUMBER)
        last is CalcToken.Moment -> fail(CalcError.MULTIPLY_MOMENT)
        last.isOp(CalcOp.TIMES, CalcOp.DIVIDE) -> change(CalcToken.Sign(op), zone)
        open != null && before is CalcToken.Number -> fail(CalcError.NEEDS_UNIT)
        else -> append(CalcToken.Sign(op), zone = zone)
    }

    private fun openBracket(zone: ZoneId): CalcInput {
        val bracket = CalcToken.Sign(CalcOp.OPEN)
        return when {
            last is CalcToken.Moment || last.isOp(CalcOp.CLOSE) || last is CalcToken.Number && open == null -> fail(CalcError.NEEDS_SIGN)
            open == null -> append(bracket, zone = zone)
            before is CalcToken.Number -> fail(CalcError.NEEDS_UNIT)
            // 2 ( means 2 times (
            else -> append(CalcToken.Sign(CalcOp.TIMES), bracket, zone = zone)
        }
    }

    private fun closeBracket(zone: ZoneId): CalcInput = when {
        depth(left()) <= 0 -> fail(CalcError.NO_BRACKET)
        last is CalcToken.Sign && !last.isOp(CalcOp.CLOSE) -> fail(CalcError.EMPTY_BRACKET)
        needsUnit -> fail(CalcError.NEEDS_UNIT)
        else -> append(CalcToken.Sign(CalcOp.CLOSE), zone = zone)
    }

    /** The input with an [error] if no moment can follow here, otherwise without one. */
    fun checkMoment(zone: ZoneId): CalcInput {
        val probe = moment(CalcMoment(LocalDate.of(2026, 1, 1)), zone)
        return copy(error = probe.error)
    }

    fun moment(moment: CalcMoment, zone: ZoneId): CalcInput = emptied().insert(moment, zone).orKeep()

    private fun insert(moment: CalcMoment, zone: ZoneId): CalcInput = when {
        last.isOp(CalcOp.TIMES, CalcOp.DIVIDE) -> fail(CalcError.MULTIPLY_MOMENT)
        open != null -> fail(CalcError.NEEDS_UNIT)
        last != null && (last !is CalcToken.Sign || last.isOp(CalcOp.CLOSE)) -> fail(CalcError.NEEDS_SIGN)
        else -> append(CalcToken.Moment(moment), zone = zone)
    }

    fun erase(): CalcInput {
        val token = last as? CalcToken.Number ?: return if (last == null) copy(error = null, fresh = false) else put(left().dropLast(1), null)
        return when {
            token.unit != null -> change(CalcToken.Number(token.digits), null)
            token.digits.length > 1 -> change(CalcToken.Number(token.digits.dropLast(1)), null)
            else -> put(left().dropLast(1), null)
        }
    }

    /** Selects a line for changes; selecting it again returns to the end. */
    fun select(index: Int): CalcInput {
        val selected = lines.getOrNull(index)
        return if (tokens.isEmpty() || selected == null || line == index) CalcInput(tokens)
        else CalcInput(tokens, selected.to, index, true)
    }

    fun removeLine(index: Int, zone: ZoneId): CalcInput {
        val selected = lines.getOrNull(index) ?: return this
        val start = if (selected.sign == null) selected.from else selected.from - 1
        val rest = tokens.take(start) + tokens.drop(selected.to)
        val all = if (rest.firstOrNull().isOp(CalcOp.PLUS)) rest.drop(1) else rest
        conflict(all, zone)?.let { return copy(error = it, refused = true) }
        return CalcInput(all)
    }

    fun evaluate(zone: ZoneId): CalcResult? = outcome(zone).result

    /** The result of the longest valid beginning, so something is shown while typing. */
    fun outcome(zone: ZoneId): CalcOutcome {
        var problem: CalcError? = null
        for (size in tokens.size downTo 1) {
            try {
                return CalcOutcome(calculate(tokens.take(size), zone), size == tokens.size, problem)
            } catch (e: CalcProblem) {
                if (size == tokens.size) problem = e.error
            }
        }
        return CalcOutcome(null, tokens.isEmpty(), problem)
    }

    /** Intermediate result of a line with several factors or brackets, otherwise null. */
    fun lineResult(line: CalcLine, zone: ZoneId): CalcResult? {
        val part = tokens.subList(line.from, line.to)
        if (part.none { it is CalcToken.Sign }) return null
        return try { calculate(part, zone) } catch (_: CalcProblem) { null }
    }
}

private fun CalcToken?.isOp(vararg ops: CalcOp) = this is CalcToken.Sign && op in ops

private fun depth(tokens: List<CalcToken>) = tokens.sumOf { when { it.isOp(CalcOp.OPEN) -> 1; it.isOp(CalcOp.CLOSE) -> -1; else -> 0 }.toInt() }

/** [pending] means that further input can still solve the problem. */
private class CalcProblem(val error: CalcError, val pending: Boolean) : Exception()

private fun conflict(tokens: List<CalcToken>, zone: ZoneId): CalcError? =
    try {
        if (tokens.isNotEmpty()) calculate(tokens, zone)
        null
    } catch (e: CalcProblem) {
        if (e.pending) null else e.error
    }

/** Intermediate value. [open] marks a bracket that is not closed yet, so its value can still change. */
private sealed class Value {
    abstract val open: Boolean

    data class At(val at: CalcResult.At, override val open: Boolean = false) : Value()
    data class Length(val months: Long, val length: CalcResult.Length, override val open: Boolean = false) : Value()
    data class Number(val number: Double, val ratio: Boolean = false, override val open: Boolean = false) : Value()

    fun marked(value: Boolean): Value = when (this) {
        is At -> copy(open = value)
        is Length -> copy(open = value)
        is Number -> copy(open = value)
    }
}

/** Splits days into whole days and minutes, tolerating rounding errors. */
private fun length(months: Long, days: Double, minutes: Double): Value.Length {
    val whole = (days + if (days < 0) -1e-9 else 1e-9).toLong()
    return Value.Length(months, CalcResult.Length(whole, minutes + (days - whole) * DAY))
}

/**
 * Brackets first, then times and divided by, then plus and minus.
 * Next to a moment, days, weeks, months and years follow the calendar while hours and minutes are exact,
 * also when the clocks change. Without a moment, a day has 24 hours. With a fixed offset as [zone], every day has 24 hours.
 */
private fun calculate(tokens: List<CalcToken>, zone: ZoneId): CalcResult {
    var index = 0
    fun take(op: CalcOp) = tokens.getOrNull(index).isOp(op).also { if (it) index++ }

    class Parser {
        fun sum(): Value {
            var left = if (take(CalcOp.MINUS)) negate(product()) else product()
            while (true) left = when {
                take(CalcOp.PLUS) -> add(left, product(), 1, zone)
                take(CalcOp.MINUS) -> add(left, product(), -1, zone)
                else -> return left
            }
        }

        fun product(): Value {
            var left = factor()
            while (true) left = when {
                take(CalcOp.TIMES) -> multiply(left, factor(), false)
                take(CalcOp.DIVIDE) -> multiply(left, factor(), true)
                else -> return left
            }
        }

        fun factor(): Value {
            if (take(CalcOp.OPEN)) {
                val value = sum()
                if (take(CalcOp.CLOSE)) return value.marked(false)
                if (index < tokens.size) throw CalcProblem(CalcError.NEEDS_SIGN, true)
                return value.marked(true)
            }
            return when (val token = tokens.getOrNull(index)) {
                is CalcToken.Moment -> Value.At(CalcResult.At(token.moment.at(zone))).also { index++ }
                is CalcToken.Number -> if (token.unit == null) Value.Number(token.value).also { index++ } else amount()
                else -> throw CalcProblem(CalcError.INCOMPLETE, true)
            }
        }

        /** Consecutive amounts such as 8 h 30 min belong together. */
        fun amount(): Value {
            var months = 0L
            var days = 0.0
            var minutes = 0.0
            while (true) {
                val token = tokens.getOrNull(index) as? CalcToken.Number ?: break
                when (token.unit) {
                    null -> throw CalcProblem(CalcError.NEEDS_UNIT, true)
                    CalcUnit.YEARS -> months += token.value.toLong() * 12
                    CalcUnit.MONTHS -> months += token.value.toLong()
                    CalcUnit.WEEKS -> days += token.value * 7
                    CalcUnit.DAYS -> days += token.value
                    CalcUnit.HOURS -> minutes += token.value * 60
                    CalcUnit.MINUTES -> minutes += token.value
                }
                index++
            }
            return length(months, days, minutes)
        }
    }

    val value = Parser().sum()
    if (index < tokens.size) throw CalcProblem(CalcError.NEEDS_SIGN, true)
    return when (value) {
        is Value.At -> value.at
        is Value.Length -> if (value.months == 0L) value.length else throw CalcProblem(CalcError.NEEDS_MOMENT, true)
        is Value.Number -> if (value.ratio) CalcResult.Ratio(value.number) else throw CalcProblem(CalcError.NEEDS_UNIT, true)
    }
}

private fun negate(value: Value): Value = when (value) {
    is Value.At -> throw CalcProblem(CalcError.SUBTRACT_MOMENT, value.open)
    is Value.Length -> Value.Length(-value.months, CalcResult.Length(-value.length.days, -value.length.minutes), value.open)
    is Value.Number -> value.copy(number = -value.number)
}

private fun add(a: Value, b: Value, sign: Int, zone: ZoneId): Value {
    val pending = a.open || b.open
    return when {
        a is Value.At && b is Value.At -> {
            if (sign > 0) throw CalcProblem(CalcError.ADD_MOMENTS, pending)
            Value.Length(0, distance(b.at.time, a.at.time))
        }
        a is Value.At && b is Value.Length -> Value.At(a.at.plus(b, sign))
        a is Value.Length && b is Value.At -> {
            if (sign < 0) throw CalcProblem(CalcError.SUBTRACT_MOMENT, pending)
            Value.At(b.at.plus(a, 1))
        }
        a is Value.Length && b is Value.Length -> Value.Length(
            a.months + sign * b.months,
            CalcResult.Length(a.length.days + sign * b.length.days, a.length.minutes + sign * b.length.minutes),
        )
        a is Value.Number && b is Value.Number -> Value.Number(a.number + sign * b.number)
        else -> throw CalcProblem(CalcError.NEEDS_UNIT, true)
    }
}

private fun multiply(a: Value, b: Value, divide: Boolean): Value {
    val pending = a.open || b.open
    if (a is Value.At || b is Value.At) throw CalcProblem(CalcError.MULTIPLY_MOMENT, pending)
    fun minutes(value: Value.Length) = value.length.days * DAY.toDouble() + value.length.minutes
    if (divide && (b is Value.Number && b.number == 0.0 || b is Value.Length && b.months == 0L && minutes(b) == 0.0)) {
        throw CalcProblem(CalcError.DIVIDE_BY_ZERO, true)
    }
    if (a is Value.Length && b is Value.Length) {
        if (!divide) throw CalcProblem(CalcError.MULTIPLY_TIMES, pending)
        if (a.months != 0L || b.months != 0L) throw CalcProblem(CalcError.NEEDS_MOMENT, pending)
        return Value.Number(minutes(a) / minutes(b), ratio = true)
    }
    if (a is Value.Number && b is Value.Number) {
        return Value.Number(if (divide) a.number / b.number else a.number * b.number, a.ratio || b.ratio)
    }
    if (divide && b is Value.Length) throw CalcProblem(CalcError.DIVIDE_BY_TIME, pending)
    val length = (a as? Value.Length) ?: b as Value.Length
    val number = ((if (a is Value.Number) a else b) as Value.Number).number
    val factor = if (divide) 1 / number else number
    val months = length.months * factor
    if (abs(months - months.roundToLong()) > 1e-9) throw CalcProblem(CalcError.WHOLE_ONLY, false)
    return length(months.roundToLong(), length.length.days * factor, length.length.minutes * factor)
}

private fun distance(from: ZonedDateTime, to: ZonedDateTime): CalcResult.Length {
    val span = spanBetween(from, to)
    val order = if (span.past) to to from else from to to
    return CalcResult.Length(
        0, (if (span.past) -span.totalMinutes else span.totalMinutes).toDouble(),
        span, order, clockChange(order.first, order.second),
    )
}

/** Adds months, then calendar days, then exact minutes, and remembers if the clocks change during these minutes. */
private fun CalcResult.At.plus(value: Value.Length, sign: Int): CalcResult.At {
    val shifted = time.plusMonths(sign * value.months)
    val from = shifted.plusDays(sign * value.length.days)
    val to = from.plusMinutes((sign * value.length.minutes).roundToLong())
    val shift = offsetMinutes(to) - offsetMinutes(from)
    return CalcResult.At(
        time = to,
        change = if (shift == 0) change else clockChange(change?.from ?: from, to, shift + (change?.shift ?: 0)),
        months = if (value.months == 0L) months else (months?.first ?: time) to shifted,
    )
}

private fun offsetMinutes(time: ZonedDateTime) = time.offset.totalSeconds / 60

/**
 * The clocks were changed between [from] and [to]; [shift] minutes are the effect on the time shown at [to].
 * [date] is only known if there was a single change.
 */
data class ClockChange(val from: ZonedDateTime, val to: ZonedDateTime, val shift: Int, val date: LocalDate?) {
    /** True if the clocks went forward, as in spring. */
    val forward: Boolean get() = (shift > 0) == !to.isBefore(from)
}

private fun clockChange(from: ZonedDateTime, to: ZonedDateTime, shift: Int = offsetMinutes(to) - offsetMinutes(from)): ClockChange? {
    if (shift == 0) return null
    val first = minOf(from.toInstant(), to.toInstant())
    val end = maxOf(from.toInstant(), to.toInstant())
    val rules = from.zone.rules
    val next = rules.nextTransition(first)?.takeIf { !it.instant.isAfter(end) }
    val single = next != null && rules.nextTransition(next.instant)?.instant?.isAfter(end) != false
    return ClockChange(from, to, shift, if (single) next!!.dateTimeBefore.toLocalDate() else null)
}

/** Days that fall into one calendar month; [partial] if it is not the whole month. */
data class MonthDays(val month: YearMonth, val days: Int, val partial: Boolean)

/** Splits the full days between two moments into calendar months. The sum is always the number of full days. */
fun monthDays(a: ZonedDateTime, b: ZonedDateTime): List<MonthDays> {
    val from = if (b.isBefore(a)) b else a
    val to = if (b.isBefore(a)) a else b
    val first = YearMonth.from(from)
    val last = YearMonth.from(to)
    if (first == last) return emptyList()
    val out = mutableListOf(MonthDays(first, first.lengthOfMonth() - from.dayOfMonth, true))
    var month = first.plusMonths(1)
    while (month < last) {
        out += MonthDays(month, month.lengthOfMonth(), false)
        month = month.plusMonths(1)
    }
    val rest = ChronoUnit.DAYS.between(from, to).toInt() - out.sumOf { it.days }
    out += MonthDays(last, rest, rest < last.lengthOfMonth())
    return out.filter { it.days > 0 }
}
