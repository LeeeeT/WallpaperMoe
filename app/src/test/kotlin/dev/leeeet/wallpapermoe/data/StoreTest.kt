package dev.leeeet.wallpapermoe.data

import dev.leeeet.wallpapermoe.Fixture
import dev.leeeet.wallpapermoe.model.AppData
import dev.leeeet.wallpapermoe.model.Feed
import dev.leeeet.wallpapermoe.model.Recipe
import dev.leeeet.wallpapermoe.model.Source
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class StoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `app data from an older version gives a fresh start`() = Fixture(folder.root).use { fixture ->
        fixture.stateFile.writeText(
            """{"sources":[{"id":"k","name":"Keep ready","recipe":{"type":"keep_ready","sourceId":"w","save":null,"prepare":{"count":3}}}],"home":{"sourceId":"k"}}""",
        )
        val initial = AppData(sources = listOf(Source("n", "Nekos.best", Recipe.NekosBest())), home = Feed("n"))
        fixture.open(initial)
        assertEquals(initial, runBlocking { fixture.store.current() })
    }
}
