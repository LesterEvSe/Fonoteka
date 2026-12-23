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
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import app.musicapp.MainActivity
import kotlin.random.Random

/**
 * Plays the music, also when the app is closed or the screen is off.
 *
 * Media3 makes the notification and handles the lock screen and headphone buttons.
 */
@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null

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

        player.addListener(QueueRules(player))

        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )
        session = MediaSession.Builder(this, player).setSessionActivity(openApp).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onDestroy() {
        session?.run {
            player.release()
            release()
        }
        session = null

        super.onDestroy()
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
