package app.musicapp.library

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TrackDao {
    @Insert
    suspend fun insert(track: Track): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(link: TrackLink)

    @Query("SELECT trackId FROM links WHERE source = :source AND sourceId = :sourceId")
    suspend fun findTrackId(source: Source, sourceId: String): Long?

    @Query("SELECT * FROM tracks WHERE id = :id")
    suspend fun get(id: Long): Track

    /** Songs that failed go to the end, so that one bad song does not hold up the others. */
    @Query(
        """
        SELECT tracks.id AS trackId, tracks.title AS title, links.sourceId AS videoId
        FROM tracks JOIN links ON links.trackId = tracks.id
        WHERE tracks.state = 'QUEUED' AND links.source = 'YOUTUBE'
        ORDER BY tracks.attempts, tracks.id
        LIMIT 1
        """
    )
    suspend fun nextInQueue(): QueuedSong?

    @Query("UPDATE tracks SET state = :state WHERE id = :id")
    suspend fun setState(id: Long, state: TrackState)

    @Query("UPDATE tracks SET state = :state, problem = :problem, attempts = :attempts WHERE id = :id")
    suspend fun setFailure(id: Long, state: TrackState, problem: Problem, attempts: Int)

    /** The song waits again, but the others go first. */
    @Query("UPDATE tracks SET state = 'QUEUED', attempts = attempts + 1 WHERE id = :id")
    suspend fun putAtEnd(id: Long)

    @Query(
        """
        UPDATE tracks SET state = 'READY', audioFile = :audioFile, coverFile = :coverFile,
            problem = NULL, attempts = 0
        WHERE id = :id
        """
    )
    suspend fun setReady(id: Long, audioFile: String, coverFile: String?)

    /** Fills only empty fields. A song without a known title has its video ID there. */
    @Query(
        """
        UPDATE tracks SET
            title = CASE WHEN title = :videoId THEN COALESCE(:title, title) ELSE title END,
            artist = COALESCE(artist, :artist),
            seconds = COALESCE(seconds, :seconds)
        WHERE id = :id
        """
    )
    suspend fun addMissingDetails(id: Long, videoId: String, title: String?, artist: String?, seconds: Int?)

    @Query("UPDATE tracks SET coverFile = :coverFile WHERE id = :id")
    suspend fun setCover(id: Long, coverFile: String?)

    @Query("UPDATE tracks SET state = 'QUEUED', attempts = 0 WHERE state IN (:states)")
    suspend fun putBackInQueue(states: List<TrackState>)

    @Query("UPDATE tracks SET state = 'QUEUED', attempts = 0 WHERE id = :id AND state IN ('FAILED', 'UNAVAILABLE')")
    suspend fun retry(id: Long)

    /** After the app was stopped in the middle of a download. */
    @Query("UPDATE tracks SET state = 'QUEUED' WHERE state = 'DOWNLOADING'")
    suspend fun resetInterrupted()

    @Query(
        """
        SELECT links.sourceId AS videoId, tracks.*
        FROM tracks JOIN links ON links.trackId = tracks.id
        WHERE links.source = 'YOUTUBE'
        """
    )
    suspend fun getAllWithVideo(): List<TrackWithVideo>

    @Query("SELECT state, COUNT(*) AS count FROM tracks GROUP BY state")
    fun watchCounts(): Flow<List<StateCount>>

    @Query("SELECT * FROM tracks WHERE state = 'DOWNLOADING' LIMIT 1")
    fun watchCurrent(): Flow<Track?>

    @Query("SELECT * FROM tracks WHERE state IN ('FAILED', 'UNAVAILABLE') ORDER BY title")
    fun watchFailed(): Flow<List<Track>>
}
