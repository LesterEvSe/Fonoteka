package app.musicapp.source

/** Reads what a single song is called. */
interface SongReader {
    /** Can throw [YouTubeRefusedException], [ReadingException] and IOException. */
    suspend fun readSong(videoId: String): FoundSong
}

data class FoundSong(
    val videoId: String,
    /** The video ID if the title is not known yet. The download brings the real one. */
    val title: String,
    val artist: String?,
    val album: String?,
    val seconds: Int?,
)

/** The song or playlist cannot be read. */
class ReadingException(
    message: String,
    /** True if it is private or removed, false if we did not understand YouTube's answer. */
    val isUnavailable: Boolean,
    cause: Throwable? = null,
) : Exception(message, cause)
