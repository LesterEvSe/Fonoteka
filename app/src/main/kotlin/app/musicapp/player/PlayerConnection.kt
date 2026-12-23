package app.musicapp.player

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** What the screens show about the current song. */
data class NowPlaying(
    /** The track in the library. */
    val trackId: Long?,
    val title: String,
    val artist: String?,
    val cover: Uri?,
    val showPlayButton: Boolean,
    val shuffle: Boolean,
    /** Zero while the length is not known. */
    val durationMs: Long,
    val cannotPlay: Boolean,
)

/** The screens control [PlaybackService] through this. Use it only on the main thread. */
@OptIn(UnstableApi::class)
class PlayerConnection(context: Context) {
    private val currentSong = MutableStateFlow<NowPlaying?>(null)

    /** Null while nothing is in the queue. */
    val nowPlaying: StateFlow<NowPlaying?> = currentSong

    private val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
    private val future = MediaController.Builder(context, token).buildAsync()
    private val mainThread = ContextCompat.getMainExecutor(context)
    private var controller: MediaController? = null

    init {
        whenConnected(::connected)
    }

    /** Plays [songs], starting with the song at [start]. */
    fun play(songs: List<MediaItem>, start: Int) = whenConnected { player ->
        player.setMediaItems(songs, start, 0)
        player.prepare()
        player.play()
    }

    fun playOrPause() {
        controller?.let { Util.handlePlayPauseButtonAction(it) }
    }

    // prepare() starts the player again after a song that could not be played.
    fun next() {
        controller?.seekToNext()
        controller?.prepare()
    }

    fun previous() {
        controller?.seekToPrevious()
        controller?.prepare()
    }

    fun jumpTo(positionMs: Long) {
        controller?.seekTo(positionMs)
    }

    fun positionMs(): Long = controller?.currentPosition ?: 0

    fun toggleShuffle() {
        controller?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled }
    }

    fun release() = MediaController.releaseFuture(future)

    /** Runs at once if the player is ready. So a song tapped early is not lost. */
    private fun whenConnected(action: (MediaController) -> Unit) {
        val runIfConnected = Runnable {
            if (!future.isCancelled) {
                action(future.get())
            }
        }

        future.addListener(runIfConnected, mainThread)
    }

    private fun connected(player: MediaController) {
        controller = player

        player.addListener(object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) = update(player)
        })
        update(player)
    }

    private fun update(player: Player) {
        // A restored queue is not loaded yet, so the length of the song is not known. prepare() does not play.
        val isNotLoaded = player.playbackState == Player.STATE_IDLE && player.playerError == null

        if (isNotLoaded && player.mediaItemCount > 0) {
            player.prepare()
        }

        val item = player.currentMediaItem
        val song = item?.mediaMetadata

        currentSong.value = song?.let {
            NowPlaying(
                trackId = item.mediaId.toLongOrNull(),
                title = it.title?.toString().orEmpty(),
                artist = it.artist?.toString(),
                cover = it.artworkUri,
                showPlayButton = Util.shouldShowPlayButton(player),
                shuffle = player.shuffleModeEnabled,
                durationMs = player.duration.coerceAtLeast(0),
                cannotPlay = player.playerError != null && !player.hasNextMediaItem(),
            )
        }
    }
}
