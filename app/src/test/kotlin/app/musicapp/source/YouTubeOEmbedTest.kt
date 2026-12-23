package app.musicapp.source

import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class YouTubeOEmbedTest {
    private val server = MockWebServer()

    @BeforeTest
    fun start() = server.start()

    @AfterTest
    fun stop() = server.close()

    @Test
    fun `reads the title and the channel with one request`() {
        server.enqueue(MockResponse(body = """{"title": "Carefree", "author_name": "Kevin MacLeod - Topic"}"""))
        val song = read()
        val question = server.takeRequest().url

        assertEquals(FoundSong("owrhKIN3Y90", "Carefree", "Kevin MacLeod", album = null, seconds = null), song)
        assertEquals(1, server.requestCount)
        assertEquals("/oembed", question.encodedPath)
        assertEquals("https://www.youtube.com/watch?v=owrhKIN3Y90", question.queryParameter("url"))
    }

    @Test
    fun `a song that other pages may not show can still be added`() {
        server.enqueue(MockResponse(code = 401))

        assertEquals("owrhKIN3Y90", read().title)
    }

    @Test
    fun `a removed song is unavailable`() {
        server.enqueue(MockResponse(code = 404))

        assertEquals(true, assertFailsWith<ReadingException> { read() }.isUnavailable)
    }

    @Test
    fun `a refusal is noticed`() {
        for (code in listOf(403, 429)) {
            server.enqueue(MockResponse(code = code))
            assertFailsWith<YouTubeRefusedException> { read() }
        }
    }

    @Test
    fun `an unknown answer does not mean that the song is removed`() {
        server.enqueue(MockResponse(code = 500))
        assertEquals(false, assertFailsWith<ReadingException> { read() }.isUnavailable)

        server.enqueue(MockResponse(body = "<html>"))
        assertEquals(false, assertFailsWith<ReadingException> { read() }.isUnavailable)
    }

    private fun read(): FoundSong = runBlocking {
        val site = server.url("/").toString().removeSuffix("/")
        YouTubeOEmbed(OkHttpClient(), site).readSong("owrhKIN3Y90")
    }
}
