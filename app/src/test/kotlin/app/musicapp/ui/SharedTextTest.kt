package app.musicapp.ui

import kotlin.test.Test
import kotlin.test.assertEquals

private const val LINK = "https://youtu.be/aaaaaaaaaaa?si=xyz"
private const val OLD = "https://youtu.be/bbbbbbbbbbb"

class SharedTextTest {
    @Test
    fun `the link goes to an empty field`() {
        assertEquals(LINK, addSharedText("", LINK))
    }

    @Test
    fun `links in the field stay`() {
        assertEquals("$OLD\n$LINK", addSharedText("$OLD\n", LINK))
    }

    @Test
    fun `a title before the link is left out`() {
        assertEquals(LINK, addSharedText("", "Some song - YouTube\n$LINK"))
    }

    @Test
    fun `a Spotify link is taken like a YouTube one, without the title`() {
        val link = "https://open.spotify.com/track/abc?si=xyz"

        assertEquals(link, addSharedText("", "Some song\n$link"))
        assertEquals(link, addSharedText("", "Some song $link"))
    }

    @Test
    fun `the same link is not added twice`() {
        assertEquals(LINK, addSharedText(LINK, LINK))
    }

    @Test
    fun `a text without a link is kept, so that the user sees it`() {
        assertEquals("hello", addSharedText("", " hello "))
    }
}
