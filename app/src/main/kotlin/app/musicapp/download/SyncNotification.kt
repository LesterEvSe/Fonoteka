package app.musicapp.download

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import androidx.core.app.NotificationCompat
import androidx.work.ForegroundInfo
import androidx.work.WorkManager
import app.musicapp.MainActivity
import app.musicapp.R
import app.musicapp.library.Library
import app.musicapp.library.Matches
import app.musicapp.library.StateCount
import app.musicapp.library.TrackState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import java.util.UUID

private const val CHANNEL_ID = "sync"
private const val NOTIFICATION_ID = 1

data class SyncProgress(
    /** Null in the pause between two songs. */
    val songTitle: String?,
    val finished: Int,
    val total: Int,
    /** Spotify songs that Sync still has to find on YouTube. */
    val toSearch: Int = 0,
) {
    val hasSongs: Boolean
        get() = finished < total
}

/** Shows what is being downloaded, with a button to stop. */
class SyncNotification(
    private val context: Context,
    private val library: Library,
    private val matches: Matches,
    private val workId: UUID,
) {
    private val manager = context.getSystemService(NotificationManager::class.java)
    private var readyAtStart: Int? = null

    fun watch(): Flow<SyncProgress> =
        combine(
            library.tracks.watchCounts(),
            library.tracks.watchCurrent(),
            matches.watchWaiting(),
        ) { counts, current, toSearch ->
            createProgress(counts, current?.title, toSearch)
        }.distinctUntilChanged().conflate()

    fun createForegroundInfo(progress: SyncProgress): ForegroundInfo =
        ForegroundInfo(NOTIFICATION_ID, create(progress), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)

    fun show(progress: SyncProgress) = manager.notify(NOTIFICATION_ID, create(progress))

    fun remove() = manager.cancel(NOTIFICATION_ID)

    private fun createProgress(counts: List<StateCount>, title: String?, toSearch: Int): SyncProgress {
        val byState = counts.associate { it.state to it.count }
        val ready = byState[TrackState.READY] ?: 0
        val queued = byState[TrackState.QUEUED] ?: 0
        val downloading = byState[TrackState.DOWNLOADING] ?: 0

        val before = readyAtStart ?: ready
        readyAtStart = before
        val finished = ready - before

        return SyncProgress(title, finished, finished + queued + downloading, toSearch)
    }

    private fun create(progress: SyncProgress): Notification {
        manager.createNotificationChannel(createChannel())

        val openApp = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val stop = WorkManager.getInstance(context).createCancelPendingIntent(workId)

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentIntent(openApp)
            .addAction(0, context.getString(R.string.stop), stop)
            .setOngoing(true)
            .setOnlyAlertOnce(true)

        if (progress.hasSongs) {
            val number = progress.finished + 1
            builder.setContentTitle(context.getString(R.string.downloading_number, number, progress.total))
            builder.setContentText(progress.songTitle)
            builder.setProgress(progress.total, progress.finished, false)
        } else {
            val title = if (progress.toSearch > 0) R.string.searching_songs else R.string.reading_playlists
            builder.setContentTitle(context.getString(title))
            builder.setProgress(0, 0, true)
        }

        return builder.build()
    }

    private fun createChannel(): NotificationChannel {
        val name = context.getString(R.string.sync)
        return NotificationChannel(CHANNEL_ID, name, NotificationManager.IMPORTANCE_LOW)
    }
}
