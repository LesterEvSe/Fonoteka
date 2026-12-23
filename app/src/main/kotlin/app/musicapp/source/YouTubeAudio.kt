package app.musicapp.source

import com.grack.nanojson.JsonObject
import com.grack.nanojson.JsonParser
import com.grack.nanojson.JsonParserException
import com.grack.nanojson.JsonWriter
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.time.Instant

/**
 * Asks YouTube for audio links in the name of one of YouTube's own apps, without signing in.
 *
 * Keep one object for many songs: it remembers the player script and the visitor.
 */
class YouTubeAudio(
    private val http: OkHttpClient,
    private val client: YouTubeClient = YouTubeClients.SAMSUNG_TV,
    private val site: String = "https://www.youtube.com",
) : AudioSource {
    private var visitor: String? = null
    private var script: PlayerScript? = null

    override fun findAudio(videoId: String): AudioLink {
        val playerScript = if (client.needsPlayerScript) currentScript() else null
        val question = playerQuestion(client, currentVisitor(), videoId, playerScript?.signatureTimestamp)
        val answer = readPlayerAnswer(ask("player", question), videoId)
        val answered = Instant.now()

        val best = chooseBest(answer.audio)
        val url = playerScript?.unlock(best) ?: best.url
        val waitMillis = (answer.secondsToWait * 1000).toLong() + SPARE_MILLIS

        val availableAt = answered.plusMillis(waitMillis)

        return AudioLink(videoId, url, client.userAgent, best.format, availableAt, answer.details)
    }

    override fun forgetSession() {
        visitor = null
        script = null
    }

    private fun currentVisitor(): String {
        val known = visitor

        if (known != null) {
            return known
        }

        val answer = ask(client.visitorMethod, visitorQuestion(client))
        val new = readVisitor(answer)
        visitor = new

        return new
    }

    private fun currentScript(): PlayerScript {
        val known = script

        if (known != null) {
            return known
        }

        val scriptId = findScriptId(read(Request.Builder().url("$site/iframe_api")))
        val address = "$site/s/player/$scriptId/player_ias.vflset/en_US/base.js"
        val new = PlayerScript(read(Request.Builder().url(address)))
        script = new

        return new
    }

    private fun ask(method: String, question: JsonObject): String {
        val body = JsonWriter.string(question).toRequestBody("application/json".toMediaType())

        val request = Request.Builder()
            .url("$site/youtubei/v1/$method?prettyPrint=false")
            .header("Origin", site)
            .header("X-YouTube-Client-Name", client.number.toString())
            .header("X-YouTube-Client-Version", client.version)
            .post(body)

        visitor?.let { request.header("X-Goog-Visitor-Id", it) }

        return read(request)
    }

    private fun read(builder: Request.Builder): String {
        val request = builder.header("User-Agent", client.userAgent).build()

        http.newCall(request).execute().use { answer ->
            if (answer.code == 403 || answer.code == 429) {
                throw YouTubeRefusedException("HTTP ${answer.code} for ${request.url.encodedPath}")
            }

            if (!answer.isSuccessful) {
                throw AudioNotFoundException("HTTP ${answer.code} for ${request.url.encodedPath}")
            }

            return answer.body.string()
        }
    }

    private companion object {
        /** YouTube's clock and ours may differ a little. */
        const val SPARE_MILLIS = 1000L
    }
}

internal fun visitorQuestion(client: YouTubeClient): JsonObject =
    JsonObject.builder().value("context", contextOf(client, visitor = null)).done()

internal fun playerQuestion(
    client: YouTubeClient,
    visitor: String,
    videoId: String,
    signatureTimestamp: Int?,
): JsonObject {
    val playback = JsonObject()
    playback["html5Preference"] = "HTML5_PREF_WANTS"

    if (signatureTimestamp != null) {
        playback["signatureTimestamp"] = signatureTimestamp
    }

    return JsonObject.builder()
        .value("context", contextOf(client, visitor))
        .value("videoId", videoId)
        .`object`("playbackContext")
        .value("contentPlaybackContext", playback)
        .end()
        .value("contentCheckOk", true)
        .value("racyCheckOk", true)
        .done()
}

/** Error messages come in the language given here, and [readPlayerAnswer] expects English. */
private fun contextOf(client: YouTubeClient, visitor: String?): JsonObject {
    val description = JsonObject()
    description["clientName"] = client.name
    description["clientVersion"] = client.version
    description["userAgent"] = client.userAgent
    description["deviceMake"] = client.deviceMake
    description["deviceModel"] = client.deviceModel
    description["osName"] = client.osName
    description["osVersion"] = client.osVersion
    description["hl"] = "en"
    description["timeZone"] = "UTC"
    description["utcOffsetMinutes"] = 0

    if (visitor != null) {
        description["visitorData"] = visitor
    }

    return JsonObject.builder().value("client", description).done()
}

internal fun readVisitor(answer: String): String {
    val json = try {
        JsonParser.`object`().from(answer)
    } catch (error: JsonParserException) {
        throw AudioNotFoundException("YouTube's visitor answer is not readable", error)
    }

    return json.getObject("responseContext").getString("visitorData")
        ?: throw AudioNotFoundException("YouTube gave no visitor data")
}

private val scriptIdPattern = Regex("""player\\?/([a-zA-Z0-9_-]{8})\\?/""")

internal fun findScriptId(page: String): String {
    val match = scriptIdPattern.find(page)
        ?: throw AudioNotFoundException("No player script on YouTube's page")

    return match.groupValues[1]
}
