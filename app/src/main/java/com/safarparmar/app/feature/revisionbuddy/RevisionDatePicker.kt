package com.safarparmar.app.feature.revisionbuddy

import android.content.Context
import android.view.ContextThemeWrapper
import android.widget.DatePicker
import com.safarparmar.app.R
import java.time.LocalDate

/** Same native calendar, year selection and minimum-date rule; only its styling changes. */
internal fun showRevisionDatePicker(context: Context, initial: LocalDate, isDark: Boolean,
    onCancel: () -> Unit = {}, onPick: (LocalDate) -> Unit) {
    val themed = ContextThemeWrapper(context,
        if (isDark) R.style.RevisionDateDialogDark else R.style.RevisionDateDialogLight)
    val picker = DatePicker(themed).apply {
        init(initial.year, initial.monthValue - 1, initial.dayOfMonth, null)
        minDate = System.currentTimeMillis()
    }
    showRevisionPickerDialog(picker, R.string.revision_buddy_date, isDark, horizontalPadding = 12, onCancel = onCancel) {
        picker.clearFocus()
        onPick(LocalDate.of(picker.year, picker.month + 1, picker.dayOfMonth))
    }
}
