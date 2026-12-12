package com.jetoh.trackdeck.feature.sets

import android.content.res.Resources
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import com.jetoh.trackdeck.core.domain.library.TrackHealth

/**
 * Shows a message in the snackbar. [onUndo] runs if Undo is tapped on "Removed …" (AC-8); [onShowSet] runs for
 * [SetMessage.ShowSet], which isn't shown.
 */
internal suspend fun SnackbarHostState.show(
    message: SetMessage,
    resources: Resources,
    onShowSet: () -> Unit = {},
    onUndo: () -> Unit = {},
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

            is SetMessage.Removed -> {
                val result =
                    showSnackbar(
                        resources.getString(R.string.set_removed, message.title),
                        actionLabel = resources.getString(R.string.set_undo),
                        duration = SnackbarDuration.Long,
                    )
                if (result == SnackbarResult.ActionPerformed) onUndo()
                return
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
