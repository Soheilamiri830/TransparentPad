package com.transparentpad.app.service

import android.inputmethodservice.InputMethodService
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyCharacterMap
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import com.transparentpad.app.bridge.InputBridge
import com.transparentpad.app.model.KeyCatalog
import java.util.concurrent.ConcurrentHashMap

/**
 * Companion InputMethodService that stays transparent / 0-height so it never covers
 * VNC Viewer or remote desktop apps, while delivering real ACTION_DOWN / repeat / ACTION_UP
 * KeyEvents (with active Shift/Ctrl/Alt/Meta modifiers) directly to the focused app.
 */
class VncKeyboardImeService : InputMethodService() {

    private val handler = Handler(Looper.getMainLooper())
    private val heldKeys = ConcurrentHashMap<Int, Long>() // keyCode -> downTime
    private val repeatRunnables = ConcurrentHashMap<Int, Runnable>()

    override fun onCreate() {
        super.onCreate()
        InputBridge.registerIme(this)
    }

    override fun onDestroy() {
        releaseAllHeldKeys()
        InputBridge.unregisterIme(this)
        super.onDestroy()
    }

    override fun onCreateInputView(): View {
        // Zero-height transparent view so the underlying app stays 100% visible
        return View(this).apply {
            alpha = 0f
            layoutParams = android.view.ViewGroup.LayoutParams(0, 0)
        }
    }

    override fun onEvaluateFullscreenMode(): Boolean = false

    override fun onEvaluateInputViewShown(): Boolean {
        // Never reserve bottom screen space; our transparent floating overlay handles input.
        return false
    }

    override fun onComputeInsets(outInsets: Insets) {
        super.onComputeInsets(outInsets)
        outInsets.touchableInsets = Insets.TOUCHABLE_INSETS_REGION
        outInsets.touchableRegion.setEmpty()
        outInsets.contentTopInsets = outInsets.visibleTopInsets
    }

    override fun onStartInput(attribute: EditorInfo?, restarting: Boolean) {
        super.onStartInput(attribute, restarting)
        InputBridge.isImeConnected = (currentInputConnection != null)
        if (currentInputConnection != null) {
            InputBridge.reportEvent("IME", "متصل شد (${attribute?.packageName ?: "نامشخص"})")
        }
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        InputBridge.isImeConnected = (currentInputConnection != null)
    }

    override fun onFinishInput() {
        releaseAllHeldKeys()
        InputBridge.isImeConnected = false
        super.onFinishInput()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (event.deviceId != KeyCharacterMap.VIRTUAL_KEYBOARD) {
            InputBridge.forwardKeyEventIfConnected(event)
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        if (event.deviceId != KeyCharacterMap.VIRTUAL_KEYBOARD) {
            InputBridge.forwardKeyEventIfConnected(event)
        }
        return super.onKeyUp(keyCode, event)
    }

    private fun currentMetaState(): Int {
        var meta = 0
        for (code in heldKeys.keys) {
            meta = meta or KeyCatalog.metaFlagForKeyCode(code)
        }
        return meta
    }

    private fun buildKeyEvent(
        downTime: Long,
        eventTime: Long,
        action: Int,
        keyCode: Int,
        repeatCount: Int,
        metaState: Int
    ): KeyEvent {
        return KeyEvent(
            downTime,
            eventTime,
            action,
            keyCode,
            repeatCount,
            metaState,
            KeyCharacterMap.VIRTUAL_KEYBOARD,
            0,
            KeyEvent.FLAG_SOFT_KEYBOARD or KeyEvent.FLAG_KEEP_TOUCH_MODE
        )
    }

    fun sendVirtualKeyDown(
        keyCode: Int,
        repeatEnabled: Boolean,
        repeatDelayMs: Int,
        repeatIntervalMs: Int
    ): Boolean {
        val ic: InputConnection = currentInputConnection ?: return false
        val now = SystemClock.uptimeMillis()

        // Cancel any stale repeat for this key
        repeatRunnables.remove(keyCode)?.let { handler.removeCallbacks(it) }

        heldKeys[keyCode] = now
        val meta = currentMetaState()
        val downEvent = buildKeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0, meta)
        val ok = ic.sendKeyEvent(downEvent)
        InputBridge.reportEvent(
            "کیبورد شفاف",
            "${KeyCatalog.labelForKeyCode(keyCode)} DOWN${if (meta != 0) " (meta=$meta)" else ""}"
        )

        // Start key repeat for non-modifier keys when enabled
        if (repeatEnabled && keyCode !in KeyCatalog.modifierKeyCodes) {
            var repeatCount = 0
            val runnable = object : Runnable {
                override fun run() {
                    val activeDownTime = heldKeys[keyCode] ?: return
                    val activeIc = currentInputConnection ?: run {
                        releaseAllHeldKeys()
                        return
                    }
                    repeatCount++
                    val rNow = SystemClock.uptimeMillis()
                    val rEvent = buildKeyEvent(
                        activeDownTime,
                        rNow,
                        KeyEvent.ACTION_DOWN,
                        keyCode,
                        repeatCount,
                        currentMetaState()
                    )
                    activeIc.sendKeyEvent(rEvent)
                    handler.postDelayed(this, repeatIntervalMs.toLong())
                }
            }
            repeatRunnables[keyCode] = runnable
            handler.postDelayed(runnable, repeatDelayMs.toLong())
        }
        return ok
    }

