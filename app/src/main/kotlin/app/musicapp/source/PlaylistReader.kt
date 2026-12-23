package app.musicapp.source

/**
 * Reads which songs a playlist or album has. Audio links are not here: they break more often and
 * come from [AudioSource].
 *
 * Every function can throw [YouTubeRefusedException], [ReadingException] and IOException.
 */
interface PlaylistReader {
    /** Reads only the beginning, to show what was found. */
    suspend fun readPlaylistName(playlistId: String): PlaylistName

    /** Reads all songs, page by page. */
    suspend fun readPlaylist(playlistId: String): FoundPlaylist
}

data class PlaylistName(
    val name: String,
    val songs: Int?,
)

data class FoundPlaylist(
    val name: String,
    val songs: List<FoundSong>,
    /** Private and removed songs. YouTube does not say which ones. */
    val hiddenSongs: Int,
    /** How many songs YouTube says there are, or null if it does not say. */
    val reportedSongs: Int?,
) {
    /** False if some songs got lost on the way. */
    val isComplete: Boolean
        get() = reportedSongs == null || songs.size + hiddenSongs >= reportedSongs
}
