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
    val importedSongs: List<ImportedSong>,
    val possibleSongs: List<PossibleSong>,
    val importedPlaylistSongs: List<ImportedPlaylistSong>,
) {
    val isEmpty: Boolean
        get() = tracks.isEmpty() && playlists.isEmpty() && importedSongs.isEmpty()
}

@Dao
interface BackupDao {
    @Transaction
    suspend fun readAll() = MusicList(
        tracks = readTracks(),
        links = readLinks(),
        playlists = readPlaylists(),
        playlistTracks = readPlaylistTracks(),
        importedSongs = readImportedSongs(),
        possibleSongs = readPossibleSongs(),
        importedPlaylistSongs = readImportedPlaylistSongs(),
    )

    /** Saved completely or not at all, also when the app is killed in the middle. */
    @Transaction
    suspend fun replaceAll(list: MusicList) {
        deletePlaylistTracks()
        deleteImportedPlaylistSongs()
        deletePossibleSongs()
        deleteImportedSongs()
        deletePlaylists()
        deleteLinks()
        deleteTracks()

        insertTracks(list.tracks)
        insertLinks(list.links)
        insertPlaylists(list.playlists)
        insertPlaylistTracks(list.playlistTracks)
        insertImportedSongs(list.importedSongs)
        insertPossibleSongs(list.possibleSongs)
        insertImportedPlaylistSongs(list.importedPlaylistSongs)
    }

    @Query("SELECT * FROM tracks")
    suspend fun readTracks(): List<Track>

    @Query("SELECT * FROM links")
    suspend fun readLinks(): List<TrackLink>

    @Query("SELECT * FROM playlists")
    suspend fun readPlaylists(): List<Playlist>

    @Query("SELECT * FROM playlist_tracks")
    suspend fun readPlaylistTracks(): List<PlaylistTrack>

    /** The order is the order of the search, see [ImportDao.nextWaiting]. */
    @Query("SELECT * FROM imported_songs ORDER BY rowid")
    suspend fun readImportedSongs(): List<ImportedSong>

    @Query("SELECT * FROM possible_songs")
    suspend fun readPossibleSongs(): List<PossibleSong>

    @Query("SELECT * FROM imported_playlist_songs")
    suspend fun readImportedPlaylistSongs(): List<ImportedPlaylistSong>

    @Query("DELETE FROM playlist_tracks")
    suspend fun deletePlaylistTracks()

    @Query("DELETE FROM imported_playlist_songs")
    suspend fun deleteImportedPlaylistSongs()

    @Query("DELETE FROM possible_songs")
    suspend fun deletePossibleSongs()

    @Query("DELETE FROM imported_songs")
    suspend fun deleteImportedSongs()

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

    @Insert
    suspend fun insertImportedSongs(songs: List<ImportedSong>)

    @Insert
    suspend fun insertPossibleSongs(songs: List<PossibleSong>)

    @Insert
    suspend fun insertImportedPlaylistSongs(rows: List<ImportedPlaylistSong>)
}
