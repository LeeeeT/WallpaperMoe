package dev.leeeet.wallpapermoe.source

import dev.leeeet.wallpapermoe.BuildConfig
import dev.leeeet.wallpapermoe.model.BingResolution
import dev.leeeet.wallpapermoe.model.Candidate
import dev.leeeet.wallpapermoe.model.Channel
import dev.leeeet.wallpapermoe.model.OwallStyle
import dev.leeeet.wallpapermoe.model.Recipe
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import dev.leeeet.wallpapermoe.net.Http
import dev.leeeet.wallpapermoe.net.RequestGate
import kotlin.math.ceil
import kotlin.math.max
import kotlin.random.Random
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

data class Cover(val width: Int, val height: Int) {
    fun scaledWidth(imageWidth: Int, imageHeight: Int): Int {
        if (imageWidth <= 0 || imageHeight <= 0) return width
        val scale = max(width.toDouble() / imageWidth, height.toDouble() / imageHeight)
        return if (scale < 1.0) ceil(imageWidth * scale).toInt() else imageWidth
    }
}

class Unsplash(private val http: Http) {
    suspend fun random(recipe: Recipe.Unsplash, cover: Cover): List<Candidate> {
        val url = "https://unsplash.com/napi/photos/random".toHttpUrl().newBuilder().apply {
            addQueryParameter("count", "30")
            addQueryParameter("content_filter", "high")
            val query = recipe.query.trim()
            if (query.isEmpty()) addQueryParameter("topics", WALLPAPERS_TOPIC) else addQueryParameter("query", query)
            if (recipe.portrait != recipe.landscape) addQueryParameter("orientation", if (recipe.portrait) "portrait" else "landscape")
        }.build()
        return http.json.decodeFromString<List<Photo>>(http.text(url)).mapNotNull { it.candidate(cover) }
    }

    @Serializable
    private data class Photo(
        val id: String = "",
        val width: Int = 0,
        val height: Int = 0,
        val premium: Boolean = false,
        val plus: Boolean = false,
        val description: String? = null,
        @SerialName("alt_description") val altDescription: String? = null,
        val urls: Urls = Urls(),
        val links: Links = Links(),
        val user: User = User(),
    ) {
        fun candidate(cover: Cover): Candidate? {
            if (id.isBlank() || premium || plus) return null
            val raw = urls.raw?.toHttpUrlOrNull()?.takeIf { it.isHttps } ?: return null
            val url = raw.newBuilder()
                .addQueryParameter("w", cover.scaledWidth(width, height).toString())
                .addQueryParameter("fm", "jpg")
                .addQueryParameter("q", "85")
                .build()
            return Candidate(
                id = id,
                url = url.toString(),
                pageUrl = links.html.webUrl(),
                title = (description ?: altDescription)?.trim()?.ifEmpty { null },
                artist = user.name?.trim()?.ifEmpty { null },
                artistUrl = user.links.html.webUrl(),
            )
        }
    }

    @Serializable
    private data class Urls(val raw: String? = null)

    @Serializable
    private data class Links(val html: String? = null)

    @Serializable
    private data class User(val name: String? = null, val links: Links = Links())

    private companion object {
        const val WALLPAPERS_TOPIC = "bo8jQKTaE0Y"
    }
}

private fun String?.webUrl(): String? = this?.trim()?.toHttpUrlOrNull()?.toString()

class Wallhaven(private val http: Http) {
    data class Page(val candidates: List<Candidate>, val lastPage: Int)

    private val gate = RequestGate(60_000L / 45)

    suspend fun search(recipe: Recipe.Wallhaven, key: String, page: Int): Page {
        val authenticated = recipe.nsfw && key.isNotBlank()
        if (!recipe.sfw && !recipe.sketchy && !authenticated) return Page(emptyList(), 1)
        val url = "https://wallhaven.cc/api/v1/search".toHttpUrl().newBuilder().apply {
            if (recipe.query.isNotBlank()) addQueryParameter("q", recipe.query.trim())
            addQueryParameter("categories", bits(recipe.general, recipe.anime, recipe.people))
            addQueryParameter("purity", bits(recipe.sfw, recipe.sketchy, authenticated))
            if (recipe.portrait != recipe.landscape) {
                addQueryParameter("ratios", if (recipe.portrait) "portrait" else "landscape")
            }
            addQueryParameter("sorting", recipe.sorting.apiValue)
            addQueryParameter("page", page.toString())
        }.build()
        gate.await()
        val body = http.text(url, if (authenticated) mapOf("X-API-Key" to key.trim()) else emptyMap())
        val response = http.json.decodeFromString<SearchResponse>(body)
        val candidates = response.data.mapNotNull { item ->
            val id = item.id?.takeIf(String::isNotBlank) ?: return@mapNotNull null
            val path = item.path?.toHttpUrlOrNull() ?: return@mapNotNull null
            Candidate(id, path.toString(), item.url?.toHttpUrlOrNull()?.toString())
        }
        return Page(candidates, response.meta?.lastPage ?: 1)
    }

