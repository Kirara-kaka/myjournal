package com.myjournal

import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Test

class JournalHomeDatesTest {
    private val today = LocalDate.of(2026, 12, 13)
    private val older = today.minusDays(2)
    private val lastMonth = LocalDate.of(2026, 11, 30)

    private fun entry(id: String, day: LocalDate, vararg tags: String) =
        JournalEntry(id, day, id, "示例", tags.toSet(), 0)

    private val entries = listOf(
        entry("a", today, "学习"), entry("b", today, "日常"),
        entry("c", older, "学习", "日常"), entry("d", lastMonth, "出游"),
    )

    @Test fun entriesShareOneDateWithoutChangingWithinDayOrder() {
        val months = homeDates(entries, null)
        assertEquals(listOf(YearMonth.from(today), YearMonth.from(lastMonth)), months.keys.toList())
        val december = months.getValue(YearMonth.from(today))
        assertEquals(listOf(today, older), december.keys.toList())
        assertEquals(listOf("a", "b"), december.getValue(today).map(JournalEntry::id))
    }
    @Test fun countAndDayGroupsOnlyUseVisibleEntries() {
        val months = homeDates(entries, "学习")
        assertEquals(setOf(YearMonth.from(today)), months.keys)
        assertEquals(2, months.values.single().values.sumOf(List<JournalEntry>::size))
        assertEquals(listOf("a"), months.values.single().getValue(today).map(JournalEntry::id))
    }
    @Test fun emptyOrNonMatchingFilterProducesNoMonthHeaders() {
        assertEquals(emptyMap<YearMonth, Map<LocalDate, List<JournalEntry>>>(), homeDates(entries, "空"))
        assertEquals(emptyMap<YearMonth, Map<LocalDate, List<JournalEntry>>>(), homeDates(emptyList(), null))
    }
}
