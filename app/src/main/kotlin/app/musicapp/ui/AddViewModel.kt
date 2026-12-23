package app.musicapp.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.musicapp.download.SyncScheduler
import app.musicapp.library.CheckedLink
import app.musicapp.library.LinkChecker
import app.musicapp.library.LinkResult
import app.musicapp.library.Settings
import app.musicapp.library.SpotifyImport
import app.musicapp.source.PastedLink
import app.musicapp.spotify.SpotifyException
import app.musicapp.spotify.SpotifyItem
import app.musicapp.spotify.SpotifyProblem
import app.musicapp.spotify.SpotifyReader
import app.musicapp.spotify.SpotifyType
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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
    /** Spotify links are checked separately. The key is the link as it was pasted. */
    val spotify: Map<String, SpotifyCheck> = emptyMap(),
) {
    val youTubeSongs: Int = links.count { it.result is LinkResult.SongFound }
    val spotifySongs: List<SpotifyItem> = spotify.values
        .filterIsInstance<SpotifyCheck.Found>()
        .map { it.item }
        .distinctBy { it.spotifyId }

    val newSongs: Int = youTubeSongs + spotifySongs.size
    val newPlaylists: Int = links.count { it.result is LinkResult.PlaylistFound }

    /** Links that Find can ask about again. */
    val notChecked: Int = links.count(::canBeCheckedAgain)

    /** For the progress while checking. */
    val checked: Int = links.count(::isChecked)

    fun canBeCheckedAgain(link: CheckedLink): Boolean {
        if (!link.isSpotify) {
            return link.canBeCheckedAgain
        }

        return spotify[link.text]?.canBeCheckedAgain ?: true
    }

    private fun isChecked(link: CheckedLink): Boolean =
        if (link.isSpotify) link.text in spotify else link.result != LinkResult.NotChecked

    /** Links that stay in the field after Add. */
    fun isNotAdded(link: CheckedLink): Boolean =
        if (link.isSpotify) spotify[link.text] !is SpotifyCheck.Found else link.result.isProblem
}

data class Added(val songs: Int, val playlists: Int)

class AddViewModel(
    private val checker: LinkChecker,
    private val scheduler: SyncScheduler,
    private val settings: Settings,
    private val spotifyLinks: SpotifyReader<String>,
    private val spotifyImport: SpotifyImport,
    private val waitBetweenSpotifyLinks: suspend () -> Unit = { delay(1000) },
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
        currentState.update { it.copy(links = emptyList(), added = null, spotify = emptyMap()) }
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

            checkSpotifyLinks()
            currentState.update { it.copy(isChecking = false) }
        }
    }

    /** One link at a time. After a refusal the rest stays unchecked. */
    private suspend fun checkSpotifyLinks() {
        val state = currentState.value
        val waiting = state.links
            .filter { it.isSpotify && state.canBeCheckedAgain(it) }
            .map { it.text }
            .distinct()
            // Links that were never checked come first.
            .sortedBy { it in state.spotify }

        for ((number, link) in waiting.withIndex()) {
            if (number > 0) {
                waitBetweenSpotifyLinks()
            }

            val check = checkSpotifyLink(link)
            currentState.update { it.copy(spotify = it.spotify + (link to check)) }

            if (check == SpotifyCheck.Failed(SpotifyProblem.REFUSED)) {
                break
            }
        }
    }

    /** Only single songs. Albums and playlists come from the data file. */
    private suspend fun checkSpotifyLink(link: String): SpotifyCheck = try {
        val item = spotifyLinks.read(link).first()

        if (item.type == SpotifyType.SONG) {
            SpotifyCheck.Found(item)
        } else {
            SpotifyCheck.Failed(SpotifyProblem.LINK_NOT_SUPPORTED)
        }
    } catch (error: SpotifyException) {
        SpotifyCheck.Failed(error.problem)
    }

    /** Links that were not added stay on the screen, so that the user can correct or check them again. */
    fun add() {
        val before = currentState.value
        val notAdded = before.links.filter(before::isNotAdded)
        val textLeft = notAdded.joinToString("\n") { it.text }
        val spotifyLeft = before.spotify.filterValues { it !is SpotifyCheck.Found }
        currentState.value = AddState(textLeft, notAdded, spotify = spotifyLeft)

        viewModelScope.launch {
            checker.add(before.links)
            val imported = spotifyImport.save(before.spotifySongs)
            settings.pastedText = textLeft

            // A Spotify song that was added earlier is not counted again.
            val added = Added(before.youTubeSongs + imported.newSongs, before.newPlaylists)
            currentState.update { it.copy(added = added) }
            scheduler.start()
        }
    }
}

private val CheckedLink.isSpotify: Boolean
    get() = link == PastedLink.NotSupported(PastedLink.Reason.SPOTIFY)

private val LinkResult.isProblem: Boolean
    get() = this is LinkResult.NotSupported || this is LinkResult.Failed || this == LinkResult.NotChecked
