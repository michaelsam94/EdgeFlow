package com.michael.edgeflow.service

import android.graphics.Rect

object EdgeOverlayBounds {
    private const val VIRTUAL_BUTTON_NAVIGATION_MIN_HEIGHT_DP = 40f
    private const val MIN_TOUCH_TARGET_WIDTH_PX = 12

    fun handleHeight(screenHeightPx: Int, bottomNavigationInsetPx: Int): Int {
        return (screenHeightPx - bottomNavigationInsetPx.coerceAtLeast(0)).coerceAtLeast(1)
    }

    fun handleTouchWidth(configuredWidthPx: Int, density: Float): Int {
        return configuredWidthPx.coerceAtLeast(MIN_TOUCH_TARGET_WIDTH_PX)
    }

    fun hasBottomVirtualButtons(bottomNavigationInsetPx: Int, density: Float): Boolean {
        val minHeightPx = VIRTUAL_BUTTON_NAVIGATION_MIN_HEIGHT_DP * density.coerceAtLeast(1f)
        return bottomNavigationInsetPx >= minHeightPx
    }

    fun systemGestureExclusionRects(widthPx: Int, heightPx: Int): List<Rect> {
        if (widthPx <= 0 || heightPx <= 0) return emptyList()
        return listOf(Rect(0, 0, widthPx, heightPx))
    }
}
