package dev.leeeet.wallpapermoe.service

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.await
import dev.leeeet.wallpapermoe.MoeApp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class PrepareWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {

    override suspend fun doWork(): Result = when {
        (applicationContext as MoeApp).graph.changer.prepare() -> Result.success()
        runAttemptCount + 1 < ATTEMPT_LIMIT -> Result.retry()
        else -> Result.success()
    }

    private companion object {
        const val ATTEMPT_LIMIT = 5
    }
}

class WorkPrepareScheduler(context: Context) : PrepareScheduler {
    private val workManager = WorkManager.getInstance(context)
    private val lock = Mutex()

    override suspend fun schedule(unmeteredOnly: Boolean, restart: Boolean) {
        lock.withLock { enqueue(unmeteredOnly, restart) }
    }

    private suspend fun enqueue(unmeteredOnly: Boolean, restart: Boolean) {
        val states = workManager.getWorkInfosForUniqueWorkFlow(NAME).first().map(WorkInfo::state)
        val policy = when {
            restart -> ExistingWorkPolicy.REPLACE
            states.any { it == WorkInfo.State.ENQUEUED || it == WorkInfo.State.BLOCKED } -> return
            WorkInfo.State.RUNNING in states -> ExistingWorkPolicy.APPEND_OR_REPLACE
            else -> ExistingWorkPolicy.REPLACE
        }
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(if (unmeteredOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
            .setRequiresBatteryNotLow(true)
            .build()
        val request = OneTimeWorkRequestBuilder<PrepareWorker>().setConstraints(constraints).build()
        workManager.enqueueUniqueWork(NAME, policy, request).await()
    }

    private companion object {
        const val NAME = "prepare"
    }
}
