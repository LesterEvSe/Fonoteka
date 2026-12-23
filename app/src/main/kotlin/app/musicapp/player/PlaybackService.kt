package app.musicapp.player

import android.app.PendingIntent
import android.content.Intent
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ShuffleOrder.DefaultShuffleOrder
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSession.MediaItemsWithStartPosition
import app.musicapp.MainActivity
import app.musicapp.MusicApp
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import kotlin.random.Random
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val SAVE_EVERY_MS = 5_000L

/**
 * Plays the music, also when the app is closed or the screen is off.
 *
 * Media3 makes the notification and handles the lock screen and headphone buttons. It remembers the
 * queue. After a restart, Android shows its player card only for a [MediaLibraryService].
 */
@OptIn(UnstableApi::class)
class PlaybackService : MediaLibraryService() {
    private var session: MediaLibrarySession? = null
    private var saver: QueueSaver? = null
    private val scope = MainScope()
    private val store by lazy { QueueStore.open(this) }

    override fun onCreate() {
        super.onCreate()

        val music = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        // Other apps can interrupt, unplugged headphones pause, and the phone stays awake.
        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(music, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()

        // Set at once, so that a list started before the queue is restored keeps the setting.
        player.shuffleModeEnabled = store.read()?.shuffle == true

        val queueSaver = QueueSaver(player, store)
        player.addListener(QueueRules(player))
        player.addListener(queueSaver)
        saver = queueSaver

        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )
        session = MediaLibrarySession.Builder(this, player, Resumption())
            .setSessionActivity(openApp)
            .build()

        restoreQueue(player)
        saveWhilePlaying(player, queueSaver)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? = session

    override fun onDestroy() {
        saver?.save()
        saver = null
        scope.cancel()

        session?.run {
            player.release()
            release()
        }
        session = null

        super.onDestroy()
    }

    private suspend fun loadSavedQueue(): MediaItemsWithStartPosition? {
        val parts = (application as MusicApp).parts
        return loadQueue(store, parts.library, parts.files)
    }

    /** Puts the last queue into the player, paused. It never starts to play. */
    private fun restoreQueue(player: ExoPlayer) = scope.launch {
        val queue = loadSavedQueue() ?: return@launch

        // The user may have started another list in the meantime.
        if (player.mediaItemCount == 0) {
            player.setMediaItems(queue.mediaItems, queue.startIndex, queue.startPositionMs)
        }
    }

    private fun saveWhilePlaying(player: ExoPlayer, queueSaver: QueueSaver) = scope.launch {
        while (true) {
            delay(SAVE_EVERY_MS)

            if (player.isPlaying) {
                queueSaver.save()
            }
        }
    }

    /** Answers Android when it wants to play, or to show a player card, and the player is empty. */
    private inner class Resumption : MediaLibrarySession.Callback {
        override fun onPlaybackResumption(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            isForPlayback: Boolean,
        ): ListenableFuture<MediaItemsWithStartPosition> {
            val answer = SettableFuture.create<MediaItemsWithStartPosition>()

            scope.launch {
                val queue = loadSavedQueue()

                if (queue == null) {
                    answer.setException(UnsupportedOperationException("Nothing to continue"))
                } else if (isForPlayback) {
                    answer.set(queue)
                } else {
                    // Only the current song is shown on the card.
                    val current = withCoverPicture(queue.mediaItems[queue.startIndex])
                    answer.set(MediaItemsWithStartPosition(listOf(current), 0, queue.startPositionMs))
                }
            }

            return answer
        }
    }

    private class QueueRules(private val player: ExoPlayer) : Player.Listener {
        /** A new list was started. */
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED) {
                startShuffleAtCurrentSong()
            }
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            startShuffleAtCurrentSong()
        }

        /** A missing or broken file does not stop the music. */
        override fun onPlayerError(error: PlaybackException) {
            Log.w("Player", "A song was not played: ${error.errorCodeName}")

            if (player.hasNextMediaItem()) {
                player.seekToNextMediaItem()
                player.prepare()
            }
        }

        private fun startShuffleAtCurrentSong() {
            val size = player.mediaItemCount

            if (size == 0) {
                return
            }

            val order = shuffledOrder(size, player.currentMediaItemIndex)
            player.setShuffleOrder(DefaultShuffleOrder(order, Random.nextLong()))
        }
    }
}
