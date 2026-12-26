package com.transparentpad.app.model

import android.view.KeyEvent

data class KeyEntry(val keyCode: Int, val label: String, val category: String)

data class ComboPreset(val label: String, val keys: List<Int>, val description: String)

object KeyCatalog {
    val modifierKeyCodes = setOf(
        KeyEvent.KEYCODE_SHIFT_LEFT,
        KeyEvent.KEYCODE_SHIFT_RIGHT,
        KeyEvent.KEYCODE_CTRL_LEFT,
        KeyEvent.KEYCODE_CTRL_RIGHT,
        KeyEvent.KEYCODE_ALT_LEFT,
        KeyEvent.KEYCODE_ALT_RIGHT,
        KeyEvent.KEYCODE_META_LEFT,
        KeyEvent.KEYCODE_META_RIGHT
    )

    val allKeys: List<KeyEntry> = buildList {
        // Movement & common gaming keys first
        add(KeyEntry(KeyEvent.KEYCODE_W, "W", "اصلی"))
        add(KeyEntry(KeyEvent.KEYCODE_A, "A", "اصلی"))
        add(KeyEntry(KeyEvent.KEYCODE_S, "S", "اصلی"))
        add(KeyEntry(KeyEvent.KEYCODE_D, "D", "اصلی"))
        add(KeyEntry(KeyEvent.KEYCODE_SPACE, "SPACE", "اصلی"))
        add(KeyEntry(KeyEvent.KEYCODE_SHIFT_LEFT, "SHIFT", "کنترلی"))
        add(KeyEntry(KeyEvent.KEYCODE_CTRL_LEFT, "CTRL", "کنترلی"))
        add(KeyEntry(KeyEvent.KEYCODE_ALT_LEFT, "ALT", "کنترلی"))
        add(KeyEntry(KeyEvent.KEYCODE_META_LEFT, "WIN", "کنترلی"))
        add(KeyEntry(KeyEvent.KEYCODE_ESCAPE, "ESC", "کنترلی"))
        add(KeyEntry(KeyEvent.KEYCODE_TAB, "TAB", "کنترلی"))
        add(KeyEntry(KeyEvent.KEYCODE_ENTER, "ENTER", "کنترلی"))
        add(KeyEntry(KeyEvent.KEYCODE_DEL, "BKSP", "کنترلی"))
        add(KeyEntry(KeyEvent.KEYCODE_FORWARD_DEL, "DEL", "کنترلی"))
        add(KeyEntry(KeyEvent.KEYCODE_CAPS_LOCK, "CAPS", "کنترلی"))

        // Arrows
        add(KeyEntry(KeyEvent.KEYCODE_DPAD_UP, "↑", "جهت"))
        add(KeyEntry(KeyEvent.KEYCODE_DPAD_DOWN, "↓", "جهت"))
        add(KeyEntry(KeyEvent.KEYCODE_DPAD_LEFT, "←", "جهت"))
        add(KeyEntry(KeyEvent.KEYCODE_DPAD_RIGHT, "→", "جهت"))
        add(KeyEntry(KeyEvent.KEYCODE_MOVE_HOME, "HOME", "جهت"))
        add(KeyEntry(KeyEvent.KEYCODE_MOVE_END, "END", "جهت"))
        add(KeyEntry(KeyEvent.KEYCODE_PAGE_UP, "PgUp", "جهت"))
        add(KeyEntry(KeyEvent.KEYCODE_PAGE_DOWN, "PgDn", "جهت"))
        add(KeyEntry(KeyEvent.KEYCODE_INSERT, "INS", "جهت"))

        // Letters A-Z (excluding duplicates of WASD? keep all alphabetically for easy picking)
        for (c in 'A'..'Z') {
            val code = KeyEvent.KEYCODE_A + (c - 'A')
            if (code !in setOf(KeyEvent.KEYCODE_W, KeyEvent.KEYCODE_A, KeyEvent.KEYCODE_S, KeyEvent.KEYCODE_D)) {
                add(KeyEntry(code, c.toString(), "حروف"))
            }
        }

        // Numbers 0-9
        for (d in 0..9) {
            add(KeyEntry(KeyEvent.KEYCODE_0 + d, d.toString(), "اعداد"))
        }

        // Function keys F1-F12
        for (f in 1..12) {
            add(KeyEntry(KeyEvent.KEYCODE_F1 + (f - 1), "F$f", "F کلیدهای"))
        }

        // Symbols
        add(KeyEntry(KeyEvent.KEYCODE_MINUS, "-", "نماد"))
        add(KeyEntry(KeyEvent.KEYCODE_EQUALS, "=", "نماد"))
        add(KeyEntry(KeyEvent.KEYCODE_LEFT_BRACKET, "[", "نماد"))
        add(KeyEntry(KeyEvent.KEYCODE_RIGHT_BRACKET, "]", "نماد"))
        add(KeyEntry(KeyEvent.KEYCODE_BACKSLASH, "\\", "نماد"))
        add(KeyEntry(KeyEvent.KEYCODE_SEMICOLON, ";", "نماد"))
        add(KeyEntry(KeyEvent.KEYCODE_APOSTROPHE, "'", "نماد"))
        add(KeyEntry(KeyEvent.KEYCODE_COMMA, ",", "نماد"))
        add(KeyEntry(KeyEvent.KEYCODE_PERIOD, ".", "نماد"))
        add(KeyEntry(KeyEvent.KEYCODE_SLASH, "/", "نماد"))
        add(KeyEntry(KeyEvent.KEYCODE_GRAVE, "`", "نماد"))
    }

