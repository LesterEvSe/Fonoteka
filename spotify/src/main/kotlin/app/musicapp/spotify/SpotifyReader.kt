package app.musicapp.spotify

/** Reads song lists from one kind of [Input], for example a link or a file. */
interface SpotifyReader<in Input> {
    /** Throws [SpotifyException] if there is nothing to return. */
    suspend fun read(input: Input): List<SpotifyItem>
}

enum class SpotifyType { SONG, ALBUM, PLAYLIST }

data class SpotifyItem(
    val type: SpotifyType,
    /** Empty if Spotify gave no name. Two playlists can have the same name. */
    val name: String,
    val coverUrl: String?,
    val spotifyId: String?,
    /** In Spotify's order, with repeated songs. Empty if the reader knows only the name. */
    val songs: List<SpotifySong>,
    /** Entries that are not in [songs]: podcasts, audiobooks and songs without a title. */
    val skipped: Int = 0,
)

/** Fields that the reader does not know are null. */
data class SpotifySong(
    val title: String,
    val artist: String?,
    val album: String?,
    val seconds: Int?,
    val coverUrl: String?,
    val spotifyId: String?,
)
