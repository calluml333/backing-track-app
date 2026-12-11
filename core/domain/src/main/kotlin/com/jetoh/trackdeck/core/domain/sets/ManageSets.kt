package com.jetoh.trackdeck.core.domain.sets

import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Clock

/** Creating, renaming, duplicating and deleting sets (spec 005, SET-1). Each change is saved straight away. */
class ManageSets(
    private val sets: SetRepository,
    private val ids: SetIdGenerator,
    private val clock: Clock,
) {
    /** Creates an empty set and makes it the active one (AC-1). */
    suspend fun create(name: String): SetChange =
        when (val check = SetNames.check(name, sets.all().map { it.name })) {
            is NameCheck.Ok -> {
                saving {
                    val now = clock.now()
                    val set = TrackSet(ids.newId(), check.name, now, now)
                    sets.create(set)
                    sets.setActive(set.id)
                    set.id
                }
            }

            else -> {
                check.toChange()
            }
        }

    /** Renames a set; changing only its case or spacing is allowed (AC-2). */
    suspend fun rename(
        id: SetId,
        name: String,
    ): SetChange =
        when (val check = SetNames.check(name, sets.all().filter { it.id != id }.map { it.name })) {
            is NameCheck.Ok -> saving { id.also { sets.rename(it, check.name) } }
            else -> check.toChange()
        }

    /** Copies a set as "[name] (copy)", with the same tracks in the same order (AC-3). */
    suspend fun duplicate(id: SetId): SetChange {
        val all = sets.all()
        val from = all.firstOrNull { it.id == id } ?: return SetChange.Failed
        return saving {
            val now = clock.now()
            val copy = TrackSet(ids.newId(), SetNames.copyName(from.name, all.map { it.name }), now, now)
            sets.duplicate(id, copy)
            copy.id
        }
    }

    /** Deletes a set. Its tracks stay in the library (AC-4). */
    suspend fun delete(id: SetId): SetChange = saving { id.also { sets.delete(it) } }

    // Any storage error becomes "Couldn't save the change", and the screen puts things back (spec edge cases).
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    private inline fun saving(write: () -> SetId): SetChange =
        try {
            SetChange.Done(write())
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (failed: Exception) {
            SetChange.Failed
        }

    private fun NameCheck.toChange(): SetChange =
        when (this) {
            is NameCheck.Ok -> SetChange.Failed
            NameCheck.Blank -> SetChange.Blank
            is NameCheck.Taken -> SetChange.NameTaken(name)
        }
}

/** What happened to a change to a set. */
sealed interface SetChange {
    data class Done(
        val id: SetId,
    ) : SetChange

    data object Blank : SetChange

    /** "A set called “…” already exists." (AC-1, AC-2) */
    data class NameTaken(
        val name: String,
    ) : SetChange

    /** "Couldn't save the change." */
    data object Failed : SetChange
}
