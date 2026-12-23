package app.musicapp.library

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** One song. The names of the enum values below are saved in the database, so do not rename them. */
@Entity(tableName = "tracks")
data class Track(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val artist: String?,
    val album: String?,
    val seconds: Int?,
    /** Names inside the folders of [MusicFiles]. */
    val audioFile: String? = null,
    val coverFile: String? = null,
    val state: TrackState = TrackState.QUEUED,
    /** Why the last try did not work. */
    val problem: Problem? = null,
    /** Failed tries since the song was put into the queue. */
    val attempts: Int = 0,
)

enum class TrackState {
    QUEUED,
    DOWNLOADING,
    READY,

    /** Did not work. The next Sync tries again. */
    FAILED,

    /** Removed or private. Only the user can ask to try again. */
    UNAVAILABLE,
}

enum class Problem {
    NO_CONNECTION,
    NOT_FOUND,
    UNAVAILABLE,
}

/** Which video or song of another service belongs to a track. One link belongs to one track. */
@Entity(
    tableName = "links",
    primaryKeys = ["source", "sourceId"],
    foreignKeys = [ForeignKey(entity = Track::class, parentColumns = ["id"], childColumns = ["trackId"])],
    indices = [Index("trackId")],
)
data class TrackLink(
    val source: Source,
    val sourceId: String,
    val trackId: Long,
    val chosenByUser: Boolean = false,
)

enum class Source {
    YOUTUBE,
    SPOTIFY,
}

@Entity(
    tableName = "playlists",
    indices = [Index("source", "sourceId", unique = true)],
)
data class Playlist(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val source: Source,
    val sourceId: String,
    /** Milliseconds since 1970, or null if it was never read. */
    val lastSync: Long? = null,
    /** Private and removed songs. YouTube does not say which ones. */
    val hiddenSongs: Int = 0,
    /** It must be read again. Saved here, so that Sync continues after a restart. */
    val mustBeRead: Boolean = true,
    val problem: Problem? = null,
)

/** The same song can be in a playlist twice, so a row is found by its position. */
@Entity(
    tableName = "playlist_tracks",
    primaryKeys = ["playlistId", "position"],
    foreignKeys = [
        ForeignKey(entity = Playlist::class, parentColumns = ["id"], childColumns = ["playlistId"]),
        ForeignKey(entity = Track::class, parentColumns = ["id"], childColumns = ["trackId"]),
    ],
    indices = [Index("trackId")],
)
data class PlaylistTrack(
    val playlistId: Long,
    val position: Int,
    val trackId: Long,
)
