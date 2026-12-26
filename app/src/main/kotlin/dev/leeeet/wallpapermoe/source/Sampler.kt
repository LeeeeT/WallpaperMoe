package dev.leeeet.wallpapermoe.source

import androidx.core.net.toUri
import dev.leeeet.wallpapermoe.data.Blob
import dev.leeeet.wallpapermoe.data.Blobs
import dev.leeeet.wallpapermoe.data.Store
import dev.leeeet.wallpapermoe.model.Candidate
import dev.leeeet.wallpapermoe.model.CombineMode
import dev.leeeet.wallpapermoe.model.Image
import dev.leeeet.wallpapermoe.model.Pick
import dev.leeeet.wallpapermoe.model.Provider
import dev.leeeet.wallpapermoe.model.Recipe
import dev.leeeet.wallpapermoe.model.Saved
import dev.leeeet.wallpapermoe.model.Screen
import dev.leeeet.wallpapermoe.model.Sorting
import dev.leeeet.wallpapermoe.model.Source
import dev.leeeet.wallpapermoe.model.withState
import dev.leeeet.wallpapermoe.net.Http
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException
import kotlin.random.Random
import okhttp3.HttpUrl.Companion.toHttpUrl

sealed interface Failure {
    data object NoSource : Failure
    data class SignIn(val provider: Provider) : Failure
    data class Unavailable(val provider: Provider) : Failure
    data class Empty(val provider: Provider) : Failure
    data class Download(val provider: Provider) : Failure
    data object FolderDenied : Failure
    data object FavoritesEmpty : Failure
    data object Metered : Failure
    data object Storage : Failure
    data object Unexpected : Failure
}

class SampleException(val failure: Failure, cause: Throwable? = null) : Exception(failure.toString(), cause)

