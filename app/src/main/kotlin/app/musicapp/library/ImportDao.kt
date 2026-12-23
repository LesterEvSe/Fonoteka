package app.musicapp.library

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface ImportDao {
    /** Known songs do not change. For them the result has -1. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertNewSongs(songs: List<ImportedSong>): List<Long>

    @Query("SELECT * FROM imported_songs WHERE id = :id")
    suspend fun find(id: String): ImportedSong?

    /** In the order of the import. */
    @Query("SELECT * FROM imported_songs WHERE state = 'WAITING' ORDER BY rowid LIMIT 1")
    suspend fun nextWaiting(): ImportedSong?

    @Query("SELECT COUNT(*) FROM imported_songs WHERE state = 'WAITING'")
    fun watchWaiting(): Flow<Int>

    @Query("UPDATE imported_songs SET state = :state WHERE id = :id")
    suspend fun setState(id: String, state: MatchState)

    @Query("UPDATE imported_songs SET state = 'WAITING' WHERE state = 'FAILED'")
    suspend fun tryFailedAgain()

    @Insert
    suspend fun insertPossible(songs: List<PossibleSong>)

    @Transaction
    @Query("SELECT * FROM imported_songs WHERE state = 'NEEDS_REVIEW' ORDER BY rowid")
    fun watchReview(): Flow<List<SongToReview>>

    @Transaction
    @Query(
        """
        SELECT imported_songs.*
        FROM imported_songs JOIN links ON links.source = 'SPOTIFY' AND links.sourceId = imported_songs.id
        WHERE links.trackId = :trackId
        """
    )
    suspend fun findByTrack(trackId: Long): List<SongToReview>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveLink(link: TrackLink)

    @Query("DELETE FROM links WHERE source = 'SPOTIFY' AND sourceId = :songId")
    suspend fun deleteLink(songId: String)

    @Query("SELECT * FROM playlists WHERE source = 'SPOTIFY' AND name = :name ORDER BY id")
    suspend fun findPlaylists(name: String): List<Playlist>

    @Query("SELECT songId FROM imported_playlist_songs WHERE playlistId = :playlistId ORDER BY position")
    suspend fun getSongIds(playlistId: Long): List<String>

    @Query("DELETE FROM imported_playlist_songs WHERE playlistId = :playlistId")
    suspend fun clearRows(playlistId: Long)

    @Insert
    suspend fun insertRows(rows: List<ImportedPlaylistSong>)

    /** Shows the songs of a playlist that are matched already. */
    @Query(
        """
        INSERT INTO playlist_tracks (playlistId, position, trackId)
        SELECT imported_playlist_songs.playlistId, imported_playlist_songs.position, links.trackId
        FROM imported_playlist_songs
        JOIN links ON links.source = 'SPOTIFY' AND links.sourceId = imported_playlist_songs.songId
        WHERE imported_playlist_songs.playlistId = :playlistId
        """
    )
    suspend fun showMatched(playlistId: Long)

    /** Shows a song in all its playlists, instead of an earlier match. */
    @Query(
        """
        INSERT OR REPLACE INTO playlist_tracks (playlistId, position, trackId)
        SELECT playlistId, position, :trackId FROM imported_playlist_songs WHERE songId = :songId
        """
    )
    suspend fun showInPlaylists(songId: String, trackId: Long)

    /** Only the list changes. The track and its file stay. */
    @Query(
        """
        DELETE FROM playlist_tracks WHERE EXISTS (
            SELECT 1 FROM imported_playlist_songs AS imported
            WHERE imported.songId = :songId
                AND imported.playlistId = playlist_tracks.playlistId
                AND imported.position = playlist_tracks.position
        )
        """
    )
    suspend fun hideInPlaylists(songId: String)
}
