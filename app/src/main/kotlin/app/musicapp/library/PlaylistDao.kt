package app.musicapp.library

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PlaylistDao {
    @Insert
    suspend fun insert(playlist: Playlist): Long

    @Update
    suspend fun update(playlist: Playlist)

    @Query("SELECT * FROM playlists WHERE source = :source AND sourceId = :sourceId")
    suspend fun find(source: Source, sourceId: String): Playlist?

    @Query("SELECT * FROM playlists WHERE mustBeRead AND source = 'YOUTUBE' ORDER BY id")
    suspend fun getWaiting(): List<Playlist>

    @Query("UPDATE playlists SET mustBeRead = 1 WHERE source = 'YOUTUBE'")
    suspend fun readAllAgain()

    @Query("UPDATE playlists SET lastSync = :time WHERE id = :id")
    suspend fun setRead(id: Long, time: Long)

    @Query("UPDATE playlists SET problem = :problem, mustBeRead = :mustBeRead WHERE id = :id")
    suspend fun setProblem(id: Long, problem: Problem, mustBeRead: Boolean)

    @Insert
    suspend fun insert(rows: List<PlaylistTrack>)

    @Query("SELECT trackId FROM playlist_tracks WHERE playlistId = :playlistId ORDER BY position")
    suspend fun getTrackIds(playlistId: Long): List<Long>

    /** Clears only the list. The songs and their files stay. */
    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun clearRows(playlistId: Long)

    /** A song that is in the playlist twice is counted once. */
    @Query(
        """
        SELECT playlists.*,
            COUNT(DISTINCT playlist_tracks.trackId) AS songs,
            COUNT(DISTINCT CASE WHEN tracks.state = 'READY' THEN tracks.id END) AS readySongs
        FROM playlists
        LEFT JOIN playlist_tracks ON playlist_tracks.playlistId = playlists.id
        LEFT JOIN tracks ON tracks.id = playlist_tracks.trackId
        GROUP BY playlists.id
        ORDER BY playlists.name
        """
    )
    fun watchAll(): Flow<List<PlaylistSummary>>
}
