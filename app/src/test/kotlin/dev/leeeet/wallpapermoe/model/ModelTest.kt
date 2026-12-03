package dev.leeeet.wallpapermoe.model

import dev.leeeet.wallpapermoe.data.moeJson
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelTest {
    private fun image(id: String) = Image(id, "blob-$id", "image/png", 100, 200, 1000, Provider.WALLHAVEN)

    private val wallhaven = Source("w", "wall", Recipe.Wallhaven())
    private val ready = Source("k", "ready", Recipe.SaveForLater(sourceId = "w"))
    private val mix = Source("c", "mix", Recipe.Combine(listOf("k", "w")))
    private val data = AppData(sources = listOf(wallhaven, ready, mix), home = Feed("c"))

    @Test
    fun `a generated name counts up from the base name`() {
        assertEquals("Wallhaven", data.sources.generatedName("Wallhaven"))
        val saved = data.withSource(Source("n", " Wallhaven ", Recipe.Wallhaven()))
        assertEquals("Wallhaven", saved.source("n")?.name)
        assertEquals("Wallhaven 2", saved.sources.generatedName("Wallhaven"))
    }

    @Test
    fun `a copy goes below the original with the next free number`() {
        val filled = data.copy(states = mapOf("k" to SourceState(turn = 1)))
        val copied = filled.withCopy("k", "k2")
        assertEquals(listOf("w", "k", "k2", "c"), copied.sources.map(Source::id))
        assertEquals(Source("k2", "ready 2", ready.recipe), copied.source("k2"))
        assertNull(copied.states["k2"])
        assertEquals("c", copied.home.sourceId)
        assertEquals("ready 3", copied.withCopy("k2", "k3").source("k3")?.name)
        assertEquals("ready 4", copied.withCopy("k2", "k3").withCopy("k2", "k4").source("k4")?.name)
        val named = listOf(Source("a", "Area 51", Recipe.Wallhaven()), Source("b", "Area 52", Recipe.Wallhaven()))
        assertEquals("Area 53", named.copyName("Area 51"))
        assertEquals(copied, copied.withCopy("missing", "x"))
    }

    @Test
    fun `a recipe change resets the source and its dependents`() {
        val state = SourceState(turn = 1)
        val filled = data.copy(states = mapOf("w" to state, "k" to state, "c" to state))
            .withFeed(Screen.LOCK, Feed("k"))
            .withPrepared(Screen.HOME, image("h"))
            .withPrepared(Screen.LOCK, image("l"))
        val renamed = filled.withSource(wallhaven.copy(name = "other"))
        assertEquals(setOf("w", "k", "c"), renamed.states.keys)
        assertEquals(filled.prepared, renamed.prepared)
        val edited = filled.withSource(wallhaven.copy(recipe = Recipe.Wallhaven(query = "sky")))
        assertTrue(edited.states.isEmpty())
        assertTrue(edited.prepared.isEmpty())
        val leaf = filled.withSource(mix.copy(recipe = Recipe.Combine(listOf("w", "k"))))
        assertEquals(setOf("w", "k"), leaf.states.keys)
        assertEquals(setOf(Screen.LOCK), leaf.prepared.keys)
    }

    @Test
    fun `a deleted source leaves the feed without a source`() {
        val deleted = data.withoutSource("c")
        assertNull(deleted.home.sourceId)
        assertNull(deleted.source("c"))
    }

    @Test
    fun `a draft cannot use a source that uses the draft`() {
        val cyclic = wallhaven.copy(recipe = Recipe.SaveForLater(sourceId = "c"))
        assertTrue(Problem.INPUT_CYCLE in data.problems(cyclic))
        assertEquals(emptyList<Source>(), data.eligibleInputs(wallhaven))
        assertEquals(listOf("w", "k"), data.eligibleInputs(mix).map(Source::id))
    }

    @Test
    fun `validation reports each recipe problem`() {
        assertEquals(listOf(Problem.NAME_TAKEN), data.problems(Source("n", "wall", Recipe.Favorites())))
        assertEquals(
            listOf(Problem.WALLHAVEN_CATEGORY, Problem.WALLHAVEN_KEY),
            data.problems(Source("n", "", Recipe.Wallhaven(general = false, anime = false, nsfw = true))),
        )
        assertEquals(
            listOf(Problem.SAVE_FOR_LATER_SOURCE),
            data.problems(Source("n", "", Recipe.SaveForLater())),
        )
        assertEquals(listOf(Problem.COMBINE_SOURCES), data.problems(Source("n", "", Recipe.Combine(listOf("w", "w")))))
        assertEquals(emptyList<Problem>(), data.problems(mix))
    }

    @Test
    fun `the history keeps the newest images without duplicates`() {
        var current = data
        for (index in 1..25) current = current.showing(Screen.HOME, image("i$index"), index.toLong())
        current = current.showing(Screen.HOME, image("i20"), 26)
        assertEquals(HISTORY_LIMIT, current.history.size)
        assertEquals(listOf("i20", "i25", "i24"), current.history.take(3).map(Image::id))
        assertEquals("i20", current.shown(Screen.HOME)?.image?.id)
    }

    @Test
    fun `the lock screen follows the home screen until it has its own feed`() {
        val shown = data.showing(Screen.HOME, image("home"), 1)
        assertEquals("home", shown.shown(Screen.LOCK)?.image?.id)
        val separate = shown.withFeed(Screen.LOCK, Feed("w")).showing(Screen.LOCK, image("lock"), 2)
        assertEquals("lock", separate.shown(Screen.LOCK)?.image?.id)
        val joined = separate.withFeed(Screen.LOCK, null)
        assertEquals("home", joined.shown(Screen.LOCK)?.image?.id)
        assertFalse("blob-lock" in joined.copy(history = emptyList()).blobs())
    }

    @Test
    fun `a lock screen that follows the home screen changes the home feed`() {
        val shared = data.withActiveFeed(Screen.LOCK) { it.copy(frequency = Frequency.HOURLY) }
        assertNull(shared.lock)
        assertEquals(Frequency.HOURLY, shared.home.frequency)
        val separate = data.withFeed(Screen.LOCK, Feed("w")).withActiveFeed(Screen.LOCK) { it.copy(sourceId = "k") }
        assertEquals("k", separate.lock?.sourceId)
        assertEquals("c", separate.home.sourceId)
    }

    @Test
    fun `prepared images stay referenced until they are shown or their feed changes`() {
        val ready = data.withPrepared(Screen.HOME, image("a")).withPrepared(Screen.HOME, image("b"))
        assertEquals(setOf("blob-a", "blob-b"), ready.blobs())
        assertEquals(listOf("a", "b"), ready.showing(Screen.HOME, image("other"), 1).prepared(Screen.HOME).map(Image::id))
        val shown = ready.showing(Screen.HOME, image("a"), 1)
        assertEquals(listOf("b"), shown.prepared(Screen.HOME).map(Image::id))
        assertEquals("a", shown.shown(Screen.HOME)?.image?.id)
        assertTrue(shown.showing(Screen.HOME, image("b"), 2).prepared.isEmpty())
        assertTrue(ready.withFeed(Screen.HOME, Feed("w")).prepared.isEmpty())
    }

    @Test
    fun `a next image goes before the prepared images`() {
        val ready = data.withPrepared(Screen.HOME, image("a")).withPrepared(Screen.HOME, image("b"))
        assertEquals(listOf("c", "a", "b"), ready.withNext(Screen.HOME, image("c")).prepared(Screen.HOME).map(Image::id))
        assertEquals(listOf("b", "a"), ready.withNext(Screen.HOME, image("b")).prepared(Screen.HOME).map(Image::id))
    }

    @Test
    fun `placing a source on one screen separates the lock screen and keeps its image`() {
        val shown = data.showing(Screen.HOME, image("home"), 1)
        val home = shown.placing("w", Placement.HOME)
        assertEquals("w", home.home.sourceId)
        assertEquals("c", home.lock?.sourceId)
        assertEquals("home", home.shown(Screen.LOCK)?.image?.id)
        val lock = shown.placing("w", Placement.LOCK)
        assertEquals("c", lock.home.sourceId)
        assertEquals("w", lock.lock?.sourceId)
        val both = lock.placing("k", Placement.BOTH)
        assertNull(both.lock)
        assertEquals("k", both.home.sourceId)
    }

    @Test
    fun `prepared images follow the source of their screen`() {
        val ready = data.withPrepared(Screen.HOME, image("next"))
        assertEquals(listOf("next"), ready.withActiveFeed(Screen.HOME) { it.copy(frequency = Frequency.HOURLY) }.prepared(Screen.HOME).map(Image::id))
        assertTrue(ready.withActiveFeed(Screen.HOME) { it.copy(sourceId = "w") }.prepared.isEmpty())
        assertTrue(ready.withoutSource("c").prepared.isEmpty())
    }

    @Test
    fun `favorites take the given order and keep images that the order does not name`() {
        val data = AppData().withFavorite(image("a"), true).withFavorite(image("b"), true).withFavorite(image("c"), true)
        val ordered = data.withFavoriteOrder(listOf("a", "c", "x"))
        assertEquals(listOf("a", "c", "b"), ordered.favorites.map { it.id })
    }

    @Test
    fun `a favorite added again goes back to its index once`() {
        val data = AppData().withFavorite(image("a"), true).withFavorite(image("b"), true).withFavorite(image("c"), true)
        val restored = data.withFavorite(image("b"), false).withFavoriteAt(image("b"), 1)
        assertEquals(listOf("c", "b", "a"), restored.favorites.map { it.id })
        assertEquals(restored, restored.withFavoriteAt(image("b"), 0))
        assertEquals(listOf("c", "a", "b"), data.withFavorite(image("b"), false).withFavoriteAt(image("b"), 9).favorites.map { it.id })
    }

    @Test
    fun `the favorites grid keeps its order and adds new favorites in place`() {
        val tiles = listOf(image("a"), image("b"), image("c"), image("d"))
        assertEquals(listOf("a", "b", "c", "d"), tiles.including(listOf(image("a"), image("c"))).map { it.id })
        assertEquals(listOf("a", "b", "c"), tiles.take(3).including(listOf(image("c"), image("a"))).map { it.id })
        assertEquals(listOf("e", "a", "b"), listOf(image("a"), image("b")).including(listOf(image("e"), image("a"))).map { it.id })
        assertEquals(listOf("a", "n", "x", "b"), listOf(image("a"), image("x"), image("b")).including(listOf(image("a"), image("n"), image("b"))).map { it.id })
        assertEquals(listOf("a", "b"), emptyList<Image>().including(listOf(image("a"), image("b"))).map { it.id })
    }

    @Test
    fun `a feed is due after its interval`() {
        val hourly = data.copy(home = Feed("c", Frequency.HOURLY))
        assertTrue(hourly.due(Screen.HOME, 0))
        val shown = hourly.showing(Screen.HOME, image("a"), 1_000_000)
        assertFalse(shown.due(Screen.HOME, 1_000_000 + 59 * 60_000))
        assertTrue(shown.due(Screen.HOME, 1_000_000 + 60 * 60_000))
        assertTrue(shown.due(Screen.HOME, 500_000))
        assertFalse(shown.due(Screen.LOCK, Long.MAX_VALUE))
        assertFalse(data.copy(home = Feed()).due(Screen.HOME, 0))
    }

    @Test
    fun `a feed that never changes is due only before its first wallpaper`() {
        val never = data.copy(home = Feed("c", Frequency.NEVER))
        assertTrue(never.due(Screen.HOME, 0))
        val shown = never.showing(Screen.HOME, image("a"), 1_000_000)
        assertFalse(shown.due(Screen.HOME, Long.MAX_VALUE))
        assertFalse(shown.due(Screen.HOME, 0))
    }

    @Test
    fun `the referenced blobs cover every place that keeps an image`() {
        val state = SourceState(saved = listOf(Saved(image("s"), 1)))
        val full = data.showing(Screen.HOME, image("h"), 1)
            .withFavorite(image("f"), true)
            .withPrepared(Screen.HOME, image("p"))
            .copy(states = mapOf("k" to state))
        assertEquals(setOf("blob-h", "blob-f", "blob-s", "blob-p"), full.blobs())
        assertEquals(setOf("blob-h", "blob-s", "blob-p"), full.withFavorite(image("f"), false).blobs())
    }

    @Test
    fun `sources survive serialization`() {
        val json = Json { encodeDefaults = true }
        assertEquals(data, json.decodeFromString<AppData>(json.encodeToString(data)))
    }

    @Test
    fun `stored keep ready sources load as save for later`() {
        val stored = """
            {"sources":[
              {"id":"k","name":"Keep ready","recipe":{"type":"keep_ready","sourceId":"w","save":null,"prepare":{"count":3}}},
              {"id":"s","name":"Saved","recipe":{"type":"keep_ready","sourceId":"w","save":{"count":20,"refresh":"DAILY"},"prepare":null}}
            ],
            "next":{"HOME":{"id":"n","blob":"b","mime":"image/png","width":1,"height":1,"bytes":1,"provider":"WALLHAVEN"}},
            "states":{"k":{"prepared":[]}}}
        """
        val loaded = moeJson.decodeFromString<AppData>(stored)
        assertEquals(Recipe.SaveForLater("w", save = null), loaded.source("k")?.recipe)
        assertEquals(Recipe.SaveForLater("w", Save(20, Refresh.DAILY)), loaded.source("s")?.recipe)
        assertTrue(loaded.prepared.isEmpty())
    }

    @Test
    fun `the initial data feeds both screens from nekos best`() {
        val initial = initialData("Nekos.best")
        assertEquals(Recipe.NekosBest(listOf("neko", "waifu"), Pick.RANDOM), initial.source(initial.home.sourceId)?.recipe)
        assertEquals(1, initial.sources.size)
        assertNull(initial.lock)
        assertEquals(initial, initial.normalized())
    }
}
