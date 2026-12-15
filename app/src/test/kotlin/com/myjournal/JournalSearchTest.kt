package com.myjournal

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalSearchTest {
    @Test fun titleAndBodySearchFindChineseAndLatinRegardlessOfCase() {
        val recent = entry("recent", "图书馆", "借了一本 Kotlin 入门")
        val early = entry("early", "KOTLIN 练习", "写了一页日记")
        val entries = listOf(recent, early)
        assertEquals(listOf("recent", "early"), searchJournal(entries, "  kotlin  ").map { it.entry.id })
        assertEquals(listOf("recent"), searchJournal(entries, "书馆").map { it.entry.id })
        assertEquals(listOf("early"), searchJournal(entries, "日记").map { it.entry.id })
    }

    @Test fun matchesAcrossWhitespaceAndShowsTheFoundPassage() {
        val target = entry("a", "周末", "开头的一些记录。".repeat(30) + "深夜\n    热茶" + "结尾。".repeat(30))
        val hit = searchJournal(listOf(target), "深夜   热茶").single()
        assertTrue(hit.excerpt.startsWith("…"))
        assertTrue(hit.excerpt.contains("深夜 热茶"))
        assertTrue(hit.excerpt.endsWith("…"))
    }

    @Test fun blankAndUnmatchedQueriesReturnNoHits() {
        val target = entry("a", "周末", "散步")
        assertTrue(searchJournal(listOf(target), " \t\n ").isEmpty())
        assertTrue(searchJournal(listOf(target), "下雨").isEmpty())
    }

    @Test fun matchingTitleCanHaveAnEmptyBody() {
        val hit = searchJournal(listOf(entry("a", "周末", "")), "周末").single()
        assertEquals("a", hit.entry.id)
        assertEquals("", hit.excerpt)
    }

    private fun entry(id: String, title: String, body: String) =
        JournalEntry(id, LocalDate.of(2026, 12, 15), title, body, emptySet(), 0)
}
