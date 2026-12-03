package dev.leeeet.wallpapermoe.service

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dev.leeeet.wallpapermoe.MoeApp

class PrepareWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {

    override suspend fun doWork(): Result = when {
        (applicationContext as MoeApp).graph.changer.prepare() -> Result.success()
        runAttemptCount + 1 < ATTEMPT_LIMIT -> Result.retry()
        else -> Result.success()
    }

    companion object {
        const val NAME = "prepare"
        private const val ATTEMPT_LIMIT = 5
    }
}
