@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.myjournal

import androidx.compose.animation.core.TargetBasedAnimation
import androidx.compose.animation.core.VectorConverter
import org.junit.Assert.*
import org.junit.Test

class JournalMotionTest {
    private val home = JournalRoute()
    private val review = JournalRoute(JournalPage.REVIEW)
    private val settings = JournalRoute(JournalPage.SETTINGS)
    private val appearance = JournalRoute(JournalPage.APPEARANCE)
    private val create = JournalRoute(JournalPage.EDITOR)

    @Test fun returnsToImmediateParentAndNotOutOfTheApp() {
        assertNull(home.parent)
        assertEquals(home, review.parent)
        assertEquals(home, settings.parent)
        assertEquals(settings, appearance.parent)
        assertEquals(home, create.parent)
    }

    @Test fun readAndEditorReturnToTheSameEntryAndSource() {
        val fromReview = JournalRoute(JournalPage.READ, "entry", fromReview = true)
        val fromHome = JournalRoute(JournalPage.READ, "entry")
        assertEquals(review, fromReview.parent)
        assertEquals(home, fromHome.parent)
        assertEquals(fromReview, fromReview.copy(page = JournalPage.EDITOR).parent)
        assertEquals(fromHome, fromHome.copy(page = JournalPage.EDITOR).parent)
        assertNotEquals(fromReview.stateKey, fromHome.stateKey)
        assertNotEquals(fromHome.stateKey, fromHome.copy(entryId = "other").stateKey)
    }

    @Test fun onlyNewJournalUsesVerticalMovementAndReturnReversesDirection() {
        assertEquals(PageMovement.UP, home.movementTo(create))
        assertEquals(PageMovement.DOWN, create.movementTo(home))
        assertEquals(PageMovement.FORWARD, home.movementTo(review))
        assertEquals(PageMovement.BACK, review.movementTo(home))
        assertEquals(PageMovement.FORWARD, settings.movementTo(appearance))
        assertEquals(PageMovement.BACK, appearance.movementTo(settings))
        val read = JournalRoute(JournalPage.READ, "entry")
        val edit = read.copy(page = JournalPage.EDITOR)
        assertEquals(PageMovement.FORWARD, read.movementTo(edit))
        assertEquals(PageMovement.BACK, edit.movementTo(read))
    }

    @Test fun fullPageSpringsSettleAboutOneQuarterLater() {
        val motion = JournalMotionScheme
        for (original in listOf(motion.defaultEffectsSpec<Float>(), motion.fastEffectsSpec<Float>(),
            motion.defaultSpatialSpec<Float>(), motion.fastSpatialSpec<Float>())) {
            val before = TargetBasedAnimation(original, Float.VectorConverter, 0f, 1f)
            val after = TargetBasedAnimation(original.forPageTransition(), Float.VectorConverter, 0f, 1f)
            val scale = after.durationNanos.toDouble() / before.durationNanos
            assertTrue("expected slower settling, but scale was $scale", scale in 1.20..1.29)
            assertEquals(0f, after.getValueFromNanos(0), 0f)
            assertEquals(1f, after.getValueFromNanos(after.durationNanos), 0f)
        }
    }
}
