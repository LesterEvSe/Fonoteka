package app.musicapp.library

import android.util.Log
import app.musicapp.source.FoundSong
import app.musicapp.source.PastedLine
import app.musicapp.source.PastedLink
import app.musicapp.source.PlaylistName
import app.musicapp.source.PlaylistReader
import app.musicapp.source.ReadingException
import app.musicapp.source.SongReader
import app.musicapp.source.YouTubeRefusedException
import app.musicapp.source.describeError
import app.musicapp.source.readPastedText
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import java.io.IOException

data class CheckedLink(
    val text: String,
    val link: PastedLink,
    val result: LinkResult,
) {
    val canBeCheckedAgain: Boolean
        get() = result == LinkResult.NotChecked ||
            result == LinkResult.Failed(LinkResult.Failure.REFUSED) ||
            result == LinkResult.Failed(LinkResult.Failure.NO_CONNECTION)
}

sealed interface LinkResult {
    data object NotChecked : LinkResult

    data class SongFound(val song: FoundSong) : LinkResult

    data class PlaylistFound(val playlistId: String, val playlist: PlaylistName) : LinkResult

    data object AlreadyAdded : LinkResult

    /** The same song or playlist was pasted twice. */
    data object Repeated : LinkResult

    data class NotSupported(val reason: PastedLink.Reason) : LinkResult

    data class Failed(val failure: Failure) : LinkResult

    enum class Failure { NO_CONNECTION, UNAVAILABLE, NOT_READABLE, REFUSED }
}

/** Finds out what the pasted links are, and adds them to the library. */
class LinkChecker(
    private val library: Library,
    private val songs: SongReader,
    private val playlists: PlaylistReader,
    private val waitBetweenLinks: suspend () -> Unit = { delay(1000) },
) {
    /** Gives the whole list again after every checked link. One bad link does not stop the others. */
    fun check(text: String): Flow<List<CheckedLink>> = flow {
        val links = checkWithoutInternet(readPastedText(text))
        emit(links)
        emitAll(askYouTube(links, links.indices.filter { links[it].canBeCheckedAgain }))
    }

    /**
     * Checks the links that did not work because of the connection or YouTube.
     *
     * Links that were never checked come first. So one link that is always refused does not hold up
     * the others.
     */
    fun continueChecking(links: List<CheckedLink>): Flow<List<CheckedLink>> {
        val waiting = links.indices.filter { links[it].canBeCheckedAgain }
        val (neverChecked, failed) = waiting.partition { links[it].result == LinkResult.NotChecked }

        return askYouTube(links, neverChecked + failed)
    }

    /** Playlists are read completely by the next Sync. */
    suspend fun add(links: List<CheckedLink>) {
        for (link in links) {
            when (val result = link.result) {
                is LinkResult.SongFound -> library.addSong(result.song)
                is LinkResult.PlaylistFound -> library.addPlaylist(result.playlistId, result.playlist.name)
                else -> continue
            }
        }
    }

    private suspend fun checkWithoutInternet(lines: List<PastedLine>): List<CheckedLink> {
        val seen = mutableSetOf<PastedLink>()

        return lines.map { line ->
            val isNew = seen.add(line.link)
            CheckedLink(line.text, line.link, firstResult(line.link, isNew))
        }
    }

    private suspend fun firstResult(link: PastedLink, isNew: Boolean): LinkResult {
        val isKnown = when (link) {
            is PastedLink.NotSupported -> return LinkResult.NotSupported(link.reason)
            is PastedLink.Song -> library.hasSong(link.videoId)
            is PastedLink.Playlist -> library.hasPlaylist(link.playlistId)
        }

        return when {
            isKnown -> LinkResult.AlreadyAdded
            !isNew -> LinkResult.Repeated
            else -> LinkResult.NotChecked
        }
    }

    /** One question at a time. After a refusal the rest stays unchecked, and nothing is lost. */
    private fun askYouTube(links: List<CheckedLink>, order: List<Int>): Flow<List<CheckedLink>> = flow {
        val results = links.toMutableList()

        for ((number, index) in order.withIndex()) {
            if (number > 0) {
                waitBetweenLinks()
            }

            val result = askYouTube(results[index].link)
            results[index] = results[index].copy(result = result)
            emit(results.toList())

            if (result == LinkResult.Failed(LinkResult.Failure.REFUSED)) {
                break
            }
        }
    }

    private suspend fun askYouTube(link: PastedLink): LinkResult = try {
        when (link) {
            is PastedLink.Song -> LinkResult.SongFound(songs.readSong(link.videoId))

            is PastedLink.Playlist -> {
                val playlist = playlists.readPlaylistName(link.playlistId)
                LinkResult.PlaylistFound(link.playlistId, playlist)
            }

            is PastedLink.NotSupported -> LinkResult.NotSupported(link.reason)
        }
    } catch (error: YouTubeRefusedException) {
        fail(LinkResult.Failure.REFUSED, error)
    } catch (error: ReadingException) {
        val failure = if (error.isUnavailable) LinkResult.Failure.UNAVAILABLE else LinkResult.Failure.NOT_READABLE
        fail(failure, error)
    } catch (error: IOException) {
        fail(LinkResult.Failure.NO_CONNECTION, error)
    }

    private fun fail(failure: LinkResult.Failure, error: Exception): LinkResult {
        Log.w("Add", "A link was not checked. ${describeError(error)}")
        return LinkResult.Failed(failure)
    }
}
