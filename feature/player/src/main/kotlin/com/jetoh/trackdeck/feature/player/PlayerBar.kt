package com.jetoh.trackdeck.feature.player

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jetoh.trackdeck.core.designsystem.PlaybackColours
import com.jetoh.trackdeck.core.domain.playback.PlayerStatus

/** Controls are at least this big, for the stage (spec 004, AC-9; NFR-7). */
private val CONTROL_SIZE = 56.dp

/**
 * Narrower than this (a tablet in portrait), the title gets a line of its own above the buttons, so it isn't cut
 * short (found on the tablet in spec 005's T6). Material's "expanded" width.
 */
private val ONE_ROW_MIN_WIDTH = 840.dp

/** What the player bar can ask for. Plain callbacks, so previews need no ViewModel. */
class PlayerBarActions(
    val onPlayPause: () -> Unit = {},
    val onStop: () -> Unit = {},
    val onSeek: (Long) -> Unit = {},
    val onPrevious: () -> Unit = {},
    val onNext: () -> Unit = {},
)

/** The player bar, wired to the app's player. */
@Composable
fun PlayerBarRoute(modifier: Modifier = Modifier) {
    val viewModel: PlayerViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    PlayerBar(
        state = state,
        actions =
            PlayerBarActions(
                viewModel::playPause,
                viewModel::stop,
                viewModel::seekTo,
                viewModel::previous,
                viewModel::next,
            ),
        modifier = modifier,
    )
}

/**
 * The loaded track, its status, Play/Pause and Stop, and its position (spec 004, PLAY-2 to PLAY-5); Previous and
 * Next through the active set (spec 005, PLAY-3).
 */
@Composable
fun PlayerBar(
    state: PlayerBarState,
    actions: PlayerBarActions,
    modifier: Modifier = Modifier,
) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = modifier.fillMaxWidth()) {
        BoxWithConstraints { BarContent(state, actions, oneRow = maxWidth >= ONE_ROW_MIN_WIDTH) }
    }
}

@Composable
private fun BarContent(
    state: PlayerBarState,
    actions: PlayerBarActions,
    oneRow: Boolean,
) {
    Column(
        // The bar sits at the bottom of an edge-to-edge screen: its colour runs behind Android's navigation
        // bar, and its controls stay above it (found on the tablet in T5).
        Modifier.navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (oneRow) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TitleLine(state, Modifier.weight(1f))
                Controls(state, actions)
            }
        } else {
            TitleLine(state)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                modifier = Modifier.fillMaxWidth(),
            ) { Controls(state, actions) }
        }
        PositionRow(state, actions.onSeek)
        state.upNext?.let { NoteLine(stringResource(R.string.player_up_next, it)) }
        state.failed?.let { NoteLine(stringResource(R.string.player_failed, it)) }
        state.skipped.forEach { NoteLine(stringResource(it.messageRes(), it.title)) }
    }
}

/** The status and the loaded track's title (AC-9). */
@Composable
private fun TitleLine(
    state: PlayerBarState,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier,
    ) {
        if (state.loaded) StatusBadge(state.status)
        Text(
            state.title ?: stringResource(R.string.player_nothing_loaded),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.run { if (state.loaded) onSurface else onSurfaceVariant },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

/** Previous, Play/Pause, Stop and Next (spec 004, spec 005). */
@Composable
private fun Controls(
    state: PlayerBarState,
    actions: PlayerBarActions,
) {
    StepButton(R.drawable.ic_previous, R.string.player_previous, state.steps.canGoBack, actions.onPrevious)
    PlayPauseButton(state, actions.onPlayPause)
    OutlinedIconButton(onClick = actions.onStop, enabled = state.loaded, modifier = Modifier.size(CONTROL_SIZE)) {
        Icon(painterResource(R.drawable.ic_stop), contentDescription = stringResource(R.string.player_stop))
    }
    StepButton(R.drawable.ic_next, R.string.player_next, state.steps.canGoForward, actions.onNext)
}

/** Previous or Next: disabled at either end of the set (spec 005, AC-19, AC-22). */
@Composable
private fun StepButton(
    @DrawableRes icon: Int,
    @StringRes label: Int,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    OutlinedIconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(CONTROL_SIZE)) {
        Icon(painterResource(icon), contentDescription = stringResource(label))
    }
}

@Composable
private fun PlayPauseButton(
    state: PlayerBarState,
    onClick: () -> Unit,
) {
    FilledIconButton(onClick = onClick, enabled = state.loaded, modifier = Modifier.size(CONTROL_SIZE)) {
        Icon(
            painterResource(if (state.playing) R.drawable.ic_pause else R.drawable.ic_play),
            contentDescription = stringResource(state.playPauseLabel()),
        )
    }
}

/** The status as an icon and a word: green only for Playing, red only for Stopped (AC-9; CLAUDE.md). */
@Composable
private fun StatusBadge(status: PlayerStatus) {
    val colour =
        when (status) {
            PlayerStatus.PLAYING -> PlaybackColours.Playing
            PlayerStatus.STOPPED -> PlaybackColours.Stopped
            PlayerStatus.READY, PlayerStatus.PAUSED -> MaterialTheme.colorScheme.onSurfaceVariant
        }
    val icon =
        when (status) {
            PlayerStatus.READY -> R.drawable.ic_ready
            PlayerStatus.PLAYING -> R.drawable.ic_play
            PlayerStatus.PAUSED -> R.drawable.ic_pause
            PlayerStatus.STOPPED -> R.drawable.ic_stop
        }
    val word = stringResource(status.label())
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.widthIn(min = 96.dp).clearAndSetSemantics { contentDescription = word },
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = colour, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(6.dp))
        Text(word, style = MaterialTheme.typography.labelLarge, color = colour)
    }
}

/** Elapsed, the position slider, and remaining (AC-10, AC-11). */
@Composable
private fun PositionRow(
    state: PlayerBarState,
    onSeek: (Long) -> Unit,
) {
    var drag by remember { mutableStateOf(SeekDrag()) }
    val interactions = remember { MutableInteractionSource() }
    LaunchedEffect(interactions) {
        interactions.interactions.collect { if (it is DragInteraction.Start) drag = drag.started() }
    }
    val shown = drag.shownMs ?: state.positionMs
    val description = stringResource(R.string.player_position)
    val position = stringResource(R.string.player_position_state, state.elapsed(shown), state.remaining(0))
    Row(verticalAlignment = Alignment.CenterVertically) {
        TimeText(state.elapsed(shown))
        val range = 0f..state.durationMs.coerceAtLeast(1).toFloat()
        val slider = remember(range) { SliderState(trackRange = range) }
        // The thumb shows the drag, or the playing position; never where a tap landed.
        SideEffect { slider.value = shown.toFloat() }
        Slider(
            state = slider,
            onValueChange = {
                drag = drag.moved(it.toLong())
                slider.value = (drag.shownMs ?: state.positionMs).toFloat()
            },
            onValueChangeFinished = {
                val (reset, seekTo) = drag.released()
                drag = reset
                seekTo?.let(onSeek)
            },
            enabled = state.loaded && state.durationMs > 0,
            interactionSource = interactions,
            modifier =
                Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp)
                    .semantics {
                        contentDescription = description
                        stateDescription = position
                    },
        )
        TimeText("−" + state.remaining(shown))
    }
}

@Composable
private fun TimeText(text: String) {
    Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.widthIn(min = 64.dp))
}

@Composable
private fun NoteLine(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
