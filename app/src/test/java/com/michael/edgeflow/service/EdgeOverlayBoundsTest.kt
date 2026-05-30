package com.michael.edgeflow.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class EdgeOverlayBoundsTest {
    @Test
    fun `handle height excludes bottom navigation inset`() {
        assertEquals(2160, EdgeOverlayBounds.handleHeight(screenHeightPx = 2400, bottomNavigationInsetPx = 240))
    }

    @Test
    fun `handle height remains full screen when there is no bottom navigation inset`() {
        assertEquals(2400, EdgeOverlayBounds.handleHeight(screenHeightPx = 2400, bottomNavigationInsetPx = 0))
    }

    @Test
    fun `handle height never falls below one pixel`() {
        assertEquals(1, EdgeOverlayBounds.handleHeight(screenHeightPx = 240, bottomNavigationInsetPx = 240))
    }

    @Test
    fun `handle touch width expands only to twelve pixels`() {
        assertEquals(12, EdgeOverlayBounds.handleTouchWidth(configuredWidthPx = 0, density = 3f))
    }

    @Test
    fun `handle touch width keeps larger configured value`() {
        assertEquals(24, EdgeOverlayBounds.handleTouchWidth(configuredWidthPx = 24, density = 3f))
    }

    @Test
    fun `large bottom navigation inset is treated as virtual button navigation`() {
        assertEquals(true, EdgeOverlayBounds.hasBottomVirtualButtons(bottomNavigationInsetPx = 144, density = 3f))
    }

    @Test
    fun `small gesture navigation inset is not treated as virtual button navigation`() {
        assertEquals(false, EdgeOverlayBounds.hasBottomVirtualButtons(bottomNavigationInsetPx = 72, density = 3f))
    }

    @Test
    fun `system gesture exclusion covers the whole edge handle`() {
        val exclusionRects = EdgeOverlayBounds.systemGestureExclusionRects(widthPx = 24, heightPx = 2400)

        assertEquals(1, exclusionRects.size)
        assertEquals(0, exclusionRects.first().left)
        assertEquals(0, exclusionRects.first().top)
        assertEquals(24, exclusionRects.first().right)
        assertEquals(2400, exclusionRects.first().bottom)
    }

    @Test
    fun `system gesture exclusion ignores empty handles`() {
        assertTrue(EdgeOverlayBounds.systemGestureExclusionRects(widthPx = 0, heightPx = 2400).isEmpty())
        assertTrue(EdgeOverlayBounds.systemGestureExclusionRects(widthPx = 24, heightPx = 0).isEmpty())
    }
}
