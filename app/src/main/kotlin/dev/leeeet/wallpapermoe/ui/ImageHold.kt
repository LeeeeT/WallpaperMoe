package dev.leeeet.wallpapermoe.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.leeeet.wallpapermoe.MoeApp
import dev.leeeet.wallpapermoe.model.Image
import dev.leeeet.wallpapermoe.model.blobs
import dev.leeeet.wallpapermoe.model.keeping
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

open class ImageHold(application: Application) : AndroidViewModel(application) {
    protected val graph = (application as MoeApp).graph
    private val pins = graph.blobs.pins()
    private val held = HashSet<String>()

    fun hold(images: Collection<Image>) {
        for (image in images) {
            if (image.blob !in held && graph.blobs.hold(pins, image.blob)) held += image.blob
        }
    }

    override fun onCleared() {
        graph.scope.launch(Dispatchers.IO + NonCancellable) { graph.blobs.release(pins, graph.store.current().blobs()) }
    }
}

data class Tile(val image: Image, val favorite: Boolean)

class FavoritesModel(application: Application) : ImageHold(application) {
    private var shown: List<Image> = emptyList()

    val tiles: StateFlow<List<Tile>?> = graph.store.data
        .filterNotNull()
        .map { data ->
            shown = shown.keeping(data.favorites)
            hold(shown)
            shown.map { Tile(it, data.isFavorite(it)) }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun arrange(images: List<Image>) {
        shown = images
    }
}
