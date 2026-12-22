package com.manh.panelsassistive

import android.content.Context
import android.graphics.Color

/** Action icons now use the Lucide outline icon library instead of hand-drawn legacy glyphs. */
class ActionGlyphView(
    context: Context,
    action: String,
    color: Int = Color.WHITE
) : LucideGlyphView(context, iconFor(action), color) {
    companion object {
        /** Mirrors the icons used by the matching rows in the settings screens. */
        fun iconFor(action: String): String = when (action.substringBefore(':')) {
            ActionDispatcher.NONE -> "ban"
            ActionDispatcher.FLASHLIGHT -> "flashlight"
            ActionDispatcher.BACKGROUND_RECORDING -> "audio-lines"
            ActionDispatcher.SCREENSHOT -> "camera"
            ActionDispatcher.SCREEN_RECORDING -> "video"
            ActionDispatcher.WIDGET_POPUP -> "square-stack"
            ActionDispatcher.EXPANSION_PANEL -> "sliders-horizontal"
            ActionDispatcher.RADIAL_MENU -> "orbit"
            ActionDispatcher.BRIGHTNESS_SLIDER -> "sun"
            ActionDispatcher.MEDIA_VOLUME -> "volume-2"
            ActionDispatcher.RINGER_PRESET -> "bell"
            // Empty ring-menu slot in edit mode.
            "__empty_slot__" -> "plus"
            ActionDispatcher.AUTO_ROTATION -> "smartphone"
            ActionDispatcher.KEEP_SCREEN_ON -> "coffee"
            ActionDispatcher.ROTATION_360 -> when (ActionDispatcher.rotationMode(action)) {
                RotationController.MODE_LANDSCAPE -> "rotate-cw"
                RotationController.MODE_PORTRAIT -> "square"
                RotationController.MODE_REVERSE_LANDSCAPE -> "rotate-ccw"
                RotationController.MODE_REVERSE_PORTRAIT -> "rotate-ccw-square"
                else -> "refresh-cw"
            }
            ActionDispatcher.CIRCLE_SEARCH -> "scan-search"
            ActionDispatcher.NOTIFICATION_PANEL -> "bell"
            ActionDispatcher.NAV_BACK -> "arrow-left"
            ActionDispatcher.NAV_HOME -> "house"
            ActionDispatcher.NAV_RECENTS -> "square-library"
            ActionDispatcher.NAV_GROUP -> "layers"
            ActionDispatcher.CALL_ASSISTANT -> "mic"
            ActionDispatcher.TOGGLE_FLOAT_BALL -> "circle-dot"
            ActionDispatcher.TOGGLE_SIDEBAR -> "panel-right"
            ActionDispatcher.HIDE_FLOAT_BALL -> "eye-off"
            ActionDispatcher.ACCESSIBILITY_SETTINGS -> "accessibility"
            ActionDispatcher.PAUSE_ACCESSIBILITY -> "accessibility"
            ActionDispatcher.OPEN_APP -> "settings-2"
            ActionDispatcher.ADVANCED_SHORTCUTS -> "sliders-horizontal"
            ActionDispatcher.ADVANCED_HIDDEN_SETTINGS -> "sliders-horizontal"
            ActionDispatcher.ADVANCED_BATTERY_SAVER -> "battery-charging"
            ActionDispatcher.ADVANCED_DEVELOPER_OPTIONS -> "code"
            ActionDispatcher.ADVANCED_APP_INFO -> "info"
            ActionDispatcher.ADVANCED_ACCESSIBILITY -> "accessibility"
            ActionDispatcher.OPEN_SELECTED_APP -> "external-link"
            ActionDispatcher.OPEN_SELECTED_SHORTCUT -> "arrow-up-right"
            else -> "circle-help"
        }
    }
}