    private fun bits(vararg flags: Boolean) = flags.joinToString("") { if (it) "1" else "0" }

    @Serializable
    private data class SearchResponse(val data: List<Item> = emptyList(), val meta: Meta? = null)

    @Serializable
    private data class Item(val id: String? = null, val url: String? = null, val path: String? = null)

    @Serializable
    private data class Meta(@SerialName("last_page") val lastPage: Int = 1)
}

class NekosBest(private val http: Http) {
    data class Art(val url: String, val pageUrl: String?, val artist: String?, val artistUrl: String?)

    private val gate = RequestGate(60_000L / 200)

    @Volatile
    private var categories: List<String>? = null

    suspend fun categories(): List<String> = categories ?: run {
        val body = http.text("$BASE/endpoints".toHttpUrl())
        http.json.parseToJsonElement(body).jsonObject
            .filter { (name, value) ->
                NAME.matches(name) && value.jsonObject["format"]?.jsonPrimitive?.content.equals("png", ignoreCase = true)
            }
            .keys.sorted()
            .also { categories = it }
    }

    suspend fun art(category: String): Art? {
        require(NAME.matches(category))
        gate.await()
        val body = http.text("$BASE/$category?amount=1".toHttpUrl())
        return http.json.decodeFromString<Response>(body).results.firstNotNullOfOrNull { item ->
            val url = item.url.webUrl() ?: return@firstNotNullOfOrNull null
            Art(url, item.sourceUrl.webUrl(), item.artistName?.trim()?.takeIf(String::isNotEmpty), item.artistUrl.webUrl())
        }
    }

    @Serializable
    private data class Response(val results: List<Item> = emptyList())

    @Serializable
    private data class Item(
        val url: String? = null,
        @SerialName("source_url") val sourceUrl: String? = null,
        @SerialName("artist_name") val artistName: String? = null,
        @SerialName("artist_href") val artistUrl: String? = null,
    )

    private companion object {
        const val BASE = "https://nekos.best/api/v2"
        val NAME = Regex("[a-z0-9_-]+")
    }
}

class Pandora(
    private val http: Http,
    private val installId: suspend () -> String,
    private val screenWidth: () -> Int,
    private val locale: () -> String,
) {
    data class Listing(val id: String, val name: String, val subscribers: Int?)

    @Volatile
    private var channels: List<Listing>? = null

    suspend fun channels(): List<Listing> = channels ?: run {
        val body = get("/api/a1/gallery/index", emptyMap())
        http.json.decodeFromString<Index>(body).items.mapNotNull { item ->
            val id = item.tagId?.takeIf(String::isNotBlank) ?: return@mapNotNull null
            val name = item.name?.takeIf(String::isNotBlank) ?: return@mapNotNull null
            Listing(id, name, item.subscribers)
        }.also { channels = it }
    }

    suspend fun image(channels: List<Channel>): Candidate? {
        val parameters = mapOf("page_size" to "1", "channel_id" to channels.joinToString(",", transform = Channel::id))
        val body = get("/api/a1/lock/lock_view", parameters)
        return http.json.decodeFromString<LockView>(body).items.firstNotNullOfOrNull { item ->
            val id = item.id?.takeIf(String::isNotBlank) ?: return@firstNotNullOfOrNull null
            if (item.type != "image") return@firstNotNullOfOrNull null
            item.images.firstNotNullOfOrNull { it.location?.url() }?.let { Candidate(id, it) }
        }
    }

    private suspend fun get(path: String, parameters: Map<String, String>): String {
        val url = "https://w.pandora.xiaomi.com$path".toHttpUrl().newBuilder().apply {
            parameters.forEach(::addQueryParameter)
            addQueryParameter("_vcode", BuildConfig.VERSION_CODE.toString())
            addQueryParameter("_vname", BuildConfig.VERSION_NAME)
            addQueryParameter("_fver", "20160831")
            addQueryParameter("_locale", locale())
            addQueryParameter("_res", screenWidth().toString())
            addQueryParameter("_devid", installId())
            addQueryParameter("_nonce", Random.nextInt().toString())
            addQueryParameter("_ts", (System.currentTimeMillis() / 1000).toString())
        }.build()
        return http.text(url)
    }

    private fun Location.url(): String? {
        val root = root?.takeIf(String::isNotBlank)?.replaceFirst("http://", "https://") ?: return null
        val locator = locator?.takeIf(String::isNotBlank) ?: return null
        return "${root}webp/w$LARGEST_WIDTH/$locator".toHttpUrlOrNull()?.toString()
    }

    @Serializable
    private data class Index(val items: List<IndexItem> = emptyList())

    @Serializable
    private data class IndexItem(
        val tagId: String? = null,
        val name: String? = null,
        @SerialName("subscribed_num") val subscribers: Int? = null,
    )

    @Serializable
    private data class LockView(val items: List<LockItem> = emptyList())

    @Serializable
    private data class LockItem(
        val id: String? = null,
        @SerialName("item_type") val type: String? = null,
        val images: List<LockImage> = emptyList(),
    )

    @Serializable
    private data class LockImage(@SerialName("cl_url") val location: Location? = null)

    @Serializable
    private data class Location(val locator: String? = null, @SerialName("url_root") val root: String? = null)

    private companion object {
        const val LARGEST_WIDTH = 4096
    }
}

