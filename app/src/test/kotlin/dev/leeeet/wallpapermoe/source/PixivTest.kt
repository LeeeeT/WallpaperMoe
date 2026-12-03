package dev.leeeet.wallpapermoe.source

import dev.leeeet.wallpapermoe.model.AppData
import dev.leeeet.wallpapermoe.model.PixivAccount
import dev.leeeet.wallpapermoe.model.PixivFeed
import dev.leeeet.wallpapermoe.model.PixivRanking
import dev.leeeet.wallpapermoe.model.Problem
import dev.leeeet.wallpapermoe.model.Recipe
import dev.leeeet.wallpapermoe.model.Source
import dev.leeeet.wallpapermoe.model.SourceState
import dev.leeeet.wallpapermoe.model.Candidate
import dev.leeeet.wallpapermoe.model.problems
import dev.leeeet.wallpapermoe.model.withPixiv
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PixivTest {
    private val cover = Cover(1080, 2400)

    private fun work(
        width: Int = 2000,
        height: Int = 3000,
        sanity: Int = 2,
        restriction: Int = 0,
        ai: Boolean = false,
        bookmarks: Int = 0,
        illustration: Boolean = true,
    ) = PixivWork("1", "https://i.pximg.net/a.png", width, height, null, null, "2", illustration, sanity, restriction, ai, bookmarks)

    @Test
    fun `the content levels follow the restriction and the sanity level`() {
        val safe = Recipe.Pixiv(safe = true)
        assertTrue(safe.accepts(work(sanity = 2), cover))
        assertFalse(safe.accepts(work(sanity = 4), cover))
        assertFalse(safe.accepts(work(restriction = 1), cover))
        assertTrue(Recipe.Pixiv(safe = false, suggestive = true).accepts(work(sanity = 6), cover))
        assertTrue(Recipe.Pixiv(safe = false, adult = true).accepts(work(restriction = 1, sanity = 6), cover))
        assertFalse(Recipe.Pixiv(safe = true, suggestive = true, adult = true).accepts(work(restriction = 2), cover))
    }

    @Test
    fun `a work must fit the orientation and the screen`() {
        val recipe = Recipe.Pixiv()
        assertFalse(recipe.accepts(work(width = 3000, height = 2000), cover))
        assertTrue(recipe.copy(landscape = true).accepts(work(width = 3000, height = 2000), cover))
        assertTrue(recipe.accepts(work(width = 2000, height = 2000), cover))
        assertTrue(recipe.accepts(work(width = 800, height = 1600), cover))
        assertFalse(recipe.accepts(work(width = 700, height = 1500), cover))
    }

    @Test
    fun `filters remove AI works, other work types and works with few bookmarks`() {
        val recipe = Recipe.Pixiv()
        assertFalse(recipe.accepts(work(ai = true), cover))
        assertTrue(recipe.copy(hideAi = false).accepts(work(ai = true), cover))
        assertFalse(recipe.accepts(work(illustration = false), cover))
        val search = recipe.copy(feed = PixivFeed.SEARCH, tag = "風景", minBookmarks = 500)
        assertFalse(search.accepts(work(bookmarks = 499), cover))
        assertTrue(search.accepts(work(bookmarks = 500), cover))
        assertTrue(recipe.copy(minBookmarks = 500).accepts(work(bookmarks = 0), cover))
    }

    @Test
    fun `only premium accounts use the minimum bookmarks`() {
        val search = Recipe.Pixiv(feed = PixivFeed.SEARCH, tag = "風景", minBookmarks = 500)
        assertEquals(500, search.forAccount(PixivAccount("2", "me", "token", premium = true)).minBookmarks)
        assertEquals(0, search.forAccount(PixivAccount("2", "me", "token")).minBookmarks)
        assertEquals(0, search.forAccount(null).minBookmarks)
    }

    @Test
    fun `an artist is an ID or a profile link`() {
        assertEquals("11", Recipe.Pixiv(artist = " 11 ").artistId)
        assertEquals("11", Recipe.Pixiv(artist = "https://www.pixiv.net/users/11").artistId)
        assertEquals("11", Recipe.Pixiv(artist = "https://www.pixiv.net/en/users/11/").artistId)
        assertEquals("11", Recipe.Pixiv(artist = "pixiv.net/users/11").artistId)
        assertNull(Recipe.Pixiv(artist = "https://www.pixiv.net/artworks/11").artistId)
        assertNull(Recipe.Pixiv(artist = "someone").artistId)
    }

    @Test
    fun `validation reports each pixiv problem`() {
        val account = PixivAccount("2", "me", "token")
        fun problems(recipe: Recipe, data: AppData = AppData(pixiv = account)) = data.problems(Source("p", "", recipe))
        assertEquals(listOf(Problem.PIXIV_ACCOUNT), problems(Recipe.Pixiv(), AppData()))
        assertEquals(listOf(Problem.PIXIV_CONTENT), problems(Recipe.Pixiv(safe = false)))
        assertEquals(
            listOf(Problem.PIXIV_NO_ADULT_RANKING),
            problems(Recipe.Pixiv(ranking = PixivRanking.MONTHLY, safe = false, adult = true)),
        )
        assertEquals(emptyList<Problem>(), problems(Recipe.Pixiv(ranking = PixivRanking.DAILY, safe = false, adult = true)))
        assertEquals(listOf(Problem.PIXIV_ASPECT), problems(Recipe.Pixiv(portrait = false)))
        assertEquals(listOf(Problem.PIXIV_ARTIST), problems(Recipe.Pixiv(feed = PixivFeed.ARTIST, artist = "x")))
        assertEquals(listOf(Problem.PIXIV_TAG), problems(Recipe.Pixiv(feed = PixivFeed.SEARCH, tag = " ")))
        assertEquals(listOf(Problem.UNSPLASH_ASPECT), problems(Recipe.Unsplash(portrait = false)))
    }

    @Test
    fun `a new account restarts the pixiv feeds only`() {
        val state = SourceState(candidates = listOf(Candidate("1", "u")), cursors = mapOf("a" to "b"), turn = 3)
        val data = AppData(
            sources = listOf(Source("p", "p", Recipe.Pixiv()), Source("u", "u", Recipe.Unsplash())),
            states = mapOf("p" to state, "u" to state),
        )
        val signedIn = data.withPixiv(PixivAccount("2", "me", "token"))
        assertEquals(SourceState(turn = 3), signedIn.state("p"))
        assertEquals(state, signedIn.state("u"))
    }

    @Test
    fun `the enlargement is the larger of the two scales`() {
        assertEquals(1.2f, cover.enlargement(900, 2400), 0.001f)
        assertEquals(0.5f, cover.enlargement(2160, 4800), 0.001f)
        assertEquals(Float.POSITIVE_INFINITY, cover.enlargement(0, 100), 0f)
    }
}