    val comboPresets: List<ComboPreset> = listOf(
        ComboPreset("Ctrl+C", listOf(KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.KEYCODE_C), "کپی"),
        ComboPreset("Ctrl+V", listOf(KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.KEYCODE_V), "جایگذاری"),
        ComboPreset("Ctrl+X", listOf(KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.KEYCODE_X), "برش"),
        ComboPreset("Ctrl+Z", listOf(KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.KEYCODE_Z), "بازگشت"),
        ComboPreset("Ctrl+A", listOf(KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.KEYCODE_A), "انتخاب همه"),
        ComboPreset("Ctrl+S", listOf(KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.KEYCODE_S), "ذخیره"),
        ComboPreset("Alt+Tab", listOf(KeyEvent.KEYCODE_ALT_LEFT, KeyEvent.KEYCODE_TAB), "جابجایی پنجره"),
        ComboPreset("Alt+F4", listOf(KeyEvent.KEYCODE_ALT_LEFT, KeyEvent.KEYCODE_F4), "بستن پنجره"),
        ComboPreset("Ctrl+Alt+Del", listOf(KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.KEYCODE_ALT_LEFT, KeyEvent.KEYCODE_FORWARD_DEL), "تسک منیجر"),
        ComboPreset("Ctrl+Shift+Esc", listOf(KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_ESCAPE), "تسک منیجر مستقیم"),
        ComboPreset("Win+D", listOf(KeyEvent.KEYCODE_META_LEFT, KeyEvent.KEYCODE_D), "دسکتاپ"),
        ComboPreset("Shift+W", listOf(KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_W), "دویدن جلو")
    )

    val colorPalette: List<Pair<String, Int>> = listOf(
        "فیروزه‌ای" to 0xFF22D3EE.toInt(),
        "زمردی" to 0xFF10B981.toInt(),
        "کهربایی" to 0xFFF59E0B.toInt(),
        "قرمز" to 0xFFF43F5E.toInt(),
        "بنفش" to 0xFFA78BFA.toInt(),
        "سفید" to 0xFFE2E8F0.toInt(),
        "آبی" to 0xFF3B82F6.toInt()
    )

    fun labelForKeyCode(keyCode: Int): String {
        allKeys.firstOrNull { it.keyCode == keyCode }?.let { return it.label }
        return KeyEvent.keyCodeToString(keyCode).removePrefix("KEYCODE_")
    }

    fun metaFlagForKeyCode(keyCode: Int): Int = when (keyCode) {
        KeyEvent.KEYCODE_SHIFT_LEFT -> KeyEvent.META_SHIFT_ON or KeyEvent.META_SHIFT_LEFT_ON
        KeyEvent.KEYCODE_SHIFT_RIGHT -> KeyEvent.META_SHIFT_ON or KeyEvent.META_SHIFT_RIGHT_ON
        KeyEvent.KEYCODE_CTRL_LEFT -> KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_LEFT_ON
        KeyEvent.KEYCODE_CTRL_RIGHT -> KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_RIGHT_ON
        KeyEvent.KEYCODE_ALT_LEFT -> KeyEvent.META_ALT_ON or KeyEvent.META_ALT_LEFT_ON
        KeyEvent.KEYCODE_ALT_RIGHT -> KeyEvent.META_ALT_ON or KeyEvent.META_ALT_RIGHT_ON
        KeyEvent.KEYCODE_META_LEFT -> KeyEvent.META_META_ON or KeyEvent.META_META_LEFT_ON
        KeyEvent.KEYCODE_META_RIGHT -> KeyEvent.META_META_ON or KeyEvent.META_META_RIGHT_ON
        else -> 0
    }
}
