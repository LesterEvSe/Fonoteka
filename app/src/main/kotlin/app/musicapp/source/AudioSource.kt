package app.musicapp.source

import java.time.Instant

/** Finds where the audio of a song can be downloaded. */
interface AudioSource {
    fun findAudio(videoId: String): AudioLink

    /** Starts again as a new visitor. Call it after YouTube refused, before the next try. */
    fun forgetSession()
}

/**
 * A link to one audio file. It works for a few hours.
 *
 * The file must be requested with [userAgent], because the link was given to that app.
 */
data class AudioLink(
    val videoId: String,
    val url: String,
    val userAgent: String,
    val format: AudioFormat,
    /** An earlier request is refused with HTTP 403. */
    val availableAt: Instant,
    val details: SongDetails = SongDetails(),
)

/** What YouTube says about the song together with the link. */
data class SongDetails(
    val title: String? = null,
    val artist: String? = null,
    val seconds: Int? = null,
)

data class AudioFormat(
    /** YouTube's number for the format: 251 is Opus, 140 is AAC. */
    val itag: Int,
    val mimeType: String,
    val averageBitrate: Int,
    val size: Long,
    /** Changes when YouTube makes the file again. */
    val lastModified: String,
) {
    val isOpus: Boolean
        get() = "opus" in mimeType

    val fileExtension: String
        get() = if (mimeType.startsWith("audio/webm")) "webm" else "m4a"
}

/** YouTube does not want to answer now. The whole queue must stop and continue later. */
class YouTubeRefusedException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** The song was removed or is private. */
class SongUnavailableException(message: String) : Exception(message)

/** This song did not work, but others may. It can be tried again later. */
class AudioNotFoundException(message: String, cause: Throwable? = null) : Exception(message, cause)
