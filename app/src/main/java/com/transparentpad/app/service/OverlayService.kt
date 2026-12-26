package com.transparentpad.app.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.transparentpad.app.R
import com.transparentpad.app.bridge.DeviceMonitor
import com.transparentpad.app.bridge.InputBridge
import com.transparentpad.app.data.StorageManager
import com.transparentpad.app.model.AppSettings
import com.transparentpad.app.model.ButtonKind
import com.transparentpad.app.model.MouseAction
import com.transparentpad.app.model.OverlayButton
import com.transparentpad.app.model.OverlayProfile
import com.transparentpad.app.ui.ButtonEditorDialog
import com.transparentpad.app.ui.CrosshairView
import com.transparentpad.app.ui.MainActivity
import com.transparentpad.app.ui.OverlayButtonView
import com.transparentpad.app.util.HapticHelper
import com.transparentpad.app.util.PermissionHelper
import kotlin.math.abs
import kotlin.math.roundToInt

class OverlayService : Service(), InputBridge.StateListener {

    private lateinit var windowManager: WindowManager
    private lateinit var storage: StorageManager
    private lateinit var haptic: HapticHelper
    private lateinit var deviceMonitor: DeviceMonitor
    private val mainHandler = Handler(Looper.getMainLooper())

    private var settings: AppSettings = AppSettings()
    private lateinit var activeProfile: OverlayProfile

    private var wakeLock: PowerManager.WakeLock? = null

    private var buttonsVisible = true
    private var isEditMode = false
    private var isDragLocked = false

    private val buttonViews = linkedMapOf<String, Pair<OverlayButtonView, WindowManager.LayoutParams>>()
    private val toggledKeys = mutableSetOf<String>() // button IDs currently toggled ON

    private var pillView: LinearLayout? = null
    private var pillParams: WindowManager.LayoutParams? = null
    private var kbDotView: View? = null
    private var mouseDotView: View? = null
    private var hwBadgeText: TextView? = null
    private var eyeIconView: ImageView? = null
    private var editIconView: ImageView? = null

    private var editToolbarView: LinearLayout? = null
    private var editToolbarParams: WindowManager.LayoutParams? = null

    private var crosshairView: CrosshairView? = null
    private var crosshairParams: WindowManager.LayoutParams? = null
    private var crosshairX: Float = 500f
    private var crosshairY: Float = 500f

    private var screenW: Int = 1080
    private var screenH: Int = 2400
    private var density: Float = 3f

    private var lastToastMs: Long = 0L

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        storage = StorageManager(this)
        haptic = HapticHelper(this)
        deviceMonitor = DeviceMonitor(this)

        updateScreenMetrics()
        settings = storage.loadSettings()
        activeProfile = storage.getActiveProfile()
        crosshairX = (settings.crosshairXFraction * screenW).coerceIn(10f, screenW - 10f)
        crosshairY = (settings.crosshairYFraction * screenH).coerceIn(10f, screenH - 10f)

        createNotificationChannel()
        startForegroundSafe()

        InputBridge.addListener(this)
        deviceMonitor.start()
        InputBridge.isOverlayRunning = true

