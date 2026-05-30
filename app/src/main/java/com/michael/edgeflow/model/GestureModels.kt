package com.michael.edgeflow.model

import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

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
    data object VolumeMute : GestureAction()
    data object SplitScreen : GestureAction()
    data object PowerDialog : GestureAction()
    data object LockScreen : GestureAction()
    data object TakeScreenshot : GestureAction()
    data object AccessibilityButton : GestureAction()
    data object AccessibilityButtonChooser : GestureAction()
    data object AccessibilityShortcut : GestureAction()
    data object AccessibilityAllApps : GestureAction()
    data object DismissNotificationShade : GestureAction()
    data object Menu : GestureAction()
    data object DpadUp : GestureAction()
    data object DpadDown : GestureAction()
    data object DpadLeft : GestureAction()
    data object DpadRight : GestureAction()
    data object DpadCenter : GestureAction()
    data object HeadsetHook : GestureAction()
    data object MediaPlayPause : GestureAction()
    data object MediaNext : GestureAction()
    data object MediaPrevious : GestureAction()
    data object MediaStop : GestureAction()
    data object OpenSettings : GestureAction()
    data object OpenAccessibilitySettings : GestureAction()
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
            is VolumeMute -> "VOLUME_MUTE"
            is SplitScreen -> "SPLIT_SCREEN"
            is PowerDialog -> "POWER_DIALOG"
            is LockScreen -> "LOCK_SCREEN"
            is TakeScreenshot -> "TAKE_SCREENSHOT"
            is AccessibilityButton -> "ACCESSIBILITY_BUTTON"
            is AccessibilityButtonChooser -> "ACCESSIBILITY_BUTTON_CHOOSER"
            is AccessibilityShortcut -> "ACCESSIBILITY_SHORTCUT"
            is AccessibilityAllApps -> "ACCESSIBILITY_ALL_APPS"
            is DismissNotificationShade -> "DISMISS_NOTIFICATION_SHADE"
            is Menu -> "MENU"
            is DpadUp -> "DPAD_UP"
            is DpadDown -> "DPAD_DOWN"
            is DpadLeft -> "DPAD_LEFT"
            is DpadRight -> "DPAD_RIGHT"
            is DpadCenter -> "DPAD_CENTER"
            is HeadsetHook -> "HEADSET_HOOK"
            is MediaPlayPause -> "MEDIA_PLAY_PAUSE"
            is MediaNext -> "MEDIA_NEXT"
            is MediaPrevious -> "MEDIA_PREVIOUS"
            is MediaStop -> "MEDIA_STOP"
            is OpenSettings -> "OPEN_SETTINGS"
            is OpenAccessibilitySettings -> "OPEN_ACCESSIBILITY_SETTINGS"
            is OpenPieMenu -> "PIE_MENU:$menuId"
            is LaunchApp -> "LAUNCH_APP_V2:$packageName:${encodeDbPart(appLabel)}"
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
            is VolumeMute -> "Mute Volume"
            is SplitScreen -> "Split Screen"
            is PowerDialog -> "Power Dialog"
            is LockScreen -> "Lock Screen"
            is TakeScreenshot -> "Take Screenshot"
            is AccessibilityButton -> "Accessibility Button"
            is AccessibilityButtonChooser -> "Accessibility Button Chooser"
            is AccessibilityShortcut -> "Accessibility Shortcut"
            is AccessibilityAllApps -> "All Apps"
            is DismissNotificationShade -> "Dismiss Notification Shade"
            is Menu -> "System Menu"
            is DpadUp -> "D-pad Up"
            is DpadDown -> "D-pad Down"
            is DpadLeft -> "D-pad Left"
            is DpadRight -> "D-pad Right"
            is DpadCenter -> "D-pad Center"
            is HeadsetHook -> "Headset Hook"
            is MediaPlayPause -> "Media Play/Pause"
            is MediaNext -> "Media Next"
            is MediaPrevious -> "Media Previous"
            is MediaStop -> "Media Stop"
            is OpenSettings -> "Open Settings"
            is OpenAccessibilitySettings -> "Open Accessibility Settings"
            is OpenPieMenu -> "Circular Menu: $menuId"
            is LaunchApp -> "Launch: $appLabel"
        }

    val shortLabel: String
        get() = when (this) {
            is Back -> "Back"
            is Home -> "Home"
            is Recents -> "Recents"
            is Notifications -> "Notify"
            is QuickSettings -> "Quick"
            is VolumeUp -> "Vol+"
            is VolumeDown -> "Vol-"
            is VolumeMute -> "Mute"
            is SplitScreen -> "Split"
            is PowerDialog -> "Power"
            is LockScreen -> "Lock"
            is TakeScreenshot -> "Shot"
            is AccessibilityButton -> "A11y Btn"
            is AccessibilityButtonChooser -> "A11y Pick"
            is AccessibilityShortcut -> "A11y Short"
            is AccessibilityAllApps -> "Apps"
            is DismissNotificationShade -> "Dismiss"
            is Menu -> "Menu"
            is DpadUp -> "Up"
            is DpadDown -> "Down"
            is DpadLeft -> "Left"
            is DpadRight -> "Right"
            is DpadCenter -> "Center"
            is HeadsetHook -> "Headset"
            is MediaPlayPause -> "Play"
            is MediaNext -> "Next"
            is MediaPrevious -> "Prev"
            is MediaStop -> "Stop"
            is OpenSettings -> "Settings"
            is OpenAccessibilitySettings -> "A11y Set"
            is OpenPieMenu -> "Menu"
            is LaunchApp -> appLabel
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
            is VolumeMute -> "volume_off"
            is SplitScreen -> "view_agenda"
            is PowerDialog -> "power_settings_new"
            is LockScreen -> "lock"
            is TakeScreenshot -> "screenshot"
            is AccessibilityButton -> "accessibility"
            is AccessibilityButtonChooser -> "accessibility_new"
            is AccessibilityShortcut -> "accessibility"
            is AccessibilityAllApps -> "apps"
            is DismissNotificationShade -> "close"
            is Menu -> "menu"
            is DpadUp -> "keyboard_arrow_up"
            is DpadDown -> "keyboard_arrow_down"
            is DpadLeft -> "keyboard_arrow_left"
            is DpadRight -> "keyboard_arrow_right"
            is DpadCenter -> "radio_button_checked"
            is HeadsetHook -> "headset"
            is MediaPlayPause -> "play_arrow"
            is MediaNext -> "skip_next"
            is MediaPrevious -> "skip_previous"
            is MediaStop -> "stop"
            is OpenSettings -> "settings"
            is OpenAccessibilitySettings -> "accessibility"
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
                str == "VOLUME_MUTE" -> VolumeMute
                str == "SPLIT_SCREEN" -> SplitScreen
                str == "POWER_DIALOG" -> PowerDialog
                str == "LOCK_SCREEN" -> LockScreen
                str == "TAKE_SCREENSHOT" -> TakeScreenshot
                str == "ACCESSIBILITY_BUTTON" -> AccessibilityButton
                str == "ACCESSIBILITY_BUTTON_CHOOSER" -> AccessibilityButtonChooser
                str == "ACCESSIBILITY_SHORTCUT" -> AccessibilityShortcut
                str == "ACCESSIBILITY_ALL_APPS" -> AccessibilityAllApps
                str == "DISMISS_NOTIFICATION_SHADE" -> DismissNotificationShade
                str == "MENU" -> Menu
                str == "DPAD_UP" -> DpadUp
                str == "DPAD_DOWN" -> DpadDown
                str == "DPAD_LEFT" -> DpadLeft
                str == "DPAD_RIGHT" -> DpadRight
                str == "DPAD_CENTER" -> DpadCenter
                str == "HEADSET_HOOK" -> HeadsetHook
                str == "MEDIA_PLAY_PAUSE" -> MediaPlayPause
                str == "MEDIA_NEXT" -> MediaNext
                str == "MEDIA_PREVIOUS" -> MediaPrevious
                str == "MEDIA_STOP" -> MediaStop
                str == "OPEN_SETTINGS" -> OpenSettings
                str == "OPEN_ACCESSIBILITY_SETTINGS" -> OpenAccessibilitySettings
                str.startsWith("PIE_MENU:") -> OpenPieMenu(str.removePrefix("PIE_MENU:"))
                str.startsWith("LAUNCH_APP_V2:") -> {
                    val parts = str.removePrefix("LAUNCH_APP_V2:").split(":", limit = 2)
                    val pkg = parts.getOrNull(0) ?: ""
                    val label = parts.getOrNull(1)?.let(::decodeDbPart) ?: pkg
                    LaunchApp(pkg, label)
                }
                str.startsWith("LAUNCH_APP:") -> {
                    val parts = str.removePrefix("LAUNCH_APP:").split(":", limit = 2)
                    val pkg = parts.getOrNull(0) ?: ""
                    val label = parts.getOrNull(1) ?: pkg
                    LaunchApp(pkg, label)
                }
                else -> Back
            }
        }

        private fun encodeDbPart(value: String): String {
            return URLEncoder.encode(value, StandardCharsets.UTF_8.name())
        }

        private fun decodeDbPart(value: String): String {
            return URLDecoder.decode(value, StandardCharsets.UTF_8.name())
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
