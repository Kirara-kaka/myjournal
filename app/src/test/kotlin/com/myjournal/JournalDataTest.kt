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
    @Test fun reopensAppearanceAndKeepsSavedEntriesAndDraft() {
        val file = work.newFolder().resolve("journal.json")
        val saved = draft()
        val unsaved = draft().copy(body = "未写完")
        val appearance = JournalAppearance(JournalDisplayMode.DARK, "apricot", true, JournalColorStyle.FIDELITY)
        val state = JournalState().saved(saved).withDraft(unsaved, null).copy(appearance = appearance)
        JournalStore(file).write(state)
        assertEquals(state, JournalStore(file).read())
    }

    @Test fun firstReleaseDynamicPreferenceSurvivesUpgrade() {
        val file = work.newFolder().resolve("journal.json")
        val legacy = """{"version":1,"entries":[],"tags":[],"edits":[],"newDraft":null,"dynamic":true}"""
        file.writeText(legacy)
        val state = JournalStore(file).read()
        assertEquals(JournalAppearance(dynamic = true), state.appearance)
        assertEquals(legacy, file.readText())
    }

    @Test fun wallpaperDoesNotLosePresetAndNeverAppliesWhenUnsupported() {
        val enabled = JournalAppearance(JournalDisplayMode.LIGHT, "wisteria").copy(dynamic = true)
        assertTrue(enabled.useWallpaper(true))
        assertFalse(enabled.useWallpaper(false))
        assertEquals("wisteria", enabled.copy(dynamic = false).presetId)
        assertEquals(JournalAppearance(JournalDisplayMode.LIGHT, "gold"), enabled.choosePreset("gold"))
        assertFalse(enabled.choosePreset("wisteria").dynamic)
    }

    @Test fun preservesStyleAroundWallpaperAndMono() {
        val appearance = JournalAppearance(presetId = "wisteria", colorStyle = JournalColorStyle.EXPRESSIVE)
        val wallpaper = appearance.copy(dynamic = true)
        assertEquals(appearance, wallpaper.copy(dynamic = false))
        assertEquals(appearance.copy(presetId = "mono"), wallpaper.choosePreset("mono"))
        assertEquals(appearance, wallpaper.choosePreset("mono").choosePreset("wisteria"))
    }

    @Test fun unknownSavedStyleUsesTonalSpot() {
        val file = work.newFolder().resolve("journal.json")
        file.writeText("""{"version":1,"entries":[],"tags":[],"edits":[],"colorPreset":"mono","colorStyle":"future"}""")
        assertEquals(JournalAppearance(presetId = "mono"), JournalStore(file).read().appearance)
    }

    @Test fun displayModeIgnoresSystemOnlyWhenExplicit() {
        assertTrue(JournalDisplayMode.SYSTEM.isDark(true))
        assertFalse(JournalDisplayMode.SYSTEM.isDark(false))
        assertTrue(JournalDisplayMode.DARK.isDark(false))
        assertFalse(JournalDisplayMode.LIGHT.isDark(true))
        assertEquals(JournalDisplayMode.SYSTEM, JournalDisplayMode.fromKey("unknown"))
    }
    @Test fun tagColorsRoundTripAndDoNotChangeMarkdown() {
        val file = work.newFolder().resolve("journal.json")
        val state = JournalState().saved(draft()).addTag("校园", JournalTagColor.BLUE)
            .addTag("未使用", JournalTagColor.MAUVE)
        JournalStore(file).write(state)
        assertEquals(state, JournalStore(file).read())
        assertEquals(buildMarkdown(state.entries), buildMarkdown(state.copy(tagColors = emptyMap()).entries))
    }

    @Test fun legacyAndUnknownTagColorsReadAsDefaults() {
        val file = work.newFolder().resolve("journal.json")
        val legacy = """{"version":1,"entries":[],"tags":["日常","校园"],"edits":[],"newDraft":null}"""
        file.writeText(legacy)
        assertEquals(setOf("日常", "校园"), JournalStore(file).read().tags)
        assertTrue(JournalStore(file).read().tagColors.isEmpty())
        file.writeText(legacy.dropLast(1) + ""","tagColors":{"日常":"future-color","校园":"blue","幽灵":"red"}}""")
        assertEquals(mapOf("校园" to JournalTagColor.BLUE), JournalStore(file).read().tagColors)
    }

    @Test fun tagRenameAndColorChangesPreserveSavedEntriesAndBothDraftKinds() {
        val entry = draft()
        val newDraft = draft()
        val edit = entry.copy(body = "修改稿")
        val original = JournalState().saved(entry).withDraft(edit, entry).withDraft(newDraft, null)
            .addTag("日常", JournalTagColor.GREEN)
        val renamed = original.replaceTag("日常", "生活")
        assertEquals(mapOf("生活" to JournalTagColor.GREEN), renamed.tagColors)
        assertEquals(setOf("生活", "校园"), renamed.entries.single().tags)
        assertEquals(setOf("生活", "校园"), renamed.newDraft?.tags)
        assertEquals(setOf("生活", "校园"), renamed.edits[entry.id]?.tags)
        val recolored = renamed.replaceTag("生活", "生活", JournalTagColor.PEACH)
        assertEquals(renamed.entries, recolored.entries)
        assertEquals(mapOf("生活" to JournalTagColor.PEACH), recolored.tagColors)
        assertTrue(recolored.replaceTag("生活", "生活", null).tagColors.isEmpty())
        val removed = recolored.replaceTag("生活", null)
        assertEquals(setOf("校园"), removed.entries.single().tags)
        assertEquals(entry.id, removed.entries.single().id)
        assertTrue(removed.tagColors.isEmpty())
    }
}
