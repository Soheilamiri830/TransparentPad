package com.transparentpad.app.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.View
import com.transparentpad.app.model.ButtonKind
import com.transparentpad.app.model.ButtonShape
import com.transparentpad.app.model.OverlayButton

/**
 * Lightweight, crisp translucent button drawn on Canvas for floating overlay windows.
 */
@SuppressLint("ViewConstructor")
class OverlayButtonView(
    context: Context,
    var button: OverlayButton
) : View(context) {

    var isPressedActive: Boolean = false
        set(value) {
            if (field != value) {
                field = value
                invalidate()
            }
        }

    var isToggleLocked: Boolean = false
        set(value) {
            if (field != value) {
                field = value
                invalidate()
            }
        }

    var isEditMode: Boolean = false
        set(value) {
            if (field != value) {
                field = value
                invalidate()
            }
        }

    var effectiveOpacityPercent: Int = 45
        set(value) {
            val clamped = value.coerceIn(10, 100)
            if (field != clamped) {
                field = clamped
                invalidate()
            }
        }

    private val density = context.resources.displayMetrics.density
    private val rect = RectF()
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val editDash = DashPathEffect(floatArrayOf(8f * density, 5f * density), 0f)

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val pad = 2.5f * density
        rect.set(pad, pad, w - pad, h - pad)

        val opacity = effectiveOpacityPercent / 100f
        val accent = button.colorHex
        val active = isPressedActive || isToggleLocked

        val bgAlpha = if (active) {
            ((opacity * 0.55f + 0.35f).coerceIn(0.25f, 0.90f) * 255).toInt()
        } else {
            ((opacity * 0.62f).coerceIn(0.08f, 0.72f) * 255).toInt()
        }

        fillPaint.color = if (active) {
            Color.argb(bgAlpha, Color.red(accent), Color.green(accent), Color.blue(accent))
        } else {
            Color.argb(bgAlpha, 12, 20, 36)
        }

        val strokeAlpha = if (active || isEditMode) {
            240
        } else {
            ((opacity * 0.95f + 0.25f).coerceIn(0.25f, 0.95f) * 255).toInt()
        }
        strokePaint.color = Color.argb(
            strokeAlpha,
            Color.red(accent),
            Color.green(accent),
            Color.blue(accent)
        )
        strokePaint.strokeWidth = (if (active || isEditMode) 2.2f else 1.5f) * density
        strokePaint.pathEffect = if (isEditMode) editDash else null

        val radius = when (button.shape) {
            ButtonShape.CIRCLE -> minOf(rect.width(), rect.height()) / 2f
            ButtonShape.SQUARE -> 4f * density
            ButtonShape.ROUNDED_RECT -> 13f * density
        }

        canvas.drawRoundRect(rect, radius, radius, fillPaint)
        canvas.drawRoundRect(rect, radius, radius, strokePaint)

        // Subtle grid dots for virtual touchpad
        if (button.kind == ButtonKind.TOUCHPAD) {
            dotPaint.color = Color.argb((strokeAlpha * 0.45f).toInt(), Color.red(accent), Color.green(accent), Color.blue(accent))
            val cols = 4
            val rows = 3
            for (r in 1..rows) {
                for (c in 1..cols) {
                    val dx = rect.left + rect.width() * c / (cols + 1)
                    val dy = rect.top + rect.height() * r / (rows + 1)
                    canvas.drawCircle(dx, dy, 1.8f * density, dotPaint)
                }
            }
        }

        // Label text
        val label = button.label.ifBlank { "?" }
        val baseSizeSp = when {
            label.length <= 1 -> 18f
            label.length <= 3 -> 13.5f
            label.length <= 5 -> 11f
            else -> 9.5f
        }
        val minDimDp = minOf(w, h) / density
        val sizeScale = (minDimDp / 52f).coerceIn(0.75f, 1.35f)
        textPaint.textSize = baseSizeSp * sizeScale * resources.displayMetrics.scaledDensity

        val textAlpha = if (active || isEditMode) 255 else ((opacity * 0.85f + 0.35f).coerceIn(0.45f, 1f) * 255).toInt()
        textPaint.color = if (active) Color.argb(255, 6, 18, 26) else Color.argb(textAlpha, 241, 245, 249)

        val fm = textPaint.fontMetrics
        val baseline = rect.centerY() - (fm.ascent + fm.descent) / 2f
        canvas.drawText(label, rect.centerX(), baseline, textPaint)

        // Small lock indicator dot in top-right corner for toggle keys
        if (button.isToggle) {
            val dotR = 3.2f * density
            val cx = rect.right - 8f * density
            val cy = rect.top + 8f * density
            dotPaint.color = if (isToggleLocked) Color.WHITE else Color.argb(strokeAlpha, Color.red(accent), Color.green(accent), Color.blue(accent))
            canvas.drawCircle(cx, cy, dotR, dotPaint)
        }
    }
}

/**
 * Tiny translucent crosshair showing exactly where virtual mouse buttons click/scroll.
 */
class CrosshairView(context: Context) : View(context) {
    private val density = context.resources.displayMetrics.density
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.8f * density
        color = Color.argb(220, 16, 185, 129)
    }
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3.4f * density
        color = Color.argb(130, 0, 0, 0)
    }
    private val centerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(235, 34, 211, 238)
    }

    var isDragging: Boolean = false
        set(value) {
            field = value
            ringPaint.color = if (value) Color.argb(240, 245, 158, 11) else Color.argb(220, 16, 185, 129)
            invalidate()
        }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val r = 10f * density
        val arm = 5f * density

        canvas.drawCircle(cx, cy, r, shadowPaint)
        canvas.drawCircle(cx, cy, r, ringPaint)

        canvas.drawLine(cx - r - arm, cy, cx - r + 2f * density, cy, shadowPaint)
        canvas.drawLine(cx + r - 2f * density, cy, cx + r + arm, cy, shadowPaint)
        canvas.drawLine(cx, cy - r - arm, cx, cy - r + 2f * density, shadowPaint)
        canvas.drawLine(cx, cy + r - 2f * density, cx, cy + r + arm, shadowPaint)

        canvas.drawLine(cx - r - arm, cy, cx - r + 2f * density, cy, ringPaint)
        canvas.drawLine(cx + r - 2f * density, cy, cx + r + arm, cy, ringPaint)
        canvas.drawLine(cx, cy - r - arm, cx, cy - r + 2f * density, ringPaint)
        canvas.drawLine(cx, cy + r - 2f * density, cx, cy + r + arm, ringPaint)

        canvas.drawCircle(cx, cy, 2.5f * density, centerPaint)
    }
}
