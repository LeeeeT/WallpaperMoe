package dev.leeeet.wallpapermoe

import android.content.ContextWrapper
import dev.leeeet.wallpapermoe.data.Blobs
import dev.leeeet.wallpapermoe.data.Bounds
import dev.leeeet.wallpapermoe.data.Store
import dev.leeeet.wallpapermoe.model.AppData
import dev.leeeet.wallpapermoe.model.Image
import dev.leeeet.wallpapermoe.model.Provider
import dev.leeeet.wallpapermoe.net.Http
import dev.leeeet.wallpapermoe.service.Changer
import dev.leeeet.wallpapermoe.service.Device
import dev.leeeet.wallpapermoe.service.PrepareScheduler
import dev.leeeet.wallpapermoe.source.Bing
import dev.leeeet.wallpapermoe.source.Cover
import dev.leeeet.wallpapermoe.source.Folders
import dev.leeeet.wallpapermoe.source.GooglePixel
import dev.leeeet.wallpapermoe.source.Lemmy
import dev.leeeet.wallpapermoe.source.Nasa
import dev.leeeet.wallpapermoe.source.NekosBest
import dev.leeeet.wallpapermoe.source.Owalls
import dev.leeeet.wallpapermoe.source.Pandora
import dev.leeeet.wallpapermoe.source.Picsum
import dev.leeeet.wallpapermoe.source.Pixabay
import dev.leeeet.wallpapermoe.source.Pixiv
import dev.leeeet.wallpapermoe.source.Sampler
import dev.leeeet.wallpapermoe.source.Spotlight
import dev.leeeet.wallpapermoe.source.Unsplash
import dev.leeeet.wallpapermoe.source.Wallhaven
import dev.leeeet.wallpapermoe.source.Wikipedia
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody

class Fixture(dir: File) : AutoCloseable {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val network = FakeNetwork()
    val device = FakeDevice()
    val scheduler = FakeScheduler()
    val blobs = Blobs(File(dir, "blobs")) { file -> if (file.readText() == BROKEN) null else Bounds("image/jpeg", 1000, 2000) }
    val stateFile = File(dir, "state.json")
    var time = 0L

    lateinit var store: Store
        private set
    lateinit var sampler: Sampler
        private set
    lateinit var changer: Changer
        private set

    private val http = Http(OkHttpClient.Builder().addInterceptor(network).build())

    fun stored(id: String, provider: Provider = Provider.FOLDER): Image {
        val hash = MessageDigest.getInstance("SHA-256").digest(id.encodeToByteArray()).joinToString("") { "%02x".format(it) }
        blobs.file(hash).writeText(id)
        return Image(id, hash, "image/jpeg", 1000, 2000, id.length.toLong(), provider)
    }

    fun open(initial: AppData = AppData()): Fixture {
        store = Store(stateFile, initial, blobs, scope)
        sampler = Sampler(
            store,
            blobs,
            http,
            Wallhaven(http),
            Pixiv(http, store) { "en" },
            Unsplash(http),
            NekosBest(http),
            Pandora(http, installId = { "install" }, screenWidth = { 1080 }, locale = { "en" }),
            Picsum(http), Bing(http), Wikipedia(http), Nasa(http),
            Spotlight(http) { "US" },
            GooglePixel(http), Owalls(http), Lemmy(http), Pixabay(http),
            Folders(ContextWrapper(null)),
            cover = { Cover(1080, 2400) },
            now = { time },
        )
        changer = Changer(store, sampler, scope, device, scheduler, now = { time })
        return this
    }

    override fun close() = scope.cancel()

    companion object {
        const val BROKEN = "broken"
    }
}

class FakeNetwork : Interceptor {
    private val counter = AtomicInteger()

    val requests = CopyOnWriteArrayList<String>()

    @Volatile
    var down = false

    @Volatile
    var page: () -> List<String> = { List(PAGE_SIZE) { "p${counter.incrementAndGet()}" } }

    val photoRequests: Int get() = requests.count { it.startsWith("https://unsplash.com/") }

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        requests += request.url.toString()
        val (code, body) = when {
            down -> 503 to ""
            request.url.host == "unsplash.com" -> 200 to page().joinToString(",", "[", "]", transform = ::photo)
            request.url.host == "picsum.photos" && request.url.pathSegments.firstOrNull() == "v2" ->
                200 to (7..9).joinToString(",", "[", "]") { id ->
                    """{"id":"$id","author":"Artist","width":5000,"height":3333,"url":"https://unsplash.com/photos/$id","download_url":"https://picsum.photos/id/$id/5000/3333"}"""
                }
            request.url.host == "picsum.photos" -> 200 to "image-${request.url.pathSegments.getOrNull(1)}"
            request.url.host == IMAGES -> 200 to request.url.pathSegments.last()
            else -> 404 to ""
        }
        return Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message(code.toString())
            .body(body.toResponseBody())
            .build()
    }

    private fun photo(id: String) =
        """{"id":"$id","width":1000,"height":2000,"urls":{"raw":"https://$IMAGES/$id"},"links":{"html":"https://unsplash.com/photos/$id"},"user":{"name":"Artist"}}"""

    private companion object {
        const val IMAGES = "images.example"
        const val PAGE_SIZE = 3
    }
}

class FakeDevice : Device {
    @Volatile
    override var interactive = false

    @Volatile
    override var unmetered = true

    override fun keepAwake() = AutoCloseable {}
}

class FakeScheduler : PrepareScheduler {
    data class Call(val unmeteredOnly: Boolean, val restart: Boolean)

    val calls = MutableStateFlow(emptyList<Call>())

    override suspend fun schedule(unmeteredOnly: Boolean, restart: Boolean) {
        calls.update { it + Call(unmeteredOnly, restart) }
    }
}