class Sampler(
    private val store: Store,
    private val blobs: Blobs,
    private val http: Http,
    private val wallhaven: Wallhaven,
    private val pixiv: Pixiv,
    private val unsplash: Unsplash,
    private val nekosBest: NekosBest,
    private val pandora: Pandora,
    private val picsum: Picsum,
    private val bing: Bing,
    private val wikipedia: Wikipedia,
    private val nasa: Nasa,
    private val spotlight: Spotlight,
    private val pixel: GooglePixel,
    private val owalls: Owalls,
    private val lemmy: Lemmy,
    private val pixabay: Pixabay,
    private val folders: Folders,
    private val cover: suspend (Screen) -> Cover,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private class Request(val screen: Screen, val pins: Blobs.Pins, val online: Boolean)

    suspend fun sample(screen: Screen, sourceId: String, pins: Blobs.Pins, online: Boolean): Image =
        guarded { sample(sourceId, Request(screen, pins, online), depth = 0) }

    private suspend fun sample(sourceId: String, request: Request, depth: Int): Image {
        if (depth > MAX_DEPTH) throw SampleException(Failure.Unexpected)
        val source = store.current().source(sourceId) ?: throw SampleException(Failure.NoSource)
        return when (val recipe = source.recipe) {
            is Recipe.Wallhaven -> wallhaven(source, recipe, request)
            is Recipe.Pixiv -> pixiv(source, recipe, request)
            is Recipe.Unsplash -> unsplash(source, recipe, request)
            is Recipe.NekosBest -> nekosBest(source, recipe, request)
            is Recipe.Pandora -> pandora(recipe, request)
            is Recipe.Picsum -> picsum(source, recipe, request)
            is Recipe.Bing -> bing(source, recipe, request)
            is Recipe.Wikipedia -> wikipedia(source, recipe, request)
            is Recipe.Nasa -> nasa(source, recipe, request)
            is Recipe.Spotlight -> spotlight(source, recipe, request)
            is Recipe.Pixel -> pixel(source, recipe, request)
            is Recipe.Owalls -> owalls(source, recipe, request)
            is Recipe.Lemmy -> lemmy(source, recipe, request)
            is Recipe.Pixabay -> pixabay(source, recipe, request)
            is Recipe.Folder -> folder(source, recipe, request)
            is Recipe.Favorites -> favorites(source, recipe, request)
            is Recipe.SaveForLater -> saveForLater(source, recipe, request, depth)
            is Recipe.Combine -> combine(source, recipe, request, depth)
        }
    }

    private suspend fun wallhaven(source: Source, recipe: Recipe.Wallhaven, request: Request): Image {
        if (!request.online) throw SampleException(Failure.Metered)
        val candidate = queued(source.id) ?: wallhavenPage(source, recipe)
        val blob = download(candidate.url, request, Provider.WALLHAVEN)
        return image("wallhaven:${candidate.id}", blob, Provider.WALLHAVEN, pageUrl = candidate.pageUrl)
    }

    private suspend fun wallhavenPage(source: Source, recipe: Recipe.Wallhaven): Candidate {
        val data = store.current()
        var number = if (recipe.sorting == Sorting.RANDOM) 1 else data.state(source.id).page
        var page = provider(Provider.WALLHAVEN) { wallhaven.search(recipe, data.wallhavenKey, number) }
        if (page.candidates.isEmpty() && number > 1) {
            number = 1
            page = provider(Provider.WALLHAVEN) { wallhaven.search(recipe, data.wallhavenKey, number) }
        }
        val first = page.candidates.firstOrNull() ?: throw SampleException(Failure.Empty(Provider.WALLHAVEN))
        val next = if (recipe.sorting == Sorting.RANDOM || number >= page.lastPage) 1 else number + 1
        store.update { it.withState(source.id) { state -> state.copy(candidates = page.candidates.drop(1), page = next) } }
        return first
    }

    private suspend fun pixiv(source: Source, recipe: Recipe.Pixiv, request: Request): Image {
        if (!request.online) throw SampleException(Failure.Metered)
        val candidate = queued(source.id) ?: pixivPage(source, recipe)
        val blob = download(candidate.url, request, Provider.PIXIV, Pixiv.IMAGE_HEADERS)
        return image("pixiv:${candidate.id}", blob, Provider.PIXIV, candidate)
    }

    private suspend fun pixivPage(source: Source, saved: Recipe.Pixiv): Candidate {
        val data = store.current()
        val account = data.pixiv ?: throw SampleException(Failure.SignIn(Provider.PIXIV))
        val recipe = saved.forAccount(account)
        val cursors = data.state(source.id).cursors
        val reached = HashMap<String, String>()
        val found = pixiv.starts(recipe, account).map { start ->
            var url = cursors[start] ?: start
            var pages = 0
            var accepted: List<Candidate>
            do {
                val page = provider(Provider.PIXIV) { pixiv.page(url) }
                accepted = page.works.filter { recipe.accepts(it) }.map(PixivWork::candidate)
                url = page.next ?: start
                pages++
            } while (accepted.isEmpty() && page.next != null && pages < PIXIV_PAGES)
            reached[start] = url
            accepted
        }
        val merged = interleaved(found).distinctBy(Candidate::id)
        store.update { it.withState(source.id) { state -> state.copy(candidates = merged.drop(1), cursors = reached) } }
        return merged.firstOrNull() ?: throw SampleException(Failure.Empty(Provider.PIXIV))
    }

    private suspend fun unsplash(source: Source, recipe: Recipe.Unsplash, request: Request): Image {
        if (!request.online) throw SampleException(Failure.Metered)
        val candidate = queued(source.id) ?: run {
            val found = provider(Provider.UNSPLASH) { unsplash.random(recipe, cover(request.screen)) }
            store.update { it.withState(source.id) { state -> state.copy(candidates = found.drop(1)) } }
            found.firstOrNull() ?: throw SampleException(Failure.Empty(Provider.UNSPLASH))
        }
        val blob = download(candidate.url, request, Provider.UNSPLASH)
        return image("unsplash:${candidate.id}", blob, Provider.UNSPLASH, candidate)
    }

    private suspend fun queued(sourceId: String): Candidate? = store.transact { data ->
        val candidates = data.state(sourceId).candidates
        data.withState(sourceId) { it.copy(candidates = candidates.drop(1)) } to candidates.firstOrNull()
    }

    private fun <T> interleaved(lists: List<List<T>>): List<T> =
        (0 until (lists.maxOfOrNull(List<T>::size) ?: 0)).flatMap { index -> lists.mapNotNull { it.getOrNull(index) } }

    private suspend fun nekosBest(source: Source, recipe: Recipe.NekosBest, request: Request): Image {
        if (!request.online) throw SampleException(Failure.Metered)
        if (recipe.categories.isEmpty()) throw SampleException(Failure.Empty(Provider.NEKOS_BEST))
        val category = recipe.categories[pick(source.id, recipe.categories.size, recipe.pick)]
        val art = provider(Provider.NEKOS_BEST) { nekosBest.art(category) }
            ?: throw SampleException(Failure.Empty(Provider.NEKOS_BEST))
        val blob = download(art.url, request, Provider.NEKOS_BEST)
        return image("nekos-best:${art.url}", blob, Provider.NEKOS_BEST, pageUrl = art.pageUrl, artist = art.artist, artistUrl = art.artistUrl)
    }

    private suspend fun pandora(recipe: Recipe.Pandora, request: Request): Image {
        if (!request.online) throw SampleException(Failure.Metered)
        val candidate = provider(Provider.PANDORA) { pandora.image(recipe.channels) }
            ?: throw SampleException(Failure.Empty(Provider.PANDORA))
        val blob = download(candidate.url, request, Provider.PANDORA)
        return image("pandora:${candidate.id}", blob, Provider.PANDORA)
    }

    private suspend fun picsum(source: Source, recipe: Recipe.Picsum, request: Request): Image {
        if (!request.online) throw SampleException(Failure.Metered)
        val candidate = next(source.id, Provider.PICSUM, recipe.pick) { picsum.page(it, cover(request.screen)) }
        val blob = download(candidate.url, request, Provider.PICSUM)
        return image("picsum:${candidate.id}", blob, Provider.PICSUM, candidate)
    }

    private suspend fun bing(source: Source, recipe: Recipe.Bing, request: Request): Image {
        if (!request.online) throw SampleException(Failure.Metered)
        val candidate = next(source.id, Provider.BING, null) { bing.images(recipe.resolution) }
        val blob = download(candidate.url, request, Provider.BING)
        return image("bing:${candidate.id}", blob, Provider.BING, candidate)
    }

    private suspend fun wikipedia(source: Source, recipe: Recipe.Wikipedia, request: Request): Image {
        if (!request.online) throw SampleException(Failure.Metered)
        val candidate = next(source.id, Provider.WIKIPEDIA, recipe.pick) { wikipedia.page(it) }
        val blob = download(candidate.url, request, Provider.WIKIPEDIA)
        return image("wikipedia:${candidate.id}", blob, Provider.WIKIPEDIA, candidate)
    }

    private suspend fun nasa(source: Source, recipe: Recipe.Nasa, request: Request): Image {
        if (!request.online) throw SampleException(Failure.Metered)
        val candidate = next(source.id, Provider.NASA, recipe.pick) { nasa.page(it) }
        val blob = download(candidate.url, request, Provider.NASA)
        return image("nasa:${candidate.id}", blob, Provider.NASA, candidate)
    }

    private suspend fun spotlight(source: Source, recipe: Recipe.Spotlight, request: Request): Image {
        if (!request.online) throw SampleException(Failure.Metered)
        val candidate = next(source.id, Provider.SPOTLIGHT, null) { spotlight.images(recipe, cover(request.screen)) }
        val blob = download(candidate.url, request, Provider.SPOTLIGHT)
        return image("spotlight:${candidate.id}", blob, Provider.SPOTLIGHT, candidate)
    }

    private suspend fun pixel(source: Source, recipe: Recipe.Pixel, request: Request): Image {
        if (!request.online) throw SampleException(Failure.Metered)
        val candidate = next(source.id, Provider.PIXEL, null) { pixel.images(recipe.category) }
        val blob = download(candidate.url, request, Provider.PIXEL)
        return image("pixel:${candidate.id}", blob, Provider.PIXEL, candidate)
    }

    private suspend fun owalls(source: Source, recipe: Recipe.Owalls, request: Request): Image {
        if (!request.online) throw SampleException(Failure.Metered)
        val candidate = next(source.id, Provider.OWALLS, null) { owalls.images(recipe.style) }
        val blob = download(candidate.url, request, Provider.OWALLS)
        return image("owalls:${candidate.id}", blob, Provider.OWALLS, candidate)
    }

    private suspend fun lemmy(source: Source, recipe: Recipe.Lemmy, request: Request): Image {
        if (!request.online) throw SampleException(Failure.Metered)
        val candidate = next(source.id, Provider.LEMMY, null) { lemmy.page(recipe, it) }
        val blob = download(candidate.url, request, Provider.LEMMY)
        return image("lemmy:${candidate.id}", blob, Provider.LEMMY, candidate)
    }

    private suspend fun pixabay(source: Source, recipe: Recipe.Pixabay, request: Request): Image {
        if (!request.online) throw SampleException(Failure.Metered)
        val candidate = next(source.id, Provider.PIXABAY, null) { pixabay.page(recipe, it) }
        val blob = download(candidate.url, request, Provider.PIXABAY)
        return image("pixabay:${candidate.id}", blob, Provider.PIXABAY, candidate)
    }

    private suspend fun next(
        sourceId: String,
        providerKind: Provider,
        pick: Pick?,
        fetch: suspend (Int) -> List<Candidate>,
    ): Candidate {
        queued(sourceId)?.let { return it }
        var number = store.current().state(sourceId).page
        var found = ordered(provider(providerKind) { fetch(number) }, pick)
        if (found.isEmpty() && number > 1) {
            number = 1
            found = ordered(provider(providerKind) { fetch(1) }, pick)
        }
        val first = found.firstOrNull() ?: throw SampleException(Failure.Empty(providerKind))
        store.update { it.withState(sourceId) { state -> state.copy(candidates = found.drop(1), page = number + 1) } }
        return first
    }

    private fun ordered(candidates: List<Candidate>, pick: Pick?): List<Candidate> =
        if (pick == Pick.RANDOM) candidates.shuffled() else candidates

    private suspend fun folder(source: Source, recipe: Recipe.Folder, request: Request): Image {
        val entries = try {
            folders.images(recipe.treeUri.toUri())
        } catch (e: SecurityException) {
            throw SampleException(Failure.FolderDenied, e)
        }
        if (entries.isEmpty()) throw SampleException(Failure.Empty(Provider.FOLDER))
        val entry = entries[pick(source.id, entries.size, recipe.pick)]
        val blob = try {
            folders.open(entry.uri)?.use { blobs.install(request.pins, it) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw SampleException(Failure.Download(Provider.FOLDER), e)
        } ?: throw SampleException(Failure.Download(Provider.FOLDER))
        return image("folder:${entry.id}", blob, Provider.FOLDER, title = entry.name)
    }

    private suspend fun favorites(source: Source, recipe: Recipe.Favorites, request: Request): Image {
        val favorites = store.current().favorites
        if (favorites.isEmpty()) throw SampleException(Failure.FavoritesEmpty)
        return held(favorites[pick(source.id, favorites.size, recipe.pick)], request)
    }

    private suspend fun saveForLater(source: Source, recipe: Recipe.SaveForLater, request: Request, depth: Int): Image {
        val input = recipe.sourceId ?: throw SampleException(Failure.NoSource)
        val save = recipe.save
        val saved = store.current().state(source.id).saved
        val newest = saved.maxOfOrNull(Saved::savedAt)
        val time = now()
        val refreshMs = save.refresh.hours * 3_600_000L
        val due = refreshMs > 0 && newest != null && (time < newest || time - newest >= refreshMs)
        if (saved.size < save.count || due) {
            try {
                val fresh = sample(input, request, depth + 1)
                store.update { data ->
                    data.withState(source.id) { state ->
                        val kept = state.saved.filterNot { it.image.id == fresh.id } + Saved(fresh, time)
                        state.copy(saved = kept.takeLast(save.count))
                    }
                }
                return fresh
            } catch (e: SampleException) {
                if (e.failure == Failure.Unexpected || saved.isEmpty()) throw e
            }
        }
        return held(saved[turn(source.id, saved.size)].image, request)
    }

    private suspend fun combine(source: Source, recipe: Recipe.Combine, request: Request, depth: Int): Image {
        val inputs = recipe.sourceIds
        if (inputs.isEmpty()) throw SampleException(Failure.NoSource)
        return when (recipe.mode) {
            CombineMode.RANDOM -> sample(inputs.random(), request, depth + 1)
            CombineMode.IN_TURN -> sample(inputs[turn(source.id, inputs.size)], request, depth + 1)
            CombineMode.FIRST_AVAILABLE -> {
                var first: SampleException? = null
                for (input in inputs) {
                    try {
                        return sample(input, request, depth + 1)
                    } catch (e: SampleException) {
                        if (e.failure == Failure.Unexpected) throw e
                        if (first == null) first = e
                    }
                }
                throw checkNotNull(first)
            }
        }
    }

    private suspend fun pick(sourceId: String, size: Int, pick: Pick): Int = when (pick) {
        Pick.RANDOM -> Random.nextInt(size)
        Pick.IN_TURN -> turn(sourceId, size)
    }

    private suspend fun turn(sourceId: String, size: Int): Int = store.transact { data ->
        val turn = data.state(sourceId).turn.mod(size)
        data.withState(sourceId) { it.copy(turn = (turn + 1).mod(size)) } to turn
    }

    private fun held(image: Image, request: Request): Image =
        if (blobs.hold(request.pins, image.blob)) image else throw SampleException(Failure.Unexpected)

    private suspend fun download(url: String, request: Request, provider: Provider, headers: Map<String, String> = emptyMap()): Blob = try {
        http.download(url.toHttpUrl(), blobs, request.pins, headers)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        throw SampleException(Failure.Download(provider), e)
    }

    private suspend fun <T> provider(provider: Provider, block: suspend () -> T): T = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: SampleException) {
        throw e
    } catch (e: Exception) {
        throw SampleException(Failure.Unavailable(provider), e)
    }

    private suspend fun <T> guarded(block: suspend () -> T): T = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: SampleException) {
        throw e
    } catch (e: IOException) {
        throw SampleException(Failure.Storage, e)
    } catch (e: Exception) {
        throw SampleException(Failure.Unexpected, e)
    }

    private fun image(
        id: String,
        blob: Blob,
        provider: Provider,
        title: String? = null,
        pageUrl: String? = null,
        artist: String? = null,
        artistUrl: String? = null,
    ) = Image(id, blob.hash, blob.mime, blob.width, blob.height, blob.bytes, provider, title, pageUrl, artist, artistUrl)

    private fun image(id: String, blob: Blob, provider: Provider, candidate: Candidate) =
        image(id, blob, provider, candidate.title, candidate.pageUrl, candidate.artist, candidate.artistUrl)

    private companion object {
        const val MAX_DEPTH = 16
        const val PIXIV_PAGES = 20
    }
}
