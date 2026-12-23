package app.musicapp.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.musicapp.download.SyncScheduler
import app.musicapp.library.CheckedLink
import app.musicapp.library.LinkChecker
import app.musicapp.library.LinkResult
import app.musicapp.library.Settings
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AddState(
    val text: String = "",
    val links: List<CheckedLink> = emptyList(),
    val isChecking: Boolean = false,
    /** How many songs and playlists were just added. */
    val added: Added? = null,
) {
    val newSongs: Int = links.count { it.result is LinkResult.SongFound }
    val newPlaylists: Int = links.count { it.result is LinkResult.PlaylistFound }

    /** Because of the connection or YouTube, not because of the link itself. */
    val notChecked: Int = links.count { it.canBeCheckedAgain }
}

data class Added(val songs: Int, val playlists: Int)

class AddViewModel(
    private val checker: LinkChecker,
    private val scheduler: SyncScheduler,
    private val settings: Settings,
) : ViewModel() {
    private val currentState = MutableStateFlow(AddState(settings.pastedText))
    val state: StateFlow<AddState> = currentState

    private var checking: Job? = null

    private val sharedState = MutableStateFlow(false)

    /** A shared text arrived, and the Add page must be shown. */
    val hasShared: StateFlow<Boolean> = sharedState

    /** The list below the field belongs to the old text, so it disappears. */
    fun changeText(text: String) {
        checking?.cancel()
        settings.pastedText = text
        currentState.value = AddState(text)
    }

    /** Only fills the field. Nothing is checked or downloaded without a tap. */
    fun addShared(text: String) {
        changeText(addSharedText(currentState.value.text, text))
        sharedState.value = true
    }

    fun sharedShown() {
        sharedState.value = false
    }

    fun check() {
        currentState.update { it.copy(links = emptyList(), added = null) }
        show(checker.check(currentState.value.text))
    }

    fun continueChecking() = show(checker.continueChecking(currentState.value.links))

    private fun show(checkedLinks: Flow<List<CheckedLink>>) {
        checking?.cancel()
        currentState.update { it.copy(isChecking = true) }

        checking = viewModelScope.launch {
            checkedLinks.collect { links ->
                currentState.update { it.copy(links = links) }
            }

            currentState.update { it.copy(isChecking = false) }
        }
    }

    /** Links that were not added stay on the screen, so that the user can correct or check them again. */
    fun add() {
        val before = currentState.value
        val notAdded = before.links.filter { it.result.isProblem }
        val textLeft = notAdded.joinToString("\n") { it.text }
        val added = Added(before.newSongs, before.newPlaylists)
        currentState.value = AddState(textLeft, notAdded, added = added)

        viewModelScope.launch {
            checker.add(before.links)
            settings.pastedText = textLeft
            scheduler.start()
        }
    }
}

private val LinkResult.isProblem: Boolean
    get() = this is LinkResult.NotSupported || this is LinkResult.Failed || this == LinkResult.NotChecked
