package io.github.ps_elektronik.duracalc.core

import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import kotlin.math.roundToLong

/** Units of the time calculator. Months and years only work together with a date. */
enum class CalcUnit(val calendar: Boolean = false) {
    MINUTES, HOURS, DAYS, WEEKS, MONTHS(true), YEARS(true)
}

data class CalcPart(val digits: String, val unit: CalcUnit? = null)

/** A point in time. Without a [minute] of the day it is only a date and counts from midnight. */
data class CalcMoment(val date: LocalDate, val minute: Int? = null) {
    fun at(zone: ZoneId): ZonedDateTime {
        val m = minute ?: 0
        return ZonedDateTime.of(date, LocalTime.of(m / 60, m % 60), zone)
    }
}

/** Either a duration made of [parts] or a [moment]. */
data class CalcTerm(
    val negative: Boolean = false,
    val parts: List<CalcPart> = emptyList(),
    val moment: CalcMoment? = null,
) {
    val empty get() = moment == null && parts.isEmpty()
}

/** Why a key had no effect. */
enum class CalcError {
    ADD_MOMENTS, SUBTRACT_MOMENT, NEEDS_SIGN, NEEDS_UNIT, NEEDS_NUMBER, NEEDS_MOMENT, WHOLE_ONLY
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

/** A calculation entered key by key, evaluated from left to right. Decimals use a point. */
data class CalcInput(val terms: List<CalcTerm> = emptyList(), val error: CalcError? = null) {
    private val last get() = terms.lastOrNull()
    private val open get() = last?.parts?.lastOrNull()?.takeIf { it.unit == null }

    /** The last number has no unit yet and is not counted. */
    val needsUnit get() = open != null

    private fun fail(error: CalcError) = copy(error = error)
    private fun withLast(term: CalcTerm) = CalcInput(terms.dropLast(1) + term)
    private fun withPart(part: CalcPart) = last!!.let { withLast(it.copy(parts = it.parts.dropLast(1) + part)) }
    private fun before(zone: ZoneId) = CalcInput(terms.dropLast(1)).evaluate(zone)

    fun key(char: Char): CalcInput {
        val term = last
        val part = open
        if (term?.moment != null) return fail(CalcError.NEEDS_SIGN)
        val fresh = CalcPart(if (char == '.') "0." else char.toString())
        return when {
            part != null -> when {
                part.digits.length >= 6 || char == '.' && '.' in part.digits -> copy(error = null)
                part.digits == "0" && char != '.' -> withPart(fresh)
                else -> withPart(CalcPart(part.digits + char))
            }
            term == null -> CalcInput(listOf(CalcTerm(parts = listOf(fresh))))
            else -> withLast(term.copy(parts = term.parts + fresh))
        }
    }

    fun unit(unit: CalcUnit, zone: ZoneId): CalcInput {
        val part = open ?: return fail(CalcError.NEEDS_NUMBER)
        if (unit.calendar) {
            if (before(zone) !is CalcResult.At) return fail(CalcError.NEEDS_MOMENT)
            if ('.' in part.digits) return fail(CalcError.WHOLE_ONLY)
        }
        return withPart(part.copy(unit = unit))
    }

    fun sign(negative: Boolean): CalcInput = when {
        needsUnit -> fail(CalcError.NEEDS_UNIT)
        last?.empty == true -> withLast(CalcTerm(negative))
        else -> CalcInput(terms + CalcTerm(negative))
    }

    /** The input with an [error] if no moment can follow here, otherwise without one. */
    fun checkMoment(zone: ZoneId): CalcInput {
        if (needsUnit) return fail(CalcError.NEEDS_UNIT)
        val term = last ?: return copy(error = null)
        if (!term.empty) return fail(CalcError.NEEDS_SIGN)
        val left = before(zone)
        if (!term.negative && left is CalcResult.At) return fail(CalcError.ADD_MOMENTS)
        if (term.negative && left !is CalcResult.At) return fail(CalcError.SUBTRACT_MOMENT)
        return copy(error = null)
    }

