package app.musicapp.download

import app.musicapp.source.AudioFormat
import app.musicapp.source.AudioLink
import app.musicapp.source.AudioSource
import app.musicapp.source.SongDetails
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import okhttp3.OkHttpClient
import okio.Buffer
import java.io.IOException
import java.time.Instant

private val songBytes = ByteArray(2500) { it.toByte() }

/** Gives links to a small server on this computer. */
class FakeAudio : AudioSource {
    val errors = mutableMapOf<String, Exception>()

    /** Songs whose file is said to be bigger than it is. */
    val sizes = mutableMapOf<String, Long>()

    /** Every question about a song, in order. */
    val asked = mutableListOf<String>()
    var sessionsForgotten = 0

    /** What the server does instead of sending the song. */
    var onDownload: (videoId: String) -> MockResponse? = { null }

    private val server = MockWebServer()

    val expectedBytes: ByteArray = songBytes
    val downloader = AudioDownloader(OkHttpClient(), partSize = 1000)

    fun start() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse = send(request)
        }
        server.start()
    }

    fun stop() = server.close()

    override fun findAudio(videoId: String): AudioLink {
        asked += videoId
        errors[videoId]?.let { throw it }

        val size = sizes[videoId] ?: songBytes.size.toLong()
        val format = AudioFormat(251, "audio/webm; codecs=\"opus\"", 140_000, size, "1")
        val details = SongDetails("Real title", "Real artist", 205)

        return AudioLink(videoId, server.url("/$videoId").toString(), "agent", format, Instant.EPOCH, details)
    }

    override fun forgetSession() {
        sessionsForgotten += 1
    }

    private fun send(request: RecordedRequest): MockResponse {
        val videoId = request.url.pathSegments.last()
        onDownload(videoId)?.let { return it }

        val range = checkNotNull(request.headers["Range"]).removePrefix("bytes=")
        val (start, end) = range.split("-").map { it.toInt() }

        return MockResponse.Builder()
            .code(206)
            .addHeader("Content-Range", "bytes $start-$end/${songBytes.size}")
            .body(Buffer().write(songBytes, start, end - start + 1))
            .build()
    }
}

fun lostConnection() = IOException("connection lost")
