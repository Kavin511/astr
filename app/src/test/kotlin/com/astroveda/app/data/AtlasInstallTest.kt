package com.astroveda.app.data

import java.io.File
import java.io.IOException
import java.io.InputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** The place atlas is only ever installed whole, and a damaged copy is replaced. */
class AtlasInstallTest {

    @get:Rule val folder = TemporaryFolder()

    private val atlas = ByteArray(100_000) { (it % 251).toByte() }

    private fun target() = File(folder.root, "atlas.db")

    private fun install(file: File, source: () -> InputStream = { atlas.inputStream() }) =
        Cities.installAtlas(file, atlas.size.toLong(), source)

    @Test
    fun aTruncatedAtlasIsReplacedByACompleteOne() {
        val file = target().apply { writeBytes(atlas.copyOf(4_096)) }
        install(file)
        assertArrayEquals(atlas, file.readBytes())
    }

    @Test
    fun anInterruptedCopyLeavesNoFileUnderTheFinalName() {
        val file = target()
        val interrupted = object : InputStream() {
            private var left = 10_000
            override fun read(): Int = if (left-- > 0) 1 else throw IOException("interrupted")
        }
        assertThrows(IOException::class.java) { install(file) { interrupted } }
        assertFalse(file.exists())
    }

    @Test
    fun aSourceThatEndsEarlyLeavesNoFileUnderTheFinalName() {
        val file = target()
        assertThrows(IOException::class.java) { install(file) { atlas.copyOf(4_096).inputStream() } }
        assertFalse(file.exists())
    }

    @Test
    fun aCompleteAtlasIsNotCopiedAgain() {
        val file = target().apply { writeBytes(atlas) }
        install(file) { throw AssertionError("copied again") }
        assertArrayEquals(atlas, file.readBytes())
    }
}
