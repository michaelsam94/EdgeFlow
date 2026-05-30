package com.michael.edgeflow.service

import com.michael.edgeflow.model.ScreenEdge
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EdgeGestureRecognizerTest {
    @Test
    fun `plain inward swipe opens menu when hold is not armed`() {
        val recognizer = EdgeGestureRecognizer(thresholdPx = 40f)

        assertTrue(recognizer.shouldOpenMenu(ScreenEdge.LEFT, holdArmed = false, deltaX = 90f))
        assertTrue(recognizer.shouldOpenMenu(ScreenEdge.RIGHT, holdArmed = false, deltaX = -90f))
    }

    @Test
    fun `plain inward swipe opens menu when normal swipe is enabled`() {
        val recognizer = EdgeGestureRecognizer(thresholdPx = 40f)

        assertTrue(recognizer.shouldOpenMenu(ScreenEdge.LEFT, holdArmed = false, deltaX = 90f, normalSwipeEnabled = true))
        assertTrue(recognizer.shouldOpenMenu(ScreenEdge.RIGHT, holdArmed = false, deltaX = -90f, normalSwipeEnabled = true))
    }

    @Test
    fun `hold without inward swipe is ignored`() {
        val recognizer = EdgeGestureRecognizer(thresholdPx = 40f)

        assertFalse(recognizer.shouldOpenMenu(ScreenEdge.LEFT, holdArmed = true, deltaX = 10f))
        assertFalse(recognizer.shouldOpenMenu(ScreenEdge.RIGHT, holdArmed = true, deltaX = -10f))
    }

    @Test
    fun `hold plus inward swipe opens menu`() {
        val recognizer = EdgeGestureRecognizer(thresholdPx = 40f)

        assertTrue(recognizer.shouldOpenMenu(ScreenEdge.LEFT, holdArmed = true, deltaX = 55f))
        assertTrue(recognizer.shouldOpenMenu(ScreenEdge.RIGHT, holdArmed = true, deltaX = -55f))
    }

    @Test
    fun `outward swipe is ignored even after hold`() {
        val recognizer = EdgeGestureRecognizer(thresholdPx = 40f)

        assertFalse(recognizer.shouldOpenMenu(ScreenEdge.LEFT, holdArmed = true, deltaX = -55f))
        assertFalse(recognizer.shouldOpenMenu(ScreenEdge.RIGHT, holdArmed = true, deltaX = 55f))
    }

    @Test
    fun `movement before hold arms cancels pending hold`() {
        val recognizer = EdgeGestureRecognizer(thresholdPx = 40f)

        assertTrue(recognizer.shouldCancelPendingHold(holdArmed = false, deltaX = 12f, deltaY = 0f, touchSlopPx = 8f))
        assertTrue(recognizer.shouldCancelPendingHold(holdArmed = false, deltaX = 0f, deltaY = 12f, touchSlopPx = 8f))
    }

    @Test
    fun `movement after hold arms keeps hold swipe active`() {
        val recognizer = EdgeGestureRecognizer(thresholdPx = 40f)

        assertFalse(recognizer.shouldCancelPendingHold(holdArmed = true, deltaX = 90f, deltaY = 90f, touchSlopPx = 8f))
    }
}
