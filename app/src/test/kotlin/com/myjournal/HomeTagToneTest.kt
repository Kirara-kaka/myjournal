package com.myjournal

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.*
import org.junit.Test

class HomeTagToneTest {
    private fun contrast(a: Color, b: Color): Float {
        val x = a.luminance()
        val y = b.luminance()
        return (maxOf(x, y) + .05f) / (minOf(x, y) + .05f)
    }

    @Test fun allMatchesOtherIdleChipsAndUsesTonalColorWhenSelected() {
        for (dark in listOf(false, true)) {
            val colors = presetFor("wisteria").colors(dark, JournalColorStyle.VIBRANT)
            val all = homeFilterTones(colors, null, dark, all = true)
            val tag = homeFilterTones(colors, JournalTagColor.MAUVE, dark, all = false)
            assertEquals(tag.idle, all.idle)
            assertEquals(TagTone(colors.secondaryContainer, colors.onSecondaryContainer), all.active)
            assertEquals(JournalTagColor.MAUVE.tone(dark), tag.active)
        }
    }

    @Test fun dotsSelectedLabelsAndCardTextAreReadableAcrossPackagedPalettes() {
        var checked = 0
        for (dark in listOf(false, true)) for (preset in journalPresets) {
            val styles = if (preset.id == "mono") listOf(JournalColorStyle.TONAL_SPOT) else JournalColorStyle.entries
            for (style in styles) {
                val colors = preset.colors(dark, style)
                val card = homeEntryContainer(colors)
                val all = homeFilterTones(colors, null, dark, all = true)
                val plain = homeFilterTones(colors, null, dark, all = false)
                for (tone in listOf(all.idle, all.active, plain.active))
                    assertTrue(contrast(tone.fill, tone.ink) >= 4.5f)
                for (tag in JournalTagColor.entries) {
                    val state = homeFilterTones(colors, tag, dark, all = false)
                    val accent = tag.accent(dark)
                    val dot = readableTagInk(accent, state.idle.fill, 3f)
                    val text = readableTagInk(accent, card)
                    val name = "${preset.id}/${style.key}/${tag.key}/dark=$dark"
                    assertTrue(name, contrast(dot, state.idle.fill) >= 3f)
                    assertTrue(name, contrast(state.active.fill, state.active.ink) >= 4.5f)
                    assertTrue(name, contrast(card, text) >= 4.5f)
                }
                checked++
            }
        }
        assertEquals(146, checked)
    }
}
