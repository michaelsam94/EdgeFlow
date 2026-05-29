package com.michael.edgeflow.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultEdgeConfigurationTest {
    @Test
    fun `default zones cover three equal areas on both edges`() {
        val zones = DefaultEdgeConfiguration.zones()

        assertEquals(6, zones.size)
        assertEquals(listOf("left_top", "left_middle", "left_bottom"), zones.filter { it.edge == ScreenEdge.LEFT }.map { it.id })
        assertEquals(listOf("right_top", "right_middle", "right_bottom"), zones.filter { it.edge == ScreenEdge.RIGHT }.map { it.id })
        assertEquals(0.0f, zones.first { it.id == "left_top" }.startFraction, 0.0001f)
        assertEquals(1f / 3f, zones.first { it.id == "left_top" }.endFraction, 0.0001f)
        assertEquals(1f / 3f, zones.first { it.id == "left_middle" }.startFraction, 0.0001f)
        assertEquals(2f / 3f, zones.first { it.id == "left_middle" }.endFraction, 0.0001f)
        assertEquals(2f / 3f, zones.first { it.id == "left_bottom" }.startFraction, 0.0001f)
        assertEquals(1f, zones.first { it.id == "left_bottom" }.endFraction, 0.0001f)
        assertEquals(0.0f, zones.first { it.id == "right_top" }.startFraction, 0.0001f)
        assertEquals(1f / 3f, zones.first { it.id == "right_top" }.endFraction, 0.0001f)
        assertEquals(1f / 3f, zones.first { it.id == "right_middle" }.startFraction, 0.0001f)
        assertEquals(2f / 3f, zones.first { it.id == "right_middle" }.endFraction, 0.0001f)
        assertEquals(2f / 3f, zones.first { it.id == "right_bottom" }.startFraction, 0.0001f)
        assertEquals(1f, zones.first { it.id == "right_bottom" }.endFraction, 0.0001f)
    }

    @Test
    fun `each default zone opens a unique five item menu`() {
        val zones = DefaultEdgeConfiguration.zones()
        val menuIds = zones.map { (it.action as GestureAction.OpenPieMenu).menuId }
        val itemsByMenu = DefaultEdgeConfiguration.pieItemsByMenu()

        assertEquals(6, menuIds.distinct().size)
        zones.forEach { zone ->
            assertEquals(GestureAction.OpenPieMenu(DefaultEdgeConfiguration.menuIdForZone(zone.id)), zone.action)
        }
        menuIds.forEach { menuId ->
            assertEquals(5, itemsByMenu.getValue(menuId).size)
        }
        assertEquals(30, itemsByMenu.values.sumOf { it.size })
        assertTrue(itemsByMenu.values.flatten().all { it.action !is GestureAction.OpenPieMenu })
    }
}
