package app.musicapp.source

import com.grack.nanojson.JsonObject
import com.grack.nanojson.JsonParser
import com.grack.nanojson.JsonParserException
import okhttp3.HttpUrl.Companion.toHttpUrl

/** An audio format as YouTube sends it. The link may still be locked. */
data class OfferedAudio(
    val format: AudioFormat,
    val url: String,
    val lockedSignature: String?,
    val signatureParameter: String,
)

/** What YouTube says about one song. */
data class PlayerAnswer(
    val audio: List<OfferedAudio>,
    /** YouTube refuses the audio (HTTP 403) until the time of the ad before the song has passed. */
    val secondsToWait: Double,
    val details: SongDetails,
)

fun readPlayerAnswer(text: String, videoId: String): PlayerAnswer {
    val answer = try {
        JsonParser.`object`().from(text)
    } catch (error: JsonParserException) {
        throw AudioNotFoundException("YouTube's answer is not readable", error)
    }

    checkPlayable(answer.getObject("playabilityStatus"))

    val video = answer.getObject("videoDetails")
    val answeredId = video.getString("videoId")

    if (answeredId != videoId) {
        throw AudioNotFoundException("Asked for $videoId, but YouTube answered about $answeredId")
    }

    val formats = answer.getObject("streamingData").getArray("adaptiveFormats")
    val offered = formats.filterIsInstance<JsonObject>().mapNotNull(::readAudio)

    if (offered.isEmpty()) {
        throw AudioNotFoundException("YouTube sent no audio links for $videoId")
    }

    return PlayerAnswer(offered, readSecondsToWait(answer), readDetails(video))
}

private fun readDetails(video: JsonObject) = SongDetails(
    title = video.getString("title")?.takeIf { it.isNotBlank() },
    artist = readArtist(video.getString("author")),
    seconds = video.getString("lengthSeconds")?.toIntOrNull()?.takeIf { it > 0 },
)

/** Opus sounds better than AAC at the same size, so it always comes first. */
fun chooseBest(offered: List<OfferedAudio>): OfferedAudio {
    val order = compareBy<OfferedAudio>({ it.format.isOpus }, { it.format.averageBitrate })
    return offered.maxWith(order)
}

private fun checkPlayable(playability: JsonObject) {
    val status = playability.getString("status", "no status")
    val reason = playability.getString("reason", "no reason")
    val message = "$status: $reason"

    if (status == "OK") {
        return
    }

    if ("not a bot" in reason) {
        throw YouTubeRefusedException(message)
    }

    if (status == "ERROR" || "private" in reason.lowercase()) {
        throw SongUnavailableException(message)
    }

    throw AudioNotFoundException(message)
}

private fun readAudio(json: JsonObject): OfferedAudio? {
    val mimeType = json.getString("mimeType", "")
    val size = json.getString("contentLength")?.toLongOrNull()
    val isDubbed = json.has("audioTrack") && !json.getObject("audioTrack").getBoolean("audioIsDefault")

    if (!mimeType.startsWith("audio/") || size == null || isDubbed || json.getBoolean("isDrc")) {
        return null
    }

    val format = AudioFormat(
        itag = json.getInt("itag"),
        mimeType = mimeType,
        averageBitrate = json.getInt("averageBitrate"),
        size = size,
        lastModified = json.getString("lastModified", "0"),
    )

    val openUrl = json.getString("url")

    if (openUrl != null) {
        return OfferedAudio(format, openUrl, lockedSignature = null, signatureParameter = "sig")
    }

    return readLockedAudio(format, json.getString("signatureCipher"))
}

/** A locked link is written as parameters: s is the signature, sp its name, url the address. */
private fun readLockedAudio(format: AudioFormat, cipher: String?): OfferedAudio? {
    if (cipher == null) {
        return null
    }

    val parameters = "https://localhost/?$cipher".toHttpUrl()
    val url = parameters.queryParameter("url") ?: return null
    val signature = parameters.queryParameter("s") ?: return null
    val name = parameters.queryParameter("sp") ?: "signature"

    return OfferedAudio(format, url, signature, name)
}