    fun moment(moment: CalcMoment, zone: ZoneId): CalcInput {
        val checked = checkMoment(zone)
        if (checked.error != null) return checked
        val term = last ?: return CalcInput(listOf(CalcTerm(moment = moment)))
        return withLast(CalcTerm(term.negative, moment = moment))
    }

    fun erase(): CalcInput {
        val term = last ?: return CalcInput()
        // Removing the content keeps the sign, except at the very beginning.
        fun emptied() = if (terms.size == 1 && !term.negative) CalcInput() else withLast(CalcTerm(term.negative))
        if (term.moment != null) return emptied()
        val part = term.parts.lastOrNull() ?: return CalcInput(terms.dropLast(1))
        if (part.unit != null) return withPart(CalcPart(part.digits))
        if (part.digits.length > 1) return withPart(CalcPart(part.digits.dropLast(1)))
        val rest = term.parts.dropLast(1)
        return if (rest.isEmpty()) emptied() else withLast(term.copy(parts = rest))
    }

    /**
     * Next to a moment, days, weeks, months and years follow the calendar while hours and minutes are exact,
     * also when the clocks change. Without a moment, a day has 24 hours. Null if nothing was entered.
     * With a fixed offset as [zone], every day has 24 hours.
     */
    fun evaluate(zone: ZoneId): CalcResult? {
        var result: CalcResult? = null
        for (term in terms) {
            val moment = term.moment?.at(zone)
            val left = result
            if (moment != null) {
                result = when {
                    left is CalcResult.At && term.negative -> spanBetween(moment, left.time).let {
                        val order = if (it.past) left.time to moment else moment to left.time
                        CalcResult.Length(
                            0, (if (it.past) -it.totalMinutes else it.totalMinutes).toDouble(),
                            it, order, clockChange(order.first, order.second),
                        )
                    }
                    left is CalcResult.Length -> CalcResult.At(moment).plusExact(left.days, left.minutes.roundToLong())
                    else -> CalcResult.At(moment)
                }
                continue
            }
            for (part in term.parts) result = add(result, part, term.negative)
        }
        return result
    }

    private fun add(left: CalcResult?, part: CalcPart, negative: Boolean): CalcResult? {
        val unit = part.unit ?: return left
        val value = (part.digits.toDoubleOrNull() ?: 0.0) * if (negative) -1 else 1
        if (unit.calendar) {
            val months = value.toLong() * if (unit == CalcUnit.YEARS) 12 else 1
            if (left !is CalcResult.At) return left
            val time = left.time.plusMonths(months)
            return left.copy(time = time, months = (left.months?.first ?: left.time) to time)
        }
        val days = when (unit) {
            CalcUnit.DAYS -> value
            CalcUnit.WEEKS -> value * 7
            else -> 0.0
        }
        val whole = days.toLong()
        val minutes = (days - whole) * DAY + when (unit) {
            CalcUnit.HOURS -> value * 60
            CalcUnit.MINUTES -> value
            else -> 0.0
        }
        return when (left) {
            is CalcResult.At -> left.plusExact(whole, minutes.roundToLong())
            is CalcResult.Length -> CalcResult.Length(left.days + whole, left.minutes + minutes)
            null -> CalcResult.Length(whole, minutes)
        }
    }

    /** Adds calendar days and then exact minutes, and remembers if the clocks change during these minutes. */
    private fun CalcResult.At.plusExact(days: Long, minutes: Long): CalcResult.At {
        val from = time.plusDays(days)
        val to = from.plusMinutes(minutes)
        val shift = offsetMinutes(to) - offsetMinutes(from)
        val change = if (shift == 0) change else clockChange(change?.from ?: from, to, shift + (change?.shift ?: 0))
        return copy(time = to, change = change)
    }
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
