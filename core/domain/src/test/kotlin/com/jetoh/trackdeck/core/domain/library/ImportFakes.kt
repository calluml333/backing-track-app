package com.jetoh.trackdeck.core.domain.library

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Fake picked files and storage for the library rules. A file's "content" is a string; the fake probe reads
 * it: `audio:<ms>` is audio of that length, `text` is unsupported, `broken` is damaged.
 */
internal class FakeWorld {
    enum class Step { DESCRIBE, CAN_FIT, STAGE, PROBE, FIND_BY_HASH, COMMIT, INSERT }

    /** Steps of editing and deleting (spec 003), kept apart so the import tests' "every step" stays import-only. */
    enum class EditStep { FIND, UPDATE, DELETE_ROW, DELETE_FILE }

    class Source(
        val name: String,
        val content: String,
        val sizeKnown: Boolean,
        val describable: Boolean,
        val readable: Boolean,
    )

    val sources = mutableMapOf<SourceRef, Source>()

    /** Each step listed here throws once, the next time it runs. */
    val failNext = mutableSetOf<Step>()
    val failEditNext = mutableSetOf<EditStep>()
    var spaceAnswer: Boolean? = true
    var diskFullDuringCopy = false
    var onStage: (SourceRef) -> Unit = {}
    var onInsert: (Track) -> Unit = {}

    fun add(
        name: String,
        content: String = "audio:1000",
        sizeKnown: Boolean = true,
        describable: Boolean = true,
        readable: Boolean = true,
    ): SourceRef {
        val ref = SourceRef("content://picked/${sources.size}")
        sources[ref] = Source(name, content, sizeKnown, describable, readable)
        return ref
    }

    fun maybeFail(step: Step) {
        if (failNext.remove(step)) throw SimulatedCrash(step)
    }

    fun maybeFail(step: EditStep) {
        if (failEditNext.remove(step)) throw SimulatedCrash(step)
    }

    class SimulatedCrash(
        step: Any,
    ) : RuntimeException("simulated failure at $step")
}

internal class FakeSourceFiles(
    private val world: FakeWorld,
) : SourceFiles {
    override suspend fun describe(source: SourceRef): SourceInfo? {
        world.maybeFail(FakeWorld.Step.DESCRIBE)
        val file = world.sources.getValue(source)
        if (!file.describable) return null
        return SourceInfo(
            file.name,
            file.content.length
                .toLong()
                .takeIf { file.sizeKnown },
        )
    }
}

internal class FakeSpace(
    private val world: FakeWorld,
) : StorageSpace {
    var calls = 0

    override suspend fun canFit(bytes: Long): Boolean? {
        calls++
        world.maybeFail(FakeWorld.Step.CAN_FIT)
        return world.spaceAnswer
    }
}

internal class FakeStore(
    private val world: FakeWorld,
) : TrackFileStore {
    /** File name to content. */
    val staged = mutableMapOf<String, String>()
    val committed = mutableMapOf<String, String>()
    var stageCalls = 0

    override suspend fun stage(
        source: SourceRef,
        fileName: String,
    ): StageResult {
        stageCalls++
        world.maybeFail(FakeWorld.Step.STAGE)
        val file = world.sources.getValue(source)
        world.onStage(source)
        return when {
            !file.readable -> {
                StageResult.Unreadable
            }

            world.diskFullDuringCopy -> {
                StageResult.NoSpace
            }

            else -> {
                staged[fileName] = file.content
                StageResult.Staged(StagedFile(fileName, file.content.length.toLong(), "sha:${file.content}"))
            }
        }
    }

    override suspend fun commit(staged: StagedFile) {
        world.maybeFail(FakeWorld.Step.COMMIT)
        committed[staged.fileName] = this.staged.remove(staged.fileName) ?: error("not staged: $staged")
    }

    override suspend fun discard(staged: StagedFile) {
        this.staged.remove(staged.fileName)
    }

    override fun pathOf(fileName: String) = "tracks/$fileName"

    override suspend fun stat(fileName: String): FileStat? = committed[fileName]?.let { FileStat(it.length.toLong()) }

    override suspend fun cleanUp(keep: Set<String>) {
        staged.clear()
        committed.keys.retainAll(keep)
    }

    val deleted = mutableListOf<String>()

    override suspend fun delete(fileName: String) {
        world.maybeFail(FakeWorld.EditStep.DELETE_FILE)
        deleted += fileName
        committed.remove(fileName)
    }

    fun contentAt(path: String): String {
        val name = path.removePrefix("tracks/")
        return staged[name] ?: committed[name] ?: error("no file at $path")
    }
}

internal class FakeProbe(
    private val world: FakeWorld,
    private val store: FakeStore,
) : AudioProbe {
    val probed = mutableListOf<String>()

    override suspend fun probe(path: String): ProbeResult {
        probed += path
        world.maybeFail(FakeWorld.Step.PROBE)
        val content = store.contentAt(path)
        return when {
            content.startsWith("audio:") -> ProbeResult.Audio(content.removePrefix("audio:").toLong())
            content == "text" -> ProbeResult.Unsupported
            else -> ProbeResult.Damaged
        }
    }
}

internal class FakeRepository(
    private val world: FakeWorld,
    initial: List<Track> = emptyList(),
) : TrackRepository {
    val tracks = MutableStateFlow(initial)

    override fun observeAll(): Flow<List<Track>> = tracks

    override suspend fun all(): List<Track> = tracks.value

    override suspend fun insert(track: Track) {
        world.maybeFail(FakeWorld.Step.INSERT)
        tracks.update { it + track }
        world.onInsert(track)
    }

    override suspend fun findByHash(sha256: String): Track? {
        world.maybeFail(FakeWorld.Step.FIND_BY_HASH)
        return tracks.value.firstOrNull { it.contentHash == sha256 }
    }

    /** How many writes changed the details, to prove a save is one write (spec 003, AC-11). */
    var detailWrites = 0

    override suspend fun find(id: TrackId): Track? {
        world.maybeFail(FakeWorld.EditStep.FIND)
        return tracks.value.firstOrNull { it.id == id }
    }

    override suspend fun updateDetails(
        id: TrackId,
        title: String,
        colour: TileColour,
        textColour: TileText?,
        note: String?,
    ): Boolean {
        world.maybeFail(FakeWorld.EditStep.UPDATE)
        if (tracks.value.none { it.id == id }) return false
        detailWrites++
        tracks.update { list -> list.map { if (it.id == id) it.withDetails(title, colour, textColour, note) else it } }
        return true
    }

    private fun Track.withDetails(
        title: String,
        colour: TileColour,
        textColour: TileText?,
        note: String?,
    ) = copy(title = title, colour = colour, textColour = textColour, note = note)

    override suspend fun delete(id: TrackId): Track? {
        world.maybeFail(FakeWorld.EditStep.DELETE_ROW)
        val track = tracks.value.firstOrNull { it.id == id } ?: return null
        tracks.update { list -> list - track }
        return track
    }
}

internal class SequentialIds : IdGenerator {
    private var next = 1

    override fun newId() = TrackId("id-${next++}")
}

internal val FIXED_NOW: Instant = Instant.parse("2026-12-10T20:00:00Z")

internal object FixedClock : Clock {
    override fun now(): Instant = FIXED_NOW
}
