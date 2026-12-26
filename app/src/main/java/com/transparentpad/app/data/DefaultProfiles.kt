package com.transparentpad.app.data

import android.view.KeyEvent
import com.transparentpad.app.model.ButtonKind
import com.transparentpad.app.model.ButtonShape
import com.transparentpad.app.model.MouseAction
import com.transparentpad.app.model.OverlayButton
import com.transparentpad.app.model.OverlayProfile

object DefaultProfiles {
    private val CYAN = 0xFF22D3EE.toInt()
    private val EMERALD = 0xFF10B981.toInt()
    private val AMBER = 0xFFF59E0B.toInt()
    private val ROSE = 0xFFF43F5E.toInt()
    private val VIOLET = 0xFFA78BFA.toInt()
    private val WHITE = 0xFFE2E8F0.toInt()

    const val ID_GAMING = "preset_vnc_gaming"
    const val ID_DESKTOP = "preset_vnc_desktop"
    const val ID_COMPACT = "preset_compact"

    fun allBuiltIn(): List<OverlayProfile> = listOf(
        gamingProfile(),
        desktopProfile(),
        compactProfile()
    )

    fun byId(id: String): OverlayProfile? = allBuiltIn().firstOrNull { it.id == id }

    fun gamingProfile(): OverlayProfile = OverlayProfile(
        id = ID_GAMING,
        name = "VNC گیمینگ (WASD + موس)",
        builtIn = true,
        buttons = listOf(
            // WASD cluster (left side)
            OverlayButton(id = "g_w", label = "W", kind = ButtonKind.KEY, keyCode = KeyEvent.KEYCODE_W, xFraction = 0.14f, yFraction = 0.56f, widthDp = 56, heightDp = 56, shape = ButtonShape.ROUNDED_RECT, colorHex = CYAN),
            OverlayButton(id = "g_a", label = "A", kind = ButtonKind.KEY, keyCode = KeyEvent.KEYCODE_A, xFraction = 0.06f, yFraction = 0.72f, widthDp = 56, heightDp = 56, shape = ButtonShape.ROUNDED_RECT, colorHex = CYAN),
            OverlayButton(id = "g_s", label = "S", kind = ButtonKind.KEY, keyCode = KeyEvent.KEYCODE_S, xFraction = 0.14f, yFraction = 0.72f, widthDp = 56, heightDp = 56, shape = ButtonShape.ROUNDED_RECT, colorHex = CYAN),
            OverlayButton(id = "g_d", label = "D", kind = ButtonKind.KEY, keyCode = KeyEvent.KEYCODE_D, xFraction = 0.22f, yFraction = 0.72f, widthDp = 56, heightDp = 56, shape = ButtonShape.ROUNDED_RECT, colorHex = CYAN),

            // Left modifiers / utility
            OverlayButton(id = "g_shift", label = "SHIFT", kind = ButtonKind.KEY, keyCode = KeyEvent.KEYCODE_SHIFT_LEFT, xFraction = 0.07f, yFraction = 0.87f, widthDp = 68, heightDp = 44, shape = ButtonShape.ROUNDED_RECT, colorHex = AMBER, isToggle = true),
            OverlayButton(id = "g_ctrl", label = "CTRL", kind = ButtonKind.KEY, keyCode = KeyEvent.KEYCODE_CTRL_LEFT, xFraction = 0.18f, yFraction = 0.87f, widthDp = 64, heightDp = 44, shape = ButtonShape.ROUNDED_RECT, colorHex = AMBER, isToggle = true),
            OverlayButton(id = "g_esc", label = "ESC", kind = ButtonKind.KEY, keyCode = KeyEvent.KEYCODE_ESCAPE, xFraction = 0.07f, yFraction = 0.20f, widthDp = 52, heightDp = 38, shape = ButtonShape.ROUNDED_RECT, colorHex = ROSE),
            OverlayButton(id = "g_tab", label = "TAB", kind = ButtonKind.KEY, keyCode = KeyEvent.KEYCODE_TAB, xFraction = 0.16f, yFraction = 0.20f, widthDp = 52, heightDp = 38, shape = ButtonShape.ROUNDED_RECT, colorHex = WHITE),

            // Right action & mouse buttons
            OverlayButton(id = "g_e", label = "E", kind = ButtonKind.KEY, keyCode = KeyEvent.KEYCODE_E, xFraction = 0.82f, yFraction = 0.45f, widthDp = 50, heightDp = 50, shape = ButtonShape.CIRCLE, colorHex = VIOLET),
            OverlayButton(id = "g_space", label = "SPACE", kind = ButtonKind.KEY, keyCode = KeyEvent.KEYCODE_SPACE, xFraction = 0.88f, yFraction = 0.86f, widthDp = 96, heightDp = 46, shape = ButtonShape.ROUNDED_RECT, colorHex = CYAN),
            OverlayButton(id = "g_lmb", label = "LMB", kind = ButtonKind.MOUSE, mouseAction = MouseAction.LEFT_CLICK, xFraction = 0.80f, yFraction = 0.68f, widthDp = 62, heightDp = 54, shape = ButtonShape.ROUNDED_RECT, colorHex = EMERALD),
            OverlayButton(id = "g_rmb", label = "RMB", kind = ButtonKind.MOUSE, mouseAction = MouseAction.RIGHT_CLICK, xFraction = 0.91f, yFraction = 0.68f, widthDp = 62, heightDp = 54, shape = ButtonShape.ROUNDED_RECT, colorHex = EMERALD),
            OverlayButton(id = "g_scru", label = "▲", kind = ButtonKind.MOUSE, mouseAction = MouseAction.SCROLL_UP, xFraction = 0.93f, yFraction = 0.34f, widthDp = 46, heightDp = 42, shape = ButtonShape.CIRCLE, colorHex = EMERALD),
            OverlayButton(id = "g_scrd", label = "▼", kind = ButtonKind.MOUSE, mouseAction = MouseAction.SCROLL_DOWN, xFraction = 0.93f, yFraction = 0.49f, widthDp = 46, heightDp = 42, shape = ButtonShape.CIRCLE, colorHex = EMERALD),
            OverlayButton(id = "g_pad", label = "PAD", kind = ButtonKind.TOUCHPAD, xFraction = 0.72f, yFraction = 0.84f, widthDp = 76, heightDp = 58, shape = ButtonShape.ROUNDED_RECT, colorHex = EMERALD)
        )
    )

