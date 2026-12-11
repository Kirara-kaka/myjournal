package com.myjournal

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min

class JournalTagColorTest {
    @Test fun everyPresetHasReadableTextAndCheckMarksInBothModes() {
        for (tag in JournalTagColor.entries) for (dark in listOf(false, true)) {
            for (active in listOf(false, true)) {
                val tone = tag.tone(dark, selected = active)
                val ratio = contrast(tone.fill, tone.ink)
                assertTrue("${tag.key}: dark=$dark selected=$active contrast=$ratio", ratio >= 4.5f)
            }
            val swatch = tag.accent(dark)
            assertTrue(contrast(swatch, highContrastInk(swatch)) >= 4.5f)
        }
    }

    private fun contrast(a: Color, b: Color): Float {
        val x = a.luminance()
        val y = b.luminance()
        return (max(x, y) + 0.05f) / (min(x, y) + 0.05f)
    }
}
