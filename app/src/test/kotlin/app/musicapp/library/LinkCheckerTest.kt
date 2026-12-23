package app.musicapp.library

import app.musicapp.library.LinkResult.Failed
import app.musicapp.library.LinkResult.Failure
import app.musicapp.library.LinkResult.NotSupported
import app.musicapp.library.LinkResult.PlaylistFound
import app.musicapp.library.LinkResult.SongFound
import app.musicapp.source.FakeReader
import app.musicapp.source.PastedLink
import app.musicapp.source.ReadingException
import app.musicapp.source.YouTubeRefusedException
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.runBlocking
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class LinkCheckerTest {
    private val database = openTestDatabase()
    private val library = Library(database)
    private val reader = FakeReader()
    private val checker = LinkChecker(library, reader, reader, waitBetweenLinks = {})

    @AfterTest
    fun close() = database.close()

    @Test
    fun `20 links together, one repeated and one broken`() = runBlocking {
        reader.playlists[PLAYLIST_ID] = playlistOf("a", "b")
        val songs = (10..26).map { "https://youtu.be/${videoId(it)}" }
        val links = songs + listOf(
            "https://www.youtube.com/playlist?list=$PLAYLIST_ID",
            "https://www.youtube.com/watch?v=${videoId(10)}",
            "https://youtu.be/broken",
        )

        val checked = checker.check(links.joinToString("\n")).last()
        val results = checked.map { it.result }

        assertEquals(20, results.size)
        assertEquals(17, results.count { it is SongFound })
        assertEquals(1, results.count { it is PlaylistFound })
        assertEquals(LinkResult.Repeated, results[18])
        assertEquals(NotSupported(PastedLink.Reason.NOT_A_LINK), results[19])

        checker.add(checked)
        assertEquals(17, library.tracks.getAllWithVideo().size)
        assertEquals(1, library.playlists.getWaiting().size)
    }

    @Test
    fun `links that were added earlier are skipped without asking YouTube`() = runBlocking {
        library.addSong(song(videoId(10)))
        library.addPlaylist(PLAYLIST_ID, "My list")
        val text = "https://youtu.be/${videoId(10)}\nhttps://www.youtube.com/playlist?list=$PLAYLIST_ID"

        val results = checker.check(text).last().map { it.result }

        assertEquals(listOf<LinkResult>(LinkResult.AlreadyAdded, LinkResult.AlreadyAdded), results)
        assertEquals(emptyList(), reader.asked)
    }

    @Test
    fun `one bad link does not stop the others`() = runBlocking {
        reader.errors[videoId(10)] = ReadingException("private", isUnavailable = true)
        reader.errors[videoId(11)] = IOException("no internet")
        val text = (10..12).joinToString("\n") { "https://youtu.be/${videoId(it)}" }

        val results = checker.check(text).last().map { it.result }

        assertEquals(Failed(Failure.UNAVAILABLE), results[0])
        assertEquals(Failed(Failure.NO_CONNECTION), results[1])
        assertTrue(results[2] is SongFound)
    }

    @Test
    fun `after a refusal YouTube is not asked again and every link stays`() = runBlocking {
        reader.errors[videoId(11)] = YouTubeRefusedException("not a bot")
        val text = (10..13).joinToString("\n") { "https://youtu.be/${videoId(it)}" }

        val links = checker.check(text).last()

        assertEquals(listOf(videoId(10), videoId(11)), reader.asked)
        assertTrue(links[0].result is SongFound)
        assertEquals(Failed(Failure.REFUSED), links[1].result)
        assertEquals(listOf<LinkResult>(LinkResult.NotChecked, LinkResult.NotChecked), links.drop(2).map { it.result })
        assertEquals(text, links.joinToString("\n") { it.text })
    }

    @Test
    fun `checking continues with the links that were not checked`() = runBlocking {
        reader.errors[videoId(10)] = YouTubeRefusedException("not a bot")
        val text = (10..12).joinToString("\n") { "https://youtu.be/${videoId(it)}" }
        val refused = checker.check(text).last()
        reader.asked.clear()

        val links = checker.continueChecking(refused).last()

        assertEquals(listOf(videoId(11), videoId(12), videoId(10)), reader.asked)
        assertEquals(Failed(Failure.REFUSED), links[0].result)
        assertTrue(links[1].result is SongFound && links[2].result is SongFound)
    }

    private fun videoId(number: Int) = "video_id_$number"

    private companion object {
        const val PLAYLIST_ID = "PL1234567890abcdef"
    }
}
