package app.musicapp.source

import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import okhttp3.OkHttpClient
import java.time.Duration
import java.time.Instant
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class YouTubeAudioTest {
    private val server = MockWebServer()
    private val asked = mutableListOf<String>()
    private var playerResponse = MockResponse(body = playerAnswer())

    @BeforeTest
    fun start() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse = answerTo(request)
        }
        server.start()
    }

    @AfterTest
    fun stop() = server.close()

    @Test
    fun `finds an unlocked link`() {
        val link = createSource().findAudio("song1")

        assertEquals("https://a.example/play?itag=251&n=cba-ok&sig=ab%3D", link.url)
        assertEquals(YouTubeClients.SAMSUNG_TV.userAgent, link.userAgent)
    }

    @Test
    fun `sends the visitor, the script version and the song`() {
        createSource().findAudio("song1")
        val question = asked.last()

        assertTrue(""""visitorData":"visitor-1"""" in question)
        assertTrue(""""signatureTimestamp":20802""" in question)
        assertTrue(""""videoId":"song1"""" in question)
        assertTrue(""""clientName":"TVHTML5"""" in question)
    }

    @Test
    fun `loads the script and the visitor once for many songs`() {
        val source = createSource()
        source.findAudio("song1")
        source.findAudio("song1")

        assertEquals(5, server.requestCount)
    }

    @Test
    fun `the link says when the ad is over`() {
        val ads = adBeforeSong("""{"playerVars": "length_seconds=6"}""")
        playerResponse = MockResponse(body = playerAnswer(ads = ads))
        val before = Instant.now()
        val link = createSource().findAudio("song1")

        assertTrue(Duration.between(before, link.availableAt) >= Duration.ofSeconds(6))
    }

    @Test
    fun `a refusal stops the queue`() {
        for (code in listOf(403, 429)) {
            playerResponse = MockResponse(code = code)
            assertFailsWith<YouTubeRefusedException> { createSource().findAudio("song1") }
        }
    }

    private fun createSource(): YouTubeAudio {
        val site = server.url("/").toString().removeSuffix("/")
        return YouTubeAudio(OkHttpClient(), site = site)
    }

    private fun answerTo(request: RecordedRequest): MockResponse {
        asked += request.body?.utf8().orEmpty()

        return when (request.url.encodedPath) {
            "/iframe_api" -> MockResponse(body = """var scriptUrl = 'https:\/\/a\/s\/player\/e03ac44d\/x.js'""")
            "/s/player/e03ac44d/player_ias.vflset/en_US/base.js" -> MockResponse(body = readExample("player-script.js"))
            "/youtubei/v1/guide" -> MockResponse(body = """{"responseContext": {"visitorData": "visitor-1"}}""")
            "/youtubei/v1/player" -> playerResponse
            else -> MockResponse(code = 404)
        }
    }
}
