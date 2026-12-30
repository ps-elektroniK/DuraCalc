package io.github.ps_elektronik.duracalc.core

import java.net.URLDecoder
import java.net.URLEncoder
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.roundToInt

/** Reads typed digits as a clock time: 7 = 07:00, 730 = 07:30, 0730 = 07:30. Null if invalid. */
fun parseClock(text: String): Int? {
    val s = text.filter { it in '0'..'9' }
    val (h, m) = when (s.length) {
        1, 2 -> s.toInt() to 0
        3 -> s.take(1).toInt() to s.drop(1).toInt()
        4 -> s.take(2).toInt() to s.drop(2).toInt()
        else -> return null
    }
    return if (h > 23 || m > 59) null else h * 60 + m
}

/** Reads hours such as 38,5 or 38.5 or 38:30 as minutes. */
fun parseHours(text: String): Int? {
    val s = text.trim()
    if (':' in s) {
        val h = s.substringBefore(':').toIntOrNull() ?: return null
        val m = s.substringAfter(':').ifEmpty { "0" }.toIntOrNull() ?: return null
        return if (h in 0..999 && m in 0..59) h * 60 + m else null
    }
    val v = s.replace(',', '.').toDoubleOrNull() ?: return null
    return if (v in 0.0..999.0) (v * 60).roundToInt() else null
}

fun clock(minutes: Int): String {
    val m = ((minutes % DAY) + DAY) % DAY
    return "%02d:%02d".format(java.util.Locale.ROOT, m / 60, m % 60)
}

/** Unsigned duration, for example 8 h 5 min. */
fun duration(minutes: Long): String = abs(minutes).let { "${it / 60} h ${it % 60} min" }
fun duration(minutes: Int): String = duration(minutes.toLong())

/** Calendar distance between two moments. */
data class Span(
    val past: Boolean,
    val years: Int, val months: Int, val restDays: Int,
    val days: Long, val restMinutes: Int, val totalMinutes: Long,
)

fun spanBetween(from: ZonedDateTime, to: ZonedDateTime): Span {
    val past = to.isBefore(from)
    val a = if (past) to else from
    val b = if (past) from else to
    val months = ChronoUnit.MONTHS.between(a, b)
    val days = ChronoUnit.DAYS.between(a, b)
    return Span(
        past = past,
        years = (months / 12).toInt(),
        months = (months % 12).toInt(),
        restDays = ChronoUnit.DAYS.between(a.plusMonths(months), b).toInt(),
        days = days,
        restMinutes = ChronoUnit.MINUTES.between(a.plusDays(days), b).toInt(),
        totalMinutes = ChronoUnit.MINUTES.between(a, b),
    )
}

/** Stores profiles as plain text, one per line. Unknown or broken values fall back to the defaults. */
object ProfileCodec {
    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    fun encode(list: List<Profile>): String = list.joinToString("\n") { p ->
        listOf(
            "name" to p.name, "mode" to p.mode, "kind" to p.targetKind, "target" to p.target, "week" to p.week,
            "days" to p.days.joinToString(","), "manual" to p.manual, "pause" to p.pause, "rule" to p.rule,
            "steps" to p.steps.joinToString(",") { "${it.above}:${it.pause}" }, "basis" to p.basis,
            "transition" to p.transition, "shortAuto" to p.shortAuto, "shortManual" to p.shortManual,
            "deduct" to p.deduct, "limit" to p.limit, "frame" to p.frame, "frameFrom" to p.frameFrom,
            "frameTo" to p.frameTo, "outside" to p.outsideCounts, "core" to p.core,
            "coreFrom" to p.coreFrom, "coreTo" to p.coreTo,
            "cap" to p.cap, "weekly" to p.weekly, "doneWeek" to p.doneWeek,
            "done" to p.done.joinToString(",") { it?.toString().orEmpty() },
        ).joinToString("&") { (k, v) -> k + "=" + enc(v.toString()) }
    }

    fun decode(text: String): List<Profile> = text.lines().filter { it.isNotBlank() }.map(::line)

    private inline fun <reified E : Enum<E>> pick(s: String?, default: E): E =
        enumValues<E>().firstOrNull { it.name == s } ?: default

    private fun line(text: String): Profile {
        val m = text.split('&').associate {
            val value = runCatching { URLDecoder.decode(it.substringAfter('=', ""), "UTF-8") }.getOrDefault("")
            it.substringBefore('=') to value
        }
        val d = Profile()
        fun num(key: String, default: Int, max: Int = DAY - 1) = m[key]?.toIntOrNull()?.takeIf { it in 0..max } ?: default
        fun flag(key: String, default: Boolean) = m[key]?.toBooleanStrictOrNull() ?: default
        val week = num("week", d.week, 60000)
        return Profile(
            name = m["name"].orEmpty(),
            mode = pick(m["mode"], d.mode),
            targetKind = pick(m["kind"], d.targetKind),
            target = num("target", d.target),
            week = week,
            days = m["days"].orEmpty().split(',').mapNotNull { it.toIntOrNull() }
                .takeIf { it.size == 7 && it.all { v -> v in 0 until DAY } } ?: distribute(week),
            manual = flag("manual", d.manual),
            pause = num("pause", d.pause),
            rule = pick(m["rule"], d.rule),
            steps = m["steps"]?.split(',')?.mapNotNull { s ->
                val a = s.substringBefore(':').toIntOrNull()
                val b = s.substringAfter(':', "").toIntOrNull()
                if (a != null && b != null && a in 0 until DAY && b in 0 until DAY) Step(a, b) else null
            } ?: d.steps,
            basis = pick(m["basis"], d.basis),
            transition = pick(m["transition"], d.transition),
            shortAuto = pick(m["shortAuto"], d.shortAuto),
            shortManual = pick(m["shortManual"], d.shortManual),
            deduct = pick(m["deduct"], d.deduct),
            limit = num("limit", d.limit),
            frame = flag("frame", d.frame),
            frameFrom = num("frameFrom", d.frameFrom),
            frameTo = num("frameTo", d.frameTo),
            outsideCounts = flag("outside", d.outsideCounts),
            core = flag("core", d.core),
            coreFrom = num("coreFrom", d.coreFrom),
            coreTo = num("coreTo", d.coreTo),
            cap = flag("cap", d.cap),
            weekly = flag("weekly", d.weekly),
            doneWeek = m["doneWeek"]?.toLongOrNull() ?: 0,
            done = m["done"]?.split(',')?.map { v -> v.toIntOrNull()?.takeIf { it in 0 until DAY } }?.takeIf { it.size == 7 } ?: NO_TIMES,
        )
    }
}
