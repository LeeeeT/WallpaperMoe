package dev.leeeet.wallpapermoe.service

import android.util.Log
import dev.leeeet.wallpapermoe.data.Store
import dev.leeeet.wallpapermoe.model.AppData
import dev.leeeet.wallpapermoe.model.Image
import dev.leeeet.wallpapermoe.model.Recipe
import dev.leeeet.wallpapermoe.model.Screen
import dev.leeeet.wallpapermoe.model.closure
import dev.leeeet.wallpapermoe.model.downloads
import dev.leeeet.wallpapermoe.model.due
import dev.leeeet.wallpapermoe.model.showing
import dev.leeeet.wallpapermoe.model.withNext
import dev.leeeet.wallpapermoe.model.withPrepared
import dev.leeeet.wallpapermoe.source.Failure
import dev.leeeet.wallpapermoe.source.SampleException
import dev.leeeet.wallpapermoe.source.Sampler
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch

sealed interface Status {
    data object Idle : Status
    data object Working : Status
    data class Failed(val failure: Failure) : Status
}

data class MissedChange(val screen: Screen, val failure: Failure)

interface Device {
    val interactive: Boolean
    val unmetered: Boolean

    fun keepAwake(): AutoCloseable
}

interface PrepareScheduler {
    suspend fun schedule(unmeteredOnly: Boolean, restart: Boolean)
}

