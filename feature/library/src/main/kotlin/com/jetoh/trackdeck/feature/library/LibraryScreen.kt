package com.jetoh.trackdeck.feature.library

import android.content.res.Resources
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jetoh.trackdeck.core.domain.library.ImportState
import com.jetoh.trackdeck.core.domain.library.TrackHealth
import com.jetoh.trackdeck.core.domain.library.TrackId
import kotlinx.coroutines.launch
import com.jetoh.trackdeck.core.designsystem.R as DesignR

/** What the picker offers (AC-1). Some file managers label `.ogg` as `application/ogg` rather than audio. */
private val PICKABLE_TYPES = arrayOf("audio/*", "application/ogg")

/** The library screen, wired to its ViewModel and the system file picker. */
@Composable
fun LibraryRoute(
    appName: String,
    versionName: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    bottomBar: @Composable () -> Unit = {},
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // The open track survives rotation and Android stopping the app; its draft is in its ViewModel.
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val resources = LocalResources.current
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
            viewModel.import(uris.map { it.toString() })
        }
    LibraryScreen(
        state = state,
        appName = appName,
        versionName = versionName,
        onImport = { picker.launch(PICKABLE_TYPES) },
        onCancelImport = viewModel::cancelImport,
        onResolveDuplicates = viewModel::resolveDuplicates,
        onDismissSummary = viewModel::dismissImportSummary,
        modifier = modifier,
        // A row's Edit button opens its edit screen (spec 003, AC-1; spec 004, AC-4).
        onOpenTrack = { editing = it.value },
        snackbar = snackbar,
        // Tapping a row loads the track (spec 004, AC-1).
        onLoadTrack = viewModel::load,
        onBack = onBack,
        bottomBar = bottomBar,
    )
    LaunchedEffect(viewModel) {
        viewModel.messages.collect { message ->
            when (message) {
                is LibraryMessage.CantPlay -> snackbar.showSnackbar(message.text(resources))
            }
        }
    }
    editing?.let { id ->
        EditTrackRoute(TrackId(id)) { deletedTitle ->
            editing = null
            if (deletedTitle != null) {
                scope.launch { snackbar.showSnackbar(resources.getString(R.string.library_deleted, deletedTitle)) }
            }
        }
    }
}

/** The library: a list of tracks, the import progress, and the import dialogs (spec 002). */
@Suppress("LongParameterList") // A screen's state and its event callbacks, kept explicit for previews.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    state: LibraryUiState,
    appName: String,
    versionName: String,
    onImport: () -> Unit,
    onCancelImport: () -> Unit,
    onResolveDuplicates: (importAnyway: Boolean) -> Unit,
    onDismissSummary: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenTrack: (TrackId) -> Unit = {},
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
    onLoadTrack: (TrackId) -> Unit = {},
    onBack: (() -> Unit)? = null,
    bottomBar: @Composable () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(appName, color = MaterialTheme.colorScheme.primary)
                        Text(
                            stringResource(R.string.library_subtitle, versionName),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                // Back to the set, when the library is opened from it (spec 005, AC-15).
                navigationIcon = {
                    onBack?.let {
                        IconButton(onClick = it, modifier = Modifier.size(56.dp)) {
                            Icon(
                                painterResource(DesignR.drawable.ic_arrow_back),
                                contentDescription = stringResource(R.string.library_back),
                            )
                        }
                    }
                },
                actions = {
                    Button(onClick = onImport, enabled = state.canImport, modifier = Modifier.padding(end = 8.dp)) {
                        Text(stringResource(R.string.library_import))
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        // The player bar, from :feature:player, put here by :app (spec 004).
        bottomBar = bottomBar,
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            (state.import as? ImportState.Running)?.let { ImportProgress(it, onCancelImport) }
            when {
                state.loading -> Unit
                state.tracks.isEmpty() -> EmptyLibrary()
                else -> TrackList(state.tracks, onLoadTrack, onOpenTrack)
            }
        }
    }
    ImportDialogs(state.import, snackbar, scope, onResolveDuplicates, onCancelImport, onDismissSummary)
}

@Composable
private fun ImportProgress(
    running: ImportState.Running,
    onCancel: () -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text =
                        if (running.cancelling) {
                            stringResource(R.string.import_cancelling)
                        } else {
                            stringResource(
                                R.string.import_progress,
                                running.current.toString(),
                                running.total.toString(),
                            )
                        },
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onCancel, enabled = !running.cancelling) {
                    Text(stringResource(R.string.import_cancel))
                }
            }
            LinearProgressIndicator(
                progress = { (running.current - 1).toFloat() / running.total },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun EmptyLibrary() {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            stringResource(R.string.library_empty_title),
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.size(8.dp))
        Text(
            stringResource(R.string.library_empty_body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** "Can't play “…”: file missing" or "…: file damaged" (spec 004, AC-22). */
private fun LibraryMessage.CantPlay.text(resources: Resources): String =
    resources.getString(
        if (health == TrackHealth.DAMAGED) R.string.library_cant_play_damaged else R.string.library_cant_play_missing,
        title,
    )
