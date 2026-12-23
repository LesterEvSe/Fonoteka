package app.musicapp.download

import android.util.Log
import app.musicapp.library.Library
import app.musicapp.library.Playlist
import app.musicapp.library.Problem
import app.musicapp.source.FoundPlaylist
import app.musicapp.source.PlaylistReader
import app.musicapp.source.ReadingException
import app.musicapp.source.YouTubeRefusedException
import app.musicapp.source.describeError
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.IOException
import java.time.Clock

/** Reads playlists and puts their new songs into the queue. */
class PlaylistSync(
    private val library: Library,
    private val reader: PlaylistReader,
    private val clock: Clock = Clock.systemUTC(),
) {
    /**
     * Reads the playlists that wait for it, except the ones in [alreadyTried] and [readDifficult].
     *
     * A playlist that cannot be read keeps its old list of songs.
     */
    suspend fun readWaiting(alreadyTried: MutableSet<Long>) {
        val waiting = library.playlists.getWaiting().filterNot(::isDifficult)
        readNew(waiting, alreadyTried)
    }

    /**
     * Reads the playlists that did not work last time. They go last, because YouTube can refuse one
     * playlist every time. Returns false if there was nothing to read.
     */
    suspend fun readDifficult(alreadyTried: MutableSet<Long>): Boolean {
        val waiting = library.playlists.getWaiting().filter(::isDifficult)
        return readNew(waiting, alreadyTried)
    }

    private fun isDifficult(playlist: Playlist): Boolean = playlist.problem == Problem.NOT_FOUND

    private suspend fun readNew(waiting: List<Playlist>, alreadyTried: MutableSet<Long>): Boolean {
        val new = waiting.filter { it.id !in alreadyTried }

        for (playlist in new) {
            alreadyTried += playlist.id
            read(playlist)
        }

        return new.isNotEmpty()
    }

    private suspend fun read(playlist: Playlist) {
        try {
            val found = reader.readPlaylist(playlist.sourceId)
            save(playlist, found)
        } catch (error: Exception) {
            // The errors of a stopped reading say nothing about the playlist.
            currentCoroutineContext().ensureActive()
            handleFailure(playlist, error)
        }
    }

    private suspend fun handleFailure(playlist: Playlist, error: Exception) {
        when (error) {
            is YouTubeRefusedException -> {
                library.playlists.setProblem(playlist.id, Problem.NOT_FOUND, mustBeRead = true)
                throw error
            }

            is ReadingException -> {
                Log.w("Sync", "Did not read a playlist. ${describeError(error)}")
                val problem = if (error.isUnavailable) Problem.UNAVAILABLE else Problem.NOT_FOUND
                library.playlists.setProblem(playlist.id, problem, mustBeRead = false)
            }

            is IOException -> library.playlists.setProblem(playlist.id, Problem.NO_CONNECTION, mustBeRead = true)
            else -> throw error
        }
    }

    /** An empty answer is trusted only if YouTube also says that the playlist has no songs. */
    private suspend fun save(playlist: Playlist, found: FoundPlaylist) {
        if (found.songs.isEmpty() && found.reportedSongs != 0) {
            library.playlists.setProblem(playlist.id, Problem.NOT_FOUND, mustBeRead = false)
            return
        }

        library.savePlaylist(playlist, found, clock.millis())
    }
}