        applyWakeLock()
        buildControlPill()
        rebuildCrosshair()
        rebuildButtonWindows()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_TOGGLE_VISIBILITY -> {
                buttonsVisible = !buttonsVisible
                if (!buttonsVisible) {
                    releaseAllStates()
                    isEditMode = false
                }
                refreshAllOverlayViews()
            }
            ACTION_RELOAD -> {
                releaseAllStates()
                settings = storage.loadSettings()
                activeProfile = storage.getActiveProfile()
                applyWakeLock()
                refreshAllOverlayViews()
            }
            ACTION_ENTER_EDIT -> {
                buttonsVisible = true
                isEditMode = true
                releaseAllStates()
                refreshAllOverlayViews()
            }
        }
        return START_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        mainHandler.postDelayed({
            updateScreenMetrics()
            crosshairX = (settings.crosshairXFraction * screenW).coerceIn(10f, screenW - 10f)
            crosshairY = (settings.crosshairYFraction * screenH).coerceIn(10f, screenH - 10f)
            clampPillToScreen()
            rebuildCrosshair()
            rebuildButtonWindows()
        }, 120L)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        releaseAllStates()
        InputBridge.removeListener(this)
        deviceMonitor.stop()
        InputBridge.isOverlayRunning = false
        releaseWakeLock()
        removeAllWindows()
        super.onDestroy()
    }

    // ---- Bridge Listener ----

    override fun onBridgeStateChanged() {
        mainHandler.post {
            updatePillIndicators()
            // Re-evaluate auto-hide when hardware keyboard/mouse connects or disconnects
            if (!isEditMode) {
                rebuildCrosshair()
                rebuildButtonWindows()
            }
        }
    }

    // ---- Screen / Metrics ----

    @Suppress("DEPRECATION")
    private fun updateScreenMetrics() {
        density = resources.displayMetrics.density
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = windowManager.currentWindowMetrics.bounds
            screenW = bounds.width().coerceAtLeast(320)
            screenH = bounds.height().coerceAtLeast(320)
        } else {
            val dm = DisplayMetrics()
            windowManager.defaultDisplay.getRealMetrics(dm)
            screenW = dm.widthPixels.coerceAtLeast(320)
            screenH = dm.heightPixels.coerceAtLeast(320)
        }
    }

    private fun dp(value: Int): Int = (value * density).roundToInt()
    private fun dpF(value: Float): Float = value * density

    // ---- Foreground Notification ----

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notif_channel_desc)
                setShowBadge(false)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(channel)
        }
    }

    private fun startForegroundSafe() {
        val openIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val toggleIntent = PendingIntent.getService(
            this, 1,
            Intent(this, OverlayService::class.java).apply { action = ACTION_TOGGLE_VISIBILITY },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this, 2,
            Intent(this, OverlayService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_keyboard)
            .setContentTitle("کیبورد شفاف فعال است")
            .setContentText("پروفایل: ${activeProfile.name}")
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(R.drawable.ic_eye, "نمایش/مخفی", toggleIntent)
            .addAction(R.drawable.ic_close, "توقف", stopIntent)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    private fun updateNotification() {
        val nm = getSystemService(NotificationManager::class.java)
        val openIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val toggleIntent = PendingIntent.getService(
            this, 1,
            Intent(this, OverlayService::class.java).apply { action = ACTION_TOGGLE_VISIBILITY },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this, 2,
            Intent(this, OverlayService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_keyboard)
            .setContentTitle(if (buttonsVisible) "کیبورد شفاف فعال است" else "کلیدهای شفاف مخفی هستند")
            .setContentText("پروفایل: ${activeProfile.name}")
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(R.drawable.ic_eye, if (buttonsVisible) "مخفی" else "نمایش", toggleIntent)
            .addAction(R.drawable.ic_close, "توقف", stopIntent)
            .build()
        nm.notify(NOTIF_ID, n)
    }

    private fun applyWakeLock() {
        releaseWakeLock()
        if (settings.keepScreenAwake) {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock = pm.newWakeLock(PowerManager.SCREEN_DIM_WAKE_LOCK, "TransparentPad::Awake").apply {
                setReferenceCounted(false)
                acquire(6 * 60 * 60 * 1000L)
            }
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        }
        wakeLock = null
    }

    // ---- Auto-hide logic based on physical keyboard/mouse detection ----

    private fun shouldHideKeyboardButtons(): Boolean {
        return !isEditMode && settings.autoHideOnPhysicalKeyboard && InputBridge.deviceStatus.hasPhysicalKeyboard
    }

    private fun shouldHideMouseButtons(): Boolean {
        return !isEditMode && settings.autoHideOnPhysicalMouse && InputBridge.deviceStatus.hasPhysicalMouse
    }

    private fun hasAnyMouseButton(): Boolean =
        activeProfile.buttons.any { it.kind == ButtonKind.MOUSE || it.kind == ButtonKind.TOUCHPAD }

    // ---- Control Pill ----

    @SuppressLint("ClickableViewAccessibility")
    private fun buildControlPill() {
        removeViewSafe(pillView)
        val pill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundResource(R.drawable.bg_pill)
            setPadding(dp(10), dp(5), dp(10), dp(5))
        }

        // Status dot: Keyboard / IME readiness
        val kbDot = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(8), dp(8)).apply { marginEnd = dp(5) }
        }
        kbDotView = kbDot
        pill.addView(kbDot)

        // Status dot: Mouse / Accessibility readiness
        val mouseDot = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(8), dp(8)).apply { marginEnd = dp(6) }
        }
        mouseDotView = mouseDot
        pill.addView(mouseDot)

        // Hardware badge text (shows "KB" / "M" when physical device is connected)
        val hwBadge = TextView(this).apply {
            textSize = 10f
            setTextColor(Color.parseColor("#22D3EE"))
            setPadding(0, 0, dp(6), 0)
            visibility = View.GONE
        }
        hwBadgeText = hwBadge
        pill.addView(hwBadge)

        fun iconBtn(resId: Int, tint: String, onClick: () -> Unit): ImageView {
            return ImageView(this).apply {
                setImageResource(resId)
                setColorFilter(Color.parseColor(tint))
                val size = dp(26)
                layoutParams = LinearLayout.LayoutParams(size, size).apply {
                    marginStart = dp(2)
                    marginEnd = dp(2)
                }
                setPadding(dp(3), dp(3), dp(3), dp(3))
                setOnClickListener {
                    haptic.tick(settings.hapticEnabled)
                    onClick()
                }
            }
        }

        val eyeBtn = iconBtn(R.drawable.ic_eye, "#F1F5F9") {
            buttonsVisible = !buttonsVisible
            if (!buttonsVisible) {
                releaseAllStates()
                isEditMode = false
            }
            refreshAllOverlayViews()
        }
        eyeIconView = eyeBtn
        pill.addView(eyeBtn)

        val editBtn = iconBtn(R.drawable.ic_edit, "#F1F5F9") {
            buttonsVisible = true
            isEditMode = !isEditMode
            releaseAllStates()
            refreshAllOverlayViews()
            if (isEditMode) toastShort("حالت ویرایش: بکشید یا لمس کنید")
        }
        editIconView = editBtn
        pill.addView(editBtn)

        pill.addView(iconBtn(R.drawable.ic_gamepad, "#22D3EE") {
            cycleProfile()
        })

        pill.addView(iconBtn(R.drawable.ic_keyboard, "#A78BFA") {
            PermissionHelper.showImePicker(this)
        })

        pill.addView(iconBtn(R.drawable.ic_close, "#F43F5E") {
            stopSelf()
        })

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (screenW * 0.34f).toInt()
            y = dp(32)
        }

        // Allow dragging the pill by touching anywhere on its background / status area
        var downRawX = 0f
        var downRawY = 0f
        var startX = 0
        var startY = 0
        var moved = false
        pill.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    downRawY = event.rawY
                    startX = params.x
                    startY = params.y
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downRawX
                    val dy = event.rawY - downRawY
                    if (abs(dx) > 6 || abs(dy) > 6) moved = true
                    if (moved) {
                        params.x = (startX + dx.toInt()).coerceIn(0, (screenW - pill.width).coerceAtLeast(0))
                        params.y = (startY + dy.toInt()).coerceIn(0, (screenH - pill.height).coerceAtLeast(0))
                        updateViewSafe(pill, params)
                    }
                    true
                }
                else -> false
            }
        }

        pillView = pill
        pillParams = params
        addViewSafe(pill, params)
        updatePillIndicators()
    }

    private fun clampPillToScreen() {
        val pill = pillView ?: return
        val params = pillParams ?: return
        params.x = params.x.coerceIn(0, (screenW - dp(200)).coerceAtLeast(0))
        params.y = params.y.coerceIn(0, (screenH - dp(48)).coerceAtLeast(0))
        updateViewSafe(pill, params)
    }

    private fun makeDotDrawable(hexColor: String): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(Color.parseColor(hexColor))
    }

    private fun updatePillIndicators() {
        val kbColor = when {
            InputBridge.isImeConnected -> "#10B981" // Ready & connected to app
            PermissionHelper.isImeSelected(this) -> "#F59E0B" // Selected, waiting for focus
            else -> "#64748B" // Not selected
        }
        val mouseColor = if (InputBridge.isAccessibilityConnected) "#10B981" else "#64748B"
        kbDotView?.background = makeDotDrawable(kbColor)
        mouseDotView?.background = makeDotDrawable(mouseColor)

        val dev = InputBridge.deviceStatus
        val badges = buildList {
            if (dev.hasPhysicalKeyboard) add("HW:KB")
            if (dev.hasPhysicalMouse) add("HW:M")
            if (dev.hasGamepad) add("PAD")
        }
        if (badges.isNotEmpty()) {
            hwBadgeText?.text = badges.joinToString(" ")
            hwBadgeText?.visibility = View.VISIBLE
        } else {
            hwBadgeText?.visibility = View.GONE
        }

        eyeIconView?.setImageResource(if (buttonsVisible) R.drawable.ic_eye else R.drawable.ic_eye_off)
        editIconView?.setColorFilter(Color.parseColor(if (isEditMode) "#F59E0B" else "#F1F5F9"))
    }

    // ---- Edit Mode Toolbar ----

    private fun updateEditToolbar() {
        if (!isEditMode) {
            removeViewSafe(editToolbarView)
            editToolbarView = null
            editToolbarParams = null
            return
        }
        if (editToolbarView != null) return

        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundResource(R.drawable.bg_pill)
            setPadding(dp(12), dp(6), dp(12), dp(6))
        }

        fun barChip(text: String, textColor: String, onClick: () -> Unit): TextView {
            return TextView(this).apply {
                this.text = text
                textSize = 12f
                setTextColor(Color.parseColor(textColor))
                setPadding(dp(8), dp(4), dp(8), dp(4))
                setOnClickListener {
                    haptic.tick(settings.hapticEnabled)
                    onClick()
                }
            }
        }

        bar.addView(barChip("+ کلید", "#22D3EE") {
            ButtonEditorDialog.show(
                context = this,
                existing = null,
                useOverlayWindowType = true,
                onSave = { newBtn ->
                    val updated = activeProfile.buttons.toMutableList().apply { add(newBtn) }
                    activeProfile = activeProfile.copy(buttons = updated)
                    storage.saveOrUpdateProfile(activeProfile)
                    rebuildButtonWindows()
                    toastShort("کلید «${newBtn.label}» اضافه شد")
                }
            )
        })

        val gridText = barChip(if (settings.snapToGrid) "شبکه: روشن" else "شبکه: خاموش", "#E2E8F0") {
            settings = settings.copy(snapToGrid = !settings.snapToGrid)
            storage.saveSettings(settings)
            (editToolbarView?.getChildAt(1) as? TextView)?.text =
                if (settings.snapToGrid) "شبکه: روشن" else "شبکه: خاموش"
        }
        bar.addView(gridText)

        bar.addView(barChip("بازنشانی", "#F59E0B") {
            activeProfile = storage.resetProfile(activeProfile.id)
            rebuildButtonWindows()
            toastShort("چیدمان بازنشانی شد")
        })

        bar.addView(barChip("ذخیره ✓", "#10B981") {
            isEditMode = false
            storage.saveOrUpdateProfile(activeProfile)
            refreshAllOverlayViews()
            toastShort("چیدمان ذخیره شد")
        })

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = dp(78)
        }

        editToolbarView = bar
        editToolbarParams = params
        addViewSafe(bar, params)
    }

    // ---- Crosshair ----

    @SuppressLint("ClickableViewAccessibility")
    private fun rebuildCrosshair() {
        removeViewSafe(crosshairView)
        crosshairView = null
        crosshairParams = null

        val shouldShow = buttonsVisible &&
            settings.showCrosshair &&
            hasAnyMouseButton() &&
            !shouldHideMouseButtons()
        if (!shouldShow) return

        val sizePx = dp(34)
        val view = CrosshairView(this).apply {
            isDragging = isDragLocked
        }
        val flags = if (isEditMode) {
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        } else {
            // Click-through so AccessibilityService gestures hit VNC Viewer beneath it!
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        }

        val params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            flags,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (crosshairX - sizePx / 2f).roundToInt().coerceIn(0, (screenW - sizePx).coerceAtLeast(0))
            y = (crosshairY - sizePx / 2f).roundToInt().coerceIn(0, (screenH - sizePx).coerceAtLeast(0))
        }

        if (isEditMode) {
            var downRawX = 0f
            var downRawY = 0f
            var startX = 0
            var startY = 0
            view.setOnTouchListener { _, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        downRawX = event.rawX
                        downRawY = event.rawY
                        startX = params.x
                        startY = params.y
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        params.x = (startX + (event.rawX - downRawX).roundToInt()).coerceIn(0, (screenW - sizePx).coerceAtLeast(0))
                        params.y = (startY + (event.rawY - downRawY).roundToInt()).coerceIn(0, (screenH - sizePx).coerceAtLeast(0))
                        crosshairX = params.x + sizePx / 2f
                        crosshairY = params.y + sizePx / 2f
                        updateViewSafe(view, params)
                        true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        settings = settings.copy(
                            crosshairXFraction = (crosshairX / screenW).coerceIn(0.02f, 0.98f),
                            crosshairYFraction = (crosshairY / screenH).coerceIn(0.02f, 0.98f)
                        )
                        storage.saveSettings(settings)
                        true
                    }
                    else -> false
                }
            }
        }

        crosshairView = view
        crosshairParams = params
        addViewSafe(view, params)
    }

    private fun moveCrosshairBy(dx: Float, dy: Float) {
        val sizePx = dp(34)
        crosshairX = (crosshairX + dx).coerceIn(4f, screenW - 4f)
        crosshairY = (crosshairY + dy).coerceIn(4f, screenH - 4f)
        val view = crosshairView
        val params = crosshairParams
        if (view != null && params != null) {
            params.x = (crosshairX - sizePx / 2f).roundToInt().coerceIn(0, (screenW - sizePx).coerceAtLeast(0))
            params.y = (crosshairY - sizePx / 2f).roundToInt().coerceIn(0, (screenH - sizePx).coerceAtLeast(0))
            updateViewSafe(view, params)
        }
        if (isDragLocked) {
            InputBridge.moveDrag(crosshairX, crosshairY)
        }
    }

    // ---- Buttons Overlay Windows ----

    private fun refreshAllOverlayViews() {
        updatePillIndicators()
        updateEditToolbar()
        rebuildCrosshair()
        rebuildButtonWindows()
        updateNotification()
    }

    private fun clearButtonWindows() {
        buttonViews.values.forEach { (view, _) -> removeViewSafe(view) }
        buttonViews.clear()
    }

    private fun rebuildButtonWindows() {
        clearButtonWindows()
        if (!buttonsVisible) return

        val hideKb = shouldHideKeyboardButtons()
        val hideMouse = shouldHideMouseButtons()
        val scale = settings.buttonScalePercent / 100f

        for (btn in activeProfile.buttons) {
            val isKb = btn.kind == ButtonKind.KEY || btn.kind == ButtonKind.COMBO
            val isMouse = btn.kind == ButtonKind.MOUSE || btn.kind == ButtonKind.TOUCHPAD
            if (hideKb && isKb) continue
            if (hideMouse && isMouse) continue

            val wPx = dp((btn.widthDp * scale).roundToInt().coerceIn(32, 240))
            val hPx = dp((btn.heightDp * scale).roundToInt().coerceIn(32, 240))

            val view = OverlayButtonView(this, btn).apply {
                isEditMode = this@OverlayService.isEditMode
                isToggleLocked = btn.id in toggledKeys || (btn.mouseAction == MouseAction.DRAG_LOCK && isDragLocked)
                effectiveOpacityPercent = if (btn.opacityPercent > 0) btn.opacityPercent else settings.globalOpacityPercent
            }

            val cx = (btn.xFraction * screenW).roundToInt()
            val cy = (btn.yFraction * screenH).roundToInt()
            val params = WindowManager.LayoutParams(
                wPx,
                hPx,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = (cx - wPx / 2).coerceIn(0, (screenW - wPx).coerceAtLeast(0))
                y = (cy - hPx / 2).coerceIn(0, (screenH - hPx).coerceAtLeast(0))
            }

            if (isEditMode) {
                attachEditTouchListener(view, params, btn)
            } else {
                attachPlayTouchListener(view, btn)
            }

            buttonViews[btn.id] = view to params
            addViewSafe(view, params)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachEditTouchListener(
        view: OverlayButtonView,
        params: WindowManager.LayoutParams,
        btn: OverlayButton
    ) {
        var downRawX = 0f
        var downRawY = 0f
        var startX = 0
        var startY = 0
        var moved = false

        view.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    downRawY = event.rawY
                    startX = params.x
                    startY = params.y
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downRawX
                    val dy = event.rawY - downRawY
                    if (abs(dx) > 8 || abs(dy) > 8) moved = true
                    if (moved) {
                        var nx = (startX + dx.roundToInt()).coerceIn(0, (screenW - params.width).coerceAtLeast(0))
                        var ny = (startY + dy.roundToInt()).coerceIn(0, (screenH - params.height).coerceAtLeast(0))
                        if (settings.snapToGrid) {
                            val step = dp(8)
                            nx = ((nx + step / 2) / step) * step
                            ny = ((ny + step / 2) / step) * step
                        }
                        params.x = nx
                        params.y = ny
                        updateViewSafe(view, params)
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (moved) {
                        val centerX = (params.x + params.width / 2f) / screenW
                        val centerY = (params.y + params.height / 2f) / screenH
                        updateButtonInProfile(
                            btn.copy(
                                xFraction = centerX.coerceIn(0.02f, 0.98f),
                                yFraction = centerY.coerceIn(0.02f, 0.98f)
                            )
                        )
                    } else {
                        haptic.tick(settings.hapticEnabled)
                        ButtonEditorDialog.show(
                            context = this,
                            existing = activeProfile.buttons.firstOrNull { it.id == btn.id } ?: btn,
                            useOverlayWindowType = true,
                            onSave = { edited ->
                                updateButtonInProfile(edited)
                                rebuildButtonWindows()
                            },
                            onDelete = {
                                val updated = activeProfile.buttons.filterNot { it.id == btn.id }
                                activeProfile = activeProfile.copy(buttons = updated)
                                storage.saveOrUpdateProfile(activeProfile)
                                rebuildButtonWindows()
                            },
                            onDuplicate = { copy ->
                                val updated = activeProfile.buttons.toMutableList().apply { add(copy) }
                                activeProfile = activeProfile.copy(buttons = updated)
                                storage.saveOrUpdateProfile(activeProfile)
                                rebuildButtonWindows()
                            }
                        )
                    }
                    true
                }
                else -> false
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachPlayTouchListener(view: OverlayButtonView, btn: OverlayButton) {
        if (btn.kind == ButtonKind.TOUCHPAD) {
            var lastX = 0f
            var lastY = 0f
            var totalMove = 0f
            view.setOnTouchListener { _, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        lastX = event.rawX
                        lastY = event.rawY
                        totalMove = 0f
                        view.isPressedActive = true
                        haptic.tick(settings.hapticEnabled)
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = (event.rawX - lastX) * settings.touchpadSensitivity
                        val dy = (event.rawY - lastY) * settings.touchpadSensitivity
                        lastX = event.rawX
                        lastY = event.rawY
                        totalMove += abs(dx) + abs(dy)
                        moveCrosshairBy(dx, dy)
                        true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        view.isPressedActive = false
                        if (totalMove < dpF(8f)) {
                            // Short tap on touchpad performs a left click at crosshair
                            val ok = InputBridge.performMouseAction(
                                MouseAction.LEFT_CLICK,
                                crosshairX,
                                crosshairY,
                                settings.rightClickMode,
                                dpF(settings.scrollDistanceDp.toFloat())
                            )
                            if (!ok) warnAccessibilityMissing()
                        }
                        true
                    }
                    else -> false
                }
            }
            return
        }

        view.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    view.isPressedActive = true
                    haptic.tick(settings.hapticEnabled)
                    when (btn.kind) {
                        ButtonKind.KEY -> {
                            if (btn.isToggle) {
                                val nowOn = btn.id !in toggledKeys
                                if (nowOn) {
                                    toggledKeys.add(btn.id)
                                    view.isToggleLocked = true
                                    val ok = InputBridge.keyDown(
                                        btn.keyCode,
                                        repeatEnabled = false,
                                        repeatDelayMs = settings.repeatDelayMs,
                                        repeatIntervalMs = settings.repeatIntervalMs
                                    )
                                    if (!ok) warnImeMissing()
                                } else {
                                    toggledKeys.remove(btn.id)
                                    view.isToggleLocked = false
                                    InputBridge.keyUp(btn.keyCode)
                                }
                            } else {
                                val ok = InputBridge.keyDown(
                                    btn.keyCode,
                                    repeatEnabled = settings.keyRepeatEnabled,
                                    repeatDelayMs = settings.repeatDelayMs,
                                    repeatIntervalMs = settings.repeatIntervalMs
                                )
                                if (!ok) warnImeMissing()
                            }
                        }
                        ButtonKind.COMBO -> {
                            val ok = InputBridge.sendCombo(btn.comboKeys)
                            if (!ok) warnImeMissing()
                        }
                        ButtonKind.MOUSE -> {
                            if (btn.mouseAction == MouseAction.DRAG_LOCK) {
                                toggleDragLock(view)
                            } else {
                                val ok = InputBridge.performMouseAction(
                                    btn.mouseAction,
                                    crosshairX,
                                    crosshairY,
                                    settings.rightClickMode,
                                    dpF(settings.scrollDistanceDp.toFloat())
                                )
                                if (!ok) warnAccessibilityMissing()
                            }
                        }
                        ButtonKind.TOUCHPAD -> Unit
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    view.isPressedActive = false
                    if (btn.kind == ButtonKind.KEY && !btn.isToggle) {
                        InputBridge.keyUp(btn.keyCode)
                    }
                    true
                }
                else -> false
            }
        }
    }

    private fun toggleDragLock(view: OverlayButtonView) {
        if (!InputBridge.isAccessibilityConnected) {
            warnAccessibilityMissing()
            return
        }
        isDragLocked = !isDragLocked
        view.isToggleLocked = isDragLocked
        crosshairView?.isDragging = isDragLocked
        if (isDragLocked) {
            InputBridge.startDrag(crosshairX, crosshairY)
            toastShort("درگ‌لاک فعال شد — تاچ‌پد را بکشید")
        } else {
            InputBridge.endDrag(crosshairX, crosshairY)
            toastShort("درگ‌لاک رها شد")
        }
    }

    private fun updateButtonInProfile(updatedBtn: OverlayButton) {
        val list = activeProfile.buttons.toMutableList()
        val idx = list.indexOfFirst { it.id == updatedBtn.id }
        if (idx >= 0) list[idx] = updatedBtn else list.add(updatedBtn)
        activeProfile = activeProfile.copy(buttons = list)
        storage.saveOrUpdateProfile(activeProfile)
    }

    private fun cycleProfile() {
        val profiles = storage.loadProfiles()
        if (profiles.isEmpty()) return
        val curIdx = profiles.indexOfFirst { it.id == activeProfile.id }
        val next = profiles[(curIdx + 1) % profiles.size]
        releaseAllStates()
        activeProfile = next
        storage.setActiveProfileId(next.id)
        refreshAllOverlayViews()
        toastShort("پروفایل: ${next.name}")
    }

    private fun releaseAllStates() {
        InputBridge.releaseAllKeys()
        toggledKeys.clear()
        if (isDragLocked) {
            InputBridge.endDrag(crosshairX, crosshairY)
            isDragLocked = false
        }
        crosshairView?.isDragging = false
    }

    private fun warnImeMissing() {
        val now = System.currentTimeMillis()
        if (now - lastToastMs < 2500L) return
        lastToastMs = now
        val msg = if (!PermissionHelper.isImeSelected(this)) {
            "ابتدا «کیبورد شفاف» را به‌عنوان کیبورد سیستم انتخاب کنید (دکمه کیبورد روی نوار)"
        } else {
            "فیلد ورودی VNC فعال نیست — آیکون کیبورد داخل VNC Viewer را بزنید"
        }
        toastShort(msg)
    }

    private fun warnAccessibilityMissing() {
        val now = System.currentTimeMillis()
        if (now - lastToastMs < 2500L) return
        lastToastMs = now
        toastShort("برای کار کردن کلیدهای موس، سرویس دسترس‌پذیری را فعال کنید")
    }

    private fun toastShort(msg: String) {
        mainHandler.post { Toast.makeText(this, msg, Toast.LENGTH_SHORT).show() }
    }

    private fun addViewSafe(view: View, params: WindowManager.LayoutParams) {
        runCatching { windowManager.addView(view, params) }
    }

    private fun updateViewSafe(view: View, params: WindowManager.LayoutParams) {
        runCatching { windowManager.updateViewLayout(view, params) }
    }

    private fun removeViewSafe(view: View?) {
        if (view != null) {
            runCatching { windowManager.removeView(view) }
        }
    }

    private fun removeAllWindows() {
        clearButtonWindows()
        removeViewSafe(crosshairView)
        crosshairView = null
        removeViewSafe(editToolbarView)
        editToolbarView = null
        removeViewSafe(pillView)
        pillView = null
    }

    companion object {
        const val CHANNEL_ID = "transparent_pad_overlay_channel"
        const val NOTIF_ID = 4107

        const val ACTION_START = "com.transparentpad.app.ACTION_START"
        const val ACTION_STOP = "com.transparentpad.app.ACTION_STOP"
        const val ACTION_TOGGLE_VISIBILITY = "com.transparentpad.app.ACTION_TOGGLE_VISIBILITY"
        const val ACTION_RELOAD = "com.transparentpad.app.ACTION_RELOAD"
        const val ACTION_ENTER_EDIT = "com.transparentpad.app.ACTION_ENTER_EDIT"

        fun start(context: Context, action: String = ACTION_START) {
            val intent = Intent(context, OverlayService::class.java).apply { this.action = action }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }
}