class Picsum(private val http: Http) {
    suspend fun page(page: Int, cover: Cover): List<Candidate> {
        val url = "https://picsum.photos/v2/list".toHttpUrl().newBuilder()
            .addQueryParameter("page", page.toString())
            .addQueryParameter("limit", PAGE_SIZE.toString())
            .build()
        return parse(http.text(url), cover)
    }

    fun parse(body: String, cover: Cover): List<Candidate> =
        http.json.decodeFromString<List<Photo>>(body).mapNotNull { photo ->
            val id = photo.id?.takeIf(String::isNotBlank) ?: return@mapNotNull null
            val sized = "https://picsum.photos/id/$id/${cover.width}/${cover.height}".toHttpUrlOrNull() ?: return@mapNotNull null
            Candidate(
                id = id,
                url = sized.toString(),
                pageUrl = photo.url.webUrl(),
                artist = photo.author?.trim()?.ifEmpty { null },
            )
        }

    @Serializable
    private data class Photo(
        val id: String? = null,
        val author: String? = null,
        val url: String? = null,
    )

    private companion object {
        const val PAGE_SIZE = 100
    }
}

class Bing(private val http: Http) {
    suspend fun images(resolution: BingResolution): List<Candidate> {
        val url = "https://www.bing.com/HPImageArchive.aspx".toHttpUrl().newBuilder()
            .addQueryParameter("format", "js")
            .addQueryParameter("idx", "0")
            .addQueryParameter("n", "7")
            .build()
        return parse(http.text(url), resolution)
    }

    fun parse(body: String, resolution: BingResolution): List<Candidate> =
        http.json.decodeFromString<Response>(body).images.mapNotNull { image ->
            val base = image.urlBase?.takeIf(String::isNotBlank) ?: return@mapNotNull null
            val url = "https://www.bing.com${base}_${resolution.suffix}.jpg".toHttpUrlOrNull() ?: return@mapNotNull null
            Candidate(
                id = base,
                url = url.toString(),
                pageUrl = image.quiz?.let { "https://www.bing.com$it" },
                title = image.title?.trim()?.ifEmpty { null },
                artist = image.copyright?.trim()?.ifEmpty { null },
            )
        }.shuffled()

    @Serializable
    private data class Response(val images: List<Image> = emptyList())

    @Serializable
    private data class Image(
        @SerialName("urlbase") val urlBase: String? = null,
        val title: String? = null,
        val copyright: String? = null,
        val quiz: String? = null,
    )
}

class Wikipedia(private val http: Http) {
    suspend fun page(page: Int): List<Candidate> {
        val titles = (0 until PAGE_SIZE).joinToString("|") { offset ->
            val date = LocalDate.now().minusDays(((page - 1) * PAGE_SIZE + offset).toLong())
            PREFIX + date.format(DateTimeFormatter.ISO_LOCAL_DATE)
        }
        val url = "https://en.wikipedia.org/w/api.php".toHttpUrl().newBuilder().apply {
            addQueryParameter("action", "query")
            addQueryParameter("format", "json")
            addQueryParameter("generator", "images")
            addQueryParameter("prop", "imageinfo")
            addQueryParameter("iiprop", "url|size")
            addQueryParameter("titles", titles)
        }.build()
        return parse(http.text(url))
    }

