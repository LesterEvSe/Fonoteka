package app.musicapp.ui

import androidx.work.WorkInfo
import app.musicapp.download.Pause
import app.musicapp.library.PlaylistSummary
import app.musicapp.library.Track
import java.time.Instant

data class SyncState(
    val status: SyncStatus = SyncStatus.Idle,
    val playlists: List<PlaylistSummary> = emptyList(),
    val failedSongs: List<Track> = emptyList(),
    val currentSong: String? = null,
    val readySongs: Int = 0,
    /** In the queue, together with the one that is being downloaded. */
    val songsLeft: Int = 0,
    val wifiOnly: Boolean = true,
    /** Spotify songs that Sync still has to find on YouTube. */
    val songsToSearch: Int = 0,
    /** Spotify songs that the user must decide. */
    val songsToDecide: Int = 0,
    val isLoaded: Boolean = false,
) {
    val isEmpty: Boolean
        get() = playlists.isEmpty() && failedSongs.isEmpty() &&
            readySongs + songsLeft + songsToSearch + songsToDecide == 0
}

sealed interface SyncStatus {
    data object Idle : SyncStatus
    data object Running : SyncStatus
    data object WaitingForNetwork : SyncStatus
    data class Paused(val pause: Pause) : SyncStatus

    /** Android or a lost connection stopped the work for a while. */
    data object ContinuesSoon : SyncStatus
}

internal fun findStatus(
    work: List<WorkInfo.State>,
    pause: Pause?,
    isNetworkAllowed: Boolean,
    now: Instant,
): SyncStatus {
    val isUnfinished = work.any { !it.isFinished }

    return when {
        !isUnfinished -> SyncStatus.Idle
        WorkInfo.State.RUNNING in work -> SyncStatus.Running
        pause != null && pause.until > now -> SyncStatus.Paused(pause)
        !isNetworkAllowed -> SyncStatus.WaitingForNetwork
        else -> SyncStatus.ContinuesSoon
    }
}
