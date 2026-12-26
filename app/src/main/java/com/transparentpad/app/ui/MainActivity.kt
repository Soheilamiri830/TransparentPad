package com.transparentpad.app.ui

import android.Manifest
import android.app.AlertDialog
import android.content.Intent
import android.content.res.ColorStateList
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.transparentpad.app.R
import com.transparentpad.app.bridge.DeviceMonitor
import com.transparentpad.app.bridge.InputBridge
import com.transparentpad.app.data.StorageManager
import com.transparentpad.app.databinding.ActivityMainBinding
import com.transparentpad.app.model.OverlayProfile
import com.transparentpad.app.service.OverlayService
import com.transparentpad.app.util.PermissionHelper
import java.util.UUID

class MainActivity : AppCompatActivity(), InputBridge.StateListener {

    private lateinit var binding: ActivityMainBinding
    private lateinit var storage: StorageManager
    private lateinit var deviceMonitor: DeviceMonitor

    private var profiles: MutableList<OverlayProfile> = mutableListOf()
    private var suppressSpinnerEvent = false

    private val notifPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ ->
        startOverlayIfPermitted()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        storage = StorageManager(this)
        deviceMonitor = DeviceMonitor(this)

        setupClicks()
        loadProfilesIntoSpinner()
    }

    override fun onResume() {
        super.onResume()
        InputBridge.addListener(this)
        deviceMonitor.start()
        loadProfilesIntoSpinner()
        refreshUi()
    }

    override fun onPause() {
        InputBridge.removeListener(this)
        deviceMonitor.stop()
        super.onPause()
    }

    override fun onBridgeStateChanged() {
        runOnUiThread { refreshUi() }
    }

    private fun setupClicks() {
        binding.btnOpenSettings.setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }

        binding.btnOpenTester.setOnClickListener {
            startActivity(Intent(this, TesterActivity::class.java))
        }

        binding.btnToggleOverlay.setOnClickListener {
            if (InputBridge.isOverlayRunning) {
                OverlayService.start(this, OverlayService.ACTION_STOP)
            } else {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    !PermissionHelper.hasNotificationPermission(this)
                ) {
                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    startOverlayIfPermitted()
                }
            }
        }

        binding.btnEditOverlay.setOnClickListener {
            if (!PermissionHelper.hasOverlayPermission(this)) {
                Toast.makeText(this, "ابتدا مجوز «نمایش روی برنامه‌های دیگر» را فعال کنید", Toast.LENGTH_SHORT).show()
                PermissionHelper.openOverlaySettings(this)
                return@setOnClickListener
            }
            OverlayService.start(this, OverlayService.ACTION_ENTER_EDIT)
            Toast.makeText(this, "حالت چیدمان زنده فعال شد — کلیدها را بکشید یا لمس کنید", Toast.LENGTH_SHORT).show()
        }

        binding.btnPermOverlay.setOnClickListener {
            PermissionHelper.openOverlaySettings(this)
        }

        binding.btnPermIme.setOnClickListener {
            PermissionHelper.openImeSettings(this)
        }

        binding.btnSelectIme.setOnClickListener {
            if (!PermissionHelper.isImeEnabled(this)) {
                Toast.makeText(this, "ابتدا «کیبورد شفاف» را در تنظیمات کیبورد فعال کنید", Toast.LENGTH_SHORT).show()
                PermissionHelper.openImeSettings(this)
            } else {
                PermissionHelper.showImePicker(this)
            }
        }

        binding.btnPermAccessibility.setOnClickListener {
            PermissionHelper.openAccessibilitySettings(this)
        }

        binding.btnNewProfile.setOnClickListener { showCreateProfileDialog() }

        binding.btnResetProfile.setOnClickListener {
            val active = storage.getActiveProfile()
            AlertDialog.Builder(this)
                .setTitle("بازنشانی پروفایل")
                .setMessage("آیا مطمئن هستید که می‌خواهید چیدمان «${active.name}» به حالت پیش‌فرض برگردد؟")
                .setPositiveButton("بازنشانی") { _, _ ->
                    storage.resetProfile(active.id)
                    loadProfilesIntoSpinner()
                    reloadServiceIfRunning()
                    Toast.makeText(this, "چیدمان بازنشانی شد", Toast.LENGTH_SHORT).show()
                }
                .setNegativeButton("انصراف", null)
                .show()
        }

        binding.btnDeleteProfile.setOnClickListener {
            val active = storage.getActiveProfile()
            if (active.builtIn) {
                Toast.makeText(this, "پروفایل پیش‌فرض قابل حذف نیست", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            AlertDialog.Builder(this)
                .setTitle("حذف پروفایل")
                .setMessage("پروفایل «${active.name}» حذف شود؟")
                .setPositiveButton("حذف") { _, _ ->
                    if (storage.deleteProfile(active.id)) {
                        loadProfilesIntoSpinner()
                        reloadServiceIfRunning()
                        Toast.makeText(this, "حذف شد", Toast.LENGTH_SHORT).show()
                    }
                }
                .setNegativeButton("انصراف", null)
                .show()
        }
    }

    private fun startOverlayIfPermitted() {
        if (!PermissionHelper.hasOverlayPermission(this)) {
            Toast.makeText(this, "لطفاً مجوز نمایش روی برنامه‌های دیگر را فعال کنید", Toast.LENGTH_LONG).show()
            PermissionHelper.openOverlaySettings(this)
            return
        }
        OverlayService.start(this, OverlayService.ACTION_START)
        if (!PermissionHelper.isImeSelected(this)) {
            Toast.makeText(
                this,
                "نکته: برای کار کردن نگه‌داشتن کلیدها در VNC، «کیبورد شفاف» را به‌عنوان کیبورد فعال انتخاب کنید",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun loadProfilesIntoSpinner() {
        profiles = storage.loadProfiles()
        val activeId = storage.getActiveProfileId()
        suppressSpinnerEvent = true
        binding.spinnerProfile.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            profiles.map { it.name }
        )
        val idx = profiles.indexOfFirst { it.id == activeId }.coerceAtLeast(0)
        binding.spinnerProfile.setSelection(idx)
        suppressSpinnerEvent = false
        updateProfileSummary(profiles.getOrNull(idx))

        binding.spinnerProfile.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, v: View?, position: Int, id: Long) {
                if (suppressSpinnerEvent) return
                val selected = profiles.getOrNull(position) ?: return
                storage.setActiveProfileId(selected.id)
                updateProfileSummary(selected)
                reloadServiceIfRunning()
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
    }

    private fun updateProfileSummary(profile: OverlayProfile?) {
        if (profile == null) return
        val kbCount = profile.buttons.count { it.kind.name == "KEY" || it.kind.name == "COMBO" }
        val mouseCount = profile.buttons.count { it.kind.name == "MOUSE" || it.kind.name == "TOUCHPAD" }
        binding.tvProfileSummary.text = "${profile.buttons.size} دکمه فعال ($kbCount کیبورد • $mouseCount موس/تاچ‌پد)"
        binding.btnDeleteProfile.isEnabled = !profile.builtIn
    }

    private fun showCreateProfileDialog() {
        val input = EditText(this).apply {
            hint = "مثلاً: ماینکرفت VNC"
            setPadding(40, 28, 40, 28)
        }
        AlertDialog.Builder(this)
            .setTitle("ساخت پروفایل جدید (کپی از پروفایل فعلی)")
            .setView(input)
            .setPositiveButton("ایجاد") { _, _ ->
                val name = input.text?.toString()?.trim().orEmpty().ifBlank { "پروفایل سفارشی" }
                val active = storage.getActiveProfile()
                val clone = active.copy(
                    id = UUID.randomUUID().toString(),
                    name = name,
                    builtIn = false
                )
                storage.saveOrUpdateProfile(clone)
                storage.setActiveProfileId(clone.id)
                loadProfilesIntoSpinner()
                reloadServiceIfRunning()
                Toast.makeText(this, "پروفایل «$name» ساخته شد", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("انصراف", null)
            .show()
    }

    private fun reloadServiceIfRunning() {
        if (InputBridge.isOverlayRunning) {
            OverlayService.start(this, OverlayService.ACTION_RELOAD)
        }
    }

    private fun refreshUi() {
        val running = InputBridge.isOverlayRunning
        binding.btnToggleOverlay.text = if (running) "توقف کیبورد شفاف" else "شروع کیبورد شفاف"
        val ctaColor = if (running) R.color.accent_rose else R.color.accent_cyan
        binding.btnToggleOverlay.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(this, ctaColor))
        binding.btnToggleOverlay.setTextColor(
            ContextCompat.getColor(this, if (running) R.color.text_primary else R.color.text_on_accent)
        )

        // Permissions
        val hasOverlay = PermissionHelper.hasOverlayPermission(this)
        binding.tvPermOverlay.text = if (hasOverlay) "فعال ✓" else "نیاز به فعال‌سازی"
        binding.tvPermOverlay.setTextColor(ContextCompat.getColor(this, if (hasOverlay) R.color.accent_emerald else R.color.accent_amber))

        val imeEnabled = PermissionHelper.isImeEnabled(this)
        val imeSelected = PermissionHelper.isImeSelected(this)
        binding.tvPermIme.text = when {
            imeSelected -> "فعال و انتخاب‌شده ✓"
            imeEnabled -> "فعال در تنظیمات — نیاز به انتخاب"
            else -> "نیاز به فعال‌سازی"
        }
        binding.tvPermIme.setTextColor(
            ContextCompat.getColor(
                this,
                when {
                    imeSelected -> R.color.accent_emerald
                    imeEnabled -> R.color.accent_cyan
                    else -> R.color.accent_amber
                }
            )
        )

        val hasA11y = PermissionHelper.isAccessibilityEnabled(this)
        binding.tvPermAccessibility.text = if (hasA11y) "فعال ✓" else "نیاز به فعال‌سازی (برای موس)"
        binding.tvPermAccessibility.setTextColor(ContextCompat.getColor(this, if (hasA11y) R.color.accent_emerald else R.color.accent_amber))

        // Live Hardware Detection
        val dev = InputBridge.deviceStatus
        binding.tvHwKeyboardStatus.text = if (dev.hasPhysicalKeyboard) {
            "کیبورد فیزیکی: متصل ✓ (${dev.keyboardNames.joinToString("، ")})"
        } else {
            "کیبورد فیزیکی: متصل نیست"
        }
        binding.tvHwKeyboardStatus.setTextColor(
            ContextCompat.getColor(this, if (dev.hasPhysicalKeyboard) R.color.accent_emerald else R.color.text_secondary)
        )

        binding.tvHwMouseStatus.text = if (dev.hasPhysicalMouse) {
            "موس / تاچ‌پد فیزیکی: متصل ✓ (${dev.mouseNames.joinToString("، ")})"
        } else {
            "موس / تاچ‌پد فیزیکی: متصل نیست"
        }
        binding.tvHwMouseStatus.setTextColor(
            ContextCompat.getColor(this, if (dev.hasPhysicalMouse) R.color.accent_emerald else R.color.text_secondary)
        )

        binding.tvHwGamepadStatus.text = if (dev.hasGamepad) {
            "گیم‌پد: متصل ✓ (${dev.gamepadNames.joinToString("، ")})"
        } else {
            "گیم‌پد: متصل نیست"
        }
        binding.tvHwGamepadStatus.setTextColor(
            ContextCompat.getColor(this, if (dev.hasGamepad) R.color.accent_cyan else R.color.text_secondary)
        )

        val imeState = when {
            InputBridge.isImeConnected -> "متصل به فیلد فعال ✓"
            imeSelected -> "آماده (در انتظار فوکوس VNC)"
            else -> "انتخاب نشده"
        }
        val mouseState = if (InputBridge.isAccessibilityConnected) "آماده ✓" else "غیرفعال"
        binding.tvServiceReadyStatus.text = "سرویس کلیدها (IME): $imeState  |  سرویس موس: $mouseState"
    }
}
