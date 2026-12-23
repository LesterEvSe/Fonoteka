package app.musicapp.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.musicapp.download.SyncScheduler
import app.musicapp.library.Matches
import app.musicapp.library.SongToReview
import app.musicapp.source.FoundSong
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The user says which YouTube song belongs to a Spotify song. */
class ReviewViewModel(
    private val matches: Matches,
    private val scheduler: SyncScheduler,
) : ViewModel() {
    /** Null while loading. */
    val songs: StateFlow<List<SongToReview>?> = matches.watchReview()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val changeCount = MutableStateFlow(0)

    /** Goes up after every decision, so that the screens can ask [findByTrack] again. */
    val changes: StateFlow<Int> = changeCount

    /** Empty for a song that did not come from Spotify. */
    suspend fun findByTrack(trackId: Long): List<SongToReview> = matches.findByTrack(trackId)

    fun choose(songId: String, found: FoundSong) {
        viewModelScope.launch {
            matches.choose(songId, found)
            changeCount.value++
            scheduler.start()
        }
    }

    fun reject(songId: String) {
        viewModelScope.launch {
            matches.reject(songId)
            changeCount.value++
        }
    }
}
