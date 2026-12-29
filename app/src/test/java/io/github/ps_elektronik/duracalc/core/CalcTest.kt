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
    private fun date(y: Int, m: Int, d: Int) = CalcMoment(LocalDate.of(y, m, d), 0, "")
    private val today = now(2026, 12, 28, 17, 45)

    /** Strings are typed key by key: T W M Y are units, < erases; moments are inserted. */
    private fun calc(vararg keys: Any): CalcInput = keys.fold(CalcInput()) { input, key ->
        if (key is CalcMoment) input.moment(key, zone)
        else (key as String).fold(input) { s, k ->
            when (k) {
                'T' -> s.unit(CalcUnit.DAYS, zone); 'h' -> s.unit(CalcUnit.HOURS, zone); 'm' -> s.unit(CalcUnit.MINUTES, zone)
                'W' -> s.unit(CalcUnit.WEEKS, zone); 'M' -> s.unit(CalcUnit.MONTHS, zone); 'Y' -> s.unit(CalcUnit.YEARS, zone)
                '+' -> s.sign(false); '-' -> s.sign(true); '<' -> s.erase(); else -> s.key(k)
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
        val result = calc(date(2027, 12, 24), "1800-", today).evaluate(zone) as CalcResult.Length
        assertEquals(519855L, result.total)
        assertEquals(listOf(361L, 15L), listOf(result.span!!.days, result.span!!.restMinutes.toLong()))
        assertEquals(-518775L, length(calc(today, "-", date(2027, 12, 24))))
        val more = calc(date(2027, 12, 24), "-", today, "+2h").evaluate(zone) as CalcResult.Length
        assertEquals(518895L, more.total); assertNull(more.span)
    }

    @Test fun timeOfDate() {
        val day = date(2027, 1, 1)
        assertEquals("2027-01-01T00:00", at(calc(day)))
        assertEquals("2027-01-01T18:00", at(calc(day, "18")))
        assertEquals("2027-01-01T07:30", at(calc(day, "730")))
        assertEquals("2027-01-01T07:30", at(calc(day, "0730")))
        assertEquals("2027-01-01T00:00", at(calc(day, "18<<")))
        assertEquals(CalcError.NO_SUCH_TIME, calc(day, "187").error)
        assertEquals(CalcError.NO_SUCH_TIME, calc(day, "2575").error)
        assertEquals(CalcError.NEEDS_SIGN, calc(day, "18001").error)
        assertEquals(CalcInput(), calc(day, "<"))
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
