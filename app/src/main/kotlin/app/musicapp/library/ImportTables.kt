package app.musicapp.library

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import app.musicapp.source.FoundSong

/** A song from Spotify. It has a [Track] only after the match, and a [TrackLink] connects them. */
@Entity(tableName = "imported_songs")
data class ImportedSong(
    /** The same as in its link. The same song in two playlists has one ID. */
    @PrimaryKey val id: String,
    val title: String,
    val artist: String?,
    val album: String?,
    val seconds: Int?,
    val coverUrl: String?,
    val state: MatchState = MatchState.WAITING,
)

/** The names are saved in the database, so do not rename them. */
enum class MatchState {
    /** Sync will search for it. */
    WAITING,
    MATCHED,

    /** The user must decide. If there are no possible songs, nothing was found. */
    NEEDS_REVIEW,

    /** The search did not work. The next Sync tries again. */
    FAILED,

    /** The user said that no song is the right one. */
    REJECTED,
}

/** A search result, saved so that the user can choose without another search. */
@Entity(
    tableName = "possible_songs",
    primaryKeys = ["songId", "position"],
    foreignKeys = [ForeignKey(entity = ImportedSong::class, parentColumns = ["id"], childColumns = ["songId"])],
)
data class PossibleSong(
    val songId: String,
    /** The best one is first. */
    val position: Int,
    val videoId: String,
    val title: String,
    val artist: String?,
    val seconds: Int?,
)

/**
 * The whole playlist as it is in Spotify. A matched song gets the same position in [PlaylistTrack],
 * so the order stays right while other songs are still waiting.
 */
@Entity(
    tableName = "imported_playlist_songs",
    primaryKeys = ["playlistId", "position"],
    foreignKeys = [
        ForeignKey(entity = Playlist::class, parentColumns = ["id"], childColumns = ["playlistId"]),
        ForeignKey(entity = ImportedSong::class, parentColumns = ["id"], childColumns = ["songId"]),
    ],
    indices = [Index("songId")],
)
data class ImportedPlaylistSong(
    val playlistId: Long,
    val position: Int,
    val songId: String,
)

/** What the review screen shows for one song. */
data class SongToReview(
    @Embedded val song: ImportedSong,
    @Relation(parentColumn = "id", entityColumn = "songId") val possible: List<PossibleSong>,
) {
    /** The best one is first. */
    val choices: List<FoundSong>
        get() = possible
            .sortedBy { it.position }
            .map { FoundSong(it.videoId, it.title, it.artist, album = null, it.seconds) }
}
