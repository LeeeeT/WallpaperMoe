package dev.leeeet.wallpapermoe.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.viewModelScope
import dev.leeeet.wallpapermoe.MoeApp
import dev.leeeet.wallpapermoe.model.Image
import dev.leeeet.wallpapermoe.model.blobs
import dev.leeeet.wallpapermoe.model.keeping
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

open class ImageHold(application: Application) : AndroidViewModel(application) {
    protected val graph = (application as MoeApp).graph
    private var pins = graph.blobs.pins()
    private val held = HashSet<String>()

    fun hold(images: Collection<Image>) {
        for (image in images) {
            if (image.blob !in held && graph.blobs.hold(pins, image.blob)) held += image.blob
        }
    }

    protected fun releaseAll() {
        val released = pins
        pins = graph.blobs.pins()
        held.clear()
        graph.scope.launch(Dispatchers.IO + NonCancellable) { graph.blobs.release(released, graph.store.current().blobs()) }
    }

    override fun onCleared() = releaseAll()
}

data class Tile(val image: Image, val favorite: Boolean)

class FavoritesModel(application: Application) : ImageHold(application) {
    private data class Keeping(val enabled: Boolean, val period: Int)

    private val keeping = MutableStateFlow(Keeping(enabled = false, period = 0))
    private var period = 0
    private var shown: List<Image> = emptyList()

    private val appStop = object : DefaultLifecycleObserver {
        override fun onStop(owner: LifecycleOwner) = settle()
    }

    init {
        ProcessLifecycleOwner.get().lifecycle.addObserver(appStop)
    }

    val tiles: StateFlow<List<Tile>?> = combine(graph.store.data.filterNotNull(), keeping) { data, keeping ->
        shown = if (keeping.enabled && keeping.period == period) shown.keeping(data.favorites) else data.favorites
        period = keeping.period
        if (keeping.enabled) hold(shown)
        shown.map { Tile(it, data.isFavorite(it)) }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun keepRemoved(enabled: Boolean) {
        if (keeping.value.enabled == enabled) return
        if (!enabled) settle()
        keeping.update { it.copy(enabled = enabled) }
    }

    fun arrange(images: List<Image>) {
        shown = images
    }

    private fun settle() {
        releaseAll()
        keeping.update { it.copy(period = it.period + 1) }
    }

    override fun onCleared() {
        ProcessLifecycleOwner.get().lifecycle.removeObserver(appStop)
        super.onCleared()
    }
}