    fun parse(body: String): List<Candidate> =
        http.json.decodeFromString<Response>(body).query?.pages?.values.orEmpty().mapNotNull { page ->
            val info = page.imageInfo.firstOrNull() ?: return@mapNotNull null
            val url = info.url?.cleanUrl() ?: return@mapNotNull null
            val title = page.title?.removePrefix("File:")?.substringBeforeLast(".")?.trim()?.ifEmpty { null }
            Candidate(
                id = page.title?.takeIf(String::isNotBlank) ?: url,
                url = url,
                pageUrl = info.descriptionUrl.webUrl(),
                title = title,
            )
        }

    @Serializable
    private data class Response(val query: Query? = null)

    @Serializable
    private data class Query(val pages: Map<String, Page> = emptyMap())

    @Serializable
    private data class Page(
        val title: String? = null,
        @SerialName("imageinfo") val imageInfo: List<ImageInfo> = emptyList(),
    )

    @Serializable
    private data class ImageInfo(
        val url: String? = null,
        @SerialName("descriptionurl") val descriptionUrl: String? = null,
    )

    private companion object {
        const val PAGE_SIZE = 10
        const val PREFIX = "Template:POTD/"
    }
}

class Nasa(private val http: Http) {
    private val gate = RequestGate(60_000L / 30)

    suspend fun page(page: Int): List<Candidate> {
        gate.await()
        val url = "https://science.nasa.gov/wp-json/wp/v2/apod-basic".toHttpUrl().newBuilder()
            .addQueryParameter("page", page.toString())
            .addQueryParameter("per_page", PAGE_SIZE.toString())
            .build()
        return parse(http.text(url))
    }

    fun parse(body: String): List<Candidate> =
        http.json.decodeFromString<List<Entry>>(body).mapNotNull { entry ->
            if (entry.mediaType != "image") return@mapNotNull null
            val url = entry.hdUrl.webUrl() ?: return@mapNotNull null
            Candidate(
                id = entry.postId?.toString() ?: entry.date.takeIf(String::isNotBlank) ?: url,
                url = url,
                pageUrl = entry.url.webUrl(),
                title = entry.title?.trim()?.ifEmpty { null },
                artist = entry.copyright?.trim()?.ifEmpty { null },
            )
        }

    @Serializable
    private data class Entry(
        val date: String = "",
        @SerialName("post_id") val postId: Int? = null,
        val title: String? = null,
        val url: String? = null,
        @SerialName("hdurl") val hdUrl: String? = null,
        @SerialName("media_type") val mediaType: String? = null,
        val copyright: String? = null,
    )

    private companion object {
        const val PAGE_SIZE = 10
    }
}

class Spotlight(
    private val http: Http,
    private val defaultCountry: () -> String,
) {
    suspend fun images(recipe: Recipe.Spotlight, cover: Cover): List<Candidate> {
        val country = recipe.country.trim().uppercase().ifEmpty { defaultCountry().uppercase() }.ifEmpty { "US" }
        val url = "https://fd.api.iris.microsoft.com/v4/api/selection".toHttpUrl().newBuilder()
            .addQueryParameter("country", country)
            .addQueryParameter("locale", "en-$country")
            .addQueryParameter("fmt", "json")
            .addQueryParameter("placement", PLACEMENT)
            .addQueryParameter("bcnt", "4")
            .build()
        return parse(http.text(url), recipe, cover)
    }

    fun parse(body: String, recipe: Recipe.Spotlight, cover: Cover): List<Candidate> {
        val portraitScreen = cover.height >= cover.width
        val response = http.json.decodeFromString<Response>(body)
        return response.batchrsp.items.mapNotNull { item ->
            val ad = runCatching { http.json.decodeFromString<Spot>(item.item).ad }.getOrNull() ?: return@mapNotNull null
            val portrait = ad.portraitImage?.asset.webUrl()
            val landscape = ad.landscapeImage?.asset.webUrl()
            val url = when {
                recipe.portrait && recipe.landscape -> if (portraitScreen) portrait ?: landscape else landscape ?: portrait
                recipe.portrait -> portrait ?: landscape
                else -> landscape ?: portrait
            } ?: return@mapNotNull null
            Candidate(
                id = ad.entityId?.takeIf(String::isNotBlank) ?: url,
                url = url,
                pageUrl = ad.ctaUri?.removePrefix("microsoft-edge:")?.webUrl(),
                title = ad.title?.trim()?.ifEmpty { null },
                artist = ad.copyright?.trim()?.ifEmpty { null },
            )
        }.shuffled()
    }

    @Serializable
    private data class Response(val batchrsp: Batch = Batch())

    @Serializable
    private data class Batch(val items: List<Item> = emptyList())

    @Serializable
    private data class Item(val item: String = "")

    @Serializable
    private data class Spot(val ad: Ad = Ad())

    @Serializable
    private data class Ad(
        val title: String? = null,
        val copyright: String? = null,
        val ctaUri: String? = null,
        val entityId: String? = null,
        val portraitImage: Asset? = null,
        val landscapeImage: Asset? = null,
    )

    @Serializable
    private data class Asset(val asset: String? = null)

    private companion object {
        const val PLACEMENT = "88000820"
    }
}

