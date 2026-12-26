package com.transparentpad.app.model

import org.json.JSONObject

enum class RightClickMode(val labelFa: String) {
    TWO_FINGER_TAP("دو انگشتی (پیشنهادی برای RealVNC)"),
    LONG_PRESS("نگه داشتن طولانی (bVNC / RDP)"),
    THREE_FINGER_TAP("سه‌انگشتی")
}

data class AppSettings(
    /** Global button transparency: 10 (very transparent) .. 95 (nearly solid) */
    val globalOpacityPercent: Int = 45,
    /** Global button scale multiplier: 70% .. 140% */
    val buttonScalePercent: Int = 100,
    /** Enable repeating ACTION_DOWN while holding a key */
    val keyRepeatEnabled: Boolean = true,
    /** Delay before repeat starts (ms) */
    val repeatDelayMs: Int = 320,
    /** Interval between repeated ACTION_DOWN events (ms) */
    val repeatIntervalMs: Int = 55,
    /** Gesture mode used when pressing Right Click button */
    val rightClickMode: RightClickMode = RightClickMode.TWO_FINGER_TAP,
    /** Scroll distance per click (dp) */
    val scrollDistanceDp: Int = 140,
    /** Show draggable virtual crosshair on screen for mouse clicks */
    val showCrosshair: Boolean = true,
    /** Crosshair initial / saved fractional position */
    val crosshairXFraction: Float = 0.5f,
    val crosshairYFraction: Float = 0.5f,
    /** Touchpad cursor sensitivity (0.8 .. 3.0) */
    val touchpadSensitivity: Float = 1.6f,
    /** Haptic vibration feedback when pressing buttons */
    val hapticEnabled: Boolean = true,
    /** Auto-hide keyboard keys when a physical keyboard is detected */
    val autoHideOnPhysicalKeyboard: Boolean = true,
    /** Auto-hide mouse buttons when a physical mouse is detected */
    val autoHideOnPhysicalMouse: Boolean = true,
    /** Snap dragged buttons to a subtle grid in Edit Mode */
    val snapToGrid: Boolean = true,
    /** Show compact text labels inside buttons */
    val keepScreenAwake: Boolean = false
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("globalOpacityPercent", globalOpacityPercent)
        put("buttonScalePercent", buttonScalePercent)
        put("keyRepeatEnabled", keyRepeatEnabled)
        put("repeatDelayMs", repeatDelayMs)
        put("repeatIntervalMs", repeatIntervalMs)
        put("rightClickMode", rightClickMode.name)
        put("scrollDistanceDp", scrollDistanceDp)
        put("showCrosshair", showCrosshair)
        put("crosshairXFraction", crosshairXFraction.toDouble())
        put("crosshairYFraction", crosshairYFraction.toDouble())
        put("touchpadSensitivity", touchpadSensitivity.toDouble())
        put("hapticEnabled", hapticEnabled)
        put("autoHideOnPhysicalKeyboard", autoHideOnPhysicalKeyboard)
        put("autoHideOnPhysicalMouse", autoHideOnPhysicalMouse)
        put("snapToGrid", snapToGrid)
        put("keepScreenAwake", keepScreenAwake)
    }

    companion object {
        fun fromJson(obj: JSONObject): AppSettings {
            val mode = runCatching {
                RightClickMode.valueOf(obj.optString("rightClickMode", RightClickMode.TWO_FINGER_TAP.name))
            }.getOrDefault(RightClickMode.TWO_FINGER_TAP)
            return AppSettings(
                globalOpacityPercent = obj.optInt("globalOpacityPercent", 45).coerceIn(10, 95),
                buttonScalePercent = obj.optInt("buttonScalePercent", 100).coerceIn(65, 150),
                keyRepeatEnabled = obj.optBoolean("keyRepeatEnabled", true),
                repeatDelayMs = obj.optInt("repeatDelayMs", 320).coerceIn(100, 1000),
                repeatIntervalMs = obj.optInt("repeatIntervalMs", 55).coerceIn(20, 300),
                rightClickMode = mode,
                scrollDistanceDp = obj.optInt("scrollDistanceDp", 140).coerceIn(40, 400),
                showCrosshair = obj.optBoolean("showCrosshair", true),
                crosshairXFraction = obj.optDouble("crosshairXFraction", 0.5).toFloat().coerceIn(0.02f, 0.98f),
                crosshairYFraction = obj.optDouble("crosshairYFraction", 0.5).toFloat().coerceIn(0.02f, 0.98f),
                touchpadSensitivity = obj.optDouble("touchpadSensitivity", 1.6).toFloat().coerceIn(0.6f, 4.0f),
                hapticEnabled = obj.optBoolean("hapticEnabled", true),
                autoHideOnPhysicalKeyboard = obj.optBoolean("autoHideOnPhysicalKeyboard", true),
                autoHideOnPhysicalMouse = obj.optBoolean("autoHideOnPhysicalMouse", true),
                snapToGrid = obj.optBoolean("snapToGrid", true),
                keepScreenAwake = obj.optBoolean("keepScreenAwake", false)
            )
        }
    }
}
