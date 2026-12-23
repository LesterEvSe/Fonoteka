package app.musicapp.library

import androidx.room.Embedded

data class QueuedSong(
    val trackId: Long,
    val title: String,
    val videoId: String,
)

data class TrackWithVideo(
    val videoId: String,
    @Embedded val track: Track,
)

data class StateCount(
    val state: TrackState,
    val count: Int,
)

data class PlaylistSummary(
    @Embedded val playlist: Playlist,
    val songs: Int,
    val readySongs: Int,
)
