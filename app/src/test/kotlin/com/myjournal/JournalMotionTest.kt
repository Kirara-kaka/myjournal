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

    @Test fun entriesRestoreLegacyDistancesWithoutChangingReturnDistances() {
        assertFalse(PageMovement.FORWARD.isReturn)
        assertFalse(PageMovement.UP.isReturn)
        assertTrue(PageMovement.BACK.isReturn)
        assertTrue(PageMovement.DOWN.isReturn)
        assertEquals(listOf(20, 9, 18, 8), listOf(PageMovement.FORWARD.incomingDp,
            PageMovement.FORWARD.outgoingDp, PageMovement.UP.incomingDp, PageMovement.UP.outgoingDp))
        assertEquals(listOf(36, 14, 32, 8), listOf(PageMovement.BACK.incomingDp,
            PageMovement.BACK.outgoingDp, PageMovement.DOWN.incomingDp, PageMovement.DOWN.outgoingDp))
    }

    @Test fun entryRestoresThe031SpringScale() {
        val motion = JournalMotionScheme
        for (spec in listOf(motion.defaultEffectsSpec<Float>(), motion.fastEffectsSpec<Float>(),
            motion.defaultSpatialSpec<Float>(), motion.fastSpatialSpec<Float>())) {
            val before = TargetBasedAnimation(spec, Float.VectorConverter, 0f, 1f)
            val after = TargetBasedAnimation(JournalPageTiming.entrySpring(spec), Float.VectorConverter, 0f, 1f)
            assertTrue(after.durationNanos.toDouble() / before.durationNanos in 1.20..1.29)
        }
    }

    @Test fun returnKeepsThe034TimingAndFadeOverlap() {
        assertEquals(300, JournalPageTiming.returnMillis)
        val travel = JournalPageTiming.travel
        val outgoing = JournalPageTiming.outgoingFade
        assertTrue(travel.transform(0.25f) in 0.13f..0.22f)
        assertTrue(travel.transform(0.5f) in 0.47f..0.56f)
        assertTrue(travel.transform(0.75f) in 0.79f..0.88f)
        assertTrue(1f - outgoing.transform(0.5f) > 0.6f)
        assertTrue(1f - outgoing.transform(0.75f) > 0.17f)
        assertEquals(0f, travel.transform(0f), 0f)
        assertEquals(1f, travel.transform(1f), 0f)
        assertEquals(0f, outgoing.transform(0f), 0f)
        assertEquals(1f, outgoing.transform(1f), 0f)
    }
}
