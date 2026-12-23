package app.musicapp.source

import kotlinx.coroutines.runBlocking
import org.schabi.newpipe.extractor.ListExtractor.InfoItemsPage
import org.schabi.newpipe.extractor.Page
import org.schabi.newpipe.extractor.exceptions.ParsingException
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import org.schabi.newpipe.extractor.stream.StreamType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlaylistPagesTest {
    @Test
    fun `reads all pages in order, also when their sizes differ`() = runBlocking {
        val pages = mapOf(
            "2" to page(listOf("CCCCCCCCCCC"), next = "3"),
            "3" to page(listOf("DDDDDDDDDDD")),
        )
        val first = page(listOf("AAAAAAAAAAA", "BBBBBBBBBBB"), next = "2")

        val all = readAllPages(first) { pages.getValue(it.url) }
        val found = collectSongs("PL1", "My list", 4, all)

        assertEquals("ABCD", found.songs.joinToString("") { it.videoId.take(1) })
        assertTrue(found.isComplete)
    }

    @Test
    fun `private songs come as errors and are counted`() {
        val found = collectSongs("PL1", "My list", 3, listOf(page(listOf("AAAAAAAAAAA"), hidden = 2)))

        assertEquals(2, found.hiddenSongs)
        assertTrue(found.isComplete)
    }

    @Test
    fun `notices that songs are missing`() {
        val found = collectSongs("PL1", "My list", 3, listOf(page(listOf("AAAAAAAAAAA"))))

        assertFalse(found.isComplete)
    }

    @Test
    fun `a song that is in the playlist twice stays there twice`() {
        val page = page(listOf("AAAAAAAAAAA", "AAAAAAAAAAA"))
        val found = collectSongs("PL1", "My list", 2, listOf(page))

        assertEquals(2, found.songs.size)
    }

    @Test
    fun `an album gives its name to the songs`() {
        val pages = listOf(page(listOf("AAAAAAAAAAA")))
        val album = collectSongs("OLAK5uy_1", "Album – Light Electronic", 1, pages)
        val playlist = collectSongs("PL1", "My list", 1, pages)

        assertEquals("Light Electronic", album.name)
        assertEquals("Light Electronic", album.songs.single().album)
        assertNull(playlist.songs.single().album)
    }

    @Test
    fun `the artist is the channel without its ending`() {
        val pages = listOf(page(listOf("AAAAAAAAAAA")))
        val song = collectSongs("PL1", "My list", 1, pages).songs.single()

        assertEquals("Kevin MacLeod", song.artist)
        assertEquals(125, song.seconds)
    }

    private fun page(ids: List<String>, next: String? = null, hidden: Int = 0): InfoItemsPage<StreamInfoItem> {
        val errors = List(hidden) { ParsingException("Could not get name") }
        return InfoItemsPage(ids.map(::item), next?.let(::Page), errors)
    }

    private fun item(id: String): StreamInfoItem {
        val item = StreamInfoItem(0, "https://www.youtube.com/watch?v=$id", "Song $id", StreamType.VIDEO_STREAM)
        item.uploaderName = "Kevin MacLeod - Topic"
        item.duration = 125

        return item
    }
}
