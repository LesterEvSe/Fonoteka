package app.musicapp.download

import app.musicapp.source.AudioFormat
import app.musicapp.source.AudioLink
import app.musicapp.source.YouTubeRefusedException
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.SocketEffect
import okhttp3.OkHttpClient
import okio.Buffer
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.time.Instant
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class AudioDownloaderTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private val folder: File
        get() = temporaryFolder.root

    private val server = MockWebServer()
    private val song = Random(1).nextBytes(2500)
    private val waits = mutableListOf<Instant>()
    private val downloader = AudioDownloader(OkHttpClient(), partSize = 1000, waitUntil = waits::add)

    @BeforeTest
    fun start() = server.start()

    @AfterTest
    fun stop() = server.close()

    @Test
    fun `saves a song in parts`() {
        enqueueParts(0..999, 1000..1999, 2000..2499)
        val file = downloader.save(link(), folder)

        assertContentEquals(song, file.readBytes())
        assertEquals(listOf("song1.webm"), namesInFolder())
        assertEquals("bytes=0-999", server.takeRequest().headers["Range"])
    }

    @Test
    fun `waits for the time in the link`() {
        enqueueParts(0..999, 1000..1999, 2000..2499)
        downloader.save(link(), folder)

        assertEquals(listOf(Instant.EPOCH), waits)
    }

    @Test
    fun `a finished song is not downloaded again`() {
        File(folder, "song1.webm").writeText("finished")
        downloader.save(link(), folder)

        assertEquals(0, server.requestCount)
    }

    @Test
    fun `continues after a lost connection`() {
        enqueueParts(0..999)
        val cut = part(1000..1999).newBuilder().onResponseBody(SocketEffect.CloseSocket()).build()
        server.enqueue(cut)
        assertFailsWith<IOException> { downloader.save(link(), folder) }

        val temporary = folder.listFiles()!!.single()
        assertTrue(temporary.name.endsWith(".part"))
        val saved = temporary.length().toInt()
        assertTrue(saved in 1000..1999)

        enqueueRest(saved)
        assertContentEquals(song, downloader.save(link(), folder).readBytes())
    }

    @Test
    fun `a refusal keeps the finished part and shows no song`() {
        enqueueParts(0..999)
        server.enqueue(MockResponse(code = 403))
        assertFailsWith<YouTubeRefusedException> { downloader.save(link(), folder) }

        assertEquals(1000, folder.listFiles()!!.single { it.name.endsWith(".part") }.length())
        assertEquals(1, namesInFolder().size)
    }

    @Test
    fun `a new version of the file starts from the beginning`() {
        File(folder, "song1.251-16-2500.part").writeBytes(ByteArray(1000))
        enqueueParts(0..999, 1000..1999, 2000..2499)

        assertContentEquals(song, downloader.save(link(), folder).readBytes())
    }

    @Test
    fun `an answer with other bytes is not saved`() {
        enqueueParts(1000..1999)
        assertFailsWith<IOException> { downloader.save(link(), folder) }

        assertEquals(0, folder.listFiles()!!.sumOf { it.length() })
    }

    private fun link(): AudioLink {
        val format = AudioFormat(251, "audio/webm; codecs=\"opus\"", 140_000, song.size.toLong(), "17")
        return AudioLink("song1", server.url("/play").toString(), "agent", format, Instant.EPOCH)
    }

    private fun enqueueParts(vararg ranges: IntRange) {
        ranges.forEach { server.enqueue(part(it)) }
    }

    private fun enqueueRest(from: Int) {
        for (start in from until song.size step 1000) {
            val end = minOf(start + 1000, song.size) - 1
            server.enqueue(part(start..end))
        }
    }

    private fun part(range: IntRange): MockResponse {
        val bytes = Buffer().write(song.sliceArray(range))

        return MockResponse.Builder()
            .code(206)
            .addHeader("Content-Range", "bytes ${range.first}-${range.last}/${song.size}")
            .body(bytes)
            .build()
    }

    private fun namesInFolder(): List<String> = folder.listFiles()!!.map { it.name }
}
