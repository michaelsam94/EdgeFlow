package com.michael.edgeflow.model

object DefaultEdgeConfiguration {
    private const val TOP_END = 1f / 3f
    private const val MIDDLE_END = 2f / 3f

    val fixedZoneIds = listOf(
        "left_top",
        "left_middle",
        "left_bottom",
        "right_top",
        "right_middle",
        "right_bottom"
    )

    fun menuIdForZone(zoneId: String): String = "menu_$zoneId"

    fun zones(): List<EdgeZone> = listOf(
        zone("left_top", ScreenEdge.LEFT, 0f, TOP_END, "Left Top"),
        zone("left_middle", ScreenEdge.LEFT, TOP_END, MIDDLE_END, "Left Middle"),
        zone("left_bottom", ScreenEdge.LEFT, MIDDLE_END, 1f, "Left Bottom"),
        zone("right_top", ScreenEdge.RIGHT, 0f, TOP_END, "Right Top"),
        zone("right_middle", ScreenEdge.RIGHT, TOP_END, MIDDLE_END, "Right Middle"),
        zone("right_bottom", ScreenEdge.RIGHT, MIDDLE_END, 1f, "Right Bottom")
    )

    fun pieItemsByMenu(): Map<String, List<PieMenuItem>> = zones().associate { zone ->
        val menuId = menuIdForZone(zone.id)
        menuId to defaultActionsFor(zone.id).mapIndexed { index, action ->
            PieMenuItem(
                id = "${menuId}_item_$index",
                label = action.label,
                action = action,
                angleDegrees = index * 45f
            )
        }
    }

    fun defaultItemsForMenu(menuId: String): List<PieMenuItem> {
        return pieItemsByMenu()[menuId] ?: fallbackItems(menuId)
    }

    fun canonicalZones(storedZones: List<EdgeZone> = emptyList()): List<EdgeZone> {
        return zones()
    }

    fun canonicalItemsForMenu(menuId: String, storedItems: List<PieMenuItem>): List<PieMenuItem> {
        val defaults = defaultItemsForMenu(menuId).take(MENU_ITEM_COUNT)
        val canonicalIds = defaults.map { it.id }.toSet()
        val storedById = storedItems
            .sortedWith(compareBy<PieMenuItem> { it.angleDegrees }.thenBy { it.id })
            .filter { it.id in canonicalIds }
            .associateBy { it.id }

        return defaults.map { defaultItem ->
            val storedItem = storedById[defaultItem.id]
            val legacyDefault = legacyDefaultItemsForMenu(menuId).firstOrNull { it.id == defaultItem.id }
            when {
                storedItem == null -> defaultItem
                legacyDefault != null &&
                    storedItem.action == legacyDefault.action &&
                    storedItem.label == legacyDefault.label -> defaultItem
                else -> storedItem.copy(id = defaultItem.id, angleDegrees = defaultItem.angleDegrees)
            }
        }
    }

    fun canonicalItemsForSave(menuId: String, items: List<PieMenuItem>): List<PieMenuItem> {
        val defaults = defaultItemsForMenu(menuId).take(MENU_ITEM_COUNT)
        return defaults.mapIndexed { index, defaultItem ->
            val item = items.getOrNull(index)
            item?.copy(id = defaultItem.id, angleDegrees = defaultItem.angleDegrees) ?: defaultItem
        }
    }

    private fun zone(id: String, edge: ScreenEdge, start: Float, end: Float, name: String): EdgeZone {
        return EdgeZone(
            id = id,
            edge = edge,
            startFraction = start,
            endFraction = end,
            action = GestureAction.OpenPieMenu(menuIdForZone(id)),
            name = name
        )
    }

    private fun defaultActionsFor(zoneId: String): List<GestureAction> {
        return when (zoneId) {
            "left_top" -> supportedActions().subList(0, 5)
            "left_middle" -> supportedActions().subList(5, 10)
            "left_bottom" -> supportedActions().subList(10, 15)
            "right_top" -> supportedActions().subList(15, 20)
            "right_middle" -> supportedActions().subList(20, 25)
            "right_bottom" -> supportedActions().subList(25, 30)
            else -> fallbackActions()
        }
    }

    private fun legacyDefaultItemsForMenu(menuId: String): List<PieMenuItem> {
        val zoneId = menuId.removePrefix("menu_")
        val actions = when (zoneId) {
            "left_top" -> listOf(GestureAction.Back, GestureAction.Home, GestureAction.Recents, GestureAction.Notifications, GestureAction.QuickSettings)
            "left_middle" -> listOf(GestureAction.Back, GestureAction.VolumeDown, GestureAction.VolumeUp, GestureAction.Home, GestureAction.Recents)
            "left_bottom" -> listOf(GestureAction.Back, GestureAction.Home, GestureAction.SplitScreen, GestureAction.Notifications, GestureAction.QuickSettings)
            "right_top" -> listOf(GestureAction.Home, GestureAction.Recents, GestureAction.Notifications, GestureAction.QuickSettings, GestureAction.Back)
            "right_middle" -> listOf(GestureAction.VolumeUp, GestureAction.VolumeDown, GestureAction.Home, GestureAction.Recents, GestureAction.Back)
            "right_bottom" -> listOf(GestureAction.SplitScreen, GestureAction.Home, GestureAction.Recents, GestureAction.Notifications, GestureAction.Back)
            else -> return emptyList()
        }

        return actions.mapIndexed { index, action ->
            PieMenuItem("${menuId}_item_$index", action.label, action, index * 45f)
        }
    }

    private fun fallbackItems(menuId: String): List<PieMenuItem> {
        return fallbackActions().mapIndexed { index, action ->
            PieMenuItem("${menuId}_fallback_$index", action.label, action, index * 45f)
        }
    }

    private fun fallbackActions(): List<GestureAction> = listOf(
        GestureAction.Back,
        GestureAction.Home,
        GestureAction.Recents,
        GestureAction.Notifications,
        GestureAction.QuickSettings
    )

    fun supportedActions(): List<GestureAction> = listOf(
        GestureAction.Back,
        GestureAction.Home,
        GestureAction.Recents,
        GestureAction.Notifications,
        GestureAction.QuickSettings,
        GestureAction.VolumeUp,
        GestureAction.VolumeDown,
        GestureAction.VolumeMute,
        GestureAction.SplitScreen,
        GestureAction.PowerDialog,
        GestureAction.LockScreen,
        GestureAction.TakeScreenshot,
        GestureAction.AccessibilityButton,
        GestureAction.AccessibilityButtonChooser,
        GestureAction.AccessibilityShortcut,
        GestureAction.AccessibilityAllApps,
        GestureAction.DismissNotificationShade,
        GestureAction.Menu,
        GestureAction.DpadUp,
        GestureAction.DpadDown,
        GestureAction.DpadLeft,
        GestureAction.DpadRight,
        GestureAction.DpadCenter,
        GestureAction.HeadsetHook,
        GestureAction.MediaPlayPause,
        GestureAction.MediaNext,
        GestureAction.MediaPrevious,
        GestureAction.MediaStop,
        GestureAction.OpenSettings,
        GestureAction.OpenAccessibilitySettings
    )

    private const val MENU_ITEM_COUNT = 5
}
