package com.myjournal

import org.junit.Assert.assertEquals
import org.junit.Test

class EntryTagFitTest {
    private fun fit(space: Int, widths: List<Int>, edit: Boolean) =
        fitEntryTags(space, 6, widths, edit) { count -> (if (count == 0) 40 else 60) to count }

    @Test fun viewOnlyShowsControlWhenSomeTagsAreHidden() {
        assertEquals(2 to null, fit(140, listOf(50, 54), false))
        assertEquals(1 to 2, fit(140, listOf(50, 54, 50), false))
    }

    @Test fun editorAlwaysLeavesRoomForTagControl() {
        assertEquals(0 to 0, fit(90, emptyList(), true))
        assertEquals(2 to 0, fit(162, listOf(50, 54), true))
        assertEquals(1 to 2, fit(140, listOf(50, 54, 50), true))
    }

    @Test fun longTagsOnNarrowScreenLeaveOverflowReachable() {
        assertEquals(0 to 2, fit(92, listOf(188, 40), true))
    }

    @Test fun additionalDigitIsMeasuredAfterHidingOneMore() {
        val result = fitEntryTags(110, 6, List(11) { 45 }, true) { count ->
            (if (count >= 10) 62 else 54) to count
        }
        assertEquals(0 to 11, result)
    }
}
