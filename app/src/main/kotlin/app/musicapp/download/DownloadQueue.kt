package app.musicapp.download

import android.util.Log
import app.musicapp.library.Library
import app.musicapp.library.Problem
import app.musicapp.library.QueuedSong
import app.musicapp.library.TrackState
import app.musicapp.source.SongUnavailableException
import app.musicapp.source.YouTubeRefusedException
import app.musicapp.source.describeError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import java.io.IOException

/** After so many lost connections a song waits for the next Sync. */
private const val MOST_ATTEMPTS = 5

/** Downloads one song and saves the result in the library. */
class DownloadQueue(
    private val library: Library,
    private val songs: SongDownloader,
    private val covers: CoverDownloader,
    private val isNetworkAllowed: () -> Boolean,
) {
    /**
     * Returns false if this song did not work, but the next one may.
     *
     * An error that concerns the whole queue is thrown: no connection, no space, refused by YouTube.
     * The song then waits in the queue again.
     */
    suspend fun download(song: QueuedSong): Boolean {
        library.tracks.setState(song.trackId, TrackState.DOWNLOADING)

        try {
            val link = runInterruptible(Dispatchers.IO) { songs.find(song.videoId) }
            library.addMissingDetails(song, link.details)

            val audio = runInterruptible(Dispatchers.IO) { songs.save(link) }
            library.tracks.setReady(song.trackId, audio.name, coverFile = null)
            Log.i("Sync", "Saved ${audio.name}, ${audio.length()} bytes")
        } catch (error: Exception) {
            // The errors of a stopped download say nothing about the song.
            if (!currentCoroutineContext().isActive) {
                putBack(song)
                throw CancellationException("Stopped")
            }

            Log.w("Sync", "Did not save ${song.videoId}. ${describeError(error)}")
            return handleFailure(song, error)
        }

        saveCover(song.trackId, song.videoId)
        return true
    }

    /** Covers that did not work earlier. */
    suspend fun addMissingCovers() {
        val withoutCover = library.tracks.getAllWithVideo()
            .filter { it.track.state == TrackState.READY && it.track.coverFile == null }

        for (item in withoutCover) {
            saveCover(item.track.id, item.videoId)
        }
    }

    private suspend fun saveCover(trackId: Long, videoId: String) {
        val cover = try {
            runInterruptible(Dispatchers.IO) { covers.save(videoId) }
        } catch (_: IOException) {
            currentCoroutineContext().ensureActive()
            null
        }

        if (cover != null) {
            library.tracks.setCover(trackId, cover.name)
        }
    }

    private suspend fun handleFailure(song: QueuedSong, error: Exception): Boolean {
        when (error) {
            is YouTubeRefusedException, is NoSpaceException -> {
                // The next run starts with another song, because the problem can be only in this one.
                library.tracks.putAtEnd(song.trackId)
                throw error
            }

            is IOException -> {
                countLostConnection(song)
                throw error
            }

            is SongUnavailableException -> fail(song, TrackState.UNAVAILABLE, Problem.UNAVAILABLE)
            else -> fail(song, TrackState.FAILED, Problem.NOT_FOUND)
        }

        return false
    }

    private suspend fun fail(song: QueuedSong, state: TrackState, problem: Problem) {
        val attempts = library.tracks.get(song.trackId).attempts
        library.tracks.setFailure(song.trackId, state, problem, attempts + 1)
    }

    /** If the network itself is gone, it is not a failed try of this song. */
    private suspend fun countLostConnection(song: QueuedSong) {
        if (!isNetworkAllowed()) {
            putBack(song)
            return
        }

        val attempts = library.tracks.get(song.trackId).attempts + 1
        val state = if (attempts < MOST_ATTEMPTS) TrackState.QUEUED else TrackState.FAILED
        library.tracks.setFailure(song.trackId, state, Problem.NO_CONNECTION, attempts)
    }

    private suspend fun putBack(song: QueuedSong) = withContext(NonCancellable) {
        library.tracks.setState(song.trackId, TrackState.QUEUED)
    }
}
