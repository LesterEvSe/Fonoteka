package app.musicapp.download

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.musicapp.MusicApp
import app.musicapp.library.Library
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Duration

private const val WORK_NAME = "daily sync"

/** Starts Sync once a day. WorkManager remembers it, also after the phone is restarted. */
class DailySync(
    context: Context,
    private val library: Library,
    private val scheduler: SyncScheduler,
) {
    private val workManager = WorkManager.getInstance(context)

    fun watchIsOn(): Flow<Boolean> =
        workManager.getWorkInfosForUniqueWorkFlow(WORK_NAME).map { work -> work.any { !it.state.isFinished } }

    /** The first run is a day later, because the user can press Sync now. */
    fun change(isOn: Boolean) {
        if (!isOn) {
            workManager.cancelUniqueWork(WORK_NAME)
            return
        }

        val day = Duration.ofDays(1)
        val request = PeriodicWorkRequestBuilder<DailySyncWorker>(day).setInitialDelay(day).build()
        workManager.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    /** Only starts the normal Sync. So the Wi-Fi rule, the pauses and "one at a time" are the same. */
    suspend fun startSync() {
        library.checkEverythingAgain()
        scheduler.start()
    }
}

class DailySyncWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val app = applicationContext as MusicApp
        app.parts.dailySync.startSync()

        return Result.success()
    }
}