    fun sendVirtualKeyUp(keyCode: Int): Boolean {
        repeatRunnables.remove(keyCode)?.let { handler.removeCallbacks(it) }
        val downTime = heldKeys.remove(keyCode) ?: SystemClock.uptimeMillis()
        val ic = currentInputConnection ?: return false
        val now = SystemClock.uptimeMillis()
        val upEvent = buildKeyEvent(downTime, now, KeyEvent.ACTION_UP, keyCode, 0, currentMetaState())
        val ok = ic.sendKeyEvent(upEvent)
        InputBridge.reportEvent("کیبورد شفاف", "${KeyCatalog.labelForKeyCode(keyCode)} UP")
        return ok
    }

    fun sendVirtualCombo(keys: List<Int>): Boolean {
        if (keys.isEmpty()) return false
        val ic = currentInputConnection ?: return false
        val downTime = SystemClock.uptimeMillis()
        var meta = currentMetaState()

        val modifiers = keys.filter { it in KeyCatalog.modifierKeyCodes }
        val mains = keys.filter { it !in KeyCatalog.modifierKeyCodes }

        // Press modifiers down first
        for (mod in modifiers) {
            meta = meta or KeyCatalog.metaFlagForKeyCode(mod)
            ic.sendKeyEvent(buildKeyEvent(downTime, SystemClock.uptimeMillis(), KeyEvent.ACTION_DOWN, mod, 0, meta))
        }

        // Press and release main keys after a tiny delay so remote VNC clients register the chord
        handler.postDelayed({
            val activeIc = currentInputConnection ?: return@postDelayed
            for (main in mains) {
                activeIc.sendKeyEvent(buildKeyEvent(downTime, SystemClock.uptimeMillis(), KeyEvent.ACTION_DOWN, main, 0, meta))
            }
            handler.postDelayed({
                val releaseIc = currentInputConnection ?: return@postDelayed
                for (main in mains.reversed()) {
                    releaseIc.sendKeyEvent(buildKeyEvent(downTime, SystemClock.uptimeMillis(), KeyEvent.ACTION_UP, main, 0, meta))
                }
                var relMeta = meta
                for (mod in modifiers.reversed()) {
                    relMeta = relMeta and KeyCatalog.metaFlagForKeyCode(mod).inv()
                    releaseIc.sendKeyEvent(buildKeyEvent(downTime, SystemClock.uptimeMillis(), KeyEvent.ACTION_UP, mod, 0, relMeta))
                }
            }, 45L)
        }, 20L)

        val comboLabel = keys.joinToString("+") { KeyCatalog.labelForKeyCode(it) }
        InputBridge.reportEvent("ترکیب کلید", comboLabel)
        return true
    }

    fun releaseAllHeldKeys() {
        val codes = heldKeys.keys.toList()
        repeatRunnables.values.forEach { handler.removeCallbacks(it) }
        repeatRunnables.clear()
        val ic = currentInputConnection
        val now = SystemClock.uptimeMillis()
        for (code in codes) {
            val downTime = heldKeys.remove(code) ?: now
            ic?.sendKeyEvent(buildKeyEvent(downTime, now, KeyEvent.ACTION_UP, code, 0, 0))
        }
    }
}
