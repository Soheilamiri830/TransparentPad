package com.transparentpad.app.ui

import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.SeekBar
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.transparentpad.app.bridge.InputBridge
import com.transparentpad.app.data.StorageManager
import com.transparentpad.app.databinding.ActivitySettingsBinding
import com.transparentpad.app.model.AppSettings
import com.transparentpad.app.model.RightClickMode
import com.transparentpad.app.service.OverlayService
import java.util.Locale

class SettingsActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySettingsBinding
    private lateinit var storage: StorageManager
    private lateinit var settings: AppSettings

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        storage = StorageManager(this)
        settings = storage.loadSettings()

        bindValues()
        setupListeners()
    }

    private fun bindValues() {
        binding.seekOpacity.progress = (settings.globalOpacityPercent - 10).coerceIn(0, 85)
        binding.tvOpacity.text = "شفافیت کلیدها: ${settings.globalOpacityPercent}%"

        binding.seekScale.progress = (settings.buttonScalePercent - 65).coerceIn(0, 85)
        binding.tvScale.text = "مقیاس اندازه کلیدها: ${settings.buttonScalePercent}%"

        binding.swHaptic.isChecked = settings.hapticEnabled
        binding.swKeepAwake.isChecked = settings.keepScreenAwake

        binding.swKeyRepeat.isChecked = settings.keyRepeatEnabled
        binding.seekRepeatDelay.progress = (settings.repeatDelayMs - 100).coerceIn(0, 700)
        binding.tvRepeatDelay.text = "تأخیر شروع تکرار: ${settings.repeatDelayMs}ms"
        binding.seekRepeatInterval.progress = (settings.repeatIntervalMs - 20).coerceIn(0, 200)
        binding.tvRepeatInterval.text = "فاصله بین تکرارها: ${settings.repeatIntervalMs}ms"

        val rcModes = RightClickMode.entries
        binding.spinnerRightClick.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            rcModes.map { it.labelFa }
        )
        binding.spinnerRightClick.setSelection(rcModes.indexOf(settings.rightClickMode).coerceAtLeast(0))

        binding.swCrosshair.isChecked = settings.showCrosshair
        binding.seekScrollDist.progress = (settings.scrollDistanceDp - 40).coerceIn(0, 300)
        binding.tvScrollDist.text = "مسافت هر اسکرول: ${settings.scrollDistanceDp}dp"

        binding.seekSensitivity.progress = ((settings.touchpadSensitivity - 0.6f) * 10f).toInt().coerceIn(0, 34)
        binding.tvSensitivity.text = String.format(Locale.US, "حساسیت تاچ‌پد: %.1fx", settings.touchpadSensitivity)

        binding.swAutoHideKb.isChecked = settings.autoHideOnPhysicalKeyboard
        binding.swAutoHideMouse.isChecked = settings.autoHideOnPhysicalMouse
    }

    private fun setupListeners() {
        binding.btnBack.setOnClickListener { finish() }

        binding.seekOpacity.setOnSeekBarChangeListener(seek { p ->
            binding.tvOpacity.text = "شفافیت کلیدها: ${10 + p}%"
        })
        binding.seekScale.setOnSeekBarChangeListener(seek { p ->
            binding.tvScale.text = "مقیاس اندازه کلیدها: ${65 + p}%"
        })
        binding.seekRepeatDelay.setOnSeekBarChangeListener(seek { p ->
            binding.tvRepeatDelay.text = "تأخیر شروع تکرار: ${100 + p}ms"
        })
        binding.seekRepeatInterval.setOnSeekBarChangeListener(seek { p ->
            binding.tvRepeatInterval.text = "فاصله بین تکرارها: ${20 + p}ms"
        })
        binding.seekScrollDist.setOnSeekBarChangeListener(seek { p ->
            binding.tvScrollDist.text = "مسافت هر اسکرول: ${40 + p}dp"
        })
        binding.seekSensitivity.setOnSeekBarChangeListener(seek { p ->
            val sens = 0.6f + p / 10f
            binding.tvSensitivity.text = String.format(Locale.US, "حساسیت تاچ‌پد: %.1fx", sens)
        })

        binding.btnExportJson.setOnClickListener {
            val json = storage.exportAllJson()
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("TransparentPad Backup", json))
            Toast.makeText(this, "پشتیبان JSON در کلیپ‌بورد کپی شد", Toast.LENGTH_SHORT).show()
        }

        binding.btnImportJson.setOnClickListener {
            val et = EditText(this).apply {
                hint = "متن JSON پشتیبان را اینجا جایگذاری کنید"
                minLines = 5
                setPadding(32, 24, 32, 24)
            }
            AlertDialog.Builder(this)
                .setTitle("ورود تنظیمات و پروفایل‌ها از JSON")
                .setView(et)
                .setPositiveButton("اعمال") { _, _ ->
                    val raw = et.text?.toString().orEmpty()
                    if (storage.importAllJson(raw)) {
                        settings = storage.loadSettings()
                        bindValues()
                        if (InputBridge.isOverlayRunning) {
                            OverlayService.start(this, OverlayService.ACTION_RELOAD)
                        }
                        Toast.makeText(this, "با موفقیت بازیابی شد", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(this, "ساختار JSON نامعتبر است", Toast.LENGTH_SHORT).show()
                    }
                }
                .setNegativeButton("انصراف", null)
                .show()
        }

        binding.btnSaveSettings.setOnClickListener {
            val updated = settings.copy(
                globalOpacityPercent = 10 + binding.seekOpacity.progress,
                buttonScalePercent = 65 + binding.seekScale.progress,
                hapticEnabled = binding.swHaptic.isChecked,
                keepScreenAwake = binding.swKeepAwake.isChecked,
                keyRepeatEnabled = binding.swKeyRepeat.isChecked,
                repeatDelayMs = 100 + binding.seekRepeatDelay.progress,
                repeatIntervalMs = 20 + binding.seekRepeatInterval.progress,
                rightClickMode = RightClickMode.entries.getOrElse(binding.spinnerRightClick.selectedItemPosition) {
                    RightClickMode.TWO_FINGER_TAP
                },
                showCrosshair = binding.swCrosshair.isChecked,
                scrollDistanceDp = 40 + binding.seekScrollDist.progress,
                touchpadSensitivity = 0.6f + binding.seekSensitivity.progress / 10f,
                autoHideOnPhysicalKeyboard = binding.swAutoHideKb.isChecked,
                autoHideOnPhysicalMouse = binding.swAutoHideMouse.isChecked
            )
            storage.saveSettings(updated)
            if (InputBridge.isOverlayRunning) {
                OverlayService.start(this, OverlayService.ACTION_RELOAD)
            }
            Toast.makeText(this, "تنظیمات ذخیره و اعمال شد", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    private fun seek(onChange: (Int) -> Unit) = object : SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) = onChange(progress)
        override fun onStartTrackingTouch(seekBar: SeekBar?) {}
        override fun onStopTrackingTouch(seekBar: SeekBar?) {}
    }
}
