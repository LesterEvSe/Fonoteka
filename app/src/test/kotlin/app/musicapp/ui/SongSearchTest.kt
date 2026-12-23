package app.musicapp.ui

import app.musicapp.library.Track
import kotlin.test.Test
import kotlin.test.assertEquals

private fun track(title: String, artist: String? = null) = Track(title = title, artist = artist, album = null, seconds = null)

private val songs = listOf(
    track("Morning Light", "The Band"),
    track("Ранкова пісня", "Океан"),
    track("Їжак у тумані"),
)

private fun titlesFor(query: String) = searchSongs(songs, query).map { it.title }

class SongSearchTest {
    @Test
    fun `letter case does not matter`() {
        assertEquals(listOf("Morning Light"), titlesFor("LIGHT"))
        assertEquals(listOf("Ранкова пісня"), titlesFor("РАНКОВА"))
        assertEquals(listOf("Їжак у тумані"), titlesFor("їЖАК"))
    }

    @Test
    fun `the artist is searched too`() {
        assertEquals(listOf("Ранкова пісня"), titlesFor("океан"))
    }

    @Test
    fun `empty text shows all and unknown text shows nothing`() {
        assertEquals(3, titlesFor("  ").size)
        assertEquals(emptyList(), titlesFor("zzz"))
    }
}
