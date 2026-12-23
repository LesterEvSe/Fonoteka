package app.musicapp.download

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import app.musicapp.library.Settings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.time.Duration

private const val WORK_NAME = "sync"

/** Asks Android to run [SyncWorker] when there is a suitable network. There is only one at a time. */
class SyncScheduler(
    context: Context,
    private val settings: Settings,
    private val pause: SyncPause,
) {
    private val workManager = WorkManager.getInstance(context)

    /**
     * Starts Sync, or lets it continue. A pause is respected.
     *
     * Running work finds new songs and playlists itself, but it can be just ending. So another
     * run is put behind it. If there is nothing left to do, that one ends at once.
     */
    suspend fun start() {
        val unfinished = watch().first().filter { !it.state.isFinished }
        val isRunning = unfinished.any { it.state == WorkInfo.State.RUNNING }
        val isAnotherWaiting = isRunning && unfinished.size > 1

        if (isAnotherWaiting) {
            return
        }

        val policy = if (isRunning) ExistingWorkPolicy.APPEND_OR_REPLACE else ExistingWorkPolicy.REPLACE
        workManager.enqueueUniqueWork(WORK_NAME, policy, createRequest())
    }

    /**
     * Called by the worker itself, just before it ends. A run that already waits behind it sees the
     * pause itself. A third one would only make the pauses longer.
     */
    suspend fun continueAfterPause() {
        val unfinished = watch().first().filter { !it.state.isFinished }

        if (unfinished.size > 1) {
            return
        }

        workManager.enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.APPEND_OR_REPLACE, createRequest())
    }

    /** Work that already exists starts again with the new rule. */
    suspend fun changeWifiOnly(value: Boolean) {
        settings.setWifiOnly(value)
        val isUnfinished = watch().first().any { !it.state.isFinished }

        if (isUnfinished) {
            workManager.enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.REPLACE, createRequest())
        }
    }

    /** The songs stay in the queue. */
    fun stop() {
        workManager.cancelUniqueWork(WORK_NAME)
    }

    fun watch(): Flow<List<WorkInfo>> = workManager.getWorkInfosForUniqueWorkFlow(WORK_NAME)

    private fun createRequest(): OneTimeWorkRequest {
        val network = if (settings.wifiOnly.value) NetworkType.UNMETERED else NetworkType.CONNECTED
        val constraints = Constraints.Builder().setRequiredNetworkType(network).build()

        return OneTimeWorkRequestBuilder<SyncWorker>()
            .setConstraints(constraints)
            .setInitialDelay(pause.timeLeft())
            .setBackoffCriteria(BackoffPolicy.LINEAR, Duration.ofSeconds(30))
            .build()
    }
}
