package app.musicapp.spotify

import com.grack.nanojson.JsonObject
import com.grack.nanojson.JsonParser
import com.grack.nanojson.JsonParserException
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request

private const val SITE = "https://open.spotify.com"

private val webHosts = setOf("open.spotify.com", "play.spotify.com")
private val shortLinkHosts = setOf("spotify.link", "spotify.app.link")

private val webLink = Regex("""/(?:intl-[a-z-]+/)?(track|album|playlist)/([a-z0-9]+)/?""", RegexOption.IGNORE_CASE)
private val appLink = Regex("""spotify:(track|album|playlist):([a-z0-9]+)""", RegexOption.IGNORE_CASE)

/**
 * Reads the name and the cover of a link with one small request and no account. Spotify offers this
 * to show links on other pages: https://developer.spotify.com/documentation/embeds/reference/oembed
 */
internal class SpotifyLinkReader(private val http: OkHttpClient) : SpotifyReader<String> {
    private class Link(val type: SpotifyType, val id: String)

    override suspend fun read(input: String): List<SpotifyItem> = runInterruptible(Dispatchers.IO) {
        val link = findLink(input.trim())

        listOf(readItem(link))
    }

    private fun findLink(text: String): Link {
        appLink.matchEntire(text)?.let { return linkOf(it) }

        val address = if ("://" in text) text else "https://$text"
        val url = address.toHttpUrlOrNull() ?: throw SpotifyException(SpotifyProblem.LINK_NOT_SUPPORTED)

        // They lead to a web page for people, not to the long link.
        if (url.host in shortLinkHosts) {
            throw SpotifyException(SpotifyProblem.SHORT_LINK)
        }

        val match = webLink.matchEntire(url.encodedPath)

        if (url.host !in webHosts || match == null) {
            throw SpotifyException(SpotifyProblem.LINK_NOT_SUPPORTED)
        }

        return linkOf(match)
    }

    private fun linkOf(match: MatchResult): Link {
        val (type, id) = match.destructured

        return when (type.lowercase()) {
            "track" -> Link(SpotifyType.SONG, id)
            "album" -> Link(SpotifyType.ALBUM, id)
            else -> Link(SpotifyType.PLAYLIST, id)
        }
    }

    private fun readItem(link: Link): SpotifyItem {
        val kind = if (link.type == SpotifyType.SONG) "track" else link.type.name.lowercase()

        // The address is built again without "?si=", which tells Spotify who shared the link.
        val address = "$SITE/oembed".toHttpUrl().newBuilder()
            .addQueryParameter("url", "$SITE/$kind/${link.id}")
            .build()

        val content = parse(ask(address))
        val name = content.getString("title")

        if (name.isNullOrBlank()) {
            throw SpotifyException(SpotifyProblem.UNKNOWN_ANSWER)
        }

        val coverUrl = content.getString("thumbnail_url")
        val song = SpotifySong(name, artist = null, album = null, seconds = null, coverUrl, link.id)
        val songs = if (link.type == SpotifyType.SONG) listOf(song) else emptyList()

        return SpotifyItem(link.type, name, coverUrl, link.id, songs)
    }

    private fun parse(answer: String): JsonObject = try {
        JsonParser.`object`().from(answer)
    } catch (error: JsonParserException) {
        throw SpotifyException(SpotifyProblem.UNKNOWN_ANSWER, error)
    }

    private fun ask(address: HttpUrl): String = try {
        http.newCall(Request.Builder().url(address).build()).execute().use { answer ->
            when (answer.code) {
                200 -> answer.body.string()
                400, 404 -> throw SpotifyException(SpotifyProblem.NOT_FOUND)
                401, 403, 429 -> throw SpotifyException(SpotifyProblem.REFUSED)
                else -> throw SpotifyException(SpotifyProblem.UNKNOWN_ANSWER)
            }
        }
    } catch (error: IOException) {
        throw SpotifyException(SpotifyProblem.NO_INTERNET, error)
    }
}
