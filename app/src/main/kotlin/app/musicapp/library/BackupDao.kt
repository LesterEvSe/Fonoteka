package app.musicapp.library

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction

/** Everything in the database. When you add a table, add it here too, or backups will miss it. */
data class MusicList(
    val tracks: List<Track>,
    val links: List<TrackLink>,
    val playlists: List<Playlist>,
    val playlistTracks: List<PlaylistTrack>,
) {
    val isEmpty: Boolean
        get() = tracks.isEmpty() && playlists.isEmpty()
}

@Dao
interface BackupDao {
    @Transaction
    suspend fun readAll() = MusicList(readTracks(), readLinks(), readPlaylists(), readPlaylistTracks())

    /** Saved completely or not at all, also when the app is killed in the middle. */
    @Transaction
    suspend fun replaceAll(list: MusicList) {
        deletePlaylistTracks()
        deletePlaylists()
        deleteLinks()
        deleteTracks()

        insertTracks(list.tracks)
        insertLinks(list.links)
        insertPlaylists(list.playlists)
        insertPlaylistTracks(list.playlistTracks)
    }

    @Query("SELECT * FROM tracks")
    suspend fun readTracks(): List<Track>

    @Query("SELECT * FROM links")
    suspend fun readLinks(): List<TrackLink>

    @Query("SELECT * FROM playlists")
    suspend fun readPlaylists(): List<Playlist>

    @Query("SELECT * FROM playlist_tracks")
    suspend fun readPlaylistTracks(): List<PlaylistTrack>

    @Query("DELETE FROM playlist_tracks")
    suspend fun deletePlaylistTracks()

    @Query("DELETE FROM playlists")
    suspend fun deletePlaylists()

    @Query("DELETE FROM links")
    suspend fun deleteLinks()

    @Query("DELETE FROM tracks")
    suspend fun deleteTracks()

    @Insert
    suspend fun insertTracks(tracks: List<Track>)

    @Insert
    suspend fun insertLinks(links: List<TrackLink>)

    @Insert
    suspend fun insertPlaylists(playlists: List<Playlist>)

    @Insert
    suspend fun insertPlaylistTracks(rows: List<PlaylistTrack>)
}
