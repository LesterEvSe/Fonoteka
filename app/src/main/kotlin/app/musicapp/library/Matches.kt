package app.musicapp.library

import androidx.room.withTransaction
import app.musicapp.match.Match
import app.musicapp.source.FoundSong
import kotlinx.coroutines.flow.Flow

/** Connects Spotify songs with YouTube songs: what the search decided and what the user chose. */
class Matches(private val database: MusicDatabase, private val library: Library) {
    private val imports = database.imports()

    /** Songs that Sync still has to search for. */
    fun watchWaiting(): Flow<Int> = imports.watchWaiting()

    /** Songs that the user must decide. */
    fun watchReview(): Flow<List<SongToReview>> = imports.watchReview()

    /** The Spotify songs of a track, to correct a wrong match. Usually one, empty for a song from YouTube. */
    suspend fun findByTrack(trackId: Long): List<SongToReview> = imports.findByTrack(trackId)

    /**
     * The user says that this is the right song. It can be one of the choices or any other YouTube
     * song. An earlier match of the song is replaced, but its track and file stay.
     *
     * Start Sync after it, because the song can be new.
     */
    suspend fun choose(songId: String, found: FoundSong) = database.withTransaction {
        val song = imports.find(songId)

        if (song != null) {
            connect(song, found, chosenByUser = true)
        }
    }

    /** The user says "none of these". The song is never asked about again. */
    suspend fun reject(songId: String) = database.withTransaction {
        imports.hideInPlaylists(songId)
        imports.deleteLink(songId)
        imports.setState(songId, MatchState.REJECTED)
    }

    suspend fun nextWaiting(): ImportedSong? = imports.nextWaiting()

    /** Saves what the search decided, but never over a decision that is already there. */
    suspend fun save(song: ImportedSong, match: Match) = saveIfWaiting(song) {
        val found = when (match) {
            is Match.Sure -> listOf(match.song) + match.others
            is Match.NotSure -> match.songs
            Match.NothingFound -> emptyList()
        }
        val possible = found.mapIndexed { position, item ->
            PossibleSong(song.id, position, item.videoId, item.title, item.artist, item.seconds)
        }

        imports.insertPossible(possible)

        if (match is Match.Sure) {
            connect(song, match.song, chosenByUser = false)
        } else {
            imports.setState(song.id, MatchState.NEEDS_REVIEW)
        }
    }

    suspend fun setFailed(song: ImportedSong) = saveIfWaiting(song) { imports.setState(song.id, MatchState.FAILED) }

    private suspend fun saveIfWaiting(song: ImportedSong, change: suspend () -> Unit) = database.withTransaction {
        if (imports.find(song.id)?.state == MatchState.WAITING) {
            change()
        }
    }

    /** A YouTube song that is already in the library is used again. */
    private suspend fun connect(song: ImportedSong, found: FoundSong, chosenByUser: Boolean) {
        val trackId = library.addSong(found.copy(album = found.album ?: song.album))

        imports.saveLink(TrackLink(Source.SPOTIFY, song.id, trackId, chosenByUser))
        imports.setState(song.id, MatchState.MATCHED)
        imports.showInPlaylists(song.id, trackId)
    }
}
