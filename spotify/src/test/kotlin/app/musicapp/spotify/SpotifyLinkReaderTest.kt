package app.musicapp.spotify

import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody

private const val ID = "0000000000000000000001"

class SpotifyLinkReaderTest {
    private val example = exampleFile("oembed.json").decodeToString()
    private val requests = mutableListOf<String>()

    @Test
    fun `reads the name and the cover of a song`() {
        val item = read("https://open.spotify.com/track/$ID?si=abc").single()
        val cover = "https://image-cdn.example/cover"
        val song = SpotifySong("Paper Boats", null, null, null, cover, ID)

        assertEquals(SpotifyItem(SpotifyType.SONG, "Paper Boats", cover, ID, listOf(song)), item)
    }

    @Test
    fun `understands all forms of a link`() {
        val links = mapOf(
            "https://open.spotify.com/album/$ID" to SpotifyType.ALBUM,
            "https://open.spotify.com/intl-de/playlist/$ID?si=abc&pt=def" to SpotifyType.PLAYLIST,
            "http://open.spotify.com/intl-pt-BR/track/$ID/" to SpotifyType.SONG,
            "open.spotify.com/track/$ID#0:30" to SpotifyType.SONG,
            " spotify:playlist:$ID " to SpotifyType.PLAYLIST,
        )

        for ((link, type) in links) {
            val item = read(link).single()

            assertEquals(type, item.type, link)
            assertEquals(ID, item.spotifyId, link)
        }
    }

    @Test
    fun `does not send who shared the link`() {
        read("https://open.spotify.com/track/$ID?si=abc")

        assertEquals("https://open.spotify.com/oembed?url=https%3A%2F%2Fopen.spotify.com%2Ftrack%2F$ID", requests.single())
    }

    @Test
    fun `other links are refused without a request`() {
        val links = listOf(
            "https://open.spotify.com/artist/$ID",
            "https://open.spotify.com/episode/$ID",
            "https://open.spotify.com/",
            "https://open.spotify.com.example.com/track/$ID",
            "https://example.com/track/$ID",
            "spotify:artist:$ID",
            "",
        )

        for (link in links) {
            assertProblem(SpotifyProblem.LINK_NOT_SUPPORTED) { read(link) }
        }

        assertEquals(emptyList(), requests)
    }

    @Test
    fun `each failure has its own problem`() {
        val answers = mapOf(
            404 to SpotifyProblem.NOT_FOUND,
            429 to SpotifyProblem.REFUSED,
            403 to SpotifyProblem.REFUSED,
            500 to SpotifyProblem.UNKNOWN_ANSWER,
        )

        for ((code, problem) in answers) {
            assertProblem(problem) { read("spotify:track:$ID", code) }
        }

        for (body in listOf("", "<html>", "[]", "{}")) {
            assertProblem(SpotifyProblem.UNKNOWN_ANSWER) { read("spotify:track:$ID", body = body) }
        }
    }

    @Test
    fun `no internet is reported`() {
        val offline = OkHttpClient.Builder().addInterceptor { throw IOException("no connection") }.build()

        assertProblem(SpotifyProblem.NO_INTERNET) { SpotifyLinkReader(offline).read("spotify:track:$ID") }
    }

    @Test
    fun `a short link gets its own problem`() {
        assertProblem(SpotifyProblem.SHORT_LINK) { read("https://spotify.link/abc") }
        assertProblem(SpotifyProblem.SHORT_LINK) { read("spotify.app.link/abc?_p=1") }
        assertEquals(emptyList(), requests)
    }

    /** Answers instead of Spotify, so nothing goes to the internet. */
    private fun read(link: String, code: Int = 200, body: String = example): List<SpotifyItem> {
        val http = OkHttpClient.Builder().addInterceptor { chain ->
            requests += chain.request().url.toString()

            Response.Builder()
                .request(chain.request())
                .protocol(Protocol.HTTP_1_1)
                .code(code)
                .message("")
                .body(body.toResponseBody())
                .build()
        }

        return runBlocking { SpotifyLinkReader(http.build()).read(link) }
    }
}
