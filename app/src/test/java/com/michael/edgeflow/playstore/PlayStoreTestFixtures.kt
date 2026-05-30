package com.michael.edgeflow.playstore

import com.michael.edgeflow.model.GestureEventLog
import com.michael.edgeflow.model.ScreenEdge

object PlayStoreTestFixtures {
    val recentLogs = listOf(
        GestureEventLog(
            timestamp = 12_000,
            edge = ScreenEdge.LEFT,
            yFraction = 0.18f,
            velocityX = 1_240f,
            resolvedActionLabel = "System Back"
        ),
        GestureEventLog(
            timestamp = 48_000,
            edge = ScreenEdge.RIGHT,
            yFraction = 0.52f,
            velocityX = -1_080f,
            resolvedActionLabel = "Media Play/Pause"
        ),
        GestureEventLog(
            timestamp = 92_000,
            edge = ScreenEdge.LEFT,
            yFraction = 0.84f,
            velocityX = 1_460f,
            resolvedActionLabel = "Take Screenshot"
        )
    )
}