    fun desktopProfile(): OverlayProfile = OverlayProfile(
        id = ID_DESKTOP,
        name = "دسکتاپ / کنترل کامل VNC",
        builtIn = true,
        buttons = listOf(
            // Modifiers & shortcuts (left column)
            OverlayButton(id = "d_esc", label = "ESC", kind = ButtonKind.KEY, keyCode = KeyEvent.KEYCODE_ESCAPE, xFraction = 0.08f, yFraction = 0.24f, widthDp = 54, heightDp = 42, colorHex = ROSE),
            OverlayButton(id = "d_ctrl", label = "CTRL", kind = ButtonKind.KEY, keyCode = KeyEvent.KEYCODE_CTRL_LEFT, xFraction = 0.08f, yFraction = 0.38f, widthDp = 60, heightDp = 42, colorHex = AMBER, isToggle = true),
            OverlayButton(id = "d_alt", label = "ALT", kind = ButtonKind.KEY, keyCode = KeyEvent.KEYCODE_ALT_LEFT, xFraction = 0.08f, yFraction = 0.51f, widthDp = 60, heightDp = 42, colorHex = AMBER, isToggle = true),
            OverlayButton(id = "d_shift", label = "SHIFT", kind = ButtonKind.KEY, keyCode = KeyEvent.KEYCODE_SHIFT_LEFT, xFraction = 0.08f, yFraction = 0.64f, widthDp = 60, heightDp = 42, colorHex = AMBER, isToggle = true),
            OverlayButton(id = "d_tab", label = "TAB", kind = ButtonKind.KEY, keyCode = KeyEvent.KEYCODE_TAB, xFraction = 0.08f, yFraction = 0.77f, widthDp = 54, heightDp = 42, colorHex = WHITE),

            // Combos (top bar)
            OverlayButton(id = "d_copy", label = "Ctrl+C", kind = ButtonKind.COMBO, comboKeys = listOf(KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.KEYCODE_C), xFraction = 0.26f, yFraction = 0.22f, widthDp = 66, heightDp = 38, colorHex = VIOLET),
            OverlayButton(id = "d_paste", label = "Ctrl+V", kind = ButtonKind.COMBO, comboKeys = listOf(KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.KEYCODE_V), xFraction = 0.40f, yFraction = 0.22f, widthDp = 66, heightDp = 38, colorHex = VIOLET),
            OverlayButton(id = "d_alttab", label = "Alt+Tab", kind = ButtonKind.COMBO, comboKeys = listOf(KeyEvent.KEYCODE_ALT_LEFT, KeyEvent.KEYCODE_TAB), xFraction = 0.54f, yFraction = 0.22f, widthDp = 72, heightDp = 38, colorHex = VIOLET),
            OverlayButton(id = "d_del", label = "DEL", kind = ButtonKind.KEY, keyCode = KeyEvent.KEYCODE_FORWARD_DEL, xFraction = 0.68f, yFraction = 0.22f, widthDp = 54, heightDp = 38, colorHex = ROSE),

            // Arrows (bottom left-center)
            OverlayButton(id = "d_up", label = "↑", kind = ButtonKind.KEY, keyCode = KeyEvent.KEYCODE_DPAD_UP, xFraction = 0.28f, yFraction = 0.68f, widthDp = 48, heightDp = 48, colorHex = CYAN),
            OverlayButton(id = "d_left", label = "←", kind = ButtonKind.KEY, keyCode = KeyEvent.KEYCODE_DPAD_LEFT, xFraction = 0.20f, yFraction = 0.82f, widthDp = 48, heightDp = 48, colorHex = CYAN),
            OverlayButton(id = "d_down", label = "↓", kind = ButtonKind.KEY, keyCode = KeyEvent.KEYCODE_DPAD_DOWN, xFraction = 0.28f, yFraction = 0.82f, widthDp = 48, heightDp = 48, colorHex = CYAN),
            OverlayButton(id = "d_right", label = "→", kind = ButtonKind.KEY, keyCode = KeyEvent.KEYCODE_DPAD_RIGHT, xFraction = 0.36f, yFraction = 0.82f, widthDp = 48, heightDp = 48, colorHex = CYAN),

            // Enter / Backspace
            OverlayButton(id = "d_enter", label = "ENTER", kind = ButtonKind.KEY, keyCode = KeyEvent.KEYCODE_ENTER, xFraction = 0.56f, yFraction = 0.82f, widthDp = 72, heightDp = 44, colorHex = WHITE),
            OverlayButton(id = "d_bksp", label = "⌫", kind = ButtonKind.KEY, keyCode = KeyEvent.KEYCODE_DEL, xFraction = 0.56f, yFraction = 0.68f, widthDp = 58, heightDp = 44, colorHex = WHITE),

            // Mouse cluster (right side)
            OverlayButton(id = "d_lmb", label = "LMB", kind = ButtonKind.MOUSE, mouseAction = MouseAction.LEFT_CLICK, xFraction = 0.80f, yFraction = 0.62f, widthDp = 62, heightDp = 52, colorHex = EMERALD),
            OverlayButton(id = "d_rmb", label = "RMB", kind = ButtonKind.MOUSE, mouseAction = MouseAction.RIGHT_CLICK, xFraction = 0.91f, yFraction = 0.62f, widthDp = 62, heightDp = 52, colorHex = EMERALD),
            OverlayButton(id = "d_dbl", label = "2×", kind = ButtonKind.MOUSE, mouseAction = MouseAction.DOUBLE_CLICK, xFraction = 0.80f, yFraction = 0.44f, widthDp = 52, heightDp = 44, shape = ButtonShape.CIRCLE, colorHex = EMERALD),
            OverlayButton(id = "d_drag", label = "DRAG", kind = ButtonKind.MOUSE, mouseAction = MouseAction.DRAG_LOCK, xFraction = 0.91f, yFraction = 0.44f, widthDp = 58, heightDp = 44, colorHex = AMBER, isToggle = true),
            OverlayButton(id = "d_scru", label = "▲", kind = ButtonKind.MOUSE, mouseAction = MouseAction.SCROLL_UP, xFraction = 0.92f, yFraction = 0.25f, widthDp = 46, heightDp = 42, shape = ButtonShape.CIRCLE, colorHex = EMERALD),
            OverlayButton(id = "d_scrd", label = "▼", kind = ButtonKind.MOUSE, mouseAction = MouseAction.SCROLL_DOWN, xFraction = 0.82f, yFraction = 0.25f, widthDp = 46, heightDp = 42, shape = ButtonShape.CIRCLE, colorHex = EMERALD),
            OverlayButton(id = "d_pad", label = "PAD", kind = ButtonKind.TOUCHPAD, xFraction = 0.85f, yFraction = 0.82f, widthDp = 86, heightDp = 58, colorHex = EMERALD)
        )
    )

