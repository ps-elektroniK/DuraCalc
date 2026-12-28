package io.github.ps_elektronik.duracalc.core

import kotlin.math.roundToLong

enum class EntryKind { CLOCK, NUMBER, HOURS }

/** Meaning of the digits typed so far, or null while they make no sense yet. */
fun entryValue(kind: EntryKind, typed: String): Int? = when (kind) {
    EntryKind.NUMBER -> typed.toIntOrNull()
    EntryKind.HOURS -> parseHours(typed)
    // 073 is the beginning of 07:3x, whereas 730 can only be 07:30.
    EntryKind.CLOCK -> if (typed.length == 3 && typed.take(2).toInt() < 24) null else parseClock(typed)
}

/** True once a clock time cannot be continued, so the next field can be opened. */
fun entryComplete(kind: EntryKind, typed: String): Boolean =
    kind == EntryKind.CLOCK && typed.length >= 3 && entryValue(kind, typed) != null

enum class SumUnit(val minutes: Int) { DAYS(DAY), HOURS(60), MINUTES(1) }

data class SumPart(val digits: String, val unit: SumUnit? = null)
data class SumTerm(val negative: Boolean = false, val parts: List<SumPart> = emptyList())

/** A calculation such as 30 h + 20 min, entered key by key. Decimals use a point. */
data class SumInput(val terms: List<SumTerm> = emptyList()) {
    private val last get() = terms.lastOrNull()
    private val open get() = last?.parts?.lastOrNull()?.takeIf { it.unit == null }

    /** The last number has no unit yet and is not counted. */
    val needsUnit get() = open != null

    /** Total in minutes, rounded. */
    val total: Long
        get() = terms.sumOf { term ->
            val value = term.parts.sumOf { (it.digits.toDoubleOrNull() ?: 0.0) * (it.unit?.minutes ?: 0) }
            if (term.negative) -value else value
        }.roundToLong()

    private fun withLast(term: SumTerm) = copy(terms = terms.dropLast(1) + term)
    private fun withPart(part: SumPart) = last!!.let { withLast(it.copy(parts = it.parts.dropLast(1) + part)) }

    fun key(char: Char): SumInput {
        val part = open
        val fresh = if (char == '.') "0." else char.toString()
        return when {
            part != null -> when {
                part.digits.length >= 6 || char == '.' && '.' in part.digits -> this
                part.digits == "0" && char != '.' -> withPart(SumPart(char.toString()))
                else -> withPart(SumPart(part.digits + char))
            }
            terms.isEmpty() -> SumInput(listOf(SumTerm(parts = listOf(SumPart(fresh)))))
            else -> withLast(last!!.let { it.copy(parts = it.parts + SumPart(fresh)) })
        }
    }

    fun unit(unit: SumUnit): SumInput = open?.let { withPart(it.copy(unit = unit)) } ?: this

    fun sign(negative: Boolean): SumInput = when {
        needsUnit -> this
        last?.parts?.isEmpty() == true -> withLast(SumTerm(negative))
        else -> copy(terms = terms + SumTerm(negative))
    }

    fun erase(): SumInput {
        val term = last ?: return this
        val part = term.parts.lastOrNull() ?: return copy(terms = terms.dropLast(1))
        if (part.unit != null) return withPart(SumPart(part.digits))
        if (part.digits.length > 1) return withPart(SumPart(part.digits.dropLast(1)))
        val rest = term.copy(parts = term.parts.dropLast(1))
        return if (rest.parts.isEmpty() && terms.size == 1 && !rest.negative) SumInput() else withLast(rest)
    }
}
