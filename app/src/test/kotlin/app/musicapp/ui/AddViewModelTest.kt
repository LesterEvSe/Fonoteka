package app.musicapp.ui

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.musicapp.AppParts
import app.musicapp.download.WorkManagerRule
import app.musicapp.library.LinkChecker
import app.musicapp.source.FakeReader
import app.musicapp.spotify.SpotifyException
import app.musicapp.spotify.SpotifyItem
import app.musicapp.spotify.SpotifyProblem
import app.musicapp.spotify.SpotifyReader
import app.musicapp.spotify.SpotifySong
import app.musicapp.spotify.SpotifyType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.Test
import kotlin.test.assertEquals

private const val YOUTUBE = "https://youtu.be/aaaaaaaaaaa"
private const val SONG = "https://open.spotify.com/track/one"
private const val OTHER_SONG = "https://open.spotify.com/track/two"
private const val ALBUM = "https://open.spotify.com/album/three"
private const val SHORT = "https://spotify.link/four"

/** Answers like Spotify, but without internet. */
private class FakeSpotify : SpotifyReader<String> {
    val problems = mutableMapOf(SHORT to SpotifyProblem.SHORT_LINK)
    val asked = mutableListOf<String>()

    override suspend fun read(input: String): List<SpotifyItem> {
        asked += input
        problems[input]?.let { throw SpotifyException(it) }

        val id = input.substringAfterLast('/')
        val type = if ("/album/" in input) SpotifyType.ALBUM else SpotifyType.SONG
        val song = SpotifySong("Title $id", artist = null, album = null, seconds = null, coverUrl = null, id)
        val songs = if (type == SpotifyType.SONG) listOf(song) else emptyList()

        return listOf(SpotifyItem(type, "Title $id", coverUrl = null, id, songs))
    }
}

@RunWith(RobolectricTestRunner::class)
class AddViewModelTest {
    @get:Rule
    val work = WorkManagerRule()

    private val parts by lazy { AppParts(ApplicationProvider.getApplicationContext<Context>()) }
    private val youTube = FakeReader()
    private val spotify = FakeSpotify()

    private val model by lazy {
        val checker = LinkChecker(parts.library, youTube, youTube, waitBetweenLinks = {})

        AddViewModel(
            checker,
            parts.scheduler,
            parts.settings,
            spotify,
            parts.spotifyImport,
            waitBetweenSpotifyLinks = {},
        )
    }

    @Test
    fun `YouTube and Spotify links work together, and only songs are added`() {
        check(YOUTUBE, SONG, ALBUM, SHORT)

        val state = model.state.value
        assertEquals(2, state.newSongs)
        assertEquals(4, state.checked)
        assertEquals(SpotifyCheck.Failed(SpotifyProblem.LINK_NOT_SUPPORTED), state.spotify[ALBUM])
        assertEquals(SpotifyCheck.Failed(SpotifyProblem.SHORT_LINK), state.spotify[SHORT])

        add()

        assertEquals(Added(songs = 2, playlists = 0), model.state.value.added)
        assertEquals("$ALBUM\n$SHORT", model.state.value.text)
        assertEquals(1, runBlocking { parts.matches.watchWaiting().first() })
        assertEquals(1, work.unfinished("sync").size)
    }

    @Test
    fun `a Spotify song that was added earlier is not counted again`() {
        check(SONG)
        add()

        check(SONG)
        add()

        assertEquals(Added(songs = 0, playlists = 0), model.state.value.added)
    }

    @Test
    fun `after a refusal Spotify is not asked again, and the rest can be checked later`() {
        spotify.problems[SONG] = SpotifyProblem.REFUSED

        check(SONG, OTHER_SONG)

        assertEquals(listOf(SONG), spotify.asked)
        assertEquals(2, model.state.value.notChecked)

        spotify.problems.remove(SONG)
        model.continueChecking()
        waitUntil { !model.state.value.isChecking }

        assertEquals(listOf(SONG, OTHER_SONG, SONG), spotify.asked)
        assertEquals(2, model.state.value.newSongs)
        assertEquals(0, model.state.value.notChecked)
    }

    private fun check(vararg links: String) {
        model.changeText(links.joinToString("\n"))
        model.check()
        waitUntil { !model.state.value.isChecking }
    }

    private fun add() {
        model.add()
        waitUntil { model.state.value.added != null }
    }
}
