package app.musicapp.library

import androidx.room.Dao
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** Reads the songs that can be played. It changes nothing. */
@Dao
interface SongListDao {
    @Query("SELECT * FROM tracks WHERE state = 'READY'")
    fun watchReady(): Flow<List<Track>>

    @Query(
        """
        SELECT tracks.*
        FROM playlist_tracks JOIN tracks ON tracks.id = playlist_tracks.trackId
        WHERE playlist_tracks.playlistId = :playlistId AND tracks.state = 'READY'
        ORDER BY playlist_tracks.position
        """
    )
    fun watchPlaylist(playlistId: Long): Flow<List<Track>>
}