class GooglePixel(private val http: Http) {
    internal data class Entry(val candidate: Candidate, val category: String)

    @Volatile
    private var entries: List<Entry>? = null

    suspend fun categories(): List<String> = all().map(Entry::category).distinct().sorted()

    suspend fun images(category: String): List<Candidate> {
        val wanted = category.trim()
        return all().filter { wanted.isEmpty() || it.category == wanted }.map(Entry::candidate).shuffled()
    }

    private suspend fun all(): List<Entry> = entries ?: run {
        val body = http.text("https://api.github.com/repos/wacko1805/Pixel-Wallpapers/git/trees/main?recursive=1".toHttpUrl())
        parse(body).also { entries = it }
    }

    internal fun parse(body: String): List<Entry> =
        http.json.decodeFromString<Response>(body).tree.mapNotNull { item ->
            val path = item.path?.takeIf(String::isNotBlank) ?: return@mapNotNull null
            if (!path.lowercase().endsWith(".jpg") && !path.lowercase().endsWith(".png")) return@mapNotNull null
            val url = RAW.toHttpUrl().newBuilder().addPathSegments(path).build().toString()
            val category = path.substringBefore("/")
            val title = path.substringAfterLast("/").substringBeforeLast(".").ifEmpty { null }
            Entry(Candidate(id = path, url = url, title = title), category)
        }

    @Serializable
    private data class Response(val tree: List<Item> = emptyList())

    @Serializable
    private data class Item(val path: String? = null)

    private companion object {
        const val RAW = "https://raw.githubusercontent.com/wacko1805/Pixel-Wallpapers/main/"
    }
}

class Owalls(private val http: Http) {
    @Volatile
    private var cached: List<Candidate>? = null

    suspend fun images(style: OwallStyle): List<Candidate> {
        val all = cached ?: parse(http.text(GIST.toHttpUrl())).also { cached = it }
        return all.filter { style.apiValue.isEmpty() || it.id.endsWith("-${style.apiValue}") }.shuffled()
    }

    fun parse(body: String): List<Candidate> {
        val root = http.json.parseToJsonElement(body).jsonObject
        return root.flatMap { (id, value) ->
            value.jsonObject.mapNotNull { (style, urlElement) ->
                val url = urlElement.jsonPrimitive.content.webUrl() ?: return@mapNotNull null
                Candidate(id = "$id-$style", url = url)
            }
        }
    }

    private companion object {
        const val GIST = "https://gist.githubusercontent.com/tanujnotes/85e2d0343ace71e76615ac346fbff82b/raw"
    }
}

class Lemmy(private val http: Http) {
    private val gate = RequestGate(60_000L / 60)

    suspend fun page(recipe: Recipe.Lemmy, page: Int): List<Candidate> {
        gate.await()
        val url = "$BASE/api/v3/post/list".toHttpUrl().newBuilder().apply {
            addQueryParameter("page", page.toString())
            addQueryParameter("community_name", recipe.community.trim())
            addQueryParameter("limit", PAGE_SIZE.toString())
            addQueryParameter("type_", recipe.postType.apiValue)
            addQueryParameter("sort", recipe.sort.apiValue)
        }.build()
        return parse(http.text(url))
    }

    fun parse(body: String): List<Candidate> =
        http.json.decodeFromString<Response>(body).posts.mapNotNull { view ->
            val post = view.post
            val url = imageUrl(post.url) ?: imageUrl(post.thumbnailUrl) ?: return@mapNotNull null
            Candidate(
                id = post.id.toString(),
                url = url,
                pageUrl = post.apId.webUrl(),
                title = post.name?.trim()?.ifEmpty { null },
                artist = view.creator?.name?.trim()?.ifEmpty { null },
            )
        }

