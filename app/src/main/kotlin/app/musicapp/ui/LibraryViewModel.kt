package app.musicapp.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.musicapp.library.Library
import app.musicapp.library.MusicFiles
import app.musicapp.library.PlaylistSummary
import app.musicapp.library.Track
import app.musicapp.player.PlayerConnection
import app.musicapp.player.toMediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.io.File

data class LibraryState(
    val isLoaded: Boolean = false,
    val showsPlaylists: Boolean = false,
    val playlists: List<PlaylistSummary> = emptyList(),
    /** The playlist whose songs are shown, or null. */
    val openPlaylist: PlaylistSummary? = null,
    /** All songs or the songs of the open playlist, before the search. */
    val allSongs: List<Track> = emptyList(),
    /** What is on the screen. */
    val songs: List<Track> = emptyList(),
)

/** What the user chose to see. */
private data class View(
    val showsPlaylists: Boolean = false,
    val playlistId: Long? = null,
    val query: String = "",
)

@OptIn(ExperimentalCoroutinesApi::class)
class LibraryViewModel(
    library: Library,
    private val files: MusicFiles,
    val player: PlayerConnection,
) : ViewModel() {
    private val view = MutableStateFlow(View())

    /** The text of the search field. Compose needs it at once, or the cursor jumps. */
    var query by mutableStateOf("")
        private set

    private val songs = view
        .map { it.playlistId }
        .distinctUntilChanged()
        .flatMapLatest { playlistId ->
            if (playlistId == null) {
                library.songList.watchReady().map(::sortByTitle)
            } else {
                library.songList.watchPlaylist(playlistId)
            }
        }

    val state: StateFlow<LibraryState> = combine(view, songs, library.playlists.watchAll()) { view, songs, playlists ->
        LibraryState(
            isLoaded = true,
            showsPlaylists = view.showsPlaylists,
            playlists = playlists,
            openPlaylist = playlists.firstOrNull { it.playlist.id == view.playlistId },
            allSongs = songs,
            songs = searchSongs(songs, view.query),
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LibraryState())

    fun search(text: String) {
        query = text
        view.value = view.value.copy(query = text)
    }

    fun showSongs() = show(View())

    fun showPlaylists() = show(View(showsPlaylists = true))

    fun open(playlist: PlaylistSummary) =
        show(View(showsPlaylists = true, playlistId = playlist.playlist.id))

    /** Another list starts without a search. */
    private fun show(newView: View) {
        query = ""
        view.value = newView
    }

    /** Plays the list that is on the screen, from the tapped song. */
    fun play(index: Int) {
        val queue = state.value.songs.map { toMediaItem(it, files) }
        player.play(queue, index)
    }

    fun coverOf(song: Track): File? = song.coverFile?.let { File(files.coverFolder, it) }

    override fun onCleared() = player.release()
}
