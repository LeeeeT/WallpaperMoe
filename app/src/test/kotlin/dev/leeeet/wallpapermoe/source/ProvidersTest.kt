package dev.leeeet.wallpapermoe.source

import dev.leeeet.wallpapermoe.data.moeJson
import dev.leeeet.wallpapermoe.model.BingResolution
import dev.leeeet.wallpapermoe.model.Kind
import dev.leeeet.wallpapermoe.model.LemmyType
import dev.leeeet.wallpapermoe.model.OwallStyle
import dev.leeeet.wallpapermoe.model.PixabayCategory
import dev.leeeet.wallpapermoe.model.Recipe
import dev.leeeet.wallpapermoe.model.Source
import dev.leeeet.wallpapermoe.model.newRecipe
import dev.leeeet.wallpapermoe.net.Http
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProvidersTest {
    private val http = Http()
    private val cover = Cover(1080, 2400)

    @Test
    fun `picsum builds a sized url from the photo id`() {
        val body = """[{"id":"10","author":"Jane Doe","width":5000,"height":3333,"url":"https://unsplash.com/photos/x","download_url":"https://picsum.photos/id/10/5000/3333"}]"""
        val candidates = Picsum(http).parse(body, cover)
        assertEquals(1, candidates.size)
        assertEquals("https://picsum.photos/id/10/1080/2400", candidates[0].url)
        assertEquals("Jane Doe", candidates[0].artist)
        assertEquals("https://unsplash.com/photos/x", candidates[0].pageUrl)
    }

    @Test
    fun `bing appends the requested resolution to the image base`() {
        val body = """{"images":[{"urlbase":"/th?id=OHR.Test","title":"A title","copyright":"A photographer","quiz":"/search?q=quiz"}]}"""
        val candidates = Bing(http).parse(body, BingResolution.PORTRAIT)
        assertEquals("https://www.bing.com/th?id=OHR.Test_1080x1920.jpg", candidates[0].url)
        assertEquals("https://www.bing.com/search?q=quiz", candidates[0].pageUrl)
        assertEquals("A title", candidates[0].title)
    }

    @Test
    fun `wikipedia strips tracking parameters and the file prefix`() {
        val body = """{"query":{"pages":{"1":{"title":"File:Snow.jpg","imageinfo":[{"url":"https://upload.wikimedia.org/Snow.jpg?utm_source=en.wikipedia.org","descriptionurl":"https://en.wikipedia.org/wiki/File:Snow.jpg","width":1000,"height":500}]}}}}"""
        val candidates = Wikipedia(http).parse(body)
        assertEquals("https://upload.wikimedia.org/Snow.jpg", candidates[0].url)
        assertEquals("Snow", candidates[0].title)
    }

    @Test
    fun `nasa keeps only image entries`() {
        val body = """[
            {"date":"2026-12-26","post_id":1,"title":"Pic","url":"https://science.nasa.gov/a","hdurl":"https://assets.example/a.jpg","media_type":"image","copyright":"NASA"},
            {"date":"2026-12-25","post_id":2,"title":"Clip","url":"https://science.nasa.gov/b","hdurl":"","media_type":"video"}
        ]"""
        val candidates = Nasa(http).parse(body)
        assertEquals(listOf("1"), candidates.map { it.id })
        assertEquals("https://science.nasa.gov/a", candidates[0].pageUrl)
    }

    @Test
    fun `spotlight reads the nested ad and prefers the portrait asset`() {
        val body = """{"batchrsp":{"items":[{"item":"{\"ad\":{\"title\":\"T\",\"copyright\":\"C\",\"ctaUri\":\"microsoft-edge:https://example.com/x\",\"entityId\":\"e1\",\"portraitImage\":{\"asset\":\"https://example.com/p.jpg\"},\"landscapeImage\":{\"asset\":\"https://example.com/l.jpg\"}}}"}]}}"""
        val candidates = Spotlight(http) { "US" }.parse(body, Recipe.Spotlight(), cover)
        assertEquals("https://example.com/p.jpg", candidates[0].url)
        assertEquals("e1", candidates[0].id)
        assertEquals("https://example.com/x", candidates[0].pageUrl)
    }

    @Test
    fun `pixel keeps only images and derives the category`() {
        val body = """{"tree":[{"path":"AOSP/one.png"},{"path":"README.md"},{"path":"Android-12/two words.jpg"}]}"""
        val entries = GooglePixel(http).parse(body)
        assertEquals(listOf("AOSP", "Android-12"), entries.map { it.category })
        assertEquals("https://raw.githubusercontent.com/wacko1805/Pixel-Wallpapers/main/Android-12/two%20words.jpg", entries[1].candidate.url)
    }

    @Test
    fun `owalls expands each style as its own candidate`() {
        val body = """{"0_0":{"light":"https://example.com/light.jpg","dark":"https://example.com/dark.jpg"}}"""
        val candidates = Owalls(http).parse(body)
        assertEquals(listOf("0_0-light", "0_0-dark"), candidates.map { it.id })
    }

    @Test
    fun `lemmy unwraps the image proxy and drops text posts`() {
        val body = """{"posts":[
            {"post":{"id":7,"name":"A pic","url":"https://lemmy.ml/api/v3/image_proxy?url=https%3A%2F%2Fexample.com%2Fpic.jpg","ap_id":"https://lemmy.world/post/7"},"creator":{"name":"Ann"}},
            {"post":{"id":8,"name":"Just text"},"creator":{"name":"Bob"}},
            {"post":{"id":9,"name":"A link","url":"https://example.com/article"},"creator":{"name":"Cat"}}
        ]}"""
        val candidates = Lemmy(http).parse(body)
        assertEquals(listOf("7"), candidates.map { it.id })
        assertEquals("https://example.com/pic.jpg", candidates[0].url)
        assertEquals("Ann", candidates[0].artist)
    }

    @Test
    fun `pixabay picks the large source and drops nsfw and wrong orientation`() {
        val body = """{"page":{"results":[
            {"id":1,"href":"/photos/a-1/","width":1000,"height":2000,"alt":"Tall","nsfw":false,"sources":{"1x":"https://cdn.example/s.jpg","large":"https://cdn.example/l.jpg","downloadUrl":"/images/download/x.jpg"},"user":{"username":"Ann","profileUrl":"/users/ann-1/"}},
            {"id":2,"href":"/photos/b-2/","width":2000,"height":1000,"alt":"Wide","nsfw":false,"sources":{"large":"https://cdn.example/w.jpg"},"user":{"username":"Bob"}},
            {"id":3,"href":"/photos/c-3/","width":1000,"height":2000,"alt":"Adult","nsfw":true,"sources":{"large":"https://cdn.example/a.jpg"},"user":{"username":"Cat"}}
        ]}}"""
        val candidates = Pixabay(http).parse(body, Recipe.Pixabay())
        assertEquals(listOf("1"), candidates.map { it.id })
        assertEquals("https://cdn.example/l.jpg", candidates[0].url)
        assertEquals("Ann", candidates[0].artist)
    }

    @Test
    fun `every new recipe survives a serialization round trip`() {
        val kinds = listOf(
            Kind.PICSUM, Kind.BING, Kind.WIKIPEDIA, Kind.NASA, Kind.SPOTLIGHT,
            Kind.PIXEL, Kind.OWALLS, Kind.LEMMY, Kind.PIXABAY,
        )
        val sources = kinds.mapIndexed { index, kind ->
            val recipe = when (kind) {
                Kind.OWALLS -> Recipe.Owalls(OwallStyle.DARK)
                Kind.LEMMY -> Recipe.Lemmy(sort = dev.leeeet.wallpapermoe.model.LemmySort.TOP_WEEK, postType = LemmyType.LOCAL)
                Kind.PIXABAY -> Recipe.Pixabay(query = "cats", category = PixabayCategory.VECTORS)
                Kind.BING -> Recipe.Bing(BingResolution.UHD)
                else -> kind.newRecipe()
            }
            Source("$index", kind.name, recipe)
        }
        val encoded = moeJson.encodeToString(sources)
        val decoded = moeJson.decodeFromString<List<Source>>(encoded)
        assertEquals(sources, decoded)
        assertTrue(decoded.all { it.recipe.kind.name == it.name })
    }
}
