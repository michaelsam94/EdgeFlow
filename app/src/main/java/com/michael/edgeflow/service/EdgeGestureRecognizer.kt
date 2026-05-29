package com.michael.edgeflow.service

import com.michael.edgeflow.model.ScreenEdge

class EdgeGestureRecognizer(private val thresholdPx: Float) {
    fun shouldOpenMenu(edge: ScreenEdge, holdArmed: Boolean, deltaX: Float): Boolean {
        if (!holdArmed) return false
        return when (edge) {
            ScreenEdge.LEFT -> deltaX > thresholdPx
            ScreenEdge.RIGHT -> deltaX < -thresholdPx
        }
    }
}
