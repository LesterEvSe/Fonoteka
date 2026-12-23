package app.musicapp.source

import app.musicapp.source.PastedLink.NotSupported
import app.musicapp.source.PastedLink.Reason
import app.musicapp.source.PastedLink.Song
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PastedTextTest {
    @Test
    fun `reads one link per line and skips empty lines`() {
        val text = "https://youtu.be/5X7H8QntGjE\r\n\n   https://youtu.be/CJeGZaKESQs  \n"

        assertEquals(listOf(Song("5X7H8QntGjE"), Song("CJeGZaKESQs")), readPastedText(text).map { it.link })
    }

    @Test
    fun `finds links next to other words`() {
        val text = "Listen to this: https://youtu.be/5X7H8QntGjE https://youtu.be/CJeGZaKESQs"

        assertEquals(listOf(Song("5X7H8QntGjE"), Song("CJeGZaKESQs")), readPastedText(text).map { it.link })
    }

    @Test
    fun `a line without a link is shown as it is`() {
        val line = readPastedText("my favourite song").single()

        assertEquals("my favourite song", line.text)
        assertEquals(NotSupported(Reason.NOT_A_LINK), line.link)
    }

    @Test
    fun `Spotify links get their own message`() {
        val text = "https://open.spotify.com/track/1?si=2\nspotify:album:3"

        assertTrue(readPastedText(text).all { it.link == NotSupported(Reason.SPOTIFY) })
    }

    @Test
    fun `an empty text has no links`() {
        assertEquals(emptyList(), readPastedText(" \n "))
    }
}
