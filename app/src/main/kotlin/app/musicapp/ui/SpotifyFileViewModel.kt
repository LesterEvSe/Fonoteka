package app.musicapp.ui

import android.content.ContentResolver
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.musicapp.download.SyncScheduler
import app.musicapp.library.SpotifyImport
import app.musicapp.spotify.SpotifyException
import app.musicapp.spotify.SpotifyItem
import app.musicapp.spotify.SpotifyProblem
import app.musicapp.spotify.SpotifyReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.InputStream

data class SpotifyFileState(
    val isReading: Boolean = false,
    val result: FileResult? = null,
)

sealed interface FileResult {
    data class Imported(val newPlaylists: Int, val newSongs: Int, val skipped: Int) : FileResult

    data class Failed(val problem: SpotifyProblem) : FileResult

    /** The file could not be opened or the songs could not be saved. */
    data object NotImported : FileResult
}

/** Reads the data file from Spotify. It goes on while the screen is closed or rotated. */
class SpotifyFileViewModel(
    private val reader: SpotifyReader<InputStream>,
    private val spotifyImport: SpotifyImport,
    private val scheduler: SyncScheduler,
    private val resolver: ContentResolver,
) : ViewModel() {
    private val currentState = MutableStateFlow(SpotifyFileState())
    val state: StateFlow<SpotifyFileState> = currentState

    fun open(file: Uri) {
        currentState.value = SpotifyFileState(isReading = true)

        viewModelScope.launch {
            currentState.value = SpotifyFileState(result = import(file))
        }
    }

    private suspend fun import(file: Uri): FileResult = try {
        val items = read(file)
        val saved = spotifyImport.save(items)
        scheduler.start()

        val skipped = items.sumOf { it.skipped }
        FileResult.Imported(saved.newPlaylists, saved.newSongs, skipped)
    } catch (error: SpotifyException) {
        FileResult.Failed(error.problem)
    } catch (error: Exception) {
        // The file belongs to another app, for example Google Drive, so any error is possible.
        currentCoroutineContext().ensureActive()
        Log.w("Spotify", "The file was not imported: ${error.javaClass.name}")
        FileResult.NotImported
    }

    private suspend fun read(file: Uri): List<SpotifyItem> = withContext(Dispatchers.IO) {
        val input = checkNotNull(resolver.openInputStream(file))
        input.use { reader.read(it) }
    }
}
