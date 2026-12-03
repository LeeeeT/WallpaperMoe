package dev.leeeet.wallpapermoe.source

import android.util.Base64
import dev.leeeet.wallpapermoe.data.Store
import dev.leeeet.wallpapermoe.model.Candidate
import dev.leeeet.wallpapermoe.model.PixivAccount
import dev.leeeet.wallpapermoe.model.PixivFeed
import dev.leeeet.wallpapermoe.model.Provider
import dev.leeeet.wallpapermoe.model.Recipe
import dev.leeeet.wallpapermoe.model.withPixiv
import dev.leeeet.wallpapermoe.net.Http
import dev.leeeet.wallpapermoe.net.HttpException
import dev.leeeet.wallpapermoe.net.RequestGate
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

data class PixivWork(
    val id: String,
    val url: String,
    val width: Int,
    val height: Int,
    val title: String?,
    val artist: String?,
    val artistId: String,
    val illustration: Boolean,
    val sanity: Int,
    val restriction: Int,
    val ai: Boolean,
    val bookmarks: Int,
) {
    fun candidate() = Candidate(
        id = id,
        url = url,
        pageUrl = "https://www.pixiv.net/artworks/$id",
        title = title,
        artist = artist,
        artistUrl = "https://www.pixiv.net/users/$artistId",
    )
}

fun Recipe.Pixiv.forAccount(account: PixivAccount?): Recipe.Pixiv =
    if (account?.premium == true) this else copy(minBookmarks = 0)

fun Recipe.Pixiv.accepts(work: PixivWork, cover: Cover): Boolean {
    val level = when (work.restriction) {
        0 -> if (work.sanity <= SAFE_SANITY) safe else suggestive
        1 -> adult
        else -> false
    }
    val shape = (portrait && work.height >= work.width) || (landscape && work.width >= work.height)
    val popular = feed != PixivFeed.SEARCH || work.bookmarks >= minBookmarks
    return work.illustration && level && shape && popular && !(hideAi && work.ai) &&
        cover.enlargement(work.width, work.height) <= Cover.MAX_ENLARGEMENT
}

private const val SAFE_SANITY = 2

class Pixiv(private val http: Http, private val store: Store, private val language: () -> String) {
    data class Page(val works: List<PixivWork>, val next: String?)

    private class Access(val refreshToken: String, val token: String, val expiresAt: Long)

    private val gate = RequestGate(1_000)
    private val tokens = Mutex()

    @Volatile
    private var access: Access? = null

    fun loginUrl(verifier: String): String {
        val challenge = MessageDigest.getInstance("SHA-256").digest(verifier.encodeToByteArray()).urlBase64()
        return "$API/web/v1/login".toHttpUrl().newBuilder()
            .addQueryParameter("code_challenge", challenge)
            .addQueryParameter("code_challenge_method", "S256")
            .addQueryParameter("client", "pixiv-android")
            .build()
            .toString()
    }

    suspend fun signIn(code: String, verifier: String): PixivAccount {
        val grant = token(
            mapOf(
                "grant_type" to "authorization_code",
                "code" to code,
                "code_verifier" to verifier,
                "redirect_uri" to REDIRECT,
                "include_policy" to "true",
            ),
        )
        val user = grant.user ?: throw IllegalStateException("The sign-in response has no user")
        val account = PixivAccount(user.id, user.name, grant.refreshToken, user.premium)
        access = Access(grant.refreshToken, grant.accessToken, grant.expiry())
        return account
    }

