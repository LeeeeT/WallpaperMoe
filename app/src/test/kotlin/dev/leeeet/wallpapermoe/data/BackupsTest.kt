package dev.leeeet.wallpapermoe.data

import dev.leeeet.wallpapermoe.Fixture
import dev.leeeet.wallpapermoe.model.AppData
import dev.leeeet.wallpapermoe.model.Appearance
import dev.leeeet.wallpapermoe.model.Feed
import dev.leeeet.wallpapermoe.model.Frequency
import dev.leeeet.wallpapermoe.model.PixivAccount
import dev.leeeet.wallpapermoe.model.Recipe
import dev.leeeet.wallpapermoe.model.Source
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class BackupsTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val sources = listOf(
        Source("w", "Wallhaven", Recipe.Wallhaven(query = "sky")),
        Source("s", "Saved", Recipe.SaveForLater("w")),
    )

    private fun fixture(name: String) = Fixture(File(folder.root, name))

    @Test
    fun `a backup restores settings and favorites but keeps the accounts of the device`() {
        val exported = fixture("from").use { from ->
            val favorite = from.stored("x")
            from.open(
                AppData(
                    sources = sources,
                    home = Feed("s"),
                    homeAppearance = Appearance(blur = 0.5f),
                    parallax = 0.25f,
                    wallhavenKey = "secret",
                    pixiv = PixivAccount("1", "me", "refresh-token"),
                    favorites = listOf(favorite),
                ),
            )
            ByteArrayOutputStream().also { runBlocking { Backups(from.store, from.blobs).export(it) } }.toByteArray()
        }
        val manifest = ZipInputStream(exported.inputStream()).use { zip ->
            generateSequence { zip.nextEntry }.first { it.name == "backup.json" }
            zip.readBytes().decodeToString()
        }
        assertFalse("secret" in manifest || "refresh-token" in manifest)
        fixture("to").use { to ->
            val history = to.stored("y")
            to.open(AppData(wallhavenKey = "mine", history = listOf(history)))
            runBlocking { Backups(to.store, to.blobs).import(exported.inputStream()) }
            val data = runBlocking { to.store.current() }
            assertEquals(sources, data.sources)
            assertEquals(Feed("s"), data.home)
            assertEquals(Appearance(blur = 0.5f), data.homeAppearance)
            assertEquals(0.25f, data.parallax)
            assertEquals(listOf("x"), data.favorites.map { it.id })
            assertTrue(to.blobs.file(data.favorites.single().blob).isFile)
            assertEquals("mine", data.wallhavenKey)
            assertEquals(listOf("y"), data.history.map { it.id })
        }
    }

    @Test
    fun `a backup from version 2 keeps its sources and settings`() = fixture("to").use { to ->
        to.open(AppData(sources = sources, wallhavenKey = "mine"))
        val old = ByteArrayOutputStream().also { output ->
            ZipOutputStream(output).use { zip ->
                zip.putNextEntry(ZipEntry("backup.json"))
                zip.write(Version2.BACKUP.encodeToByteArray())
                zip.closeEntry()
            }
        }.toByteArray()
        runBlocking { Backups(to.store, to.blobs).import(old.inputStream()) }
        val data = runBlocking { to.store.current() }
        assertEquals(Version2.UPGRADED_SOURCES, data.sources)
        assertEquals(Feed(Version2.NEKOS_BEST), data.home)
        assertEquals(Feed("m1", Frequency.HOURLY), data.lock)
        assertEquals("mine", data.wallhavenKey)
    }

    @Test
    fun `a backup that is not valid changes nothing`() = fixture("to").use { to ->
        to.open(AppData(sources = sources))
        val broken = ByteArrayOutputStream().also { output ->
            ZipOutputStream(output).use { zip ->
                zip.putNextEntry(ZipEntry("backup.json"))
                zip.write("""{"version":1,"sources":[{"id":"x"}]}""".encodeToByteArray())
                zip.closeEntry()
            }
        }.toByteArray()
        assertThrows(IOException::class.java) { runBlocking { Backups(to.store, to.blobs).import(broken.inputStream()) } }
        assertEquals(sources, runBlocking { to.store.current() }.sources)
    }
}