class Changer(
    private val store: Store,
    private val sampler: Sampler,
    private val scope: CoroutineScope,
    private val device: Device,
    private val scheduler: PrepareScheduler,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val running = HashMap<Screen, Job>()
    private val state = MutableStateFlow<Map<Screen, Status>>(emptyMap())
    private val missedChanges = MutableSharedFlow<MissedChange>(extraBufferCapacity = MISSED_BUFFER)

    val status: StateFlow<Map<Screen, Status>> = state
    val missed: SharedFlow<MissedChange> = missedChanges

    init {
        scope.launch {
            var started = false
            store.data.filterNotNull().map { it.plan() }.distinctUntilChanged().collect { plan ->
                scheduler.schedule(plan.unmeteredOnly, restart = started)
                started = true
            }
        }
    }

    fun screenOff(): Job {
        val awake = device.keepAwake()
        return work {
            awake.use {
                val time = now()
                val data = store.current()
                data.feeds.filter { data.due(it, time) }.map { change(it, manual = false) }.joinAll()
            }
        }
    }

    fun start(): Job = work {
        val data = store.current()
        data.feeds.filter { data.shown[it] == null && data.feed(it)?.sourceId != null }.map { change(it, manual = true) }.joinAll()
    }

    fun changeAll(): Job = work {
        store.current().feeds.map { change(it, manual = true) }.joinAll()
    }

    fun changeNow(screen: Screen): Job = work {
        change(screen, manual = true).join()
    }

    suspend fun show(screen: Screen, image: Image) {
        store.update { it.showing(screen, image, now()) }
    }

    suspend fun prepare(): Boolean {
        var pending = store.current().feeds
        val duplicates = HashMap<Screen, Int>()
        var failed = false
        while (pending.isNotEmpty()) {
            pending = pending.filter { screen ->
                when (prepareOne(screen)) {
                    Step.ADDED -> true
                    Step.DUPLICATE -> duplicates.merge(screen, 1, Int::plus)!! < DUPLICATE_LIMIT
                    Step.DONE -> false
                    Step.FAILED -> {
                        failed = true
                        false
                    }
                }
            }
        }
        return !failed
    }

    private fun work(block: suspend () -> Unit): Job = scope.launch {
        try {
            block()
        } catch (e: IOException) {
            Log.w(TAG, "The app data cannot be read or written", e)
        }
    }

    private fun change(screen: Screen, manual: Boolean): Job = synchronized(running) {
        running[screen]?.takeIf(Job::isActive) ?: scope.launch {
            state.update { it + (screen to Status.Working) }
            val failure = try {
                replace(screen, manual)
                null
            } catch (e: SampleException) {
                if (e.failure != Failure.Metered) Log.w(TAG, "The wallpaper change failed for $screen", e)
                e.failure
            } catch (e: IOException) {
                Log.w(TAG, "The wallpaper change cannot be stored for $screen", e)
                Failure.Storage
            }
            val needsAction = failure?.needsAction == true
            state.update { it + (screen to if (needsAction) Status.Failed(checkNotNull(failure)) else Status.Idle) }
            if (manual && failure != null && !needsAction) missedChanges.tryEmit(MissedChange(screen, failure))
            prepareLater()
        }.also { running[screen] = it }
    }

    private suspend fun replace(screen: Screen, manual: Boolean) {
        fun shows() = manual || !device.interactive
        val fromPrepared = store.transact { data ->
            val image = data.prepared(screen).firstOrNull()
            when {
                image == null -> data to false
                shows() -> data.showing(screen, image, now()) to true
                else -> data to true
            }
        }
        if (fromPrepared) return
        store.pinned { pins ->
            val sourceId = store.current().feed(screen)?.sourceId ?: throw SampleException(Failure.NoSource)
            val image = sampler.sample(screen, sourceId, pins, online = manual || online())
            store.update(pins) { if (shows()) it.showing(screen, image, now()) else it.withNext(screen, image) }
        }
    }

    private suspend fun prepareLater() {
        val unmeteredOnly = try {
            store.current().unmeteredOnly
        } catch (e: IOException) {
            Log.w(TAG, "The app data cannot be read", e)
            return
        }
        scheduler.schedule(unmeteredOnly, restart = false)
    }

    private suspend fun prepareOne(screen: Screen): Step {
        val data = store.current()
        if (data.prepared(screen).size >= AppData.PREPARED) return Step.DONE
        val sourceId = data.feed(screen)?.sourceId ?: return Step.DONE
        if (!data.sources.downloads(sourceId)) return Step.DONE
        val recipes = data.recipes(sourceId)
        return try {
            store.pinned { pins ->
                val image = sampler.sample(screen, sourceId, pins, online())
                store.transact(pins) { current ->
                    val prepared = current.prepared(screen)
                    val step = when {
                        current.feed(screen)?.sourceId != sourceId || current.recipes(sourceId) != recipes -> Step.DONE
                        prepared.size >= AppData.PREPARED -> Step.DONE
                        prepared.any { it.id == image.id } || current.shown[screen]?.image?.id == image.id -> Step.DUPLICATE
                        else -> Step.ADDED
                    }
                    (if (step == Step.ADDED) current.withPrepared(screen, image) else current) to step
                }
            }
        } catch (e: SampleException) {
            if (e.failure != Failure.Metered) Log.w(TAG, "A wallpaper cannot be prepared for $screen", e)
            if (e.failure.transient) Step.FAILED else Step.DONE
        } catch (e: IOException) {
            Log.w(TAG, "A prepared wallpaper cannot be stored for $screen", e)
            Step.FAILED
        }
    }

    private suspend fun online(): Boolean = !store.current().unmeteredOnly || device.unmetered

    private enum class Step { ADDED, DUPLICATE, DONE, FAILED }

    private data class Plan(val recipes: Map<Screen, Map<String, Recipe>>, val unmeteredOnly: Boolean)

    private fun AppData.plan() = Plan(feeds.associateWith { screen -> feed(screen)?.sourceId?.let { recipes(it) }.orEmpty() }, unmeteredOnly)

    private fun AppData.recipes(sourceId: String): Map<String, Recipe> = sources.closure(listOf(sourceId)).associate { it.id to it.recipe }

    private val Failure.transient: Boolean
        get() = this is Failure.Download || this is Failure.Unavailable || this == Failure.Metered || this == Failure.Storage

    private val Failure.needsAction: Boolean
        get() = when (this) {
            Failure.NoSource, is Failure.SignIn, is Failure.Empty, Failure.FolderDenied, Failure.FavoritesEmpty, Failure.Storage -> true
            is Failure.Unavailable, is Failure.Download, Failure.Metered, Failure.Unexpected -> false
        }

    private companion object {
        const val TAG = "WallpaperMoe"
        const val DUPLICATE_LIMIT = 3
        const val MISSED_BUFFER = 8
    }
}
