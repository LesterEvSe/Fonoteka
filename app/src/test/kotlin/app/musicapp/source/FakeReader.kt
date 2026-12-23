package app.musicapp.source

/** Answers like YouTube, but without internet. */
class FakeReader : SongReader, PlaylistReader {
    val playlists = mutableMapOf<String, FoundPlaylist>()
    val errors = mutableMapOf<String, Exception>()
    val asked = mutableListOf<String>()
    var beforeAnswer: suspend () -> Unit = {}

    override suspend fun readSong(videoId: String): FoundSong {
        answer(videoId)
        return FoundSong(videoId, "Title $videoId", "Artist", album = null, seconds = 100)
    }

    override suspend fun readPlaylistName(playlistId: String): PlaylistName {
        answer(playlistId)
        val playlist = playlists.getValue(playlistId)

        return PlaylistName(playlist.name, playlist.reportedSongs)
    }

    override suspend fun readPlaylist(playlistId: String): FoundPlaylist {
        answer(playlistId)
        return playlists.getValue(playlistId)
    }

    private suspend fun answer(id: String) {
        asked += id
        beforeAnswer()
        errors[id]?.let { throw it }
    }
}
