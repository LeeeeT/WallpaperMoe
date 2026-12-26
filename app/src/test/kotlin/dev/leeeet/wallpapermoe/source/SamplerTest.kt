package dev.leeeet.wallpapermoe.source

import dev.leeeet.wallpapermoe.Fixture
import dev.leeeet.wallpapermoe.model.AppData
import dev.leeeet.wallpapermoe.model.CombineMode
import dev.leeeet.wallpapermoe.model.Image
import dev.leeeet.wallpapermoe.model.Pick
import dev.leeeet.wallpapermoe.model.Provider
import dev.leeeet.wallpapermoe.model.Recipe
import dev.leeeet.wallpapermoe.model.Refresh
import dev.leeeet.wallpapermoe.model.Save
import dev.leeeet.wallpapermoe.model.Saved
import dev.leeeet.wallpapermoe.model.Screen
import dev.leeeet.wallpapermoe.model.Source
import dev.leeeet.wallpapermoe.model.SourceState
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SamplerTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val unsplash = Source("u", "Unsplash", Recipe.Unsplash())
    private val favorites = Source("f", "Favorites", Recipe.Favorites(Pick.IN_TURN))

    private fun saved(save: Save = Save()) = Source("s", "Saved", Recipe.SaveForLater("u", save))

    private fun combine(mode: CombineMode, vararg inputs: String) = Source("c", "Mix", Recipe.Combine(inputs.toList(), mode))

    private fun Fixture.sample(sourceId: String, online: Boolean = true): Image = runBlocking {
        store.pinned { pins -> sampler.sample(Screen.HOME, sourceId, pins, online) }
    }

    private fun Fixture.failure(sourceId: String, online: Boolean = true): Failure =
        assertThrows(SampleException::class.java) { sample(sourceId, online) }.failure

    @Test
    fun `save for later keeps new wallpapers and reuses them when its input fails`() = Fixture(folder.root).use { fixture ->
        fixture.open(AppData(sources = listOf(unsplash, saved())))
        val first = fixture.sample("s")
        val second = fixture.sample("s")
        assertEquals(listOf("unsplash:p1", "unsplash:p2"), listOf(first.id, second.id))
        fixture.network.down = true
        assertTrue(fixture.sample("s").id in setOf(first.id, second.id))
    }

    @Test
    fun `save for later reports the input failure when it has nothing saved`() = Fixture(folder.root).use { fixture ->
        fixture.open(AppData(sources = listOf(unsplash, saved())))
        fixture.network.down = true
        assertEquals(Failure.Unavailable(Provider.UNSPLASH), fixture.failure("s"))
    }

    @Test
    fun `a full save list is reused in turn until the refresh is due`() = Fixture(folder.root).use { fixture ->
        val images = List(10) { fixture.stored("old$it", Provider.UNSPLASH) }
        fixture.open(
            AppData(
                sources = listOf(unsplash, saved(Save(10, Refresh.HOURLY))),
                states = mapOf("s" to SourceState(saved = images.map { Saved(it, 0L) })),
            ),
        )
        fixture.time = 30 * 60_000L
        assertEquals(listOf("old0", "old1"), listOf(fixture.sample("s").id, fixture.sample("s").id))
        assertTrue(fixture.network.requests.isEmpty())
        fixture.time = 2 * 60 * 60_000L
        assertEquals("unsplash:p1", fixture.sample("s").id)
        val kept = runBlocking { fixture.store.current() }.state("s").saved.map { it.image.id }
        assertEquals(images.drop(1).map(Image::id) + "unsplash:p1", kept)
    }

    @Test
    fun `combine in turn alternates between its inputs`() = Fixture(folder.root).use { fixture ->
        val favorite = fixture.stored("x")
        fixture.open(AppData(sources = listOf(favorites, unsplash, combine(CombineMode.IN_TURN, "f", "u")), favorites = listOf(favorite)))
        assertEquals(listOf("x", "unsplash:p1", "x"), List(3) { fixture.sample("c").id })
    }

    @Test
    fun `combine first available skips an input that fails`() = Fixture(folder.root).use { fixture ->
        val favorite = fixture.stored("x")
        fixture.open(AppData(sources = listOf(favorites, unsplash, combine(CombineMode.FIRST_AVAILABLE, "u", "f")), favorites = listOf(favorite)))
        fixture.network.down = true
        assertEquals("x", fixture.sample("c").id)
    }

    @Test
    fun `combine first available reports the first failure when every input fails`() = Fixture(folder.root).use { fixture ->
        fixture.open(AppData(sources = listOf(favorites, unsplash, combine(CombineMode.FIRST_AVAILABLE, "u", "f"))))
        fixture.network.down = true
        assertEquals(Failure.Unavailable(Provider.UNSPLASH), fixture.failure("c"))
    }

    @Test
    fun `picsum samples come from the queued list in turn`() = Fixture(folder.root).use { fixture ->
        val picsum = Source("p", "Picsum", Recipe.Picsum(Pick.IN_TURN))
        fixture.open(AppData(sources = listOf(picsum)))
        assertEquals(listOf("picsum:7", "picsum:8"), listOf(fixture.sample("p").id, fixture.sample("p").id))
        assertEquals(Failure.Metered, fixture.failure("p", online = false))
    }

    @Test
    fun `an offline sample uses only the sources on the device`() = Fixture(folder.root).use { fixture ->
        val favorite = fixture.stored("x")
        fixture.open(AppData(sources = listOf(favorites, unsplash, combine(CombineMode.FIRST_AVAILABLE, "u", "f")), favorites = listOf(favorite)))
        assertEquals("x", fixture.sample("c", online = false).id)
        assertEquals(Failure.Metered, fixture.failure("u", online = false))
        assertTrue(fixture.network.requests.isEmpty())
    }
}
