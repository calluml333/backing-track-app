package com.jetoh.trackdeck.feature.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.jetoh.trackdeck.core.domain.library.ImportFailure
import com.jetoh.trackdeck.core.domain.library.ImportFailureReason
import com.jetoh.trackdeck.core.domain.library.ImportState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@Composable
internal fun ImportDialogs(
    import: ImportState,
    snackbar: SnackbarHostState,
    scope: CoroutineScope,
    onResolveDuplicates: (importAnyway: Boolean) -> Unit,
    onCancelImport: () -> Unit,
    onDismissSummary: () -> Unit,
) {
    when (import) {
        is ImportState.AwaitingDuplicateDecision -> {
            DuplicatesDialog(import, onResolveDuplicates, onCancelImport)
        }

        is ImportState.Finished -> {
            if (import.failures.isEmpty()) {
                QuietSummary(import, snackbar, scope, onDismissSummary)
            } else {
                FailuresDialog(import, onDismissSummary)
            }
        }

        ImportState.Idle, is ImportState.Running -> {
            // No dialog: progress shows on the screen itself.
        }
    }
}

@Composable
private fun DuplicatesDialog(
    question: ImportState.AwaitingDuplicateDecision,
    onResolve: (importAnyway: Boolean) -> Unit,
    onCancel: () -> Unit,
) {
    val count = question.duplicates.size
    AlertDialog(
        // Dismissing the question (back, or a tap outside) means Skip, like Cancel (AC-4a).
        onDismissRequest = onCancel,
        title = { Text(pluralStringResource(R.plurals.import_duplicates_title, count, count.toString())) },
        text = {
            LazyColumn {
                items(question.duplicates) { duplicate ->
                    Text(
                        stringResource(R.string.import_duplicate_item, duplicate.originalName, duplicate.existingTitle),
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = { onResolve(false) }) { Text(stringResource(R.string.import_skip_duplicates)) }
        },
        dismissButton = {
            TextButton(onClick = { onResolve(true) }) { Text(stringResource(R.string.import_anyway)) }
        },
    )
}

/**
 * A batch with no failures: a short message, and back to idle. The message is shown from the screen's
 * [scope]: returning to idle removes this composable, which would cancel a message shown from its own effect.
 */
@Composable
private fun QuietSummary(
    finished: ImportState.Finished,
    snackbar: SnackbarHostState,
    scope: CoroutineScope,
    onDismiss: () -> Unit,
) {
    val message = summaryLines(finished).joinToString(". ")
    LaunchedEffect(finished) {
        scope.launch { snackbar.showSnackbar(message) }
        onDismiss()
    }
}

@Composable
private fun FailuresDialog(
    finished: ImportState.Finished,
    onDismiss: () -> Unit,
) {
    val failed = finished.failures.size
    val lines = summaryLines(finished)
    val failures = finished.failures.map { failureText(it) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(pluralStringResource(R.plurals.import_failed_title, failed, failed.toString())) },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(failures) { Text(it) }
                items(lines) { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        },
        confirmButton = { Button(onClick = onDismiss) { Text(stringResource(R.string.import_ok)) } },
    )
}

@Composable
private fun summaryLines(finished: ImportState.Finished): List<String> =
    buildList {
        if (finished.cancelled) add(stringResource(R.string.import_cancelled))
        add(pluralStringResource(R.plurals.import_done, finished.imported, finished.imported.toString()))
        if (finished.skippedDuplicates > 0) {
            add(
                pluralStringResource(
                    R.plurals.import_skipped,
                    finished.skippedDuplicates,
                    finished.skippedDuplicates.toString(),
                ),
            )
        }
    }

@Composable
private fun failureText(failure: ImportFailure): String =
    stringResource(
        R.string.import_failure_item,
        failure.name ?: stringResource(R.string.import_unknown_file),
        stringResource(
            when (failure.reason) {
                ImportFailureReason.UNSUPPORTED_FORMAT -> R.string.import_reason_unsupported
                ImportFailureReason.DAMAGED -> R.string.import_reason_damaged
                ImportFailureReason.NO_SPACE -> R.string.import_reason_no_space
                ImportFailureReason.UNREADABLE -> R.string.import_reason_unreadable
            },
        ),
    )
