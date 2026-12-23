package app.musicapp.source

/** Knows where the picture of a song is. The best address comes first. */
fun interface CoverSource {
    fun findCovers(videoId: String): List<String>
}

/**
 * All these pictures are wide. The middle square is the album art of an official song.
 * The last one is small, but every video has it.
 */
object YouTubeCovers : CoverSource {
    private val sizes = listOf("maxresdefault", "hq720", "mqdefault")

    override fun findCovers(videoId: String): List<String> =
        sizes.map { "https://i.ytimg.com/vi/$videoId/$it.jpg" }
}
