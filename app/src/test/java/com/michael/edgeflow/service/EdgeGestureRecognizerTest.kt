package com.michael.edgeflow.service

import com.michael.edgeflow.model.ScreenEdge
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EdgeGestureRecognizerTest {
    @Test
    fun `plain inward swipe is ignored when hold is not armed`() {
        val recognizer = EdgeGestureRecognizer(thresholdPx = 40f)

        assertFalse(recognizer.shouldOpenMenu(ScreenEdge.LEFT, holdArmed = false, deltaX = 90f))
        assertFalse(recognizer.shouldOpenMenu(ScreenEdge.RIGHT, holdArmed = false, deltaX = -90f))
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
}
