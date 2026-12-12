package com.jetoh.trackdeck.feature.sets

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jetoh.trackdeck.core.designsystem.TrackRowContent
import com.jetoh.trackdeck.core.designsystem.flagText
import com.jetoh.trackdeck.core.domain.library.TrackId
import kotlinx.coroutines.flow.collectLatest

/** Add tracks, wired to its ViewModel (spec 005, AC-6, AC-9). [onShowSet] goes back to the set. */
@Composable
fun AddTracksRoute(
    onBack: () -> Unit,
    onShowSet: () -> Unit,
    modifier: Modifier = Modifier,
    bottomBar: @Composable () -> Unit = {},
    viewModel: AddTracksViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    AddTracksScreen(state, onBack, viewModel::toggle, viewModel::add, modifier, snackbar, bottomBar)
    LaunchedEffect(viewModel) {
        viewModel.messages.collectLatest { snackbar.show(it, resources, onShowSet = onShowSet) }
    }
}

/** The library with a checkbox on each track; tracks already in the set are ticked and can't be unticked. */
@Suppress("LongParameterList") // A screen's state and its event callbacks, kept explicit for previews.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddTracksScreen(
    state: AddTracksUiState,
    onBack: () -> Unit,
    onToggle: (TrackId) -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
    bottomBar: @Composable () -> Unit = {},
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(R.string.add_title, state.setName),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = { BackButton(onBack) },
                actions = {
                    Button(
                        onClick = onAdd,
                        enabled = state.adding > 0,
                        modifier = Modifier.padding(end = 8.dp),
                    ) { Text(stringResource(R.string.add_confirm, state.adding.toString())) }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = bottomBar,
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                state.loading -> {
                    Unit
                }

                state.tracks.isEmpty() -> {
                    Message(stringResource(R.string.set_add_tracks), stringResource(R.string.add_empty))
                }

                else -> {
                    LazyColumn(contentPadding = PaddingValues(vertical = 8.dp)) {
                        items(state.tracks, key = { it.track.id.value }) { row ->
                            PickItem(row) { onToggle(row.track.id) }
                            HorizontalDivider(color = MaterialTheme.colorScheme.surface)
                        }
                    }
                }
            }
        }
    }
}

/** Flagged tracks can be added, and keep their flag (AC-9). */
@Composable
private fun PickItem(
    row: PickRow,
    onToggle: () -> Unit,
) {
    val track = row.track
    val flag = track.health.flagText()
    val inSet = stringResource(R.string.add_in_set)
    val description = listOfNotNull(track.title, track.duration, track.note, flag, inSet.takeIf { row.inSet })
    Row(
        modifier =
            Modifier
                .heightIn(min = ROW_MIN_HEIGHT)
                .toggleable(
                    value = row.ticked,
                    enabled = !row.inSet,
                    role = Role.Checkbox,
                    onValueChange = { onToggle() },
                ).padding(horizontal = 8.dp, vertical = 8.dp)
                .semantics(mergeDescendants = true) { contentDescription = description.joinToString(", ") },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = row.ticked, onCheckedChange = null, enabled = !row.inSet)
        Spacer(Modifier.size(8.dp))
        TrackRowContent(track.title, track.duration, track.colour, track.note, flag)
        Spacer(Modifier.size(8.dp))
    }
}
