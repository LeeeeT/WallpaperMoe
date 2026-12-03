package dev.leeeet.wallpapermoe.data

import dev.leeeet.wallpapermoe.Fixture
import dev.leeeet.wallpapermoe.model.AppData
import dev.leeeet.wallpapermoe.model.Appearance
import dev.leeeet.wallpapermoe.model.Feed
import dev.leeeet.wallpapermoe.model.Frequency
import dev.leeeet.wallpapermoe.model.Screen
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class StoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `app data from version 2 keeps the sources, settings and images`() = Fixture(folder.root).use { fixture ->
        fixture.stateFile.writeText(Version2.STATE)
        fixture.open(AppData())
        val data = runBlocking { fixture.store.current() }
        assertEquals(Version2.UPGRADED_SOURCES, data.sources)
        assertEquals(Feed(Version2.NEKOS_BEST), data.home)
        assertEquals(Feed("m1", Frequency.HOURLY), data.lock)
        assertEquals(Appearance(brightness = 0.8f, contrast = 1.2f, blur = 0.1f), data.lockAppearance)
        assertEquals("testkey123", data.wallhavenKey)
        assertEquals(mapOf(Screen.HOME to listOf(Version2.NEXT_HOME), Screen.LOCK to listOf(Version2.NEXT_LOCK)), data.prepared.mapValues { (_, images) -> images.map { it.id } })
        assertEquals(setOf("w1", "s1", "m1"), data.states.keys)
        assertEquals(5, data.state("s1").saved.size)
        assertEquals(5, data.history.size)
        assertEquals(2, data.favorites.size)
    }

    @Test
    fun `current app data stays the same when it is upgraded`() {
        val data = AppData(
            sources = Version2.UPGRADED_SOURCES,
            home = Feed(Version2.NEKOS_BEST),
            lock = Feed("m1", Frequency.HOURLY),
            wallhavenKey = "key",
        )
        assertEquals(data, decodeUpgraded<AppData>(moeJson.encodeToString(data)))
    }
}
