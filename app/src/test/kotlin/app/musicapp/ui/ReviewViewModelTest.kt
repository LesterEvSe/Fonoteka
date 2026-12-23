package app.musicapp.ui

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.musicapp.AppParts
import app.musicapp.download.WorkManagerRule
import app.musicapp.library.SongToReview
import app.musicapp.library.song
import app.musicapp.library.spotifySong
import app.musicapp.library.trackOf
import app.musicapp.match.Match
import app.musicapp.spotify.SpotifyItem
import app.musicapp.spotify.SpotifyType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class ReviewViewModelTest {
    @get:Rule
    val work = WorkManagerRule()

    private val parts by lazy { AppParts(ApplicationProvider.getApplicationContext<Context>()) }
    private val model by lazy { ReviewViewModel(parts.matches, parts.scheduler) }

    /** Two songs that the search was not sure about. */
    @BeforeTest
    fun search() = runBlocking {
        val songs = listOf(spotifySong("first"), spotifySong("second"))
        val item = SpotifyItem(SpotifyType.PLAYLIST, "Evening", coverUrl = null, spotifyId = null, songs)
        parts.spotifyImport.save(listOf(item))

        repeat(2) {
            val waiting = checkNotNull(parts.matches.nextWaiting())
            parts.matches.save(waiting, Match.NotSure(listOf(song("a"), song("b"))))
        }
    }

    @Test
    fun `a choice takes the song off the list, adds it and starts Sync`() {
        model.choose("first", song("b"))
        waitUntil { work.unfinished("sync").isNotEmpty() }

        assertEquals(listOf("second"), toReview().map { it.song.id })

        val track = runBlocking { parts.library.trackOf("b") }
        val found = runBlocking { model.findByTrack(track.id) }
        assertEquals(listOf("first"), found.map { it.song.id })
        assertEquals(listOf("a", "b"), found.single().choices.map { it.videoId })
    }

    @Test
    fun `none of these takes the song off the list without adding anything`() {
        model.reject("first")
        waitUntil { toReview().size == 1 }

        assertEquals("second", toReview().single().song.id)
        assertEquals(false, runBlocking { parts.library.hasSong("a") })
    }

    private fun toReview(): List<SongToReview> = runBlocking { parts.matches.watchReview().first() }
}
