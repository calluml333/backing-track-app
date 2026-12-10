package com.jetoh.trackdeck.core.domain.library

/** A file that wasn't imported. [name] is `null` when even its name couldn't be read. */
data class ImportFailure(
    val name: String?,
    val reason: ImportFailureReason,
)

/** A picked file whose contents are already in the library (AC-4a). */
data class Duplicate(
    val originalName: String,
    val existingTitle: String,
)

/** Where the app-wide import is. Exactly one import runs at a time. */
sealed interface ImportState {
    data object Idle : ImportState

    /** Working on file [current] of [total] (1-based). [cancelling] once Cancel was tapped (AC-3a). */
    data class Running(
        val current: Int,
        val total: Int,
        val imported: Int,
        val cancelling: Boolean = false,
    ) : ImportState

    /** Every file is processed; the user decides once about the batch's [duplicates] (AC-4a). */
    data class AwaitingDuplicateDecision(
        val duplicates: List<Duplicate>,
    ) : ImportState

    /**
     * The batch is over. [cancelled] if Cancel left some files unprocessed. Stays until [ImportController.acknowledge].
     */
    data class Finished(
        val imported: Int,
        val skippedDuplicates: Int,
        val failures: List<ImportFailure>,
        val cancelled: Boolean,
    ) : ImportState
}
