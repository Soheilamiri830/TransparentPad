package com.transparentpad.app.bridge

import android.content.Context
import android.hardware.input.InputManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.InputDevice

/**
 * Monitors connected hardware input devices (USB/OTG/Bluetooth keyboards, mice, touchpads, gamepads)
 * and publishes real-time updates to InputBridge.
 */
class DeviceMonitor(context: Context) {
    private val inputManager = context.applicationContext.getSystemService(Context.INPUT_SERVICE) as InputManager
    private var registered = false

    private val listener = object : InputManager.InputDeviceListener {
        override fun onInputDeviceAdded(deviceId: Int) {
            scanAndPublish("اتصال دستگاه ورودی")
        }

        override fun onInputDeviceRemoved(deviceId: Int) {
            scanAndPublish("قطع دستگاه ورودی")
        }

        override fun onInputDeviceChanged(deviceId: Int) {
            scanAndPublish("تغییر دستگاه ورودی")
        }
    }

    fun start() {
        if (registered) return
        registered = true
        inputManager.registerInputDeviceListener(listener, Handler(Looper.getMainLooper()))
        scanAndPublish(null)
    }

    fun stop() {
        if (!registered) return
        registered = false
        inputManager.unregisterInputDeviceListener(listener)
    }

    fun scanNow(): InputDeviceStatus {
        val keyboards = mutableListOf<String>()
        val mice = mutableListOf<String>()
        val gamepads = mutableListOf<String>()

        for (id in InputDevice.getDeviceIds()) {
            val device = InputDevice.getDevice(id) ?: continue
            if (device.isVirtual) continue

            val sources = device.sources
            val isExternal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                device.isExternal
            } else {
                !device.name.contains("gpio", ignoreCase = true) &&
                    !device.name.contains("pwr", ignoreCase = true) &&
                    !device.name.contains("sec_touch", ignoreCase = true) &&
                    !device.name.contains("touchscreen", ignoreCase = true) &&
                    !device.name.contains("fingerprint", ignoreCase = true) &&
                    !device.name.contains("hall", ignoreCase = true)
            }

            if (!isExternal) continue

            val isMouse = ((sources and InputDevice.SOURCE_MOUSE) == InputDevice.SOURCE_MOUSE) ||
                ((sources and InputDevice.SOURCE_MOUSE_RELATIVE) == InputDevice.SOURCE_MOUSE_RELATIVE) ||
                ((sources and InputDevice.SOURCE_TRACKBALL) == InputDevice.SOURCE_TRACKBALL) ||
                ((sources and InputDevice.SOURCE_TOUCHPAD) == InputDevice.SOURCE_TOUCHPAD)

            val isKeyboard = ((sources and InputDevice.SOURCE_KEYBOARD) == InputDevice.SOURCE_KEYBOARD) &&
                device.keyboardType == InputDevice.KEYBOARD_TYPE_ALPHABETIC

            val isGamepad = ((sources and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD) ||
                ((sources and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK)

            val cleanName = device.name.ifBlank { "دستگاه #$id" }
            if (isMouse) mice.add(cleanName)
            if (isKeyboard) keyboards.add(cleanName)
            if (isGamepad) gamepads.add(cleanName)
        }

        return InputDeviceStatus(
            hasPhysicalKeyboard = keyboards.isNotEmpty(),
            keyboardNames = keyboards.distinct(),
            hasPhysicalMouse = mice.isNotEmpty(),
            mouseNames = mice.distinct(),
            hasGamepad = gamepads.isNotEmpty(),
            gamepadNames = gamepads.distinct()
        )
    }

    private fun scanAndPublish(reason: String?) {
        val status = scanNow()
        InputBridge.updateDeviceStatus(status)
        if (reason != null) {
            InputBridge.reportEvent(
                source = reason,
                detail = "کیبورد: ${status.keyboardNames.size} | موس: ${status.mouseNames.size} | گیم‌پد: ${status.gamepadNames.size}"
            )
        }
    }
}
