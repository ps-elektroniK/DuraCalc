package io.github.ps_elektronik.duracalc.core

import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CalcTest {
    private val zone = ZoneId.of("Europe/Berlin")
    private fun now(y: Int, m: Int, d: Int, h: Int = 0, min: Int = 0) = CalcMoment(LocalDate.of(y, m, d), h * 60 + min)
    private fun date(y: Int, m: Int, d: Int) = CalcMoment(LocalDate.of(y, m, d))
    private val today = now(2026, 12, 28, 17, 45)

    /** Strings are typed key by key: T W M Y are units, < erases; moments are inserted. */
    private fun calc(vararg keys: Any): CalcInput = keys.fold(CalcInput()) { input, key ->
        if (key is CalcMoment) input.moment(key, zone)
        else (key as String).fold(input) { s, k ->
            when (k) {
                'T' -> s.unit(CalcUnit.DAYS, zone); 'h' -> s.unit(CalcUnit.HOURS, zone); 'm' -> s.unit(CalcUnit.MINUTES, zone)
                'W' -> s.unit(CalcUnit.WEEKS, zone); 'M' -> s.unit(CalcUnit.MONTHS, zone); 'Y' -> s.unit(CalcUnit.YEARS, zone)
                '+' -> s.op(CalcOp.PLUS, zone); '-' -> s.op(CalcOp.MINUS, zone); '*' -> s.op(CalcOp.TIMES, zone); '/' -> s.op(CalcOp.DIVIDE, zone)
                '(' -> s.op(CalcOp.OPEN, zone); ')' -> s.op(CalcOp.CLOSE, zone); '<' -> s.erase(); else -> s.key(k, zone)
            }
        }
    }

    private fun at(input: CalcInput) = (input.evaluate(zone) as CalcResult.At).time.toLocalDateTime().toString()
    private fun length(input: CalcInput) = (input.evaluate(zone) as CalcResult.Length).total

    @Test fun durations() {
        assertEquals(1820L, length(calc("30h+20m")))
        assertEquals(-1090L, length(calc("5h50m-1T")))
        assertEquals(90L, length(calc("1.5h")))
        assertEquals(12240L, length(calc("1W+1.5T")))
        assertEquals(60L, length(calc("1h+30"))); assertTrue(calc("1h+30").needsUnit)
        assertNull(CalcInput().evaluate(zone))
    }

    @Test fun momentPlusDuration() {
        assertEquals("2026-12-29T08:20", at(calc(today, "+14h35m")))
        assertEquals("2027-03-28T17:45", at(calc(today, "+3M")))
        assertEquals("2024-12-28T17:45", at(calc(today, "-2Y")))
        assertEquals("2026-12-30T17:45", at(calc("2T+", today)))
        // End of month and change of clocks.
        assertEquals("2027-02-28T00:00", at(calc(now(2027, 1, 31), "+1M")))
        assertEquals("2027-03-28T12:00", at(calc(now(2027, 3, 27, 12), "+1T")))
        assertEquals("2027-03-28T13:00", at(calc(now(2027, 3, 27, 12), "+24h")))
        assertEquals("2026-12-30T05:45", at(calc(today, "+1.5T")))
    }

    @Test fun momentMinusMoment() {
        val result = calc(now(2027, 12, 24, 18), "-", today).evaluate(zone) as CalcResult.Length
        assertEquals(519855L, result.total)
        assertEquals(listOf(361L, 15L), listOf(result.span!!.days, result.span!!.restMinutes.toLong()))
        assertEquals(-518775L, length(calc(today, "-", date(2027, 12, 24))))
        val more = calc(date(2027, 12, 24), "-", today, "+2h").evaluate(zone) as CalcResult.Length
        assertEquals(518895L, more.total); assertNull(more.span)
    }

    @Test fun timeOfDate() {
        fun typed(digits: String) = digits.fold(TimeEntry(LocalDate.of(2027, 1, 1))) { t, c -> t.key(c) }
        assertEquals(listOf(null, 1080, 1080, 450, 450), listOf("", "18", "1800", "730", "0730").map { typed(it).minute })
        assertEquals(listOf("--:--", "1:--", "18:--", "18:3-", "07:30"), listOf("", "1", "18", "183", "730").map { typed(it).text })
        assertTrue(typed("187").invalid); assertEquals("18", typed("187").typed)
        assertEquals("18", typed("1800").erase().erase().typed)
        assertEquals("2027-01-01T00:00", at(calc(date(2027, 1, 1))))
        assertEquals(CalcError.NEEDS_SIGN, calc(date(2027, 1, 1), "1").error)
        assertEquals(CalcInput(), calc(date(2027, 1, 1), "<"))
    }

    @Test fun clockChangeIsReported() {
        fun change(input: CalcInput) = input.evaluate(zone).let { (it as? CalcResult.At)?.change ?: (it as? CalcResult.Length)?.change }
        val spring = now(2027, 3, 27, 18)
        change(calc(spring, "+24h"))!!.let { assertEquals(listOf(60, true, LocalDate.of(2027, 3, 28)), listOf(it.shift, it.forward, it.date)) }
        change(calc(now(2027, 3, 28, 18), "-24h"))!!.let { assertEquals(listOf(-60, true), listOf(it.shift, it.forward)) }
        change(calc(now(2027, 10, 30, 18), "+24h"))!!.let { assertEquals(listOf(-60, false, LocalDate.of(2027, 10, 31)), listOf(it.shift, it.forward, it.date)) }
        change(calc(now(2027, 3, 28, 18), "-", spring))!!.let { assertEquals(listOf(60, true), listOf(it.shift, it.forward)) }
        change(calc(spring, "-", now(2027, 3, 28, 18)))!!.let { assertEquals(listOf(60, true), listOf(it.shift, it.forward)) }
        assertNull(change(calc(spring, "+1T"))); assertNull(change(calc(today, "+14h")))
        assertEquals("2027-03-28T06:00", at(calc("5h+", now(2027, 3, 28))))
        // Several changes in between: the date is not named.
        assertNull(change(calc(now(2028, 6, 1), "-", now(2026, 12, 1)))!!.date)
        // Switched off: every day has 24 hours.
        val off = java.time.ZoneOffset.UTC
        val plain = calc(spring, "+24h").evaluate(off) as CalcResult.At
        assertEquals("2027-03-28T18:00", plain.time.toLocalDateTime().toString()); assertNull(plain.change)
        assertEquals(1440L, (calc(now(2027, 3, 28, 18), "-", spring).evaluate(off) as CalcResult.Length).total)
    }

    @Test fun daysPerMonth() {
        fun months(input: CalcInput): String {
            val pair = input.evaluate(zone).let { (it as? CalcResult.At)?.months ?: (it as? CalcResult.Length)?.months } ?: return "-"
            return monthDays(pair.first, pair.second).joinToString(" ") { if (it.partial) "(${it.days})" else "${it.days}" }
        }
        assertEquals("(12) 31 29 (12)", months(calc(date(2028, 3, 12), "-", date(2027, 12, 19))))
        assertEquals("(12) 31 29 (12)", months(calc(date(2027, 12, 19), "-", date(2028, 3, 12))))
        assertEquals("(12) 31 29 (19)", months(calc(date(2027, 12, 19), "+3M")))
        assertEquals("28", months(calc(date(2027, 1, 31), "+1M")))
        assertEquals("31", months(calc(date(2027, 3, 31), "-1M")))
        assertEquals("(2) 31 28", months(calc(date(2027, 3, 1), "-", now(2026, 12, 29, 17, 45))))
        assertEquals("", months(calc(date(2027, 1, 20), "-", date(2027, 1, 5))))
        assertEquals("-", months(calc(today, "+40T")))
        // The sum always equals the full days.
        for (i in 0L..800L step 7) {
            val a = date(2026, 1, 1).at(zone).plusDays(i).plusHours(i % 24)
            for (j in 0L..500L step 11) {
                val b = a.plusHours(j * 25)
                val list = monthDays(a, b)
                if (list.isNotEmpty()) assertEquals(java.time.temporal.ChronoUnit.DAYS.between(a, b), list.sumOf { it.days }.toLong())
            }
        }
    }

    @Test fun timesBeforePlus() {
        assertEquals(540L, length(calc("3h+2*3h"))); assertEquals(360L, length(calc("3h*2")))
        assertEquals(462L, length(calc("38.5h/5"))); assertEquals(3.75, (calc("30h/8h").evaluate(zone) as CalcResult.Ratio).value, 1e-9)
        assertEquals(2550L, length(calc("8h30m*5"))); assertEquals(90L, length(calc("3h*0.5")))
        assertEquals("2027-03-28T19:00", at(calc(now(2027, 3, 27, 18), "+2*12h")))
        assertEquals("2028-06-19T00:00", at(calc(date(2027, 12, 19), "+2*3M")))
        // Incomplete input shows the result so far.
        calc("3h+2").outcome(zone).let { assertEquals(false, it.complete); assertEquals(CalcError.NEEDS_UNIT, it.problem) }
        assertEquals(CalcError.DIVIDE_BY_ZERO, calc("3h/0").outcome(zone).problem); assertTrue(calc("3h*2").outcome(zone).complete)
    }

    @Test fun brackets() {
        assertEquals(420L, length(calc("2*(3h+30m)"))); assertEquals(360L, length(calc("2(3h)")))
        assertEquals(510L, length(calc("10h-(2h-30m)"))); assertEquals(1, calc("2*(3h").openBrackets)
        assertEquals("2026-12-30T17:45", at(calc(today, "+(", date(2026, 12, 31), "-", date(2026, 12, 29), ")")))
        assertEquals(4 * 1440L, length(calc("(", date(2026, 12, 31), "-", date(2026, 12, 29), ")*2")))
        assertEquals("2027-03-01T00:00", at(calc(date(2027, 1, 31), "+(1M+1T)")))
        assertEquals(CalcError.ADD_MOMENTS, calc(today, "+(", today, ")").error)
        assertEquals(CalcError.NO_BRACKET, calc("3h)").error); assertEquals(CalcError.EMPTY_BRACKET, calc("(3h+)").error)
        assertEquals(CalcError.NEEDS_SIGN, calc("3h(").error)
    }

    @Test fun impossibleProducts() {
        assertEquals(CalcError.MULTIPLY_TIMES, calc("3h*2h").error); assertEquals(CalcError.MULTIPLY_MOMENT, calc(today, "*").error)
        assertEquals(CalcError.MULTIPLY_MOMENT, calc("2*", today).error); assertEquals(CalcError.DIVIDE_BY_TIME, calc("6/2h").error)
        assertEquals(CalcError.WHOLE_ONLY, calc(date(2027, 1, 1), "+3M/2").error); assertEquals(CalcError.NEEDS_NUMBER, calc("*").error)
    }

    @Test fun linesCanBeChanged() {
        val input = calc("3h+14h-1h")
        assertEquals(listOf(null, CalcOp.PLUS, CalcOp.MINUS), input.lines.map { it.sign })
        assertEquals(1, calc("3h*(2+1)").lines.size); assertEquals(2, calc("3h+2*(1h+1h)").lines.size)
        val changed = input.select(1).key('5', zone).unit(CalcUnit.HOURS, zone)
        assertEquals(420L, length(changed)); assertEquals(1, changed.line)
        assertEquals(-180L, length(changed.select(1).select(1).op(CalcOp.MINUS, zone)))
        assertEquals(120L, length(changed.removeLine(1, zone))); assertEquals(240L, length(changed.removeLine(0, zone)))
        // A sign after a changed value starts a new line behind it.
        val inserted = calc("3h+4h").select(0).key('2', zone).unit(CalcUnit.HOURS, zone).op(CalcOp.PLUS, zone).key('1', zone).unit(CalcUnit.HOURS, zone)
        assertEquals(420L, length(inserted)); assertEquals(3, inserted.lines.size)
        // What would make the rest impossible is refused.
        assertEquals(CalcError.SUBTRACT_MOMENT, calc(today, "-", today).removeLine(0, zone).error)
        assertEquals(CalcInput(calc("3h+1h").tokens), calc("3h+1h").select(1).select(1))
        assertEquals(360L, (calc("3h+2*3h").let { it.lineResult(it.lines[1], zone) } as CalcResult.Length).total)
        assertNull(calc("3h").let { it.lineResult(it.lines[0], zone) })
    }

    @Test fun impossibleInputIsExplained() {
        assertEquals(CalcError.ADD_MOMENTS, calc(today, "+", today).error)
        assertEquals(CalcError.SUBTRACT_MOMENT, calc("3h-", today).error)
        assertEquals(CalcError.SUBTRACT_MOMENT, calc("-", today).error)
        assertEquals(CalcError.NEEDS_SIGN, calc(today, "5").error)
        assertEquals(CalcError.NEEDS_SIGN, calc("3h", today).error)
        assertEquals(CalcError.NEEDS_UNIT, calc("3+").error)
        assertEquals(CalcError.NEEDS_UNIT, calc("3", today).error)
        assertEquals(CalcError.NEEDS_NUMBER, calc("h").error)
        assertEquals(CalcError.NEEDS_MOMENT, calc("3M").error)
        assertEquals(CalcError.WHOLE_ONLY, calc(today, "+1.5M").error)
        // The next valid key continues where the input was left.
        assertEquals(180L, length(calc("3M", "h"))); assertNull(calc("3Mh").error)
    }

    @Test fun erasing() {
        assertEquals(calc("3"), calc("3h+<<"))
        assertEquals(CalcInput(), calc("3h<<"))
        assertEquals(calc(today, "-"), calc(today, "-", today, "<"))
        assertEquals(calc(today), calc(today, "-", today, "<<"))
        assertEquals(calc("1h-"), calc("1h+-")); assertEquals(calc("5h"), calc("05h"))
        assertEquals(CalcInput(), calc("<"))
    }
}
