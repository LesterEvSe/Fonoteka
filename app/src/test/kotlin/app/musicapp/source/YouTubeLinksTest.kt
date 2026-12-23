package app.musicapp.source

import app.musicapp.source.PastedLink.NotSupported
import app.musicapp.source.PastedLink.Playlist
import app.musicapp.source.PastedLink.Reason
import app.musicapp.source.PastedLink.Song
import kotlin.test.Test
import kotlin.test.assertEquals

class YouTubeLinksTest {
    @Test
    fun `recognises all forms of a song link`() {
        val links = listOf(
            "https://www.youtube.com/watch?v=5X7H8QntGjE",
            "https://music.youtube.com/watch?v=5X7H8QntGjE&si=abc",
            "http://m.youtube.com/watch?app=desktop&v=5X7H8QntGjE&t=10s",
            "https://youtu.be/5X7H8QntGjE?si=abc",
            "youtu.be/5X7H8QntGjE",
            "www.youtube.com/shorts/5X7H8QntGjE",
            "https://www.youtube.com/live/5X7H8QntGjE",
            "https://www.youtube.com/embed/5X7H8QntGjE",
        )

        for (link in links) {
            assertEquals(Song("5X7H8QntGjE"), readYouTubeLink(link), link)
        }
    }

    @Test
    fun `a song opened from a playlist is only a song`() {
        val link = "https://www.youtube.com/watch?v=5X7H8QntGjE&list=PL1234567890abcdef&index=2"

        assertEquals(Song("5X7H8QntGjE"), readYouTubeLink(link))
    }

    @Test
    fun `recognises playlists and albums`() {
        assertEquals(
            Playlist("PL1234567890abcdef"),
            readYouTubeLink("https://www.youtube.com/playlist?list=PL1234567890abcdef"),
        )
        assertEquals(
            Playlist("OLAK5uy_1234567890"),
            readYouTubeLink("https://music.youtube.com/playlist?list=OLAK5uy_1234567890&si=abc"),
        )
        assertEquals(
            Playlist("PL1234567890abcdef"),
            readYouTubeLink("https://www.youtube.com/playlist?list=VLPL1234567890abcdef"),
        )
    }

    @Test
    fun `explains what cannot be read`() {
        val expected = mapOf(
            "https://www.youtube.com/playlist?list=LL" to Reason.NEEDS_SIGN_IN,
            "https://music.youtube.com/playlist?list=LM" to Reason.NEEDS_SIGN_IN,
            "https://www.youtube.com/playlist?list=RDCLAK5uy_1234567890" to Reason.ENDLESS_MIX,
            "https://www.youtube.com/@channel" to Reason.OTHER_YOUTUBE_PAGE,
            "https://music.youtube.com/browse/MPREb_1234567890" to Reason.OTHER_YOUTUBE_PAGE,
            "https://www.youtube.com/watch?v=short" to Reason.NOT_A_LINK,
            "https://youtu.be/" to Reason.NOT_A_LINK,
            "https://youtu.be/../../etc" to Reason.NOT_A_LINK,
            "https://youtube.com.example.com/watch?v=5X7H8QntGjE" to Reason.NOT_A_LINK,
            "https://exam ple" to Reason.NOT_A_LINK,
        )

        for ((link, reason) in expected) {
            assertEquals(NotSupported(reason), readYouTubeLink(link), link)
        }
    }
}
