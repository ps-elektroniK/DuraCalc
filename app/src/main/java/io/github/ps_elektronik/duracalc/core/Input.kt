package io.github.ps_elektronik.duracalc.core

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
