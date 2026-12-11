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

    class SimulatedCrash(
        step: Step,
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
}

internal class SequentialIds : IdGenerator {
    private var next = 1

    override fun newId() = TrackId("id-${next++}")
}

internal val FIXED_NOW: Instant = Instant.parse("2026-12-10T20:00:00Z")

internal object FixedClock : Clock {
    override fun now(): Instant = FIXED_NOW
}
