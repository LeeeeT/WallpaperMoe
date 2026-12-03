package dev.leeeet.wallpapermoe.service

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.PowerManager
import android.util.Log
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import dev.leeeet.wallpapermoe.data.Store
import dev.leeeet.wallpapermoe.model.AppData
import dev.leeeet.wallpapermoe.model.Image
import dev.leeeet.wallpapermoe.model.Recipe
import dev.leeeet.wallpapermoe.model.Screen
import dev.leeeet.wallpapermoe.model.closure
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
import kotlinx.coroutines.flow.MutableStateFlow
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

class Changer(
    context: Context,
    private val store: Store,
    private val sampler: Sampler,
    private val scope: CoroutineScope,
) {
    private val connectivity = context.getSystemService(ConnectivityManager::class.java)
    private val power = context.getSystemService(PowerManager::class.java)
    private val workManager = WorkManager.getInstance(context)
    private val running = HashMap<Screen, Job>()
    private val state = MutableStateFlow<Map<Screen, Status>>(emptyMap())

    val status: StateFlow<Map<Screen, Status>> = state

    init {
        scope.launch {
            var previous: Plan? = null
            store.data.filterNotNull().map { it.plan() }.distinctUntilChanged().collect { plan ->
                prepareLater(if (previous == null) ExistingWorkPolicy.KEEP else ExistingWorkPolicy.REPLACE, plan.unmeteredOnly)
                previous = plan
            }
        }
    }

    fun screenOff() {
        val wakeLock = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "WallpaperMoe:change")
        wakeLock.setReferenceCounted(false)
        wakeLock.acquire(WAKE_LIMIT_MS)
        work {
            try {
                val now = System.currentTimeMillis()
                val data = store.current()
                data.feeds.filter { data.due(it, now) }.map { change(it, manual = false) }.joinAll()
            } finally {
                wakeLock.release()
            }
        }
    }

    fun start() = work {
        val data = store.current()
        data.feeds.filter { data.shown[it] == null && data.feed(it)?.sourceId != null }.map { change(it, manual = true) }.joinAll()
    }

    fun changeAll() = work {
        store.current().feeds.map { change(it, manual = true) }.joinAll()
    }

    fun changeNow(screen: Screen) = work {
        change(screen, manual = true).join()
    }

    suspend fun show(screen: Screen, image: Image) {
        store.update { it.showing(screen, image, System.currentTimeMillis()) }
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

    private fun work(block: suspend () -> Unit) {
        scope.launch {
            try {
                block()
            } catch (e: IOException) {
                Log.w(TAG, "The app data cannot be read or written", e)
            }
        }
    }

    private fun change(screen: Screen, manual: Boolean): Job = synchronized(running) {
        running[screen]?.takeIf(Job::isActive) ?: scope.launch {
            state.update { it + (screen to Status.Working) }
            val result = try {
                store.pinned { pins ->
                    val data = store.current()
                    val image = data.prepared(screen).firstOrNull() ?: run {
                        val sourceId = data.feed(screen)?.sourceId ?: throw SampleException(Failure.NoSource)
                        sampler.sample(sourceId, pins, online = manual || online())
                    }
                    store.update(pins) {
                        if (manual || !power.isInteractive) it.showing(screen, image, System.currentTimeMillis()) else it.withNext(screen, image)
                    }
                }
                Status.Idle
            } catch (e: SampleException) {
                Log.w(TAG, "The wallpaper change failed for $screen", e)
                Status.Failed(e.failure)
            } catch (e: IOException) {
                Log.w(TAG, "The wallpaper change cannot be stored for $screen", e)
                Status.Failed(Failure.Storage)
            }
            state.update { it + (screen to result) }
            prepareLater(ExistingWorkPolicy.APPEND_OR_REPLACE, store.current().unmeteredOnly)
        }.also { running[screen] = it }
    }

    private fun prepareLater(policy: ExistingWorkPolicy, unmeteredOnly: Boolean) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(if (unmeteredOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
            .setRequiresBatteryNotLow(true)
            .build()
        workManager.enqueueUniqueWork(PrepareWorker.NAME, policy, OneTimeWorkRequestBuilder<PrepareWorker>().setConstraints(constraints).build())
    }

    private suspend fun prepareOne(screen: Screen): Step {
        val data = store.current()
        if (data.prepared(screen).size >= AppData.PREPARED) return Step.DONE
        val sourceId = data.feed(screen)?.sourceId ?: return Step.DONE
        val recipes = data.recipes(sourceId)
        return try {
            store.pinned { pins ->
                val image = sampler.sample(sourceId, pins, online())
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

    private suspend fun online(): Boolean {
        if (!store.current().unmeteredOnly) return true
        val capabilities = connectivity.getNetworkCapabilities(connectivity.activeNetwork) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }

    private enum class Step { ADDED, DUPLICATE, DONE, FAILED }

    private data class Plan(val recipes: Map<Screen, Map<String, Recipe>>, val unmeteredOnly: Boolean)

    private fun AppData.plan() = Plan(feeds.associateWith { screen -> feed(screen)?.sourceId?.let { recipes(it) }.orEmpty() }, unmeteredOnly)

    private fun AppData.recipes(sourceId: String): Map<String, Recipe> = sources.closure(listOf(sourceId)).associate { it.id to it.recipe }

    private val Failure.transient: Boolean
        get() = this is Failure.Download || this is Failure.Unavailable || this == Failure.Metered || this == Failure.Storage

    private companion object {
        const val TAG = "WallpaperMoe"
        const val WAKE_LIMIT_MS = 3 * 60_000L
        const val DUPLICATE_LIMIT = 3
    }
}