    fun starts(recipe: Recipe.Pixiv, account: PixivAccount): List<String> {
        fun url(path: String, vararg parameters: Pair<String, String>): String =
            "$API$path".toHttpUrl().newBuilder().apply { parameters.forEach { (name, value) -> addQueryParameter(name, value) } }.build().toString()
        return when (recipe.feed) {
            PixivFeed.RANKING -> listOfNotNull(
                recipe.ranking.mode.takeIf { recipe.safe || recipe.suggestive },
                recipe.ranking.adultMode?.takeIf { recipe.adult },
            ).map { url("/v1/illust/ranking", "mode" to it, "filter" to FILTER) }
            PixivFeed.FOLLOWING -> listOf(url("/v2/illust/follow", "restrict" to "public"))
            PixivFeed.RECOMMENDED -> listOf(
                url("/v1/illust/recommended", "content_type" to "illust", "include_ranking_label" to "true", "filter" to FILTER),
            )
            PixivFeed.BOOKMARKS -> listOf(url("/v1/user/bookmarks/illust", "user_id" to account.userId, "restrict" to "public"))
            PixivFeed.PRIVATE_BOOKMARKS -> listOf(url("/v1/user/bookmarks/illust", "user_id" to account.userId, "restrict" to "private"))
            PixivFeed.ARTIST -> listOfNotNull(recipe.artistId).map {
                url("/v1/user/illusts", "user_id" to it, "type" to "illust", "filter" to FILTER)
            }
            PixivFeed.SEARCH -> listOf(
                url(
                    "/v1/search/illust",
                    *listOfNotNull(
                        "word" to recipe.tag.trim(),
                        "search_target" to "partial_match_for_tags",
                        "sort" to "date_desc",
                        "filter" to FILTER,
                        ("search_ai_type" to "1").takeIf { recipe.hideAi },
                        ("bookmark_num_min" to recipe.minBookmarks.toString()).takeIf { recipe.minBookmarks > 0 },
                    ).toTypedArray(),
                ),
            )
        }
    }

    suspend fun page(url: String): Page {
        val target = url.toHttpUrlOrNull()?.takeIf { it.isHttps && it.host == API_HOST } ?: throw IllegalArgumentException("Not a Pixiv API address")
        val body = try {
            get(target)
        } catch (e: HttpException) {
            if (e.code != 400 || "OAuth" !in e.body) throw e
            access = null
            get(target)
        }
        val response = http.json.decodeFromString<Illusts>(body)
        return Page(response.illusts.mapNotNull(Illust::work), response.next?.takeIf(String::isNotBlank))
    }

    private suspend fun get(url: HttpUrl): String {
        val token = authorized()
        gate.await()
        return http.text(url, headers() + ("Authorization" to "Bearer $token"))
    }

    private suspend fun authorized(): String = tokens.withLock {
        val account = store.current().pixiv ?: throw SampleException(Failure.SignIn(Provider.PIXIV))
        access?.takeIf { it.refreshToken == account.refreshToken && it.expiresAt > System.currentTimeMillis() }?.let { return@withLock it.token }
        val grant = try {
            token(mapOf("grant_type" to "refresh_token", "refresh_token" to account.refreshToken, "include_policy" to "true"))
        } catch (e: HttpException) {
            if (e.code == 400 && "invalid_grant" in e.body) {
                store.update { if (it.pixiv == account) it.withPixiv(null) else it }
                throw SampleException(Failure.SignIn(Provider.PIXIV), e)
            }
            throw e
        }
        store.update { data ->
            val current = data.pixiv
            if (current?.userId != account.userId) return@update data
            val premium = grant.user?.premium ?: current.premium
            val refreshed = current.copy(refreshToken = grant.refreshToken, premium = premium)
            if (premium == current.premium) data.copy(pixiv = refreshed) else data.withPixiv(refreshed)
        }
        access = Access(grant.refreshToken, grant.accessToken, grant.expiry())
        grant.accessToken
    }

    private suspend fun token(fields: Map<String, String>): Grant {
        val time = OffsetDateTime.now().truncatedTo(ChronoUnit.SECONDS).format(CLIENT_TIME)
        val hash = MessageDigest.getInstance("MD5").digest((time + HASH_SALT).encodeToByteArray()).joinToString("") { "%02x".format(it) }
        val body = http.form(
            "$OAUTH/auth/token".toHttpUrl(),
            fields + mapOf("client_id" to CLIENT_ID, "client_secret" to CLIENT_SECRET),
            headers() + mapOf("X-Client-Time" to time, "X-Client-Hash" to hash),
        )
        return http.json.decodeFromString<Grant>(body)
    }

