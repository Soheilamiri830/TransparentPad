package com.transparentpad.app.bridge

import android.view.KeyEvent
import com.transparentpad.app.model.MouseAction
import com.transparentpad.app.model.RightClickMode
import com.transparentpad.app.service.MouseAccessibilityService
import com.transparentpad.app.service.VncKeyboardImeService
import java.lang.ref.WeakReference
import java.util.concurrent.CopyOnWriteArraySet

data class InputDeviceStatus(
    val hasPhysicalKeyboard: Boolean = false,
    val keyboardNames: List<String> = emptyList(),
    val hasPhysicalMouse: Boolean = false,
    val mouseNames: List<String> = emptyList(),
    val hasGamepad: Boolean = false,
    val gamepadNames: List<String> = emptyList()
)

data class LiveInputEvent(
    val timestampMs: Long = System.currentTimeMillis(),
    val source: String,
    val detail: String
)

/**
 * In-process singleton hub connecting OverlayService, VncKeyboardImeService,
 * MouseAccessibilityService, DeviceMonitor, and UI activities.
 */
object InputBridge {
    private var imeRef: WeakReference<VncKeyboardImeService>? = null
    private var accessibilityRef: WeakReference<MouseAccessibilityService>? = null

    @Volatile
    var isOverlayRunning: Boolean = false
        set(value) {
            field = value
            notifyStateChanged()
        }

    @Volatile
    var isImeConnected: Boolean = false
        set(value) {
            field = value
            notifyStateChanged()
        }

    @Volatile
    var isAccessibilityConnected: Boolean = false
        set(value) {
            field = value
            notifyStateChanged()
        }

    @Volatile
    var foregroundPackage: String? = null
        set(value) {
            if (field != value) {
                field = value
                notifyStateChanged()
            }
        }

    @Volatile
    var deviceStatus: InputDeviceStatus = InputDeviceStatus()
        private set

    interface StateListener {
        fun onBridgeStateChanged()
        fun onLiveEvent(event: LiveInputEvent) {}
    }

    private val listeners = CopyOnWriteArraySet<StateListener>()

    fun addListener(listener: StateListener) {
        listeners.add(listener)
    }

    fun removeListener(listener: StateListener) {
        listeners.remove(listener)
    }

    fun registerIme(service: VncKeyboardImeService) {
        imeRef = WeakReference(service)
        notifyStateChanged()
    }

    fun unregisterIme(service: VncKeyboardImeService) {
        if (imeRef?.get() === service) {
            imeRef = null
            isImeConnected = false
            notifyStateChanged()
        }
    }

    fun registerAccessibility(service: MouseAccessibilityService) {
        accessibilityRef = WeakReference(service)
        isAccessibilityConnected = true
        notifyStateChanged()
    }

    fun unregisterAccessibility(service: MouseAccessibilityService) {
        if (accessibilityRef?.get() === service) {
            accessibilityRef = null
            isAccessibilityConnected = false
            notifyStateChanged()
        }
    }

    fun updateDeviceStatus(status: InputDeviceStatus) {
        if (deviceStatus != status) {
            deviceStatus = status
            notifyStateChanged()
        }
    }

    fun reportEvent(source: String, detail: String) {
        val evt = LiveInputEvent(source = source, detail = detail)
        listeners.forEach { it.onLiveEvent(evt) }
    }

    private fun notifyStateChanged() {
        listeners.forEach { it.onBridgeStateChanged() }
    }

    // ---- Keyboard Dispatch (via IME InputConnection) ----

    fun isImeServiceAlive(): Boolean = imeRef?.get() != null

    fun keyDown(keyCode: Int, repeatEnabled: Boolean, repeatDelayMs: Int, repeatIntervalMs: Int): Boolean {
        val ime = imeRef?.get() ?: return false
        return ime.sendVirtualKeyDown(keyCode, repeatEnabled, repeatDelayMs, repeatIntervalMs)
    }

    fun keyUp(keyCode: Int): Boolean {
        val ime = imeRef?.get() ?: return false
        return ime.sendVirtualKeyUp(keyCode)
    }

    fun sendCombo(keys: List<Int>): Boolean {
        val ime = imeRef?.get() ?: return false
        return ime.sendVirtualCombo(keys)
    }

    fun releaseAllKeys() {
        imeRef?.get()?.releaseAllHeldKeys()
    }

    fun forwardKeyEventIfConnected(event: KeyEvent) {
        reportEvent(
            source = "کیبورد فیزیکی",
            detail = "${KeyEvent.keyCodeToString(event.keyCode)} (${if (event.action == KeyEvent.ACTION_DOWN) "DOWN" else "UP"}) • repeat=${event.repeatCount}"
        )
    }

    // ---- Mouse Dispatch (via AccessibilityService gestures) ----

    fun performMouseAction(
        action: MouseAction,
        x: Float,
        y: Float,
        rightClickMode: RightClickMode,
        scrollDistancePx: Float
    ): Boolean {
        val service = accessibilityRef?.get() ?: return false
        return service.performAction(action, x, y, rightClickMode, scrollDistancePx)
    }

    fun startDrag(x: Float, y: Float): Boolean {
        return accessibilityRef?.get()?.startDrag(x, y) ?: false
    }

    fun moveDrag(x: Float, y: Float): Boolean {
        return accessibilityRef?.get()?.moveDrag(x, y) ?: false
    }

    fun endDrag(x: Float, y: Float): Boolean {
        return accessibilityRef?.get()?.endDrag(x, y) ?: false
    }
}
