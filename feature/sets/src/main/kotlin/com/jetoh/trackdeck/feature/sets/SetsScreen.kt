package com.jetoh.trackdeck.feature.sets

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.collectLatest
import com.jetoh.trackdeck.core.designsystem.R as DesignR

/**
 * The list of sets, wired to its ViewModel (spec 005, AC-1 to AC-5, AC-17). [startWithNewSet] opens the name
 * dialog straight away, for New set on the main screen. [onShowSet] goes back to the set.
 */
@Composable
fun SetsRoute(
    onBack: () -> Unit,
    onShowSet: () -> Unit,
    modifier: Modifier = Modifier,
    startWithNewSet: Boolean = false,
    bottomBar: @Composable () -> Unit = {},
    viewModel: SetsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    SetsScreen(
        state = state,
        actions =
            SetsActions(
                back = onBack,
                choose = { viewModel.choose(it.id) },
                newSet = viewModel::newSet,
                rename = viewModel::rename,
                duplicate = { viewModel.duplicate(it.id) },
                askDelete = viewModel::askDelete,
                submitName = viewModel::submitName,
                dismissName = viewModel::dismissName,
                confirmDelete = viewModel::confirmDelete,
                cancelDelete = viewModel::cancelDelete,
            ),
        modifier = modifier,
        snackbar = snackbar,
        bottomBar = bottomBar,
    )
    LaunchedEffect(viewModel) {
        if (startWithNewSet) viewModel.newSet()
        viewModel.messages.collectLatest { snackbar.show(it, resources, onShowSet = onShowSet) }
    }
}

/** Every set by name, with its track count, total time and "Active" (AC-5), and each set's menu. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetsScreen(
    state: SetsUiState,
    actions: SetsActions,
    modifier: Modifier = Modifier,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
    bottomBar: @Composable () -> Unit = {},
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.sets_title)) },
                navigationIcon = { BackButton(actions.back) },
                actions = {
                    Button(
                        onClick = actions.newSet,
                        modifier = Modifier.padding(end = 8.dp),
                    ) { Text(stringResource(R.string.set_new)) }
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

                state.sets.isEmpty() -> {
                    Message(stringResource(R.string.sets_title), stringResource(R.string.sets_empty))
                }

                else -> {
                    LazyColumn(contentPadding = PaddingValues(vertical = 8.dp)) {
                        items(state.sets, key = { it.id.value }) { row ->
                            SetItem(row, actions)
                            HorizontalDivider(color = MaterialTheme.colorScheme.surface)
                        }
                    }
                }
            }
        }
    }
    SetDialogs(state, actions)
}

/** A tap makes the set active (AC-17); the menu renames, duplicates or deletes it (AC-2 to AC-4). */
@Composable
private fun SetItem(
    row: SetListRow,
    actions: SetsActions,
) {
    val summary = pluralStringResource(R.plurals.set_summary, row.trackCount, row.trackCount.toString(), row.total)
    val active = stringResource(R.string.sets_active)
    val chooseLabel = stringResource(R.string.sets_row_choose)
    val description = listOfNotNull(row.name, summary, active.takeIf { row.active }).joinToString(", ")
    Row(verticalAlignment = Alignment.CenterVertically) {
        Row(
            modifier =
                Modifier
                    .weight(1f)
                    .heightIn(min = ROW_MIN_HEIGHT)
                    .clickable(onClickLabel = chooseLabel) { actions.choose(row) }
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .clearAndSetSemantics {
                        contentDescription = description
                        onClick(label = chooseLabel) {
                            actions.choose(row)
                            true
                        }
                    },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    row.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            // The active set: an icon and the word, never colour alone (AC-5, NFR-7).
            if (row.active) {
                Icon(
                    painterResource(R.drawable.ic_active),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.size(8.dp))
                Text(active, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
        }
        SetMenu(row, actions)
    }
}

@Composable
private fun SetMenu(
    row: SetListRow,
    actions: SetsActions,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }, modifier = Modifier.padding(horizontal = 4.dp).size(BUTTON_SIZE)) {
            Icon(
                painterResource(R.drawable.ic_more),
                contentDescription = stringResource(R.string.sets_menu_named, row.name),
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            listOf(
                R.string.sets_rename to actions.rename,
                R.string.sets_duplicate to actions.duplicate,
                R.string.sets_delete to actions.askDelete,
            ).forEach { (label, action) ->
                DropdownMenuItem(
                    text = { Text(stringResource(label)) },
                    onClick = {
                        open = false
                        action(row)
                    },
                    modifier = Modifier.heightIn(min = ROW_MIN_HEIGHT),
                )
            }
        }
    }
}

@Composable
internal fun BackButton(onBack: () -> Unit) {
    IconButton(onClick = onBack, modifier = Modifier.size(BUTTON_SIZE)) {
        Icon(painterResource(DesignR.drawable.ic_arrow_back), contentDescription = stringResource(R.string.sets_back))
    }
}
