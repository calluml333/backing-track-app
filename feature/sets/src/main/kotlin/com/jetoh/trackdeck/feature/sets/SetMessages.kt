package com.jetoh.trackdeck.feature.sets

import android.content.res.Resources
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import com.jetoh.trackdeck.core.domain.library.TrackHealth

/** Shows a message in the snackbar. [onShowSet] runs for [SetMessage.ShowSet], which isn't shown. */
internal suspend fun SnackbarHostState.show(
    message: SetMessage,
    resources: Resources,
    onShowSet: () -> Unit = {},
) {
    val text =
        when (message) {
            is SetMessage.CantPlay -> {
                resources.getString(
                    if (message.health == TrackHealth.DAMAGED) {
                        R.string.set_cant_play_damaged
                    } else {
                        R.string.set_cant_play_missing
                    },
                    message.title,
                )
            }

            SetMessage.MidSong -> {
                resources.getString(R.string.set_mid_song)
            }

            SetMessage.SaveFailed -> {
                resources.getString(R.string.set_save_failed)
            }

            SetMessage.ShowSet -> {
                return onShowSet()
            }
        }
    showSnackbar(text)
}

/** "Removed “…” from the set", with Undo (AC-8). Returns whether Undo was tapped. */
internal suspend fun SnackbarHostState.offerUndo(
    offer: UndoOffer,
    resources: Resources,
): Boolean =
    showSnackbar(
        resources.getString(R.string.set_removed, offer.title),
        actionLabel = resources.getString(R.string.set_undo),
        duration = SnackbarDuration.Long,
    ) == SnackbarResult.ActionPerformed
