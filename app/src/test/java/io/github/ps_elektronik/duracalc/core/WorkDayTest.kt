package io.github.ps_elektronik.duracalc.core

import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkDayTest {
    private fun t(h: Int, m: Int = 0) = h * 60 + m
    private fun auto(min: Int) = PauseInput(false, min)
    private fun manual(vararg p: Pause) = PauseInput(true, entries = p.toList())
    private fun timed(from: Int, to: Int) = Pause(true, from, to)
    private fun loose(min: Int) = Pause(false, minutes = min)
    private val open = Profile(frame = false, cap = false)
    private val std = Profile(frame = true, cap = false)
    private val night = Profile(frame = true, frameFrom = t(21), frameTo = t(7), pause = 45)

    @Test fun legalBreakStartsAboveSixHours() {
        assertEquals(360, evaluate(open, 0, t(6), auto(0), 480).credited)
        assertEquals(360, evaluate(open, 0, t(6, 10), auto(0), 480).credited)
        assertEquals(360, evaluate(open, 0, t(6, 30), auto(0), 480).credited)
        assertEquals(361, evaluate(open, 0, t(6, 31), auto(0), 480).credited)
    }

    @Test fun fullTransitionDeductsAtOnce() =
        assertEquals(340, evaluate(open.copy(transition = Transition.FULL), 0, t(6, 10), auto(0), 480).credited)

    @Test fun secondStepAboveNineHours() {
        assertEquals(35, evaluate(open, 0, t(9, 35), auto(30), 480).pause)
        assertEquals(45, evaluate(open, 0, t(10), auto(30), 480).pause)
        assertEquals(30, evaluate(open.copy(basis = Basis.TARGET), 0, t(10), auto(30), 480).pause)
    }

    @Test fun enteredBreakCanWin() =
        assertEquals(480, evaluate(open.copy(shortAuto = Short.ENTERED), 0, t(8, 20), auto(20), 480).credited)

    @Test fun noRule() = assertEquals(600, evaluate(open.copy(rule = Rule.NONE), 0, t(10), auto(0), 480).credited)

    @Test fun endOfWork() {
        assertEquals(t(15, 30), findEnd(std, t(7), auto(30), 480).end)
        assertEquals(t(15, 30), findEnd(std, t(7), auto(20), 480).end)
        assertEquals(t(16), findEnd(std, t(7), auto(60), 480).end)
        assertEquals(t(13), findEnd(std, t(7), auto(0), 360).end)
        assertEquals(t(13, 31), findEnd(std, t(7), auto(0), 361).end)
        assertEquals(t(7), findEnd(std, t(7), auto(30), 0).end)
    }

    @Test fun frameIsRespected() {
        assertEquals(t(14, 30), findEnd(std, t(5, 30), auto(30), 480).end)
        assertEquals(EndResult(t(21), false, 90), findEnd(std, t(14), auto(30), 480))
        assertEquals(EndResult(t(22), false, 480, possible = false), findEnd(std, t(22), auto(30), 480))
        // Without a profile there is no frame.
        assertEquals(EndResult(t(30, 30), true), findEnd(open, t(22), auto(30), 480))
        val r = evaluate(std, t(5, 30), t(16, 30), auto(30), 480)
        assertEquals(listOf(30, 45, 585, 615), listOf(r.outside, r.pause, r.credited, r.work))
    }

    @Test fun outsideTimeCanBeIgnoredForRules() =
        assertEquals(350, evaluate(std.copy(outsideCounts = false), t(5), t(12, 20), auto(30), 480).work)

    @Test fun breakCanBeTakenFromOutsideFirst() {
        val r = evaluate(std.copy(deduct = Deduct.OUTSIDE), t(5, 30), t(14), auto(45), 480)
        assertEquals(listOf(0, 465), listOf(r.outside, r.credited))
    }

    @Test fun nightShift() {
        assertEquals(t(30, 45), findEnd(night, t(22), auto(45), 480).end)
        assertEquals(0, evaluate(night, t(22), t(30, 45), auto(45), 480).outside)
        assertEquals(t(6), findEnd(night, t(1), auto(0), 300).end)
        assertEquals(420, nightMinutes(t(22), t(30)))
        assertEquals(0, nightMinutes(t(7), t(15)))
    }

    @Test fun manualBreaks() {
        assertEquals(t(15, 50), findEnd(std, t(7), manual(timed(t(9), t(9, 15)), timed(t(12), t(12, 35))), 480).end)
        // A break planned after the end of work is not deducted.
        assertEquals(t(11), findEnd(std, t(7), manual(timed(t(12), t(12, 30))), 240).end)
        // Overlapping breaks count once, durations are added.
        assertEquals(60, evaluate(std, t(7), t(16), manual(timed(t(12), t(12, 30)), timed(t(12, 15), t(12, 45)), loose(15)), 480).pause)
        // Too short: only the entered time counts, the rule is still reported.
        val r = evaluate(std, t(7), t(15, 20), manual(loose(20)), 480)
        assertEquals(listOf(20, 30, 480), listOf(r.pause, r.required, r.credited))
        assertEquals(30, evaluate(std.copy(shortManual = Short.RULE), t(7), t(15, 30), manual(loose(20)), 480).pause)
        // Timed breaks are deducted exactly where they were taken.
        val early = evaluate(std, t(5), t(11), manual(timed(t(5, 15), t(5, 45))), 480)
        assertEquals(listOf(30, 300), listOf(early.outside, early.credited))
        // Beyond midnight.
        assertEquals(30, evaluate(night, t(22), t(30), manual(timed(t(23, 45), t(0, 15))), 480).pause)
        assertEquals(30, evaluate(night, t(22), t(30), manual(timed(t(2), t(2, 30))), 480).pause)
    }

    @Test fun partsAlwaysAddUp() {
        for (deduct in Deduct.values()) for (outside in listOf(true, false)) for (start in 0 until DAY step 37)
            for (len in 0..1000 step 13) for (input in listOf(auto(0), auto(45), manual(timed(t(12), t(12, 30)), loose(20)))) {
                val r = evaluate(std.copy(deduct = deduct, outsideCounts = outside), start, start + len, input, 480)
                assertEquals(len, r.credited + r.pause + r.outside)
                assertTrue(r.credited >= 0 && r.pause >= 0 && r.outside >= 0)
            }
    }

    @Test fun limit() {
        assertEquals(t(17, 45), findLimit(std, t(7), auto(30), 480))
        assertNull(findLimit(std.copy(limit = 0), t(7), auto(30), 480))
    }

    @Test fun limitStopsTheClock() {
        val capped = open.copy(cap = true)
        // 11 h of work with a 45 min break: the last hour is only credited without the cap.
        evaluate(capped, t(7), t(18, 45), auto(45), 480).let { assertEquals(listOf(600, 60, 660), listOf(it.credited, it.over, it.work)) }
        evaluate(open, t(7), t(18, 45), auto(45), 480).let { assertEquals(listOf(660, 60, 660), listOf(it.credited, it.over, it.work)) }
        assertEquals(EndResult(t(17, 45), false, 60, limited = true), findEnd(capped, t(7), auto(30), 660))
        assertEquals(EndResult(t(17, 45), true), findEnd(capped, t(7), auto(30), 600))
        assertEquals(t(18, 45), findEnd(open, t(7), auto(30), 660).end)
        assertEquals(660, evaluate(capped.copy(limit = 0), t(7), t(18, 45), auto(45), 480).credited)
        // Own limit, and time outside the frame counts towards it.
        assertEquals(540, evaluate(capped.copy(limit = 540), t(7), t(18, 45), auto(45), 480).credited)
        evaluate(std.copy(cap = true), t(5), t(16, 45), auto(45), 480).let { assertEquals(listOf(540, 60, 60), listOf(it.credited, it.outside, it.over)) }
        // The end of the frame comes first.
        assertEquals(EndResult(t(21), false, 270), findEnd(std.copy(cap = true), t(14), auto(30), 660))
    }

    @Test fun plannedWeek() {
        assertEquals(listOf(480, 480, 480, 480, 480, 0, 0), List(7) { Profile().plannedOn(it) })
        assertEquals(distribute(2310), List(7) { Profile(targetKind = TargetKind.WEEK, days = distribute(2310)).plannedOn(it) })
    }

    @Test fun remainingTime() {
        assertEquals(135, remaining(t(7), t(15, 30), t(13, 15)))
        assertEquals(-30, remaining(t(7), t(15, 30), t(16)))
        assertEquals(345, remaining(t(22), t(30, 45), t(1)))
    }

    @Test fun parsing() {
        assertEquals(450, parseClock("0730")); assertEquals(450, parseClock("7:30")); assertEquals(420, parseClock("7"))
        assertNull(parseClock("2560")); assertNull(parseClock(""))
        assertEquals(2310, parseHours("38,5")); assertEquals(2310, parseHours("38:30")); assertNull(parseHours("x"))
        assertEquals("06:45", clock(t(30, 45)))
    }

    @Test fun weekIsDistributed() {
        assertEquals(listOf(462, 462, 462, 462, 462, 0, 0), distribute(2310))
        assertEquals(2313, distribute(2313).sum())
    }

    @Test fun spans() {
        val z = ZoneId.of("Europe/Berlin")
        fun at(y: Int, m: Int, d: Int, h: Int = 0) = ZonedDateTime.of(y, m, d, h, 0, 0, 0, z)
        val a = spanBetween(at(2026, 12, 22, 16), at(2028, 2, 1))
        assertEquals(listOf(1, 1, 9, 480), listOf(a.years, a.months, a.restDays, a.restMinutes))
        // Clock change: one calendar day, but only 23 real hours.
        val b = spanBetween(at(2027, 3, 27, 12), at(2027, 3, 28, 12))
        assertEquals(1L, b.days); assertEquals(23 * 60L, b.totalMinutes)
        assertTrue(spanBetween(at(2027, 1, 2), at(2027, 1, 1)).past)
    }

    @Test fun codecKeepsProfiles() {
        val list = listOf(std, night.copy(name = "Büro & Co = 100 %\n", manual = true, steps = emptyList(), limit = 0, weekly = true, doneWeek = 20815, done = listOf(462, null, 0, null, null, null, 240)))
        assertEquals(list, ProfileCodec.decode(ProfileCodec.encode(list)))
        assertEquals(listOf(Profile(name = "x")), ProfileCodec.decode("name=x&done=1,2&mode=??&days=1,2&pause=-5&%%%"))
    }

    @Test fun suggestedBreak() {
        assertEquals(30, suggestPause(std, t(7), null, emptyList(), 480))
        assertEquals(20, suggestPause(std, t(7), null, listOf(loose(10)), 480))
        assertEquals(15, suggestPause(std, t(7), null, listOf(loose(30)), 480))
        assertEquals(45, suggestPause(std, t(7), t(18), emptyList(), 480))
        assertEquals(15, suggestPause(std, t(7), t(12), emptyList(), 480))
        assertEquals(360, evaluate(std, t(7), t(15, 30), auto(10), 480).threshold)
    }

    @Test fun typedEntries() {
        fun clock(s: String) = entryValue(EntryKind.CLOCK, s)
        assertEquals(420, clock("07")); assertNull(clock("073")); assertEquals(450, clock("0730")); assertEquals(450, clock("730"))
        assertTrue(entryComplete(EntryKind.CLOCK, "730")); assertTrue(!entryComplete(EntryKind.CLOCK, "16"))
        assertTrue(!entryComplete(EntryKind.CLOCK, "160")); assertTrue(entryComplete(EntryKind.CLOCK, "1600"))
        assertNull(clock("2575")); assertEquals(2310, entryValue(EntryKind.HOURS, "38,5"))
    }
}
