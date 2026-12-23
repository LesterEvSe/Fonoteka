package app.musicapp.download

import android.util.Log
import app.musicapp.library.ImportedSong
import app.musicapp.library.Matches
import app.musicapp.match.SongMatcher
import app.musicapp.source.YouTubeRefusedException
import app.musicapp.spotify.SpotifySong
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.IOException

/** Searches for one Spotify song after another. Every result is saved at once, so nothing is searched twice. */
class MatchQueue(private val matches: Matches, private val matcher: SongMatcher) {
    suspend fun next(): ImportedSong? = matches.nextWaiting()

    /**
     * Returns false if the search did not work for this song, but the next one may.
     *
     * An error that concerns the whole queue is thrown: no connection, refused by YouTube. The song
     * then keeps waiting.
     */
    suspend fun match(song: ImportedSong): Boolean {
        val match = try {
            matcher.match(createQuestion(song))
        } catch (error: Exception) {
            // The errors of a stopped search say nothing about the song.
            currentCoroutineContext().ensureActive()

            if (error is YouTubeRefusedException || error is IOException) {
                throw error
            }

            // Without the message: it could have the title, and the list of songs is personal.
            val causes = generateSequence<Throwable>(error) { it.cause }.map { it.javaClass.simpleName }
            Log.w("Sync", "A search did not work. ${causes.joinToString(" <- ")}")
            matches.setFailed(song)

            return false
        }

        matches.save(song, match)
        return true
    }

    private fun createQuestion(song: ImportedSong) =
        SpotifySong(song.title, song.artist, song.album, song.seconds, song.coverUrl, spotifyId = null)
}
