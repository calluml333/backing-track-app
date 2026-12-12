package com.jetoh.trackdeck.feature.sets

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jetoh.trackdeck.core.designsystem.TrackRowContent
import com.jetoh.trackdeck.core.designsystem.flagText
import com.jetoh.trackdeck.core.domain.library.TrackId
import kotlinx.coroutines.flow.collectLatest

/** Stage-friendly touch targets (NFR-7). */
internal val ROW_MIN_HEIGHT = 56.dp
internal val BUTTON_SIZE = 56.dp

/** The main screen, wired to its ViewModel (spec 005, AC-11, AC-12, AC-15). */
@Composable
fun SetRoute(
    navigation: SetNavigation,
    modifier: Modifier = Modifier,
    bottomBar: @Composable () -> Unit = {},
    viewModel: SetViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    SetScreen(
        state = state,
        navigation = navigation,
        onLoadTrack = viewModel::load,
        onRemoveTrack = viewModel::remove,
        modifier = modifier,
        snackbar = snackbar,
        bottomBar = bottomBar,
    )
    LaunchedEffect(viewModel) {
        // The newest message replaces one still showing, so nothing old waits in a queue.
        viewModel.messages.collectLatest { snackbar.show(it, resources) }
    }
    // A new removal replaces the offer, and this restarts, closing the old snackbar (AC-8).
    state.undo?.let { offer ->
        LaunchedEffect(offer) {
            if (snackbar.offerUndo(offer, resources)) viewModel.undoRemove(offer) else viewModel.dismissUndo(offer)
        }
        // Leaving the set screen ends the offer, so it never comes back later.
        DisposableEffect(offer) { onDispose { viewModel.dismissUndo(offer) } }
    }
}

/** The active set in order, with its total time; or, with no set, New set and Choose a set. */
@Suppress("LongParameterList") // A screen's state and its event callbacks, kept explicit for previews.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetScreen(
    state: SetUiState,
    navigation: SetNavigation,
    onLoadTrack: (TrackId) -> Unit,
    onRemoveTrack: (TrackId) -> Unit,
    modifier: Modifier = Modifier,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
    bottomBar: @Composable () -> Unit = {},
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { state.set?.let { SetTitle(it) } },
                actions = {
                    TextButton(onClick = navigation.openSets) { Text(stringResource(R.string.set_open_sets)) }
                    TextButton(onClick = navigation.openLibrary, modifier = Modifier.padding(end = 8.dp)) {
                        Text(stringResource(R.string.set_open_library))
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        // The player bar, from :feature:player, put here by :app (spec 004).
        bottomBar = bottomBar,
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            val set = state.set
            when {
                state.loading -> Unit
                set == null -> NoSet(navigation)
                else -> SetTracks(set, onLoadTrack, onRemoveTrack, navigation.addTracks)
            }
        }
    }
}

@Composable
private fun SetTitle(set: ActiveSet) {
    Column {
        Text(
            set.name,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            pluralStringResource(
                R.plurals.set_summary,
                set.tracks.size,
                set.tracks.size.toString(),
                set.total,
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SetTracks(
    set: ActiveSet,
    onLoadTrack: (TrackId) -> Unit,
    onRemoveTrack: (TrackId) -> Unit,
    onAddTracks: () -> Unit,
) {
    LazyColumn(contentPadding = PaddingValues(vertical = 8.dp)) {
        if (set.tracks.isEmpty()) {
            item { Message(stringResource(R.string.set_empty_title), stringResource(R.string.set_empty_body)) }
        }
        itemsIndexed(set.tracks, key = { _, row -> row.id.value }) { index, row ->
            SetTrackItem(index + 1, row, onLoad = { onLoadTrack(row.id) }, onRemove = { onRemoveTrack(row.id) })
            HorizontalDivider(color = MaterialTheme.colorScheme.surface)
        }
        item {
            Button(onClick = onAddTracks, modifier = Modifier.padding(16.dp).heightIn(min = BUTTON_SIZE)) {
                Icon(painterResource(R.drawable.ic_add), contentDescription = null)
                Spacer(Modifier.size(8.dp))
                Text(stringResource(R.string.set_add_tracks))
            }
        }
    }
}

/** A tap on the row loads the track (AC-11); its Remove button takes it out of the set (AC-8). */
@Composable
private fun SetTrackItem(
    number: Int,
    row: SetTrackRow,
    onLoad: () -> Unit,
    onRemove: () -> Unit,
) {
    val flag = row.health.flagText()
    // TalkBack reads one line per track: number, title, length, note, flag.
    val description =
        listOfNotNull(
            stringResource(R.string.set_row_number, number.toString()),
            row.title,
            row.duration,
            row.note,
            flag,
        ).joinToString(", ")
    val loadLabel = stringResource(R.string.set_row_load)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Row(
            modifier =
                Modifier
                    .weight(1f)
                    .heightIn(min = ROW_MIN_HEIGHT)
                    .clickable(onClickLabel = loadLabel, onClick = onLoad)
                    .padding(start = 8.dp, top = 8.dp, bottom = 8.dp)
                    .clearAndSetSemantics {
                        contentDescription = description
                        onClick(label = loadLabel) {
                            onLoad()
                            true
                        }
                    },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TrackRowContent(row.title, row.duration, row.colour, row.note, flag, number = number)
        }
        IconButton(onClick = onRemove, modifier = Modifier.padding(horizontal = 4.dp).size(BUTTON_SIZE)) {
            Icon(
                painterResource(R.drawable.ic_remove),
                contentDescription = stringResource(R.string.set_row_remove_named, row.title),
            )
        }
    }
}

/** No set is active: the first start, or after deleting the active set (AC-12). */
@Composable
private fun NoSet(navigation: SetNavigation) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Message(stringResource(R.string.set_none_title), stringResource(R.string.set_none_body))
        Spacer(Modifier.size(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Button(onClick = navigation.newSet, modifier = Modifier.heightIn(min = BUTTON_SIZE)) {
                Text(stringResource(R.string.set_new))
            }
            OutlinedButton(onClick = navigation.openSets, modifier = Modifier.heightIn(min = BUTTON_SIZE)) {
                Text(stringResource(R.string.set_choose))
            }
        }
    }
}

@Composable
internal fun Message(
    title: String,
    body: String,
) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            title,
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.size(8.dp))
        Text(
            body,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
