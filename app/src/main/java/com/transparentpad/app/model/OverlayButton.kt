package com.transparentpad.app.model

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class ButtonKind {
    KEY,
    COMBO,
    MOUSE,
    TOUCHPAD
}

enum class ButtonShape {
    ROUNDED_RECT,
    CIRCLE,
    SQUARE
}

enum class MouseAction(val labelFa: String, val shortLabel: String) {
    LEFT_CLICK("کلیک چپ", "LMB"),
    RIGHT_CLICK("کلیک راست", "RMB"),
    MIDDLE_CLICK("کلیک وسط", "MMB"),
    DOUBLE_CLICK("دبل‌کلیک", "2×"),
    DRAG_LOCK("درگ / نگه داشتن کلیک چپ", "DRAG"),
    SCROLL_UP("اسکرول بالا", "▲"),
    SCROLL_DOWN("اسکرول پایین", "▼"),
    SCROLL_LEFT("اسکرول چپ", "◀"),
    SCROLL_RIGHT("اسکرول راست", "▶")
}

data class OverlayButton(
    val id: String = UUID.randomUUID().toString(),
    val label: String,
    val kind: ButtonKind,
    val keyCode: Int = 0,
    val comboKeys: List<Int> = emptyList(),
    val mouseAction: MouseAction = MouseAction.LEFT_CLICK,
    /** Horizontal center position as fraction of screen width (0f..1f) */
    val xFraction: Float = 0.5f,
    /** Vertical center position as fraction of screen height (0f..1f) */
    val yFraction: Float = 0.5f,
    val widthDp: Int = 58,
    val heightDp: Int = 58,
    val shape: ButtonShape = ButtonShape.ROUNDED_RECT,
    /** Accent color as ARGB int (e.g. 0xFF22D3EE) */
    val colorHex: Int = 0xFF22D3EE.toInt(),
    /** Optional per-button opacity override (0 = follow global setting, 10..100 = explicit %) */
    val opacityPercent: Int = 0,
    /** If true, tapping toggles key held state on/off instead of hold-while-touched */
    val isToggle: Boolean = false
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("label", label)
        put("kind", kind.name)
        put("keyCode", keyCode)
        put("comboKeys", JSONArray().apply { comboKeys.forEach { put(it) } })
        put("mouseAction", mouseAction.name)
        put("xFraction", xFraction.toDouble())
        put("yFraction", yFraction.toDouble())
        put("widthDp", widthDp)
        put("heightDp", heightDp)
        put("shape", shape.name)
        put("colorHex", colorHex)
        put("opacityPercent", opacityPercent)
        put("isToggle", isToggle)
    }

    companion object {
        fun fromJson(obj: JSONObject): OverlayButton {
            val comboArr = obj.optJSONArray("comboKeys") ?: JSONArray()
            val combo = mutableListOf<Int>()
            for (i in 0 until comboArr.length()) {
                combo.add(comboArr.optInt(i))
            }
            val kind = runCatching { ButtonKind.valueOf(obj.optString("kind", "KEY")) }
                .getOrDefault(ButtonKind.KEY)
            val shape = runCatching { ButtonShape.valueOf(obj.optString("shape", "ROUNDED_RECT")) }
                .getOrDefault(ButtonShape.ROUNDED_RECT)
            val mouseAction = runCatching {
                MouseAction.valueOf(obj.optString("mouseAction", "LEFT_CLICK"))
            }.getOrDefault(MouseAction.LEFT_CLICK)
            return OverlayButton(
                id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                label = obj.optString("label", "?"),
                kind = kind,
                keyCode = obj.optInt("keyCode", 0),
                comboKeys = combo,
                mouseAction = mouseAction,
                xFraction = obj.optDouble("xFraction", 0.5).toFloat().coerceIn(0.02f, 0.98f),
                yFraction = obj.optDouble("yFraction", 0.5).toFloat().coerceIn(0.02f, 0.98f),
                widthDp = obj.optInt("widthDp", 58).coerceIn(32, 220),
                heightDp = obj.optInt("heightDp", 58).coerceIn(32, 220),
                shape = shape,
                colorHex = obj.optInt("colorHex", 0xFF22D3EE.toInt()),
                opacityPercent = obj.optInt("opacityPercent", 0).coerceIn(0, 100),
                isToggle = obj.optBoolean("isToggle", false)
            )
        }
    }
}
