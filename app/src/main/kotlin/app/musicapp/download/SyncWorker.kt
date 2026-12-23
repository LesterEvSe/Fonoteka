package app.musicapp.download

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import app.musicapp.MusicApp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

/** Runs [SyncRun] in the background. Android can stop and start it at any time. */
class SyncWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    private val app = (context.applicationContext as MusicApp).parts
    private val notification = SyncNotification(context, app.library, app.matches, id)

    override suspend fun doWork(): Result = coroutineScope {
        if (!app.pause.timeLeft().isZero) {
            app.scheduler.continueAfterPause()
            return@coroutineScope Result.success()
        }

        val progress = launch {
            notification.watch().collect(::showProgress)
        }

        val result = try {
            app.syncRun.run()
        } finally {
            progress.cancel()
            notification.remove()
        }

        Log.i("Sync", "Finished with $result")

        when (result) {
            SyncResult.FINISHED -> Result.success()
            SyncResult.TRY_AGAIN_SOON -> Result.retry()

            SyncResult.PAUSED -> {
                app.scheduler.continueAfterPause()
                Result.success()
            }
        }
    }

    /**
     * The first call also asks Android to keep the work running, up to 6 hours. Android does not allow
     * this if the work starts in the background. Then it runs in shorter pieces with long breaks.
     *
     * WorkManager does not always tell us about it, so the notification is also shown by us.
     */
    private suspend fun showProgress(progress: SyncProgress) {
        try {
            setForeground(notification.createForegroundInfo(progress))
        } catch (error: IllegalStateException) {
            currentCoroutineContext().ensureActive()
            Log.w("Sync", "Android does not allow long work now: ${error.message}")
        }

        notification.show(progress)
    }
}