    private fun imageUrl(raw: String?): String? {
        val parsed = raw?.toHttpUrlOrNull() ?: return null
        val unwrapped = parsed.queryParameter("url")?.toHttpUrlOrNull() ?: parsed
        val name = unwrapped.pathSegments.lastOrNull()?.lowercase() ?: return null
        if (listOf(".jpg", ".jpeg", ".png", ".webp").none(name::endsWith)) return null
        return unwrapped.toString()
    }

    @Serializable
    private data class Response(val posts: List<PostView> = emptyList())

    @Serializable
    private data class PostView(
        val post: Post = Post(),
        val creator: Creator? = null,
    )

    @Serializable
    private data class Post(
        val id: Int = 0,
        val name: String? = null,
        val url: String? = null,
        @SerialName("thumbnail_url") val thumbnailUrl: String? = null,
        @SerialName("ap_id") val apId: String? = null,
    )

    @Serializable
    private data class Creator(val name: String? = null)

    private companion object {
        const val BASE = "https://lemmy.ml"
        const val PAGE_SIZE = 20
    }
}

class Pixabay(private val http: Http) {
    private val gate = RequestGate(60_000L / 60)

    suspend fun page(recipe: Recipe.Pixabay, page: Int): List<Candidate> {
        gate.await()
        val url = "https://pixabay.com".toHttpUrl().newBuilder().apply {
            addPathSegment(recipe.category.apiValue)
            addPathSegment("search")
            val query = recipe.query.trim()
            if (query.isNotEmpty()) addPathSegment(query)
            addQueryParameter("pagi", page.toString())
            if (recipe.portrait != recipe.landscape) {
                addQueryParameter("orientation", if (recipe.portrait) "vertical" else "horizontal")
            }
            if (recipe.color.apiValue.isNotEmpty()) addQueryParameter("colors", recipe.color.apiValue)
            if (recipe.content.apiValue.isNotEmpty()) addQueryParameter("content_type", recipe.content.apiValue)
        }.build()
        return parse(http.text(url, HEADERS), recipe)
    }

    fun parse(body: String, recipe: Recipe.Pixabay): List<Candidate> =
        http.json.decodeFromString<Response>(body).page.results.mapNotNull { result ->
            if (result.nsfw) return@mapNotNull null
            if (recipe.portrait && !recipe.landscape && result.height <= result.width) return@mapNotNull null
            if (recipe.landscape && !recipe.portrait && result.width <= result.height) return@mapNotNull null
            val url = listOfNotNull(
                result.sources["large"],
                result.sources["2x"],
                result.sources["1x"],
                result.sources.values.firstOrNull { it.toHttpUrlOrNull()?.encodedPath?.endsWith(".jpg") == true },
            ).firstNotNullOfOrNull { it.webUrl() } ?: return@mapNotNull null
            Candidate(
                id = result.id.toString(),
                url = url,
                pageUrl = result.href?.let { if (it.startsWith("/")) "https://pixabay.com$it" else it.webUrl() },
                title = result.alt?.trim()?.ifEmpty { null },
                artist = result.user?.username?.trim()?.ifEmpty { null },
                artistUrl = result.user?.profileUrl?.let { if (it.startsWith("/")) "https://pixabay.com$it" else it.webUrl() },
            )
        }

    @Serializable
    private data class Response(val page: Page = Page())

    @Serializable
    private data class Page(val results: List<Result> = emptyList())

    @Serializable
    private data class Result(
        val id: Int = 0,
        val href: String? = null,
        val width: Int = 0,
        val height: Int = 0,
        val alt: String? = null,
        val nsfw: Boolean = false,
        val sources: Map<String, String> = emptyMap(),
        val user: User? = null,
    )

    @Serializable
    private data class User(
        val username: String? = null,
        @SerialName("profileUrl") val profileUrl: String? = null,
    )

    private companion object {
        val HEADERS = mapOf(
            "User-Agent" to "Mozilla/5.0 (X11; Linux x86_64; rv:151.0) Gecko/20100101 Firefox/151.0",
            "x-bootstrap-cache-miss" to "1",
            "x-fetch-bootstrap" to "1",
        )
    }
}

private fun String?.cleanUrl(): String? {
    val parsed = this?.toHttpUrlOrNull() ?: return null
    val builder = parsed.newBuilder()
    parsed.queryParameterNames.filter { it.startsWith("utm_") }.forEach { builder.removeAllQueryParameters(it) }
    return builder.build().toString()
}
