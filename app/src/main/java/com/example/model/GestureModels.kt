package com.example.model

enum class ScreenEdge {
    LEFT, RIGHT
}

sealed class GestureAction {
    data object Back : GestureAction()
    data object Home : GestureAction()
    data object Recents : GestureAction()
    data object Notifications : GestureAction()
    data object QuickSettings : GestureAction()
    data object VolumeUp : GestureAction()
    data object VolumeDown : GestureAction()
    data object SplitScreen : GestureAction()
    data class OpenPieMenu(val menuId: String) : GestureAction()
    data class LaunchApp(val packageName: String, val appLabel: String) : GestureAction()

    fun toDbString(): String {
        return when (this) {
            is Back -> "BACK"
            is Home -> "HOME"
            is Recents -> "RECENTS"
            is Notifications -> "NOTIFICATIONS"
            is QuickSettings -> "QUICK_SETTINGS"
            is VolumeUp -> "VOLUME_UP"
            is VolumeDown -> "VOLUME_DOWN"
            is SplitScreen -> "SPLIT_SCREEN"
            is OpenPieMenu -> "PIE_MENU:$menuId"
            is LaunchApp -> "LAUNCH_APP:$packageName:$appLabel"
        }
    }

    val label: String
        get() = when (this) {
            is Back -> "System Back"
            is Home -> "System Home"
            is Recents -> "Recent Apps"
            is Notifications -> "Notification Shade"
            is QuickSettings -> "Quick Settings"
            is VolumeUp -> "Volume Up"
            is VolumeDown -> "Volume Down"
            is SplitScreen -> "Split Screen"
            is OpenPieMenu -> "Circular Menu: $menuId"
            is LaunchApp -> "Launch: $appLabel"
        }

    val iconName: String
        get() = when (this) {
            is Back -> "arrow_back"
            is Home -> "home"
            is Recents -> "apps"
            is Notifications -> "notifications"
            is QuickSettings -> "settings"
            is VolumeUp -> "volume_up"
            is VolumeDown -> "volume_down"
            is SplitScreen -> "view_agenda"
            is OpenPieMenu -> "grid_view"
            is LaunchApp -> "launch"
        }

    companion object {
        fun fromDbString(str: String): GestureAction {
            return when {
                str == "BACK" -> Back
                str == "HOME" -> Home
                str == "RECENTS" -> Recents
                str == "NOTIFICATIONS" -> Notifications
                str == "QUICK_SETTINGS" -> QuickSettings
                str == "VOLUME_UP" -> VolumeUp
                str == "VOLUME_DOWN" -> VolumeDown
                str == "SPLIT_SCREEN" -> SplitScreen
                str.startsWith("PIE_MENU:") -> OpenPieMenu(str.removePrefix("PIE_MENU:"))
                str.startsWith("LAUNCH_APP:") -> {
                    val parts = str.removePrefix("LAUNCH_APP:").split(":")
                    val pkg = parts.getOrNull(0) ?: ""
                    val label = parts.getOrNull(1) ?: pkg
                    LaunchApp(pkg, label)
                }
                else -> Back
            }
        }
    }
}

data class EdgeZone(
    val id: String,
    val edge: ScreenEdge,
    val startFraction: Float, // 0.0 to 1.0 (top to bottom)
    val endFraction: Float,   // 0.0 to 1.0 (top to bottom)
    val action: GestureAction,
    val name: String
)

data class PieMenuItem(
    val id: String,
    val label: String,
    val action: GestureAction,
    val angleDegrees: Float // angle on the semicircle (e.g. 0 to 180 degrees)
)

data class GestureEventLog(
    val id: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val edge: ScreenEdge,
    val yFraction: Float,
    val velocityX: Float,
    val resolvedActionLabel: String
)
