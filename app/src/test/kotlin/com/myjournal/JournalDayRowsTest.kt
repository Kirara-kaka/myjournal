package com.myjournal

import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Test

class JournalDayRowsTest {
    private val today = LocalDate.of(2026, 12, 16)
    private val older = today.minusDays(1)

    private fun entry(id: String, day: LocalDate = today, tag: String = "日常") =
        JournalEntry(id, day, id, "示例", setOf(tag), 0)

    private fun ids(rows: List<JournalEntry>) = rows.map(JournalEntry::id)
    private fun days(rows: List<JournalEntry>, filter: String?) =
        homeDates(rows, filter).getValue(YearMonth.from(today))

    @Test fun oneToThreeSameDayEntriesKeepDateIdentityAndCanonicalMembership() {
        val a = entry("a")
        val b = entry("b", tag = "学习")
        val c = entry("c")
        val d = entry("d", older, "学习")
        val entries = listOf(a, b, c, d)

        val all = days(entries, null)
        val filtered = days(entries, "学习")
        assertEquals(listOf(today, older), all.keys.toList())
        assertEquals(all.keys, filtered.keys)
        assertEquals(listOf("b"), ids(filtered.getValue(today)))
        assertEquals(listOf("a", "b", "c"), ids(all.getValue(today)))
        assertEquals(all.getValue(today), mergeDayRows(filtered.getValue(today), all.getValue(today)))
    }

    @Test fun fastFilterAwayAndBackDoesNotDuplicateOrRestoreStaleValues() {
        val a = entry("a")
        val b = entry("b", tag = "学习")
        val c = entry("c")
        val all = listOf(a, b, c)
        val onlyLearning = days(all, "学习").getValue(today)
        val exiting = mergeDayRows(all, onlyLearning)
        assertEquals(all, exiting)

        val newest = listOf(a.copy(title = "更新后"), b, c)
        assertEquals(newest, mergeDayRows(exiting, newest))
        assertEquals(newest, mergeDayRows(onlyLearning, newest)) // Also works if exit already pruned.
    }

    @Test fun multipleDeletesStayNearSurvivingNeighborsAndCanBePrunedIndividually() {
        val previous = listOf("leading", "a", "mid1", "mid2", "b", "last").map { entry(it) }
        val a = previous[1]
        val b = previous[4]
        val live = listOf(b, entry("inserted"), a.copy(title = "实时更新"))
        val exiting = mergeDayRows(previous, live)
        assertEquals(listOf("b", "last", "inserted", "leading", "a", "mid1", "mid2"), ids(exiting))
        assertEquals(live, exiting.filter { row -> live.any { it.id == row.id } })

        val mid2Reinserted = previous[3].copy(title = "重新插入")
        val withReinsert = listOf(live[0], mid2Reinserted, live[1], live[2])
        val pruned = exiting.filterNot { it.id == "mid1" || it.id == "leading" || it.id == "last" }
        assertEquals(withReinsert, mergeDayRows(pruned, withReinsert))
    }

    @Test fun noSurvivorKeepsOldRowsInPlaceUntilPruned() {
        val old = listOf(entry("old1"), entry("old2"))
        val new = listOf(entry("new"))
        assertEquals(old, mergeDayRows(old, emptyList()))
        assertEquals(old + new, mergeDayRows(old, new))
        assertEquals(new, mergeDayRows(emptyList(), new))
    }
}
