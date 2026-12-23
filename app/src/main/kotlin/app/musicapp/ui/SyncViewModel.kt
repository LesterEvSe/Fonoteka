package app.musicapp.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.musicapp.download.DailySync
import app.musicapp.download.NetworkRule
import app.musicapp.download.SyncPause
import app.musicapp.download.SyncScheduler
import app.musicapp.library.Library
import app.musicapp.library.Matches
import app.musicapp.library.MusicFiles
import app.musicapp.library.PlaylistSummary
import app.musicapp.library.Settings
import app.musicapp.library.Space
import app.musicapp.library.StateCount
import app.musicapp.library.Track
import app.musicapp.library.TrackState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant

class SyncViewModel(
    private val library: Library,
    private val files: MusicFiles,
    private val scheduler: SyncScheduler,
    private val dailySync: DailySync,
    private val pause: SyncPause,
    private val network: NetworkRule,
    private val settings: Settings,
    private val matches: Matches,
) : ViewModel() {
    val state: StateFlow<SyncState> = createState()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SyncState())

    val isDailyOn: StateFlow<Boolean> = dailySync.watchIsOn()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    /** Measured again when a song is added. */
    val space: StateFlow<Space?> = library.tracks.watchCounts()
        .map { files.measureSpace() }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /** Reads all playlists again and gives failed songs a new chance. Also ends a pause. */
    fun sync() {
        viewModelScope.launch {
            library.checkEverythingAgain()
            pause.skip()
            scheduler.start()
        }
    }

    fun stop() = scheduler.stop()

    fun retry(track: Track) {
        viewModelScope.launch {
            library.tracks.retry(track.id)
            scheduler.start()
        }
    }

    fun changeWifiOnly(value: Boolean) {
        viewModelScope.launch { scheduler.changeWifiOnly(value) }
    }

    fun changeDaily(isOn: Boolean) = dailySync.change(isOn)

    private fun createState(): Flow<SyncState> = combine(
        watchStatus(),
        watchSongs(),
        library.playlists.watchAll(),
        settings.wifiOnly,
        watchSpotify(),
        ::fillState,
    )

    private fun watchStatus(): Flow<SyncStatus> =
        combine(scheduler.watch(), pause.current, network.watchAllowed()) { work, currentPause, isAllowed ->
            findStatus(work.map { it.state }, currentPause, isAllowed, Instant.now())
        }

    private fun watchSongs(): Flow<Songs> =
        combine(library.tracks.watchCounts(), library.tracks.watchCurrent(), library.tracks.watchFailed(), ::Songs)

    private fun watchSpotify(): Flow<SpotifyCounts> {
        val toDecide = matches.watchReview().map { it.size }

        return combine(matches.watchWaiting(), toDecide, ::SpotifyCounts)
    }

    private fun fillState(
        status: SyncStatus,
        songs: Songs,
        playlists: List<PlaylistSummary>,
        wifiOnly: Boolean,
        spotify: SpotifyCounts,
    ) = SyncState(
        status = status,
        playlists = playlists,
        failedSongs = songs.failed,
        currentSong = songs.current?.title,
        readySongs = songs.count(TrackState.READY),
        songsLeft = songs.count(TrackState.QUEUED) + songs.count(TrackState.DOWNLOADING),
        wifiOnly = wifiOnly,
        songsToSearch = spotify.toSearch,
        songsToDecide = spotify.toDecide,
        isLoaded = true,
    )

    private class SpotifyCounts(val toSearch: Int, val toDecide: Int)

    private class Songs(
        private val counts: List<StateCount>,
        val current: Track?,
        val failed: List<Track>,
    ) {
        fun count(state: TrackState): Int = counts.firstOrNull { it.state == state }?.count ?: 0
    }
}
