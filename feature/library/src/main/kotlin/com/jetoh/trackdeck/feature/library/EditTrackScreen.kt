package com.jetoh.trackdeck.feature.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jetoh.trackdeck.core.domain.library.TileColour
import com.jetoh.trackdeck.core.domain.library.TrackId

/**
 * The edit screen for [trackId], as a full-screen dialog over the library (spec 003). [onClose] gets the title
 * of a deleted track, for the library's "Deleted …" message, or `null`.
 */
@Composable
fun EditTrackRoute(
    trackId: TrackId,
    onClose: (deletedTitle: String?) -> Unit,
) {
    // One edit screen at a time, so one ViewModel for it, whichever track is open. open() reloads the track.
    val viewModel: EditTrackViewModel = hiltViewModel(key = "edit-track")
    val current by viewModel.state.collectAsStateWithLifecycle()
    val state = current.takeIf { it.trackId == trackId } ?: EditTrackUiState(trackId = trackId)
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    LaunchedEffect(trackId) { viewModel.open(trackId) }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                EditTrackEvent.Saved, EditTrackEvent.Closed -> onClose(null)
                is EditTrackEvent.Deleted -> onClose(event.title)
                EditTrackEvent.SaveFailed -> snackbar.showSnackbar(resources.getString(R.string.edit_save_failed))
                EditTrackEvent.DeleteFailed -> snackbar.showSnackbar(resources.getString(R.string.edit_delete_failed))
                EditTrackEvent.DeleteInUse -> snackbar.showSnackbar(resources.getString(R.string.edit_delete_in_use))
            }
        }
    }
    LaunchedEffect(state.gone) { if (state.gone) onClose(null) }

    Dialog(
        // Back and tapping outside go through "Discard changes?" when there are edits (AC-11).
        onDismissRequest = viewModel::requestClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        EditTrackScreen(
            state = state,
            actions =
                EditTrackActions(
                    onTitle = viewModel::editTitle,
                    onColour = viewModel::pickColour,
                    onText = viewModel::pickText,
                    onNote = viewModel::editNote,
                    onSave = viewModel::save,
                    onClose = viewModel::requestClose,
                    onAnswerDiscard = viewModel::answerDiscard,
                    onDelete = viewModel::requestDelete,
                    onAnswerDelete = viewModel::answerDelete,
                ),
            snackbar = snackbar,
        )
    }
}

/** The edit screen's content: title, colour, note, details and Delete (spec 003, AC-1). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditTrackScreen(
    state: EditTrackUiState,
    actions: EditTrackActions,
    modifier: Modifier = Modifier,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = actions.onClose) {
                        Icon(
                            painterResource(R.drawable.ic_close),
                            contentDescription = stringResource(R.string.edit_close),
                        )
                    }
                },
                title = { Text(stringResource(R.string.edit_title)) },
                actions = {
                    TextButton(
                        onClick = actions.onSave,
                        enabled = state.canSave,
                        modifier = Modifier.padding(end = 8.dp),
                    ) {
                        Text(stringResource(R.string.edit_save))
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        if (!state.loading) {
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(
                    modifier = Modifier.widthIn(max = FORM_MAX_WIDTH),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    PreviewTile(state.draft)
                    TitleField(state.draft.title, state.titleError, actions.onTitle)
                    ColourPicker(state.draft.colour, actions.onColour)
                    TextColourPicker(state.draft.colour, state.draft.text, actions.onText)
                    NoteField(state.draft.note, actions.onNote)
                    state.facts?.let { TrackDetails(it) }
                    DeleteButton(enabled = !state.deleting, onClick = actions.onDelete)
                }
            }
        }
    }
    EditTrackDialogs(state, actions)
}

/** The form stays readable on a wide tablet screen. */
private val FORM_MAX_WIDTH = 640.dp
