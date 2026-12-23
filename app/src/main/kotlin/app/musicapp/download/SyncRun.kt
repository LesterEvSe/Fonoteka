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
 * Reads the waiting playlists, downloads the queue and searches for Spotify songs, one song at a time.
 *
 * It can be stopped at any moment: everything it needs to continue is in the library.
 */
class SyncRun(
    private val library: Library,
    private val files: MusicFiles,
    private val playlists: PlaylistSync,
    private val queue: DownloadQueue,
    private val matching: MatchQueue,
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
        var failedDownloads = 0
        var failedSearches = 0

        while (true) {
            // The user can add a playlist while songs are being downloaded.
            playlists.readWaiting(playlistsTried)

            // Downloads go first, so the music arrives even if the search does not work.
            val song = library.tracks.nextInQueue()
            val unmatched = if (song == null) matching.next() else null

            if (song == null && unmatched == null) {
                val hasReadMore = playlists.readDifficult(playlistsTried)

                // They can have new songs.
                if (hasReadMore) {
                    continue
                }

                break
            }

            if (!isFirst) {
                waitBetweenSongs()
            }

            isFirst = false

            if (unmatched != null) {
                failedSearches = if (matching.match(unmatched)) 0 else failedSearches + 1
            }

            if (song != null) {
                failedDownloads = if (queue.download(song)) 0 else failedDownloads + 1
            }

            // A search does not end the pauses: it can work while downloads are refused.
            if (song != null && failedDownloads == 0) {
                pause.forget()
            }

            if (maxOf(failedDownloads, failedSearches) >= MOST_FAILURES_IN_A_ROW) {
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
