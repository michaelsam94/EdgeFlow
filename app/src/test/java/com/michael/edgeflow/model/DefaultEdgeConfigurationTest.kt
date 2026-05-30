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
        val allActions = itemsByMenu.values.flatten().map { it.action }

        assertEquals(6, menuIds.distinct().size)
        zones.forEach { zone ->
            assertEquals(GestureAction.OpenPieMenu(DefaultEdgeConfiguration.menuIdForZone(zone.id)), zone.action)
        }
        menuIds.forEach { menuId ->
            assertEquals(5, itemsByMenu.getValue(menuId).size)
        }
        assertEquals(30, itemsByMenu.values.sumOf { it.size })
        assertTrue(allActions.all { it !is GestureAction.OpenPieMenu })
        assertEquals(6, itemsByMenu.values.map { items -> items.map { it.action } }.distinct().size)
        assertEquals(DefaultEdgeConfiguration.supportedActions(), allActions)
        assertEquals(30, allActions.distinct().size)
    }

    @Test
    fun `all supported actions round trip through database strings`() {
        val actions = DefaultEdgeConfiguration.supportedActions()

        assertEquals(30, actions.size)
        assertEquals(30, actions.map { it.toDbString() }.distinct().size)
        actions.forEach { action ->
            assertEquals(action, GestureAction.fromDbString(action.toDbString()))
        }
    }

    @Test
    fun `launch app actions round trip through database strings with punctuation in labels`() {
        val action = GestureAction.LaunchApp(
            packageName = "com.example.notes",
            appLabel = "Notes: Work & Home"
        )

        assertEquals(action, GestureAction.fromDbString(action.toDbString()))
    }

    @Test
    fun `legacy launch app database strings remain readable`() {
        val action = GestureAction.fromDbString("LAUNCH_APP:com.example.notes:Notes")

        assertEquals(GestureAction.LaunchApp("com.example.notes", "Notes"), action)
    }

    @Test
    fun `canonical zones ignore legacy stored geometry and actions`() {
        val legacyZones = listOf(
            EdgeZone(
                id = "left_top",
                edge = ScreenEdge.RIGHT,
                startFraction = 0.42f,
                endFraction = 0.64f,
                action = GestureAction.Back,
                name = "Legacy Left Top"
            ),
            EdgeZone(
                id = "legacy_extra",
                edge = ScreenEdge.LEFT,
                startFraction = 0f,
                endFraction = 1f,
                action = GestureAction.Home,
                name = "Legacy Extra"
            )
        )

        val canonicalZones = DefaultEdgeConfiguration.canonicalZones(legacyZones)

        assertEquals(DefaultEdgeConfiguration.zones(), canonicalZones)
    }

    @Test
    fun `canonical menu items preserve stored canonical slots and ignore stale extras`() {
        val menuId = DefaultEdgeConfiguration.menuIdForZone("left_top")
        val defaults = DefaultEdgeConfiguration.defaultItemsForMenu(menuId)
        val storedItems = listOf(
            defaults[2].copy(label = "Custom Two", action = GestureAction.VolumeUp),
            PieMenuItem(
                id = "${menuId}_stale_extra",
                label = "Stale Extra",
                action = GestureAction.VolumeDown,
                angleDegrees = 12f
            ),
            defaults[0].copy(label = "Custom Zero", action = GestureAction.SplitScreen)
        )

        val canonicalItems = DefaultEdgeConfiguration.canonicalItemsForMenu(menuId, storedItems)

        assertEquals(defaults.map { it.id }, canonicalItems.map { it.id })
        assertEquals(defaults.map { it.angleDegrees }, canonicalItems.map { it.angleDegrees })
        assertEquals(5, canonicalItems.size)
        assertEquals(GestureAction.SplitScreen, canonicalItems[0].action)
        assertEquals("Custom Zero", canonicalItems[0].label)
        assertEquals(defaults[1], canonicalItems[1])
        assertEquals(GestureAction.VolumeUp, canonicalItems[2].action)
        assertEquals("Custom Two", canonicalItems[2].label)
        assertEquals(defaults[3], canonicalItems[3])
        assertEquals(defaults[4], canonicalItems[4])
    }

    @Test
    fun `canonical menu items refresh legacy untouched defaults`() {
        val menuId = DefaultEdgeConfiguration.menuIdForZone("left_top")
        val oldDefaultItems = listOf(
            GestureAction.Back,
            GestureAction.Home,
            GestureAction.Recents,
            GestureAction.Notifications,
            GestureAction.QuickSettings
        ).mapIndexed { index, action ->
            PieMenuItem("${menuId}_item_$index", action.label, action, index * 45f)
        }

        val canonicalItems = DefaultEdgeConfiguration.canonicalItemsForMenu(menuId, oldDefaultItems)

        assertEquals(DefaultEdgeConfiguration.defaultItemsForMenu(menuId), canonicalItems)
    }

    @Test
    fun `menu items prepared for save use canonical ids and angles`() {
        val menuId = DefaultEdgeConfiguration.menuIdForZone("right_middle")
        val defaults = DefaultEdgeConfiguration.defaultItemsForMenu(menuId)
        val editedItems = listOf(
            PieMenuItem("temporary_0", "Edited 0", GestureAction.VolumeDown, 999f),
            PieMenuItem("temporary_1", "Edited 1", GestureAction.VolumeUp, 888f),
            PieMenuItem("temporary_2", "Edited 2", GestureAction.Home, 777f),
            PieMenuItem("temporary_3", "Edited 3", GestureAction.Recents, 666f),
            PieMenuItem("temporary_4", "Edited 4", GestureAction.Back, 555f),
            PieMenuItem("temporary_5", "Edited 5", GestureAction.SplitScreen, 444f)
        )

        val saveItems = DefaultEdgeConfiguration.canonicalItemsForSave(menuId, editedItems)

        assertEquals(defaults.map { it.id }, saveItems.map { it.id })
        assertEquals(defaults.map { it.angleDegrees }, saveItems.map { it.angleDegrees })
        assertEquals(5, saveItems.size)
        assertEquals("Edited 0", saveItems[0].label)
        assertEquals(GestureAction.VolumeDown, saveItems[0].action)
        assertEquals("Edited 4", saveItems[4].label)
        assertEquals(GestureAction.Back, saveItems[4].action)
    }
}
