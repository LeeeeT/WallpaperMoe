package dev.leeeet.wallpapermoe

import android.app.Application
import android.content.Context
import dev.leeeet.wallpapermoe.data.Backups
import dev.leeeet.wallpapermoe.data.Blobs
import dev.leeeet.wallpapermoe.data.claimStorage
import dev.leeeet.wallpapermoe.data.Store
import dev.leeeet.wallpapermoe.net.Http
import dev.leeeet.wallpapermoe.model.initialData
import dev.leeeet.wallpapermoe.service.Changer
import dev.leeeet.wallpapermoe.service.ColorUpdate
import dev.leeeet.wallpapermoe.source.Cover
import dev.leeeet.wallpapermoe.source.Folders
import dev.leeeet.wallpapermoe.source.NekosBest
import dev.leeeet.wallpapermoe.source.Pandora
import dev.leeeet.wallpapermoe.source.Pixiv
import dev.leeeet.wallpapermoe.source.Sampler
import dev.leeeet.wallpapermoe.source.Unsplash
import dev.leeeet.wallpapermoe.source.Wallhaven
import java.io.File
import java.util.UUID
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow

class MoeApp : Application() {
    val graph by lazy { Graph(this) }
}

class Graph(context: Context) {
    private val state = claimStorage(context, File(context.filesDir, "state.json"))
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val blobs = Blobs(File(context.filesDir, "blobs"))
    val store = Store(
        state,
        initialData(context.getString(R.string.kind_keep_ready), context.getString(R.string.kind_nekos_best)),
        blobs,
        scope,
    )
    val folders = Folders(context)
    val nekosBest: NekosBest
    val pandora: Pandora
    val pixiv: Pixiv
    val changer: Changer
    val backups = Backups(context, store, blobs)
    val colorUpdate = MutableStateFlow<ColorUpdate?>(null)

    init {
        val http = Http()
        nekosBest = NekosBest(http)
        pandora = Pandora(
            http,
            installId = { store.update { if (it.installId.isEmpty()) it.copy(installId = UUID.randomUUID().toString()) else it }.installId },
            screenWidth = { context.resources.displayMetrics.widthPixels },
            locale = { context.resources.configuration.locales[0].toString() },
        )
        pixiv = Pixiv(http, store, language = { context.resources.configuration.locales[0].toLanguageTag() })
        val sampler = Sampler(store, blobs, http, Wallhaven(http), pixiv, Unsplash(http), nekosBest, pandora, folders, cover = { cover(context) })
        changer = Changer(context, store, sampler, scope)
    }

    private suspend fun cover(context: Context): Cover {
        val metrics = context.resources.displayMetrics
        val long = max(metrics.widthPixels, metrics.heightPixels)
        val short = min(metrics.widthPixels, metrics.heightPixels)
        val wide = if (context.resources.configuration.smallestScreenWidthDp >= LARGE_SCREEN_DP) long else short
        return Cover((wide * (1f + 2f * store.current().parallax)).roundToInt(), long)
    }
}

private const val LARGE_SCREEN_DP = 600
