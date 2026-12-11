package com.jetoh.trackdeck.core.data.library

import com.jetoh.trackdeck.core.domain.library.FileStat
import com.jetoh.trackdeck.core.domain.library.SourceRef
import com.jetoh.trackdeck.core.domain.library.StageResult
import com.jetoh.trackdeck.core.domain.library.StagedFile
import com.jetoh.trackdeck.core.domain.library.TrackFileStore
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest

/** A staged copy's suffix. Only startup cleanup and [FileTrackStore.discard] delete these. */
internal const val PART_SUFFIX = ".part"

private const val BUFFER_BYTES = 64 * 1024

/**
 * Private track files in [root] (`filesDir/tracks/`; LIB-2, ADR-0006). Plain `java.io`, so it is tested on the
 * JVM with a temporary folder.
 *
 * A copy is streamed in 64 KB chunks into `<fileName>.part`, hashed (SHA-256) on the way, synced to disk, and
 * only made the track's file by an atomic rename in [commit]. A failed copy deletes its `.part` file at once.
 *
 * @param openSource opens a picked file; may throw [IOException] or [SecurityException] if it can't be read.
 * @param openOutput opens a staged file for writing; replaceable in tests to simulate a full disk.
 */
class FileTrackStore(
    private val root: File,
    private val openSource: (SourceRef) -> InputStream,
    private val openOutput: (File) -> OutputStream = ::FileOutputStream,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : TrackFileStore {
    override suspend fun stage(
        source: SourceRef,
        fileName: String,
    ): StageResult =
        withContext(io) {
            root.mkdirs()
            val part = partFile(fileName)
            try {
                val (size, sha256) = copy(source, part)
                StageResult.Staged(StagedFile(fileName, size, sha256))
            } catch (failure: CopyFailure) {
                part.delete()
                failure.result
            } catch (other: IOException) {
                part.delete()
                throw other
            }
        }

    override suspend fun commit(staged: StagedFile) {
        withContext(io) {
            Files.move(
                partFile(staged.fileName).toPath(),
                File(root, staged.fileName).toPath(),
                StandardCopyOption.ATOMIC_MOVE,
            )
        }
    }

    override suspend fun discard(staged: StagedFile) {
        withContext(io) { partFile(staged.fileName).delete() }
    }

    /** The committed file's path, or the staged copy's while it is only staged (the probe reads it there). */
    override fun pathOf(fileName: String): String {
        val final = File(root, fileName)
        val part = partFile(fileName)
        return (if (!final.exists() && part.exists()) part else final).path
    }

    override suspend fun stat(fileName: String): FileStat? =
        withContext(io) {
            File(root, fileName).takeIf { it.isFile }?.let { FileStat(it.length()) }
        }

    override suspend fun cleanUp(keep: Set<String>) {
        withContext(io) {
            root
                .listFiles()
                .orEmpty()
                .filter { it.isFile && (it.name.endsWith(PART_SUFFIX) || it.name !in keep) }
                .forEach { it.delete() }
        }
    }

    override suspend fun delete(fileName: String) {
        withContext(io) { Files.deleteIfExists(File(root, fileName).toPath()) }
    }

    private fun partFile(fileName: String) = File(root, fileName + PART_SUFFIX)

    /** Copies [source] into [part], returning its size and SHA-256 (lower-case hex). */
    private fun copy(
        source: SourceRef,
        part: File,
    ): Pair<Long, String> {
        val digest = MessageDigest.getInstance("SHA-256")
        var size = 0L
        val input = readOrFail { openSource(source) }
        input.use {
            writeOrFail { openOutput(part) }.use { output ->
                val buffer = ByteArray(BUFFER_BYTES)
                while (true) {
                    val read = readOrFail { input.read(buffer) }
                    if (read < 0) break
                    digest.update(buffer, 0, read)
                    writeOrFail { output.write(buffer, 0, read) }
                    size += read
                }
                writeOrFail {
                    output.flush()
                    (output as? FileOutputStream)?.fd?.sync()
                }
            }
        }
        return size to digest.digest().toHex()
    }

    private class CopyFailure(
        val result: StageResult,
        cause: Throwable,
    ) : IOException(cause)

    private inline fun <T> readOrFail(block: () -> T): T =
        try {
            block()
        } catch (failure: IOException) {
            throw CopyFailure(StageResult.Unreadable, failure)
        } catch (denied: SecurityException) {
            throw CopyFailure(StageResult.Unreadable, denied)
        }

    /** A write that fails because the disk is full is [StageResult.NoSpace]; any other write error is thrown. */
    private inline fun <T> writeOrFail(block: () -> T): T =
        try {
            block()
        } catch (failure: IOException) {
            if (failure.isNoSpace()) throw CopyFailure(StageResult.NoSpace, failure) else throw failure
        }
}

/** Android and Linux report a full disk as `ENOSPC (No space left on device)`. */
private fun IOException.isNoSpace(): Boolean {
    val text = generateSequence<Throwable>(this) { it.cause }.joinToString(" ") { it.message.orEmpty() }
    return "ENOSPC" in text || "No space left" in text
}

private const val HEX_DIGITS = "0123456789abcdef"
private const val NIBBLE_BITS = 4
private const val NIBBLE_MASK = 0x0f

/** Lower-case hex, built by hand: `String.format` follows the device locale (CLAUDE.md). */
internal fun ByteArray.toHex(): String =
    buildString(size * 2) {
        for (byte in this@toHex) {
            val value = byte.toInt()
            append(HEX_DIGITS[(value shr NIBBLE_BITS) and NIBBLE_MASK])
            append(HEX_DIGITS[value and NIBBLE_MASK])
        }
    }
