package com.myjournal

/** Reserve space for the actual +N label before deciding the visible prefix. */
internal fun <T> fitEntryTags(
    available: Int, gap: Int, widths: List<Int>, alwaysShowControl: Boolean,
    measureControl: (Int) -> Pair<Int, T>,
): Pair<Int, T?> {
    var count = 0
    var used = 0
    for (width in widths) {
        if (used + gap + width > available) break
        used += gap + width
        count++
    }
    if (!alwaysShowControl && count == widths.size) return count to null
    while (true) {
        val control = measureControl(widths.size - count)
        if (count == 0 || used + gap + control.first <= available) return count to control.second
        count--
        used -= gap + widths[count]
    }
}