    private fun headers() = mapOf(
        "User-Agent" to APP_USER_AGENT,
        "App-OS" to "android",
        "App-OS-Version" to "11",
        "App-Version" to APP_VERSION,
        "Accept-Language" to language(),
    )

    private fun Grant.expiry() = System.currentTimeMillis() + (expiresIn - 60).coerceAtLeast(0) * 1000L

    private fun ByteArray.urlBase64(): String = Base64.encodeToString(this, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)

    @Serializable
    private data class Grant(
        @SerialName("access_token") val accessToken: String,
        @SerialName("refresh_token") val refreshToken: String,
        @SerialName("expires_in") val expiresIn: Long = 3600,
        val user: User? = null,
    )

    @Serializable
    private data class User(val id: String, val name: String, @SerialName("is_premium") val premium: Boolean = false)

    @Serializable
    private data class Illusts(val illusts: List<Illust> = emptyList(), @SerialName("next_url") val next: String? = null)

    @Serializable
    private data class Illust(
        val id: Long = 0,
        val title: String = "",
        val type: String = "",
        val user: Artist = Artist(),
        val width: Int = 0,
        val height: Int = 0,
        @SerialName("sanity_level") val sanity: Int = 0,
        @SerialName("x_restrict") val restriction: Int = 0,
        @SerialName("illust_ai_type") val aiType: Int = 0,
        @SerialName("meta_single_page") val single: SinglePage = SinglePage(),
        @SerialName("meta_pages") val pages: List<MetaPage> = emptyList(),
        @SerialName("total_bookmarks") val bookmarks: Int = 0,
        val visible: Boolean = true,
        @SerialName("is_muted") val muted: Boolean = false,
    ) {
        fun work(): PixivWork? {
            if (id <= 0 || !visible || muted) return null
            val original = (single.original ?: pages.firstOrNull()?.urls?.original)
                ?.toHttpUrlOrNull()?.takeIf { it.isHttps && it.host == IMAGE_HOST } ?: return null
            return PixivWork(
                id = id.toString(),
                url = original.toString(),
                width = width,
                height = height,
                title = title.trim().ifEmpty { null },
                artist = user.name.trim().ifEmpty { null },
                artistId = user.id.toString(),
                illustration = type == "illust",
                sanity = sanity,
                restriction = restriction,
                ai = aiType == AI_GENERATED,
                bookmarks = bookmarks,
            )
        }
    }

    @Serializable
    private data class Artist(val id: Long = 0, val name: String = "")

    @Serializable
    private data class SinglePage(@SerialName("original_image_url") val original: String? = null)

    @Serializable
    private data class MetaPage(@SerialName("image_urls") val urls: ImageUrls = ImageUrls())

    @Serializable
    private data class ImageUrls(val original: String? = null)

    companion object {
        val IMAGE_HEADERS = mapOf("Referer" to "$API/", "User-Agent" to APP_USER_AGENT)

        fun verifier(): String = ByteArray(32).also(SecureRandom()::nextBytes).let {
            Base64.encodeToString(it, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        }

        private const val API_HOST = "app-api.pixiv.net"
        private const val API = "https://$API_HOST"
        private const val IMAGE_HOST = "i.pximg.net"
        private const val OAUTH = "https://oauth.secure.pixiv.net"
        private const val REDIRECT = "https://app-api.pixiv.net/web/v1/users/auth/pixiv/callback"
        private const val CLIENT_ID = "MOBrBDS8blbauoSck0ZfDbtuzpyT"
        private const val CLIENT_SECRET = "lsACyCD94FhDUtGTXi3QzcFE2uU1hqtDaKeqrdwj"
        private const val HASH_SALT = "28c1fdd170a5204386cb1313c7077b34f83e4aaf4aa829ce78c231e05b0bae2c"
        private const val APP_VERSION = "6.96.0"
        private const val APP_USER_AGENT = "PixivAndroidApp/$APP_VERSION (Android 11; Pixel 5)"
        private const val FILTER = "for_android"
        private const val AI_GENERATED = 2
        private val CLIENT_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssxxx")
    }
}
