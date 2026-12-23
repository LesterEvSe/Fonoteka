package app.musicapp.source

import com.grack.nanojson.JsonObject
import com.grack.nanojson.JsonParser
import com.grack.nanojson.JsonParserException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Reads the title and the channel of a song with one small request. NewPipeExtractor needs 5 or 6
 * requests for the same, and YouTube sometimes refuses them.
 *
 * oEmbed is YouTube's public address for showing a video on other pages: https://oembed.com
 */
class YouTubeOEmbed(
    private val http: OkHttpClient,
    private val site: String = "https://www.youtube.com",
) : SongReader {
    override suspend fun readSong(videoId: String): FoundSong = runInterruptible(Dispatchers.IO) {
        val address = "$site/oembed".toHttpUrl().newBuilder()
            .addQueryParameter("url", "https://www.youtube.com/watch?v=$videoId")
            .addQueryParameter("format", "json")
            .build()

        http.newCall(Request.Builder().url(address).build()).execute().use { answer ->
            when (answer.code) {
                200 -> readTitle(videoId, answer.body.string())

                // The author does not allow other pages to show the video. It can still be a good song.
                401 -> songWithoutTitle(videoId)

                403, 429 -> throw YouTubeRefusedException("HTTP ${answer.code} for /oembed")
                400, 404 -> throw ReadingException("HTTP ${answer.code} for /oembed", isUnavailable = true)
                else -> throw ReadingException("HTTP ${answer.code} for /oembed", isUnavailable = false)
            }
        }
    }

    private fun readTitle(videoId: String, text: String): FoundSong {
        val answer = parse(text)
        val title = answer.getString("title")

        if (title.isNullOrBlank()) {
            return songWithoutTitle(videoId)
        }

        return songWithoutTitle(videoId).copy(title = title, artist = readArtist(answer.getString("author_name")))
    }

    private fun parse(text: String): JsonObject = try {
        JsonParser.`object`().from(text)
    } catch (error: JsonParserException) {
        throw ReadingException("YouTube's oEmbed answer is not readable", isUnavailable = false, error)
    }

    private fun songWithoutTitle(videoId: String) =
        FoundSong(videoId, title = videoId, artist = null, album = null, seconds = null)
}
