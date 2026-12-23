package app.musicapp.spotify

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SpotifyLinksTest {
    @Test
    fun `recognises all forms of a link`() {
        val links = listOf(
            "https://open.spotify.com/track/4cOdK2wGLETKBW3PvgPWqT?si=1",
            "https://open.spotify.com/intl-de/playlist/37i9dQZF1DXcBWIGoYBM5M",
            "open.spotify.com/album/1",
            "https://spotify.link/abc",
            "spotify:track:4cOdK2wGLETKBW3PvgPWqT",
        )

        for (link in links) {
            assertTrue(isSpotifyLink(link), link)
        }
    }

    @Test
    fun `other links are not from Spotify`() {
        assertFalse(isSpotifyLink("https://www.youtube.com/watch?v=5X7H8QntGjE"))
        assertFalse(isSpotifyLink("https://example.com/open.spotify.com/track/1"))
        assertFalse(isSpotifyLink("spotify"))
    }
}
