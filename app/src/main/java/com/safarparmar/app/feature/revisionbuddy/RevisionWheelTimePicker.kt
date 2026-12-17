package com.safarparmar.app.feature.revisionbuddy

import android.app.Dialog
import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Build
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.NumberPicker
import android.widget.TextView
import com.safarparmar.app.R
import java.text.DateFormatSymbols
import java.time.LocalTime
import java.util.Locale

internal fun revisionWheelHour(hour: Int, afternoon: Boolean): Int = hour % 12 + if (afternoon) 12 else 0

private fun pickerDark(context: Context) =
    context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES

private class WheelPalette(dark: Boolean) {
    val paper = Color.parseColor(if (dark) "#241D2F" else "#FFFBF7")
    val ink = Color.parseColor(if (dark) "#F4EDF9" else "#352342")
    val muted = Color.parseColor(if (dark) "#C5B7D2" else "#796A87")
    val action = Color.parseColor(if (dark) "#BD9AE8" else "#7146AB")
    val onAction = Color.parseColor(if (dark) "#291A3C" else "#FFFFFF")
}

private fun rounded(fill: Int, radius: Float) = GradientDrawable().apply {
    setColor(fill); cornerRadius = radius
}

private fun softButton(context: Context, label: String, fill: Int, ink: Int): Button {
    val density = context.resources.displayMetrics.density
    return Button(context).apply {
        text = label; isAllCaps = false; setSingleLine(true)
        textSize = 14f; setTextColor(ink)
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        minWidth = 0; minimumWidth = 0; minHeight = 0; minimumHeight = 0
        setPadding((8 * density).toInt(), 0, (8 * density).toInt(), 0)
        stateListAnimator = null; elevation = 0f; backgroundTintList = null
        background = RippleDrawable(ColorStateList.valueOf((ink and 0x00FFFFFF) or 0x18000000),
            rounded(fill, 24 * density), rounded(Color.WHITE, 24 * density))
    }
}

/** The real picker and Titli practice share this same soft, model-free wheel view. */
internal fun revisionTimeWheels(context: Context, initial: LocalTime,
    isDark: Boolean = pickerDark(context)): Pair<LinearLayout, () -> LocalTime> {
    val themed = ContextThemeWrapper(context,
        if (isDark) R.style.RevisionWheelDialogDark else R.style.RevisionWheelDialogLight)
    val c = WheelPalette(isDark)
    val density = themed.resources.displayMetrics.density
    fun dp(value: Int) = (value * density).toInt()
    val military = android.text.format.DateFormat.is24HourFormat(context)
    // One plain wheel row inside the dialog; no inner cards, bands or presets.
    val content = LinearLayout(themed).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER
        setPadding(dp(8), 0, dp(8), 0)
    }
    fun wheel(min: Int, max: Int, value: Int) = NumberPicker(themed).apply {
        minValue = min; maxValue = max; this.value = value
        wrapSelectorWheel = true
        descendantFocusability = NumberPicker.FOCUS_BLOCK_DESCENDANTS
        if (Build.VERSION.SDK_INT >= 29) {
            textColor = c.ink
            textSize = 20f * themed.resources.displayMetrics.scaledDensity
            selectionDividerHeight = dp(1)
        }
        layoutParams = LinearLayout.LayoutParams(0, dp(184), 1f)
        content.addView(this)
    }
    val hour = wheel(if (military) 0 else 1, if (military) 23 else 12,
        if (military) initial.hour else (initial.hour % 12).let { if (it == 0) 12 else it })
    hour.contentDescription = themed.getString(R.string.revision_wheel_hour)
    val minute = wheel(0, 59, initial.minute).apply {
        setFormatter { String.format(Locale.getDefault(), "%02d", it) }
        contentDescription = themed.getString(R.string.revision_wheel_minute)
    }
    val period = if (!military) wheel(0, 1, initial.hour / 12).apply {
        displayedValues = DateFormatSymbols.getInstance().amPmStrings
        contentDescription = themed.getString(R.string.revision_wheel_period)
    } else null
    val selectedTime = {
        LocalTime.of(if (military) hour.value else revisionWheelHour(hour.value, period!!.value == 1), minute.value)
    }
    return content to selectedTime
}

internal fun showRevisionWheelTimePicker(context: Context, initial: LocalTime,
    isDark: Boolean = pickerDark(context), onCancel: () -> Unit = {}, onPick: (LocalTime) -> Unit) {
    val (body, selectedTime) = revisionTimeWheels(context, initial, isDark)
    showRevisionPickerDialog(body, R.string.revision_wheel_title, isDark, onCancel = onCancel) { onPick(selectedTime()) }
}

/** Shared neutral dialog shell: date and time differ only in their selection control. */
internal fun showRevisionPickerDialog(body: View, title: Int, isDark: Boolean,
    horizontalPadding: Int = 20, onCancel: () -> Unit = {}, onConfirm: () -> Unit) {
    val themed = body.context
    val c = WheelPalette(isDark)
    val density = themed.resources.displayMetrics.density
    fun dp(value: Int) = (value * density).toInt()
    // Cancel button, back and an outside tap all count as a cancel; Done does not.
    val dialog = Dialog(themed).apply { setCanceledOnTouchOutside(true); setOnCancelListener { onCancel() } }
    val root = LinearLayout(themed).apply {
        orientation = LinearLayout.VERTICAL
        background = rounded(c.paper, dp(28).toFloat())
        setPadding(dp(horizontalPadding), dp(22), dp(horizontalPadding), dp(20))
    }
    root.addView(TextView(themed).apply {
        text = themed.getString(title)
        textSize = 21f; setTextColor(c.ink)
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        setPadding(dp(2), 0, 0, dp(16))
    })
    root.addView(body)
    val actions = LinearLayout(themed).apply { setPadding(0, dp(20), 0, 0) }
    actions.addView(softButton(themed, themed.getString(android.R.string.cancel), Color.TRANSPARENT, c.muted).apply {
        layoutParams = LinearLayout.LayoutParams(0, dp(50), 1f).apply { rightMargin = dp(10) }
        setOnClickListener { dialog.cancel() }
    })
    actions.addView(softButton(themed, themed.getString(R.string.revision_buddy_done), c.action, c.onAction).apply {
        textSize = 16f
        layoutParams = LinearLayout.LayoutParams(0, dp(50), 2f)
        setOnClickListener { onConfirm(); dialog.dismiss() }
    })
    root.addView(actions)
    dialog.setContentView(root)
    dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
    dialog.show()
    dialog.window?.apply {
        setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        setLayout(minOf(context.resources.displayMetrics.widthPixels - dp(32), dp(400)), ViewGroup.LayoutParams.WRAP_CONTENT)
        setGravity(Gravity.CENTER)
    }
}
