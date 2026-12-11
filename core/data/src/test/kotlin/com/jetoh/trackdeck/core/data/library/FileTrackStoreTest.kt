package com.jetoh.trackdeck.core.data.library

import com.jetoh.trackdeck.core.domain.library.FileStat
import com.jetoh.trackdeck.core.domain.library.SourceRef
import com.jetoh.trackdeck.core.domain.library.StageResult
import com.jetoh.trackdeck.core.domain.library.StagedFile
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.ints.shouldBeLessThanOrEqual
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.FilterOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest

class FileTrackStoreTest {
    @TempDir
    lateinit var temp: File

    private val root by lazy { File(temp, "tracks") }
    private val sources = mutableMapOf<SourceRef, () -> InputStream>()

    private fun store(openOutput: (File) -> OutputStream = ::FileOutputStream) =
        FileTrackStore(root, { sources.getValue(it)() }, openOutput)

    private fun source(
        name: String,
        bytes: ByteArray,
    ): SourceRef = SourceRef(name).also { sources[it] = { ByteArrayInputStream(bytes) } }

    private fun files() = root.list().orEmpty().toList()

    private suspend fun stageOk(
        store: FileTrackStore,
        source: SourceRef,
        fileName: String,
    ): StagedFile = store.stage(source, fileName).shouldBeInstanceOf<StageResult.Staged>().file

    @Test
    fun `hashes the copy with sha-256 and records its size`() =
        runTest {
            val staged = stageOk(store(), source("hello", "hello".toByteArray()), "a.mp3")

            staged shouldBe
                StagedFile("a.mp3", 5, "2cf24dba5fb0a30e26e83b2ac5b9e29e1b161e5c1fa7425e73043362938b9824")
        }

    @Test
    fun `a copy is only a part file until it is committed`() =
        runTest {
            val store = store()
            val staged = stageOk(store, source("s", byteArrayOf(1, 2, 3)), "a.wav")

            files() shouldContainExactlyInAnyOrder listOf("a.wav.part")
            store.stat("a.wav") shouldBe null
            store.pathOf("a.wav") shouldBe File(root, "a.wav.part").path

            store.commit(staged)

            files() shouldContainExactlyInAnyOrder listOf("a.wav")
            store.stat("a.wav") shouldBe FileStat(3)
            store.pathOf("a.wav") shouldBe File(root, "a.wav").path
            File(root, "a.wav").readBytes().toList() shouldBe listOf<Byte>(1, 2, 3)
        }

    @Test
    fun `discard leaves nothing behind`() =
        runTest {
            val store = store()
            val staged = stageOk(store, source("s", byteArrayOf(1)), "a.wav")

            store.discard(staged)
            store.discard(staged)

            files().shouldBeEmpty()
        }

    @Test
    fun `copies of files with the same original name never collide`() =
        runTest {
            val store = store()
            store.commit(stageOk(store, source("x", byteArrayOf(1)), "id-1.wav"))
            store.commit(stageOk(store, source("y", byteArrayOf(2)), "id-2.wav"))

            File(root, "id-1.wav").readBytes().toList() shouldBe listOf<Byte>(1)
            File(root, "id-2.wav").readBytes().toList() shouldBe listOf<Byte>(2)
        }

    @Test
    fun `a source that can't be opened is unreadable and leaves nothing`() =
        runTest {
            sources[SourceRef("gone")] = { throw FileNotFoundException("gone") }
            sources[SourceRef("revoked")] = { throw SecurityException("permission revoked") }

            store().stage(SourceRef("gone"), "a.wav") shouldBe StageResult.Unreadable
            store().stage(SourceRef("revoked"), "b.wav") shouldBe StageResult.Unreadable
            files().shouldBeEmpty()
        }

    @Test
    fun `a source that fails part way is unreadable and leaves nothing`() =
        runTest {
            val failing =
                object : InputStream() {
                    private var sent = 0

                    override fun read(): Int = if (sent++ < 10) 7 else throw IOException("provider went away")
                }
            sources[SourceRef("flaky")] = { failing }

            store().stage(SourceRef("flaky"), "a.wav") shouldBe StageResult.Unreadable
            files().shouldBeEmpty()
        }

    @Test
    fun `a full disk is reported as no space and leaves nothing`() =
        runTest {
            val fullDisk = { file: File ->
                object : FilterOutputStream(FileOutputStream(file)) {
                    override fun write(
                        b: ByteArray,
                        off: Int,
                        len: Int,
                    ): Unit = throw IOException("write failed: ENOSPC (No space left on device)")
                }
            }

            store(fullDisk).stage(source("big", ByteArray(100)), "a.wav") shouldBe StageResult.NoSpace
            files().shouldBeEmpty()
        }

    @Test
    fun `any other write error is thrown and leaves nothing`() =
        runTest {
            val broken = { _: File -> throw IOException("read-only file system") }

            shouldThrow<IOException> { store(broken).stage(source("s", ByteArray(1)), "a.wav") }
            files().shouldBeEmpty()
        }

    @Test
    fun `large files are streamed in small chunks`() =
        runTest {
            val total = 64L * 1024 * 1024
            var largestRead = 0
            val generated =
                object : InputStream() {
                    private var remaining = total

                    override fun read(): Int = if (remaining-- > 0) 0 else -1

                    override fun read(
                        b: ByteArray,
                        off: Int,
                        len: Int,
                    ): Int {
                        if (remaining <= 0) return -1
                        largestRead = maxOf(largestRead, len)
                        val n = minOf(len.toLong(), remaining).toInt()
                        b.fill(0, off, off + n)
                        remaining -= n
                        return n
                    }
                }
            sources[SourceRef("big")] = { generated }
            val expected = MessageDigest.getInstance("SHA-256")
            val zeros = ByteArray(1024 * 1024)
            repeat(64) { expected.update(zeros) }

            val staged = stageOk(store(), SourceRef("big"), "big.wav")

            staged.sizeBytes shouldBe total
            staged.sha256 shouldBe expected.digest().toHex()
            largestRead shouldBeLessThanOrEqual 64 * 1024
        }

    @Test
    fun `hex is lower case with leading zeros`() {
        byteArrayOf(0, 15, 16, -1).toHex() shouldBe "000f10ff"
    }

    @Test
    fun `cleanup removes part files and orphans and keeps referenced files`() =
        runTest {
            val store = store()
            store.commit(stageOk(store, source("k", byteArrayOf(1)), "kept.wav"))
            store.commit(stageOk(store, source("o", byteArrayOf(2)), "orphan.wav"))
            stageOk(store, source("p", byteArrayOf(3)), "half.wav")

            store.cleanUp(keep = setOf("kept.wav", "half.wav"))

            files() shouldContainExactlyInAnyOrder listOf("kept.wav")
        }

    @Test
    fun `deleting a track's file removes only that file`() =
        runTest {
            val store = store()
            store.commit(stageOk(store, source("k", byteArrayOf(1)), "kept.wav"))
            store.commit(stageOk(store, source("g", byteArrayOf(2)), "gone.mp3"))

            store.delete("gone.mp3")

            files() shouldContainExactlyInAnyOrder listOf("kept.wav")
        }

    @Test
    fun `deleting a file that is already missing is harmless`() =
        runTest {
            val store = store()
            store.commit(stageOk(store, source("k", byteArrayOf(1)), "kept.wav"))

            store.delete("never-there.mp3")

            files() shouldContainExactlyInAnyOrder listOf("kept.wav")
        }

    @Test
    fun `cleanup of a library that never imported anything is harmless`() =
        runTest {
            store().cleanUp(keep = emptySet())

            files().shouldBeEmpty()
        }
}
