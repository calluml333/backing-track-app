package com.jetoh.trackdeck.feature.sets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jetoh.trackdeck.core.domain.formatDuration
import com.jetoh.trackdeck.core.domain.sets.Choice
import com.jetoh.trackdeck.core.domain.sets.ChooseSet
import com.jetoh.trackdeck.core.domain.sets.ManageSets
import com.jetoh.trackdeck.core.domain.sets.SetChange
import com.jetoh.trackdeck.core.domain.sets.SetId
import com.jetoh.trackdeck.core.domain.sets.SetRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** The list of sets: choosing one, and creating, renaming, duplicating and deleting them (spec 005, SET-1). */
@HiltViewModel
class SetsViewModel
    @Inject
    constructor(
        sets: SetRepository,
        private val manage: ManageSets,
        private val choose: ChooseSet,
    ) : ViewModel() {
        private val messageChannel = Channel<SetMessage>(Channel.BUFFERED)
        private val dialogs = MutableStateFlow(SetsUiState(loading = false))

        val messages: Flow<SetMessage> = messageChannel.receiveAsFlow()

        /** Sorted by name, ignoring case, by the repository (AC-5). */
        val state: StateFlow<SetsUiState> =
            combine(sets.observeSummaries(), dialogs) { summaries, open ->
                open.copy(
                    sets =
                        summaries.map {
                            SetListRow(it.set.id, it.set.name, it.trackCount, formatDuration(it.totalMs), it.active)
                        },
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), SetsUiState())

        /** Makes a set active, unless a song is under way (AC-17). */
        fun choose(id: SetId) {
            viewModelScope.launch {
                messageChannel.send(
                    when (choose.invoke(id)) {
                        Choice.Chosen -> SetMessage.ShowSet
                        Choice.MidSong -> SetMessage.MidSong
                        Choice.Failed -> SetMessage.SaveFailed
                    },
                )
            }
        }

        fun newSet() = dialogs.update { it.copy(nameDialog = NameDialog()) }

        fun rename(row: SetListRow) = dialogs.update { it.copy(nameDialog = NameDialog(row.id, row.name)) }

        fun dismissName() = dialogs.update { it.copy(nameDialog = null) }

        /** OK in the name dialog. A blank or taken name keeps the dialog open, with the error (AC-1, AC-2). */
        fun submitName(name: String) {
            val dialog = dialogs.value.nameDialog ?: return
            viewModelScope.launch {
                val change = dialog.renaming?.let { manage.rename(it, name) } ?: manage.create(name)
                when (change) {
                    SetChange.Blank -> {
                        showError(NameError.Blank)
                    }

                    is SetChange.NameTaken -> {
                        showError(NameError.Taken(change.name))
                    }

                    else -> {
                        dismissName()
                        afterChange(change, created = dialog.renaming == null)
                    }
                }
            }
        }

        fun duplicate(id: SetId) {
            viewModelScope.launch { afterChange(manage.duplicate(id), created = false) }
        }

        fun askDelete(row: SetListRow) = dialogs.update { it.copy(deleting = row) }

        fun cancelDelete() = dialogs.update { it.copy(deleting = null) }

        /** Deletes the set being asked about; its tracks stay in the library (AC-4). */
        fun confirmDelete() {
            val row = dialogs.value.deleting ?: return
            cancelDelete()
            viewModelScope.launch { afterChange(manage.delete(row.id), created = false) }
        }

        private fun showError(error: NameError) =
            dialogs.update { it.copy(nameDialog = it.nameDialog?.copy(error = error)) }

        private suspend fun afterChange(
            change: SetChange,
            created: Boolean,
        ) {
            when (change) {
                // A new set is the active one: show it, ready for Add tracks (AC-1).
                is SetChange.Done -> if (created) messageChannel.send(SetMessage.ShowSet)

                is SetChange.NotActive -> messageChannel.send(SetMessage.MidSong)

                SetChange.Failed -> messageChannel.send(SetMessage.SaveFailed)

                SetChange.Blank, is SetChange.NameTaken -> Unit
            }
        }
    }
