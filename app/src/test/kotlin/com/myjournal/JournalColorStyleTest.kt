package com.myjournal

import androidx.compose.ui.graphics.luminance
import org.junit.Assert.*
import org.junit.Test

class JournalColorStyleTest {
    @Test fun allStylesResolveBothModesForEveryPreset() {
        var count = 0
        for (dark in listOf(false, true)) for (preset in journalPresets) {
            val original = preset.colors(dark)
            if (preset.id == "mono") {
                JournalColorStyle.entries.forEach { assertSame(original, preset.colors(dark, it)) }
                count++
                continue
            }
            assertSame(original, preset.colors(dark, JournalColorStyle.TONAL_SPOT))
            for (style in JournalColorStyle.entries) {
                val scheme = preset.colors(dark, style)
                for ((a, b) in listOf(
                    scheme.onPrimary to scheme.primary,
                    scheme.onSurface to scheme.surface,
                    scheme.onSurfaceVariant to scheme.surfaceContainerHigh,
                    scheme.onSecondaryContainer to scheme.secondaryContainer,
                )) {
                    val high = maxOf(a.luminance(), b.luminance())
                    val low = minOf(a.luminance(), b.luminance())
                    assertTrue("${preset.id}/${style.key}/dark=$dark", (high + .05f) / (low + .05f) >= 4.5f)
                }
                count++
            }
        }
        assertEquals(146, count)
        assertNotEquals(presetFor("apricot").colors(false), presetFor("apricot").colors(false, JournalColorStyle.EXPRESSIVE))
    }
}
