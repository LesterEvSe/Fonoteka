package app.musicapp.download

import android.util.Log
import app.musicapp.library.Library
import app.musicapp.library.MusicFiles
import app.musicapp.library.MusicList
import app.musicapp.source.YouTubeRefusedException
import app.musicapp.source.describeError
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException
import kotlin.random.Random

enum class SyncResult {
    FINISHED,

    /** The connection was lost, or a playlist could not be read. */
    TRY_AGAIN_SOON,

    /** The queue waits until the time in [SyncPause]. */
    PAUSED,
}

/** If so many songs in a row do not work, the problem is not in the songs. */
private const val MOST_FAILURES_IN_A_ROW = 10

/**
 * Reads the waiting playlists and downloads the queue, one song at a time.
 *
 * It can be stopped at any moment: everything it needs to continue is in the library.
 */
class SyncRun(
    private val library: Library,
    private val files: MusicFiles,
    private val playlists: PlaylistSync,
    private val queue: DownloadQueue,
    private val songs: SongDownloader,
    private val pause: SyncPause,
    private val waitBetweenSongs: suspend () -> Unit = { delay(Random.nextLong(5000, 10_000)) },
) {
    /** A stopped run may need a moment to end. The next one waits for it. */
    private val onlyOneRun = Mutex()

    suspend fun run(): SyncResult = onlyOneRun.withLock {
        library.repair(files)

        try {
            work()
        } catch (error: YouTubeRefusedException) {
            Log.w("Sync", "The queue stops. ${describeError(error)}")
            pauseFor(PauseReason.REFUSED)
        } catch (_: NoSpaceException) {
            pauseFor(PauseReason.NO_SPACE)
        } catch (_: IOException) {
            SyncResult.TRY_AGAIN_SOON
        } finally {
            // Frees more than 100 MB. After a refusal the next run must also start as a new visitor.
            songs.forgetSession()
        }
    }

    /** Stop the work first, or this waits until everything is downloaded. */
    suspend fun replaceLibrary(list: MusicList) = onlyOneRun.withLock { library.replaceAll(list, files) }

    private suspend fun work(): SyncResult {
        val playlistsTried = mutableSetOf<Long>()
        var isFirst = true
        var failuresInARow = 0

        while (true) {
            // The user can add a playlist while songs are being downloaded.
            playlists.readWaiting(playlistsTried)
            val song = library.tracks.nextInQueue() ?: break

            if (!isFirst) {
                waitBetweenSongs()
            }

            isFirst = false

            if (queue.download(song)) {
                failuresInARow = 0
                pause.forget()
                continue
            }

            failuresInARow += 1

            if (failuresInARow >= MOST_FAILURES_IN_A_ROW) {
                return pauseFor(PauseReason.NOT_WORKING)
            }
        }

        queue.addMissingCovers()
        val isEverythingRead = library.playlists.getWaiting().isEmpty()

        return if (isEverythingRead) SyncResult.FINISHED else SyncResult.TRY_AGAIN_SOON
    }

    private fun pauseFor(reason: PauseReason): SyncResult {
        pause.begin(reason)
        return SyncResult.PAUSED
    }
}
