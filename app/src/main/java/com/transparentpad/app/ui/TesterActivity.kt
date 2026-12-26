package com.transparentpad.app.ui

import android.annotation.SuppressLint
import android.os.Bundle
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.appcompat.app.AppCompatActivity
import com.transparentpad.app.bridge.InputBridge
import com.transparentpad.app.bridge.LiveInputEvent
import com.transparentpad.app.databinding.ActivityTesterBinding
import com.transparentpad.app.model.KeyCatalog
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class TesterActivity : AppCompatActivity(), InputBridge.StateListener {

    private lateinit var binding: ActivityTesterBinding
    private val heldKeys = linkedSetOf<String>()
    private val logLines = ArrayDeque<String>()
    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityTesterBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnBackTester.setOnClickListener { finish() }
        binding.btnClearLog.setOnClickListener {
            logLines.clear()
            binding.tvEventLog.text = ""
        }

        // Capture mouse hover, scroll, and button events inside the test zone
        binding.mouseTestZone.setOnGenericMotionListener { _, event ->
            val src = when {
                (event.source and InputDevice.SOURCE_MOUSE) == InputDevice.SOURCE_MOUSE -> "موس"
                (event.source and InputDevice.SOURCE_TOUCHPAD) == InputDevice.SOURCE_TOUCHPAD -> "تاچ‌پد"
                else -> "اشاره‌گر"
            }
            when (event.actionMasked) {
                MotionEvent.ACTION_SCROLL -> {
                    val v = event.getAxisValue(MotionEvent.AXIS_VSCROLL)
                    val h = event.getAxisValue(MotionEvent.AXIS_HSCROLL)
                    appendLog("$src SCROLL", String.format(Locale.US, "v=%.1f h=%.1f", v, h))
                    binding.tvMouseCoords.text = String.format(Locale.US, "$src اسکرول: v=%.1f  h=%.1f", v, h)
                    true
                }
                MotionEvent.ACTION_HOVER_MOVE -> {
                    binding.tvMouseCoords.text = String.format(
                        Locale.US,
                        "$src حرکت: X=%.0f  Y=%.0f",
                        event.x,
                        event.y
                    )
                    true
                }
                MotionEvent.ACTION_BUTTON_PRESS -> {
                    val btnName = mouseButtonName(event.actionButton)
                    appendLog("$src CLICK", "$btnName فشار داده شد (${event.x.toInt()}, ${event.y.toInt()})")
                    binding.tvMouseCoords.text = "$src دکمه: $btnName"
                    true
                }
                MotionEvent.ACTION_BUTTON_RELEASE -> {
                    val btnName = mouseButtonName(event.actionButton)
                    appendLog("$src RELEASE", "$btnName رها شد")
                    true
                }
                else -> false
            }
        }

        binding.mouseTestZone.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    val count = event.pointerCount
                    val type = if (event.getToolType(0) == MotionEvent.TOOL_TYPE_MOUSE) "موس" else "لمس/شبیه‌سازی"
                    appendLog(type, "DOWN (${event.x.toInt()}, ${event.y.toInt()}) انگشت=$count")
                    binding.tvMouseCoords.text = "$type: X=${event.x.toInt()}  Y=${event.y.toInt()}"
                }
                MotionEvent.ACTION_POINTER_DOWN -> {
                    appendLog("چندلمسی", "POINTER_DOWN انگشت=${event.pointerCount} (کلیک راست/وسط RealVNC)")
                }
                MotionEvent.ACTION_MOVE -> {
                    binding.tvMouseCoords.text = "حرکت: X=${event.x.toInt()}  Y=${event.y.toInt()}"
                }
                MotionEvent.ACTION_UP -> {
                    appendLog("اشاره‌گر", "UP (${event.x.toInt()}, ${event.y.toInt()})")
                }
            }
            false
        }
    }

    override fun onResume() {
        super.onResume()
        InputBridge.addListener(this)
    }

    override fun onPause() {
        InputBridge.removeListener(this)
        super.onPause()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val label = KeyCatalog.labelForKeyCode(event.keyCode)
        val devType = if (event.deviceId == -1) "مجازی (IME)" else "سخت‌افزاری (${event.device?.name ?: "KB"})"
        when (event.action) {
            KeyEvent.ACTION_DOWN -> {
                heldKeys.add(label)
                updateHeldKeysText()
                if (event.repeatCount == 0 || event.repeatCount % 5 == 0) {
                    appendLog(devType, "$label DOWN • repeat=${event.repeatCount}")
                }
            }
            KeyEvent.ACTION_UP -> {
                heldKeys.remove(label)
                updateHeldKeysText()
                appendLog(devType, "$label UP")
            }
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onBridgeStateChanged() = Unit

    override fun onLiveEvent(event: LiveInputEvent) {
        runOnUiThread {
            appendLog(event.source, event.detail)
        }
    }

    private fun updateHeldKeysText() {
        binding.tvHeldKeys.text = if (heldKeys.isEmpty()) {
            "کلیدهای نگه‌داشته‌شده: —"
        } else {
            "کلیدهای نگه‌داشته‌شده: ${heldKeys.joinToString(" + ")}"
        }
    }

    private fun mouseButtonName(button: Int): String = when (button) {
        MotionEvent.BUTTON_PRIMARY -> "کلیک چپ (LMB)"
        MotionEvent.BUTTON_SECONDARY -> "کلیک راست (RMB)"
        MotionEvent.BUTTON_TERTIARY -> "کلیک وسط (MMB)"
        MotionEvent.BUTTON_BACK -> "عقب"
        MotionEvent.BUTTON_FORWARD -> "جلو"
        else -> "دکمه #$button"
    }

    private fun appendLog(source: String, detail: String) {
        val ts = timeFormat.format(Date())
        logLines.addFirst("[$ts] $source → $detail")
        while (logLines.size > 40) logLines.removeLast()
        binding.tvEventLog.text = logLines.joinToString("\n")
    }
}
