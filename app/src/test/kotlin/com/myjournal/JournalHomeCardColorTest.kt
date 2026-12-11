package com.myjournal

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.*
import org.junit.Test

class JournalHomeCardColorTest {
    @Test fun tintedCardsKeepTextReadableAcrossAllPackagedPalettes() {
        var checked = 0
        for (dark in listOf(false, true)) for (preset in journalPresets) {
            val styles = if (preset.id == "mono") listOf(JournalColorStyle.TONAL_SPOT) else JournalColorStyle.entries
            for (style in styles) {
                val colors = preset.colors(dark, style)
                val card = homeEntryContainer(colors)
                val fill = card.luminance()
                val title = homeEntryInk(card, colors.onSurface, colors.onSurface)
                val supporting = homeEntryInk(card, colors.onSurfaceVariant, title)
                for (ink in listOf(title, supporting)) {
                    val text = ink.luminance()
                    val ratio = (maxOf(fill, text) + .05f) / (minOf(fill, text) + .05f)
                    assertTrue("${preset.id}/${style.key}/dark=$dark: $ratio", ratio >= 4.5f)
                }
                checked++
            }
        }
        assertEquals(146, checked)
    }

    @Test fun supportingTextFallsBackWhenItsContrastIsTooLow() {
        val fill = Color(0xffeeeeee)
        assertEquals(Color.Black, homeEntryInk(fill, Color(0xff999999), Color.Black))
    }

    @Test fun wisteriaVibrantUsesTheSameQuarterTintInBothModes() {
        for (dark in listOf(false, true)) {
            val colors = presetFor("wisteria").colors(dark, JournalColorStyle.VIBRANT)
            val expected = lerp(colors.surfaceContainerHigh, colors.primaryContainer, 0.25f)
            assertEquals(expected, homeEntryContainer(colors))
        }
    }

    @Test fun monochromeStaysNeutralAndThemedCardsChangeInBothModes() {
        for (dark in listOf(false, true)) {
            val mono = homeEntryContainer(presetFor("mono").colors(dark)).toArgb()
            assertEquals((mono shr 16) and 255, (mono shr 8) and 255)
            assertEquals((mono shr 8) and 255, mono and 255)
            val apricot = presetFor("apricot").colors(dark)
            assertNotEquals(apricot.surfaceContainerHigh.toArgb(), homeEntryContainer(apricot).toArgb())
        }
    }
}
