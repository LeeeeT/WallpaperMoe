package dev.leeeet.wallpapermoe.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.leeeet.wallpapermoe.MoeApp
import dev.leeeet.wallpapermoe.model.AppData
import dev.leeeet.wallpapermoe.model.Image
import dev.leeeet.wallpapermoe.model.blobs
import dev.leeeet.wallpapermoe.model.including
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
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
    private var data = AppData()
    private val shown = MutableStateFlow<List<Tile>?>(null)
    val tiles: StateFlow<List<Tile>?> = shown

    init {
        viewModelScope.launch {
            graph.store.data.filterNotNull().collect {
                data = it
                show(images().including(it.favorites))
            }
        }
    }

    fun move(from: Int, to: Int) = show(images().moved(from, to))

    private fun images() = shown.value.orEmpty().map(Tile::image)

    private fun show(images: List<Image>) {
        hold(images)
        shown.value = images.map { Tile(it, data.isFavorite(it)) }
    }
}
