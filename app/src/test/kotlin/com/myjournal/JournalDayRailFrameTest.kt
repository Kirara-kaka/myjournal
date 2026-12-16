package com.myjournal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalDayRailFrameTest {
    private fun frame(vararg extents: Int) = measureDayRail(extents.toList(), start = 77, trailingGap = 2, revealSpan = 12)

    @Test fun oneCardHasNoLineEvenWhenItsHeightChanges() {
        for (height in listOf(72, 88, 120, 200)) {
            assertEquals(DayRailFrame(height - 2, 0), frame(0, height, 0))
        }
    }

    @Test fun addingAFirstCardKeepsTheRailOnTheSameAnimatedBottom() {
        // Model the recorded 2 → 3 case: a new first card grows while the old first gets shorter.
        for (grow in 0..88) {
            val oldFirst = 88 - 14 * grow / 88
            val result = frame(grow, oldFirst, 74)
            assertEquals(grow + oldFirst + 74 - 2, result.cardHeight)
            assertEquals(result.cardHeight - 77, result.lineHeight)
        }
    }

    @Test fun oneToManyAndBackReusesTheSameFrameGeometryInEitherDirection() {
        val grow = (0..74).map { frame(88, it) }
        assertTrue(grow.zipWithNext().all { (a, b) -> b.lineHeight >= a.lineHeight })
        assertEquals(grow, (74 downTo 0).map { frame(88, it) }.asReversed())
        assertEquals(0, grow.first().lineHeight)
        assertEquals(83, grow.last().lineHeight)
    }

    @Test fun alternatingFiltersBeforeSettleUsesCurrentHeightsWithoutACachedTarget() {
        val partiallyEntered = frame(26, 83, 74)
        val reversing = frame(18, 85, 74)
        val enteringAgain = frame(29, 82, 74)
        assertEquals(listOf(181, 175, 183), listOf(partiallyEntered, reversing, enteringAgain).map { it.cardHeight })
        assertEquals(listOf(104, 98, 106), listOf(partiallyEntered, reversing, enteringAgain).map { it.lineHeight })
    }
}