    fun compactProfile(): OverlayProfile = OverlayProfile(
        id = ID_COMPACT,
        name = "فشرده (جهت‌ها + کلیک)",
        builtIn = true,
        buttons = listOf(
            OverlayButton(id = "c_w", label = "W", kind = ButtonKind.KEY, keyCode = KeyEvent.KEYCODE_W, xFraction = 0.14f, yFraction = 0.66f, widthDp = 52, heightDp = 52, colorHex = CYAN),
            OverlayButton(id = "c_a", label = "A", kind = ButtonKind.KEY, keyCode = KeyEvent.KEYCODE_A, xFraction = 0.06f, yFraction = 0.80f, widthDp = 52, heightDp = 52, colorHex = CYAN),
            OverlayButton(id = "c_s", label = "S", kind = ButtonKind.KEY, keyCode = KeyEvent.KEYCODE_S, xFraction = 0.14f, yFraction = 0.80f, widthDp = 52, heightDp = 52, colorHex = CYAN),
            OverlayButton(id = "c_d", label = "D", kind = ButtonKind.KEY, keyCode = KeyEvent.KEYCODE_D, xFraction = 0.22f, yFraction = 0.80f, widthDp = 52, heightDp = 52, colorHex = CYAN),
            OverlayButton(id = "c_lmb", label = "LMB", kind = ButtonKind.MOUSE, mouseAction = MouseAction.LEFT_CLICK, xFraction = 0.80f, yFraction = 0.78f, widthDp = 62, heightDp = 50, colorHex = EMERALD),
            OverlayButton(id = "c_rmb", label = "RMB", kind = ButtonKind.MOUSE, mouseAction = MouseAction.RIGHT_CLICK, xFraction = 0.92f, yFraction = 0.78f, widthDp = 62, heightDp = 50, colorHex = EMERALD)
        )
    )
}
