package com.jetoh.trackdeck.feature.sets

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization

/** The name dialog and the delete confirmation (spec 005, AC-1, AC-2, AC-4). */
@Composable
internal fun SetDialogs(
    state: SetsUiState,
    actions: SetsActions,
) {
    state.nameDialog?.let { NameDialogContent(it, actions) }
    state.deleting?.let { row ->
        AlertDialog(
            onDismissRequest = actions.cancelDelete,
            title = { Text(stringResource(R.string.sets_delete_title, row.name)) },
            text = { Text(stringResource(R.string.sets_delete_body)) },
            confirmButton = {
                TextButton(onClick = actions.confirmDelete) { Text(stringResource(R.string.sets_delete)) }
            },
            dismissButton = {
                TextButton(onClick = actions.cancelDelete) { Text(stringResource(R.string.sets_cancel)) }
            },
        )
    }
}

/** A blank or taken name shows its error under the field, and the dialog stays open (AC-1, AC-2). */
@Composable
private fun NameDialogContent(
    dialog: NameDialog,
    actions: SetsActions,
) {
    var name by rememberSaveable(dialog.renaming?.value) { mutableStateOf(dialog.initialName) }
    val error =
        when (val shown = dialog.error) {
            NameError.Blank -> stringResource(R.string.sets_name_blank)
            is NameError.Taken -> stringResource(R.string.sets_name_taken, shown.name)
            null -> null
        }
    AlertDialog(
        onDismissRequest = actions.dismissName,
        title = {
            Text(stringResource(if (dialog.renaming == null) R.string.sets_new_title else R.string.sets_rename_title))
        },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.sets_name_label)) },
                singleLine = true,
                // Names start each word with a capital by default; the performer can still type lower case (005-T7).
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                isError = error != null,
                supportingText = { error?.let { Text(it) } },
            )
        },
        confirmButton = {
            TextButton(onClick = { actions.submitName(name) }) {
                Text(stringResource(if (dialog.renaming == null) R.string.sets_create else R.string.sets_save))
            }
        },
        dismissButton = {
            TextButton(onClick = actions.dismissName) { Text(stringResource(R.string.sets_cancel)) }
        },
    )
}
