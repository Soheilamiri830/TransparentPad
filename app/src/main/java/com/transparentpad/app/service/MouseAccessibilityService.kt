package com.transparentpad.app.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import com.transparentpad.app.bridge.InputBridge
import com.transparentpad.app.model.MouseAction
import com.transparentpad.app.model.RightClickMode

/**
 * AccessibilityService solely responsible for dispatching mouse gestures (left click,
 * right click via 2-finger tap / long press / 3-finger tap, double click, scroll, and drag)
 * at the virtual crosshair position on top of VNC Viewer and remote apps.
 */
class MouseAccessibilityService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private var activeDragStroke: GestureDescription.StrokeDescription? = null
    private var lastDragX: Float = 0f
    private var lastDragY: Float = 0f

    override fun onServiceConnected() {
        super.onServiceConnected()
        InputBridge.registerAccessibility(this)
        InputBridge.reportEvent("موس (دسترس‌پذیری)", "سرویس فعال شد")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val pkg = event.packageName?.toString()
            if (!pkg.isNullOrBlank() && pkg != packageName) {
                InputBridge.foregroundPackage = pkg
            }
        }
    }

    override fun onInterrupt() {
        activeDragStroke = null
    }

    override fun onDestroy() {
        activeDragStroke = null
        InputBridge.unregisterAccessibility(this)
        super.onDestroy()
    }

    fun performAction(
        action: MouseAction,
        x: Float,
        y: Float,
        rightClickMode: RightClickMode,
        scrollDistancePx: Float
    ): Boolean {
        val sx = x.coerceAtLeast(1f)
        val sy = y.coerceAtLeast(1f)
        return when (action) {
            MouseAction.LEFT_CLICK -> {
                InputBridge.reportEvent("موس", "کلیک چپ (${sx.toInt()}, ${sy.toInt()})")
                dispatchSingleTap(sx, sy, 45L)
            }
            MouseAction.DOUBLE_CLICK -> {
                InputBridge.reportEvent("موس", "دبل‌کلیک (${sx.toInt()}, ${sy.toInt()})")
                val ok = dispatchSingleTap(sx, sy, 40L)
                handler.postDelayed({ dispatchSingleTap(sx, sy, 40L) }, 95L)
                ok
            }
            MouseAction.RIGHT_CLICK -> {
                InputBridge.reportEvent("موس", "کلیک راست [${rightClickMode.name}] (${sx.toInt()}, ${sy.toInt()})")
                when (rightClickMode) {
                    RightClickMode.TWO_FINGER_TAP -> dispatchMultiFingerTap(sx, sy, fingers = 2, durationMs = 60L)
                    RightClickMode.LONG_PRESS -> dispatchSingleTap(sx, sy, 680L)
                    RightClickMode.THREE_FINGER_TAP -> dispatchMultiFingerTap(sx, sy, fingers = 3, durationMs = 60L)
                }
            }
            MouseAction.MIDDLE_CLICK -> {
                InputBridge.reportEvent("موس", "کلیک وسط (${sx.toInt()}, ${sy.toInt()})")
                dispatchMultiFingerTap(sx, sy, fingers = 3, durationMs = 60L)
            }
            MouseAction.SCROLL_UP -> {
                InputBridge.reportEvent("موس", "اسکرول بالا")
                // Swiping finger down scrolls content up
                dispatchSwipe(sx, sy, sx, (sy + scrollDistancePx).coerceAtLeast(1f), 170L)
            }
            MouseAction.SCROLL_DOWN -> {
                InputBridge.reportEvent("موس", "اسکرول پایین")
                // Swiping finger up scrolls content down
                dispatchSwipe(sx, sy, sx, (sy - scrollDistancePx).coerceAtLeast(1f), 170L)
            }
            MouseAction.SCROLL_LEFT -> {
                InputBridge.reportEvent("موس", "اسکرول چپ")
                dispatchSwipe(sx, sy, (sx + scrollDistancePx).coerceAtLeast(1f), sy, 170L)
            }
            MouseAction.SCROLL_RIGHT -> {
                InputBridge.reportEvent("موس", "اسکرول راست")
                dispatchSwipe(sx, sy, (sx - scrollDistancePx).coerceAtLeast(1f), sy, 170L)
            }
            MouseAction.DRAG_LOCK -> {
                // Handled by OverlayService via startDrag / moveDrag / endDrag
                true
            }
        }
    }

    private fun dispatchSingleTap(x: Float, y: Float, durationMs: Long): Boolean {
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGesture(gesture, null, null)
    }

    private fun dispatchMultiFingerTap(x: Float, y: Float, fingers: Int, durationMs: Long): Boolean {
        val builder = GestureDescription.Builder()
        val spacing = 36f
        val startOffset = -((fingers - 1) * spacing) / 2f
        for (i in 0 until fingers) {
            val fx = (x + startOffset + i * spacing).coerceAtLeast(2f)
            val path = Path().apply { moveTo(fx, y) }
            builder.addStroke(GestureDescription.StrokeDescription(path, 0L, durationMs))
        }
        return dispatchGesture(builder.build(), null, null)
    }

    private fun dispatchSwipe(x1: Float, y1: Float, x2: Float, y2: Float, durationMs: Long): Boolean {
        val path = Path().apply {
            moveTo(x1, y1)
            lineTo(x2, y2)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGesture(gesture, null, null)
    }

    fun startDrag(x: Float, y: Float): Boolean {
        val sx = x.coerceAtLeast(1f)
        val sy = y.coerceAtLeast(1f)
        lastDragX = sx
        lastDragY = sy
        val path = Path().apply { moveTo(sx, sy) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 60L, true)
        activeDragStroke = stroke
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        InputBridge.reportEvent("موس", "شروع درگ (${sx.toInt()}, ${sy.toInt()})")
        return dispatchGesture(gesture, null, null)
    }

    fun moveDrag(x: Float, y: Float): Boolean {
        val prev = activeDragStroke ?: return false
        val nx = x.coerceAtLeast(1f)
        val ny = y.coerceAtLeast(1f)
        val path = Path().apply {
            moveTo(lastDragX, lastDragY)
            lineTo(nx, ny)
        }
        val next = runCatching { prev.continueStroke(path, 0L, 50L, true) }.getOrNull() ?: return false
        activeDragStroke = next
        lastDragX = nx
        lastDragY = ny
        return dispatchGesture(GestureDescription.Builder().addStroke(next).build(), null, null)
    }

    fun endDrag(x: Float, y: Float): Boolean {
        val prev = activeDragStroke ?: return false
        val nx = x.coerceAtLeast(1f)
        val ny = y.coerceAtLeast(1f)
        val path = Path().apply {
            moveTo(lastDragX, lastDragY)
            lineTo(nx, ny)
        }
        val finalStroke = runCatching { prev.continueStroke(path, 0L, 35L, false) }.getOrNull()
        activeDragStroke = null
        if (finalStroke != null) {
            InputBridge.reportEvent("موس", "پایان درگ")
            return dispatchGesture(GestureDescription.Builder().addStroke(finalStroke).build(), null, null)
        }
        return false
    }
}
