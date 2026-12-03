package dev.leeeet.wallpapermoe.data

import dev.leeeet.wallpapermoe.Fixture
import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class BlobsTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val root get() = java.io.File(folder.root, "blobs")

    private fun Fixture.install(pins: Blobs.Pins, content: String) = runBlocking { blobs.install(pins, content.byteInputStream()) }

    @Test
    fun `the same content is stored once and stays while one pin holds it`() = Fixture(folder.root).use { fixture ->
        val first = fixture.blobs.pins()
        val second = fixture.blobs.pins()
        val blob = fixture.install(first, "image")
        assertEquals(blob, fixture.install(second, "image"))
        fixture.blobs.release(first, emptySet())
        assertTrue(fixture.blobs.file(blob.hash).isFile)
        fixture.blobs.release(second, emptySet())
        assertFalse(fixture.blobs.file(blob.hash).isFile)
    }

    @Test
    fun `a released image stays while the app data refers to it`() = Fixture(folder.root).use { fixture ->
        val pins = fixture.blobs.pins()
        val blob = fixture.install(pins, "image")
        fixture.blobs.release(pins, setOf(blob.hash))
        assertTrue(fixture.blobs.file(blob.hash).isFile)
    }

    @Test
    fun `a file that is not an image leaves nothing behind`() = Fixture(folder.root).use { fixture ->
        assertThrows(IOException::class.java) { fixture.install(fixture.blobs.pins(), Fixture.BROKEN) }
        assertEquals(listOf("tmp"), root.list()?.toList())
        assertEquals(0, java.io.File(root, "tmp").list()?.size)
    }

    @Test
    fun `the sweep keeps referenced and pinned images`() = Fixture(folder.root).use { fixture ->
        val referenced = fixture.stored("a")
        val pinned = fixture.stored("b")
        val unused = fixture.stored("c")
        val pins = fixture.blobs.pins()
        assertTrue(fixture.blobs.hold(pins, pinned.blob))
        fixture.blobs.sweep(setOf(referenced.blob))
        assertTrue(fixture.blobs.file(referenced.blob).isFile)
        assertTrue(fixture.blobs.file(pinned.blob).isFile)
        assertFalse(fixture.blobs.file(unused.blob).isFile)
    }
}
