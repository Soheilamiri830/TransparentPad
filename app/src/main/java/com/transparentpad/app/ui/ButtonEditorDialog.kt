package com.transparentpad.app.ui

import android.app.AlertDialog
import android.content.Context
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.CheckBox
import android.widget.EditText
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.TextView
import com.transparentpad.app.R
import com.transparentpad.app.model.ButtonKind
import com.transparentpad.app.model.ButtonShape
import com.transparentpad.app.model.KeyCatalog
import com.transparentpad.app.model.MouseAction
import com.transparentpad.app.model.OverlayButton

object ButtonEditorDialog {
    fun show(
        context: Context,
        existing: OverlayButton?,
        useOverlayWindowType: Boolean,
        onSave: (OverlayButton) -> Unit,
        onDelete: (() -> Unit)? = null,
        onDuplicate: ((OverlayButton) -> Unit)? = null
    ) {
        val themedCtx = ContextThemeWrapper(context, R.style.Theme_TransparentPad)
        val view = LayoutInflater.from(themedCtx).inflate(R.layout.dialog_edit_button, null)

        val etLabel = view.findViewById<EditText>(R.id.etLabel)
        val spinnerKind = view.findViewById<Spinner>(R.id.spinnerKind)
        val tvActionLabel = view.findViewById<TextView>(R.id.tvActionLabel)
        val spinnerAction = view.findViewById<Spinner>(R.id.spinnerAction)
        val cbToggle = view.findViewById<CheckBox>(R.id.cbToggle)
        val tvWidthLabel = view.findViewById<TextView>(R.id.tvWidthLabel)
        val seekWidth = view.findViewById<SeekBar>(R.id.seekWidth)
        val tvHeightLabel = view.findViewById<TextView>(R.id.tvHeightLabel)
        val seekHeight = view.findViewById<SeekBar>(R.id.seekHeight)
        val tvOpacityLabel = view.findViewById<TextView>(R.id.tvOpacityLabel)
        val seekOpacity = view.findViewById<SeekBar>(R.id.seekOpacity)
        val spinnerShape = view.findViewById<Spinner>(R.id.spinnerShape)
        val spinnerColor = view.findViewById<Spinner>(R.id.spinnerColor)

        val kinds = listOf(
            ButtonKind.KEY to "کلید کیبورد (تکی)",
            ButtonKind.COMBO to "ترکیب کلید (ماکرو)",
            ButtonKind.MOUSE to "کلید موس / اسکرول",
            ButtonKind.TOUCHPAD to "تاچ‌پد مجازی حرکت نشانه‌گر"
        )
        spinnerKind.adapter = ArrayAdapter(
            themedCtx,
            android.R.layout.simple_spinner_dropdown_item,
            kinds.map { it.second }
        )

        val shapes = listOf(
            ButtonShape.ROUNDED_RECT to "مستطیل گرد",
            ButtonShape.CIRCLE to "دایره‌ای",
            ButtonShape.SQUARE to "مربعی"
        )
        spinnerShape.adapter = ArrayAdapter(
            themedCtx,
            android.R.layout.simple_spinner_dropdown_item,
            shapes.map { it.second }
        )

        val colors = KeyCatalog.colorPalette
        spinnerColor.adapter = ArrayAdapter(
            themedCtx,
            android.R.layout.simple_spinner_dropdown_item,
            colors.map { it.first }
        )

        val base = existing ?: OverlayButton(
            label = "W",
            kind = ButtonKind.KEY,
            keyCode = android.view.KeyEvent.KEYCODE_W,
            xFraction = 0.5f,
            yFraction = 0.5f
        )

        etLabel.setText(base.label)
        cbToggle.isChecked = base.isToggle

        seekWidth.progress = (base.widthDp - 36).coerceIn(0, 140)
        seekHeight.progress = (base.heightDp - 36).coerceIn(0, 140)
        tvWidthLabel.text = "عرض: ${36 + seekWidth.progress}dp"
        tvHeightLabel.text = "ارتفاع: ${36 + seekHeight.progress}dp"
        seekWidth.setOnSeekBarChangeListener(simpleSeek { p -> tvWidthLabel.text = "عرض: ${36 + p}dp" })
        seekHeight.setOnSeekBarChangeListener(simpleSeek { p -> tvHeightLabel.text = "ارتفاع: ${36 + p}dp" })

        seekOpacity.progress = base.opacityPercent
        val updateOpacityText = { p: Int ->
            tvOpacityLabel.text = if (p == 0) "شفافیت اختصاصی: پیش‌فرض برنامه" else "شفافیت اختصاصی: $p%"
        }
        updateOpacityText(base.opacityPercent)
        seekOpacity.setOnSeekBarChangeListener(simpleSeek(updateOpacityText))

        spinnerKind.setSelection(kinds.indexOfFirst { it.first == base.kind }.coerceAtLeast(0))
        spinnerShape.setSelection(shapes.indexOfFirst { it.first == base.shape }.coerceAtLeast(0))
        spinnerColor.setSelection(colors.indexOfFirst { it.second == base.colorHex }.coerceAtLeast(0))

        var actionLabels = listOf<String>()
        var isFirstBind = true

        fun populateActions(kind: ButtonKind) {
            when (kind) {
                ButtonKind.KEY -> {
                    tvActionLabel.visibility = View.VISIBLE
                    spinnerAction.visibility = View.VISIBLE
                    cbToggle.visibility = View.VISIBLE
                    tvActionLabel.text = "انتخاب کلید کیبورد"
                    actionLabels = KeyCatalog.allKeys.map { "${it.label}  (${it.category})" }
                    spinnerAction.adapter = ArrayAdapter(themedCtx, android.R.layout.simple_spinner_dropdown_item, actionLabels)
                    val idx = KeyCatalog.allKeys.indexOfFirst { it.keyCode == base.keyCode }.coerceAtLeast(0)
                    spinnerAction.setSelection(idx)
                }
                ButtonKind.COMBO -> {
                    tvActionLabel.visibility = View.VISIBLE
                    spinnerAction.visibility = View.VISIBLE
                    cbToggle.visibility = View.GONE
                    tvActionLabel.text = "انتخاب ترکیب کلید آماده"
                    actionLabels = KeyCatalog.comboPresets.map { "${it.label}  (${it.description})" }
                    spinnerAction.adapter = ArrayAdapter(themedCtx, android.R.layout.simple_spinner_dropdown_item, actionLabels)
                    val idx = KeyCatalog.comboPresets.indexOfFirst { it.keys == base.comboKeys }.coerceAtLeast(0)
                    spinnerAction.setSelection(idx)
                }
                ButtonKind.MOUSE -> {
                    tvActionLabel.visibility = View.VISIBLE
                    spinnerAction.visibility = View.VISIBLE
                    cbToggle.visibility = View.VISIBLE
                    tvActionLabel.text = "انتخاب عمل موس"
                    actionLabels = MouseAction.entries.map { "${it.labelFa} (${it.shortLabel})" }
                    spinnerAction.adapter = ArrayAdapter(themedCtx, android.R.layout.simple_spinner_dropdown_item, actionLabels)
                    spinnerAction.setSelection(MouseAction.entries.indexOf(base.mouseAction).coerceAtLeast(0))
                }
                ButtonKind.TOUCHPAD -> {
                    tvActionLabel.visibility = View.GONE
                    spinnerAction.visibility = View.GONE
                    cbToggle.visibility = View.GONE
                }
            }
        }

        populateActions(base.kind)
        spinnerKind.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, v: View?, position: Int, id: Long) {
                if (isFirstBind) {
                    isFirstBind = false
                    return
                }
                val selectedKind = kinds[position].first
                populateActions(selectedKind)
                if (existing == null) {
                    when (selectedKind) {
                        ButtonKind.KEY -> etLabel.setText(KeyCatalog.allKeys.firstOrNull()?.label ?: "W")
                        ButtonKind.COMBO -> etLabel.setText(KeyCatalog.comboPresets.firstOrNull()?.label ?: "Ctrl+C")
                        ButtonKind.MOUSE -> etLabel.setText(MouseAction.LEFT_CLICK.shortLabel)
                        ButtonKind.TOUCHPAD -> etLabel.setText("PAD")
                    }
                }
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        fun buildResult(keepId: Boolean): OverlayButton {
            val selectedKind = kinds[spinnerKind.selectedItemPosition].first
            val selectedShape = shapes[spinnerShape.selectedItemPosition].first
            val selectedColor = colors[spinnerColor.selectedItemPosition].second
            val wDp = 36 + seekWidth.progress
            val hDp = 36 + seekHeight.progress
            val opacity = seekOpacity.progress

            var keyCode = base.keyCode
            var comboKeys = base.comboKeys
            var mouseAction = base.mouseAction
            var fallbackLabel = "KEY"

            when (selectedKind) {
                ButtonKind.KEY -> {
                    val entry = KeyCatalog.allKeys.getOrElse(spinnerAction.selectedItemPosition) { KeyCatalog.allKeys.first() }
                    keyCode = entry.keyCode
                    comboKeys = emptyList()
                    fallbackLabel = entry.label
                }
                ButtonKind.COMBO -> {
                    val preset = KeyCatalog.comboPresets.getOrElse(spinnerAction.selectedItemPosition) { KeyCatalog.comboPresets.first() }
                    comboKeys = preset.keys
                    keyCode = 0
                    fallbackLabel = preset.label
                }
                ButtonKind.MOUSE -> {
                    mouseAction = MouseAction.entries.getOrElse(spinnerAction.selectedItemPosition) { MouseAction.LEFT_CLICK }
                    keyCode = 0
                    comboKeys = emptyList()
                    fallbackLabel = mouseAction.shortLabel
                }
                ButtonKind.TOUCHPAD -> {
                    keyCode = 0
                    comboKeys = emptyList()
                    fallbackLabel = "PAD"
                }
            }

            val finalLabel = etLabel.text?.toString()?.trim().orEmpty().ifBlank { fallbackLabel }
            return if (keepId) {
                base.copy(
                    label = finalLabel,
                    kind = selectedKind,
                    keyCode = keyCode,
                    comboKeys = comboKeys,
                    mouseAction = mouseAction,
                    widthDp = wDp,
                    heightDp = hDp,
                    shape = selectedShape,
                    colorHex = selectedColor,
                    opacityPercent = opacity,
                    isToggle = cbToggle.isChecked && (selectedKind == ButtonKind.KEY || selectedKind == ButtonKind.MOUSE)
                )
            } else {
                base.copy(
                    id = java.util.UUID.randomUUID().toString(),
                    label = finalLabel,
                    kind = selectedKind,
                    keyCode = keyCode,
                    comboKeys = comboKeys,
                    mouseAction = mouseAction,
                    xFraction = (base.xFraction + 0.06f).coerceIn(0.05f, 0.95f),
                    yFraction = (base.yFraction + 0.06f).coerceIn(0.05f, 0.95f),
                    widthDp = wDp,
                    heightDp = hDp,
                    shape = selectedShape,
                    colorHex = selectedColor,
                    opacityPercent = opacity,
                    isToggle = cbToggle.isChecked && (selectedKind == ButtonKind.KEY || selectedKind == ButtonKind.MOUSE)
                )
            }
        }

        val builder = AlertDialog.Builder(themedCtx)
            .setTitle(if (existing == null) "افزودن کلید جدید" else "ویرایش کلید «${existing.label}»")
            .setView(view)
            .setPositiveButton("ذخیره") { _, _ -> onSave(buildResult(keepId = true)) }
            .setNegativeButton("انصراف", null)

        if (existing != null && onDelete != null) {
            builder.setNeutralButton("حذف") { _, _ -> onDelete() }
        } else if (existing != null && onDuplicate != null) {
            builder.setNeutralButton("کپی") { _, _ -> onDuplicate(buildResult(keepId = false)) }
        }

        val dialog = builder.create()
        if (useOverlayWindowType) {
            dialog.window?.setType(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY)
        }
        dialog.show()
    }

    private fun simpleSeek(onChange: (Int) -> Unit) = object : SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
            onChange(progress)
        }
        override fun onStartTrackingTouch(seekBar: SeekBar?) {}
        override fun onStopTrackingTouch(seekBar: SeekBar?) {}
    }
}
