package com.myjournal

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.time.LocalDate

class JournalDataTest {
    @get:Rule val work = TemporaryFolder()
    private val date = LocalDate.of(2026, 12, 10)
    private fun draft() = JournalEntry.draft(date).copy(body = "去看雨。", tags = setOf("日常", "校园"))

    @Test fun writesTagsAndReopensSavedJournal() {
        val file = work.newFolder().resolve("journal.json")
        val entry = draft()
        val store = JournalStore(file)
        store.write(JournalState().withDraft(entry, null))
        val reopenedDraft = JournalStore(file).read()
        assertEquals(entry, reopenedDraft.newDraft)
        assertTrue(reopenedDraft.entries.isEmpty())
        store.write(reopenedDraft.saved(entry))
        val reopened = JournalStore(file).read()
        assertEquals(listOf(entry), reopened.entries)
        assertEquals(setOf("日常", "校园"), reopened.entries.single().tags)
        assertNull(reopened.newDraft)
    }

    @Test fun unfinishedEditDoesNotReplaceOriginal() {
        val file = work.newFolder().resolve("journal.json")
        val e = draft()
        val unfinished = e.copy(body = "暂时别覆盖")
        val store = JournalStore(file)
        store.write(JournalState().saved(e).withDraft(unfinished, e))
        val stored = JournalStore(file).read()
        assertEquals(e, stored.entries.single())
        assertEquals(unfinished, stored.edits[e.id])
        assertEquals(unfinished, stored.saved(unfinished).entries.single())
        assertTrue(stored.saved(unfinished).edits.isEmpty())
    }

    @Test fun renameAndRemoveTagNeverDeletesEntry() {
        val e = draft()
        val data = JournalState().saved(e).replaceTag("日常", "随想").replaceTag("校园", null)
        assertEquals(setOf("随想"), data.entries.single().tags)
        assertEquals(e.id, data.entries.single().id)
    }

    @Test fun titleFallbackAndOriginalMarkdownDate() {
        val e = draft().copy(date = date.minusDays(20))
        assertEquals("去看雨。", e.displayTitle)
        assertTrue(buildMarkdown(listOf(e)).contains("2026-11-20"))
        assertFalse(buildMarkdown(listOf(e)).contains("2026-12-10"))
        assertTrue(buildMarkdown(listOf(e)).contains("#校园"))
    }

    @Test fun corruptDataDoesNotReadAsEmpty() {
        val file = work.newFolder().resolve("journal.json").apply { writeText("not a journal") }
        assertTrue(runCatching { JournalStore(file).read() }.isFailure)
        assertEquals("not a journal", file.readText())
    }
}
