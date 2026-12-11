package com.jetoh.trackdeck.feature.library

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource

/** "Discard changes?" and "Delete …?" (spec 003, AC-11, AC-13, AC-14). */
@Composable
internal fun EditTrackDialogs(
    state: EditTrackUiState,
    actions: EditTrackActions,
) {
    if (state.askingToDiscard) {
        AlertDialog(
            onDismissRequest = { actions.onAnswerDiscard(false) },
            title = { Text(stringResource(R.string.discard_title)) },
            confirmButton = {
                TextButton(
                    onClick = { actions.onAnswerDiscard(true) },
                ) { Text(stringResource(R.string.discard_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { actions.onAnswerDiscard(false) }) { Text(stringResource(R.string.discard_keep)) }
            },
        )
    }
    state.deleteConfirmation?.let { sets -> DeleteConfirmation(state.saved.title, sets, actions.onAnswerDelete) }
}

@Composable
private fun DeleteConfirmation(
    title: String,
    sets: List<String>,
    onAnswer: (delete: Boolean) -> Unit,
) {
    val body = stringResource(R.string.delete_body)
    val setsLine =
        if (sets.isEmpty()) {
            null
        } else {
            pluralStringResource(R.plurals.delete_sets, sets.size, sets.size.toString(), sets.joinToString(", "))
        }
    AlertDialog(
        // Tapping outside or back is Cancel, the default (AC-13).
        onDismissRequest = { onAnswer(false) },
        title = { Text(stringResource(R.string.delete_title, title)) },
        text = { Text(listOfNotNull(body, setsLine).joinToString("\n\n")) },
        confirmButton = {
            TextButton(onClick = { onAnswer(true) }) { Text(stringResource(R.string.delete_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = { onAnswer(false) }) { Text(stringResource(R.string.delete_cancel)) }
        },
    )
}
