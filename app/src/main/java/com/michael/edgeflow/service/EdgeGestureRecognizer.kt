package com.michael.edgeflow.service

import com.michael.edgeflow.model.ScreenEdge
import kotlin.math.hypot

class EdgeGestureRecognizer(private val thresholdPx: Float) {
    fun shouldOpenMenu(
        edge: ScreenEdge,
        holdArmed: Boolean,
        deltaX: Float,
        normalSwipeEnabled: Boolean = false
    ): Boolean {
        return when (edge) {
            ScreenEdge.LEFT -> deltaX > thresholdPx
            ScreenEdge.RIGHT -> deltaX < -thresholdPx
        }
    }

    fun shouldCancelPendingHold(holdArmed: Boolean, deltaX: Float, deltaY: Float, touchSlopPx: Float): Boolean {
        if (holdArmed) return false
        return hypot(deltaX, deltaY) > touchSlopPx
    }
}
