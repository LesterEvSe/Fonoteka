package app.musicapp.source

import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The answers have only the fields that the library reads. They are not saved YouTube answers. */
class YouTubeSearchTest {
    private val questions = mutableListOf<String>()
    private var code = 200
    private var answer = page(song("5X7H8QntGjE", "Carefree", "Kevin MacLeod", "3:25"))

    private val fakeYouTube = Interceptor { chain ->
        val request = chain.request()
        val isSearch = request.url.encodedPath.endsWith("/v1/search")

        if (isSearch) {
            questions += Buffer().also { request.body!!.writeTo(it) }.readUtf8()
        }

        // The library checks its version first and wants a long answer.
        val text = if (isSearch) answer else "{}".padEnd(1000)

        Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message("Fake")
            .body(text.toResponseBody("application/json".toMediaType()))
            .build()
    }

    @Test
    fun `finds songs with one search`() {
        answer = page(
            song("5X7H8QntGjE", "Carefree", "Kevin MacLeod", "3:25"),
            song("owrhKIN3Y90", "Безтурботний", "Гурт", "1:02:03"),
        )

        val expected = listOf(
            FoundSong("5X7H8QntGjE", "Carefree", "Kevin MacLeod", album = null, seconds = 205),
            FoundSong("owrhKIN3Y90", "Безтурботний", "Гурт", album = null, seconds = 3723),
        )

        assertEquals(expected, search("Kevin MacLeod Carefree"))
        assertEquals(1, questions.size)
        assertTrue("\"Kevin MacLeod Carefree\"" in questions.single())
    }

    @Test
    fun `no songs is an empty list`() {
        answer = page()

        assertEquals(emptyList(), search("nothing"))
    }

    @Test
    fun `a refusal is noticed`() {
        for (refusal in listOf(403, 429)) {
            code = refusal
            assertFailsWith<YouTubeRefusedException> { search("song") }
        }
    }

    @Test
    fun `an unknown answer is an error and not an empty list`() {
        val unknown = listOf(
            "{}".padEnd(1000),
            "<html>".padEnd(1000),
            page("""{"musicResponsiveListItemRenderer": {"flexColumns": [], "new": true}}"""),
        )

        for (text in unknown) {
            answer = text
            assertFalse(assertFailsWith<ReadingException> { search("song") }.isUnavailable)
        }
    }

    @Test
    fun `a lost connection stays an IOException`() {
        val http = OkHttpClient.Builder().addInterceptor { throw IOException("offline") }.build()

        assertFailsWith<IOException> { runBlocking { YouTubeSearch(http).findSongs("song") } }
    }

    private fun search(text: String): List<FoundSong> = runBlocking {
        YouTubeSearch(OkHttpClient.Builder().addInterceptor(fakeYouTube).build()).findSongs(text)
    }

    private fun page(vararg items: String) = """
        {"contents": {"tabbedSearchResultsRenderer": {"tabs": [{"tabRenderer": {"content": {"sectionListRenderer":
        {"contents": [{"musicShelfRenderer": {"contents": [${items.joinToString()}]}}]}}}}]}}}
    """

    private fun song(id: String, title: String, artist: String, length: String) = """
        {"musicResponsiveListItemRenderer": {
          "playlistItemData": {"videoId": "$id"},
          "flexColumns": [
            {"musicResponsiveListItemFlexColumnRenderer": {"text": {"runs": [{"text": "$title"}]}}},
            {"musicResponsiveListItemFlexColumnRenderer": {"text": {"runs": [
              {"text": "$artist"}, {"text": " • "}, {"text": "Album"}, {"text": " • "}, {"text": "$length"}
            ]}}}
          ],
          "thumbnail": {"musicThumbnailRenderer": {"thumbnail": {"thumbnails": [
            {"url": "https://example.com/a=w120-h120", "width": 120, "height": 120}
          ]}}}
        }}
    """
}
