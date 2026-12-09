package com.safarparmar.app.ui.studyplanner.components

import androidx.compose.ui.res.stringResource
import com.safarparmar.app.R

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Density

/**
 * Shared "type a name, confirm" dialog — used by both the live Syllabus screen (which
 * mutates a real saved plan) and the Create-Plan wizard's manual topic-tree step (which
 * only touches in-memory draft state). Neither caller's mutation logic lives here; it's
 * purely a `(String) -> Unit` callback, so both flows share one look with zero coupling.
 * [confirmLabel] defaults to "Save" (renaming an existing item) — pass "Add" when creating
 * a brand-new one.
 */
@Composable
fun TextInputDialog(
    title: String,
    label: String,
    onDismiss: () -> Unit,
    initialValue: String = "",
    confirmLabel: String = "Save",
    emptyHint: String = "Please type a name first",
    validationMessage: (String) -> String? = { null },
    onConfirm: (String) -> Unit,
) {
    var text by remember(initialValue) { mutableStateOf(initialValue) }
    val trimmed = text.trim()
    val issue = validationMessage(trimmed)
    val canSave = trimmed.length >= 2 && issue == null
    PlannerDialog(
        onDismissRequest = onDismiss,
        title = title,
        text = {
            OutlinedTextField(
                text,
                { text = it },
                label = { Text(label) },
                supportingText = { (issue ?: emptyHint.takeIf { trimmed.isEmpty() })?.let { Text(it) } },
                isError = issue != null,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(
                    onDone = { if (canSave) onConfirm(trimmed) },
                ),
            )
        },
        dismissButton = {
            PlannerDialogTextAction(stringResource(R.string.common_cancel), onClick = onDismiss)
        },
        confirmButton = {
            PlannerDialogAction(
                text = confirmLabel,
                onClick = { onConfirm(trimmed) },
                enabled = canSave,
            )
        },
    )
}
