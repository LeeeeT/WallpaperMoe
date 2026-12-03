package dev.leeeet.wallpapermoe.service

import dev.leeeet.wallpapermoe.FakeScheduler
import dev.leeeet.wallpapermoe.Fixture
import dev.leeeet.wallpapermoe.model.AppData
import dev.leeeet.wallpapermoe.model.Feed
import dev.leeeet.wallpapermoe.model.Provider
import dev.leeeet.wallpapermoe.model.Recipe
import dev.leeeet.wallpapermoe.model.Screen
import dev.leeeet.wallpapermoe.model.Source
import dev.leeeet.wallpapermoe.source.Failure
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ChangerTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val unsplash = Source("u", "Unsplash", Recipe.Unsplash())
    private val favorites = Source("f", "Favorites", Recipe.Favorites())

    private fun Fixture.prepared(screen: Screen) = runBlocking { store.current() }.prepared(screen).map { it.id }

    @Test
    fun `prepare gets three wallpapers ready for each screen`() = Fixture(folder.root).use { fixture ->
        fixture.open(AppData(sources = listOf(unsplash), home = Feed("u"), lock = Feed("u")))
        assertTrue(runBlocking { fixture.changer.prepare() })
        assertEquals(3, fixture.prepared(Screen.HOME).size)
        assertEquals(3, fixture.prepared(Screen.LOCK).size)
    }

    @Test
    fun `prepare stops when the source repeats the same wallpaper`() = Fixture(folder.root).use { fixture ->
        fixture.network.page = { listOf("same") }
        fixture.open(AppData(sources = listOf(unsplash), home = Feed("u")))
        assertTrue(runBlocking { fixture.changer.prepare() })
        assertEquals(listOf("unsplash:same"), fixture.prepared(Screen.HOME))
        assertEquals(4, fixture.network.photoRequests)
    }

    @Test
    fun `prepare asks for a retry after a network failure`() = Fixture(folder.root).use { fixture ->
        fixture.network.down = true
        fixture.open(AppData(sources = listOf(unsplash), home = Feed("u")))
        assertFalse(runBlocking { fixture.changer.prepare() })
        assertTrue(fixture.prepared(Screen.HOME).isEmpty())
    }

    @Test
    fun `prepare leaves sources that do not download`() = Fixture(folder.root).use { fixture ->
        fixture.open(AppData(sources = listOf(favorites), home = Feed("f"), favorites = listOf(fixture.stored("x"))))
        assertTrue(runBlocking { fixture.changer.prepare() })
        assertTrue(fixture.prepared(Screen.HOME).isEmpty())
    }

    @Test
    fun `a change shows the first prepared wallpaper`() = Fixture(folder.root).use { fixture ->
        val first = fixture.stored("a", Provider.UNSPLASH)
        val second = fixture.stored("b", Provider.UNSPLASH)
        fixture.open(AppData(sources = listOf(unsplash), home = Feed("u"), prepared = mapOf(Screen.HOME to listOf(first, second))))
        runBlocking { fixture.changer.changeNow(Screen.HOME).join() }
        val data = runBlocking { fixture.store.current() }
        assertEquals("a", data.shown[Screen.HOME]?.image?.id)
        assertEquals(listOf("b"), data.prepared(Screen.HOME).map { it.id })
        assertTrue(fixture.blobs.file(first.blob).isFile)
        assertTrue(fixture.network.requests.isEmpty())
    }

    @Test
    fun `a manual change that fails for a network reason reports a missed change`() = Fixture(folder.root).use { fixture ->
        fixture.network.down = true
        fixture.open(AppData(sources = listOf(unsplash), home = Feed("u")))
        runBlocking {
            val missed = async(Dispatchers.Default, CoroutineStart.UNDISPATCHED) { fixture.changer.missed.first() }
            fixture.changer.changeNow(Screen.HOME).join()
            assertEquals(MissedChange(Screen.HOME, Failure.Unavailable(Provider.UNSPLASH)), withTimeout(5_000) { missed.await() })
        }
        assertEquals(Status.Idle, fixture.changer.status.value[Screen.HOME])
    }

    @Test
    fun `a failure that needs the user stays as the status`() = Fixture(folder.root).use { fixture ->
        fixture.open(AppData(sources = listOf(favorites), home = Feed("f")))
        runBlocking { fixture.changer.changeNow(Screen.HOME).join() }
        assertEquals(Status.Failed(Failure.FavoritesEmpty), fixture.changer.status.value[Screen.HOME])
    }

    @Test
    fun `an automatic change waits for an unmetered network without an error`() = Fixture(folder.root).use { fixture ->
        fixture.device.unmetered = false
        fixture.open(AppData(sources = listOf(unsplash), home = Feed("u"), unmeteredOnly = true))
        runBlocking { fixture.changer.screenOff().join() }
        assertEquals(Status.Idle, fixture.changer.status.value[Screen.HOME])
        assertNull(runBlocking { fixture.store.current() }.shown[Screen.HOME])
        assertTrue(fixture.network.requests.isEmpty())
    }

    @Test
    fun `a network setting change replaces the waiting preparation`() {
        Fixture(folder.root).use { fixture ->
            fixture.open(AppData(sources = listOf(unsplash), home = Feed("u")))
            runBlocking {
                withTimeout(5_000) { fixture.scheduler.calls.first { it == listOf(FakeScheduler.Call(false, false)) } }
                fixture.store.update { it.copy(unmeteredOnly = true) }
                withTimeout(5_000) { fixture.scheduler.calls.first { FakeScheduler.Call(true, true) in it } }
            }
        }
    }
}
