package com.myjournal

/**
 * Keep outgoing rows in their previous neighborhood until the caller drops them.
 * Live rows always use the order and values in [current].
 */
internal fun mergeDayRows(previous: List<JournalEntry>, current: List<JournalEntry>): List<JournalEntry> {
    if (previous.isEmpty()) return current
    if (current.isEmpty()) return previous

    val liveIds = current.mapTo(hashSetOf(), JournalEntry::id)
    val leading = mutableListOf<JournalEntry>()
    val after = mutableMapOf<String, MutableList<JournalEntry>>()
    var firstSurvivor: String? = null
    var lastSurvivor: String? = null
    previous.forEach { entry ->
        if (entry.id in liveIds) {
            if (firstSurvivor == null) firstSurvivor = entry.id
            lastSurvivor = entry.id
        } else {
            val anchor = lastSurvivor
            if (anchor == null) leading += entry
            else after.getOrPut(anchor) { mutableListOf() } += entry
        }
    }
    if (leading.isEmpty() && after.isEmpty()) return current

    return buildList {
        if (firstSurvivor == null) addAll(leading)
        current.forEach { entry ->
            if (entry.id == firstSurvivor) addAll(leading)
            add(entry)
            after[entry.id]?.let { addAll(it) }
        }
    }
}

internal data class DayRailFrame(val cardHeight: Int, val lineHeight: Int)

/** Derive line length solely from this layout pass's animated card measurements. */
internal fun measureDayRail(
    cardExtents: List<Int>,
    start: Int,
    trailingGap: Int,
    revealSpan: Int,
): DayRailFrame {
    val sum = cardExtents.sum()
    val end = (sum - trailingGap).coerceAtLeast(0)
    val room = (end - start).coerceAtLeast(0)
    val added = sum - (cardExtents.maxOrNull() ?: 0)
    // Single-card dates have no stub. Blend in the initial gap as additional rows grow.
    val reveal = added.toFloat().div(revealSpan.coerceAtLeast(1)).coerceIn(0f, 1f)
    val line = if (reveal >= 1f) room else {
        val guaranteed = minOf(added, room)
        guaranteed + ((room - guaranteed) * reveal).toInt()
    }
    return DayRailFrame(end, line)
}
