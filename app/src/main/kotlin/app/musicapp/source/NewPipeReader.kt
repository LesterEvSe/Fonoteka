package app.musicapp.source

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runInterruptible
import okhttp3.OkHttpClient
import org.schabi.newpipe.extractor.ListExtractor.InfoItemsPage
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.Page
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.exceptions.ContentNotAvailableException
import org.schabi.newpipe.extractor.exceptions.ExtractionException
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import org.schabi.newpipe.extractor.exceptions.SignInConfirmNotBotException
import org.schabi.newpipe.extractor.playlist.PlaylistExtractor
import org.schabi.newpipe.extractor.stream.StreamInfoItem

private const val PAUSE_BETWEEN_PAGES_MILLIS = 1500L

/** Reads playlists with the NewPipeExtractor library. */
class NewPipeReader(http: OkHttpClient) : PlaylistReader {
    init {
        NewPipe.init(NewPipeHttp(http))
    }

    override suspend fun readPlaylistName(playlistId: String): PlaylistName = askYouTube {
        val extractor = openPlaylist(playlistId)
        PlaylistName(readPlaylistTitle(extractor.name), readCount(extractor))
    }

    override suspend fun readPlaylist(playlistId: String): FoundPlaylist {
        val extractor = askYouTube { openPlaylist(playlistId) }
        val firstPage = askYouTube { extractor.initialPage }

        val pages = readAllPages(firstPage) { next ->
            delay(PAUSE_BETWEEN_PAGES_MILLIS)
            askYouTube { extractor.getPage(next) }
        }

        return askYouTube { collectSongs(playlistId, extractor.name, readCount(extractor), pages) }
    }

    private fun openPlaylist(playlistId: String): PlaylistExtractor {
        val extractor = ServiceList.YouTube.getPlaylistExtractor("https://www.youtube.com/playlist?list=$playlistId")
        extractor.fetchPage()

        return extractor
    }

    private fun readCount(extractor: PlaylistExtractor): Int? =
        extractor.streamCount.takeIf { it >= 0 }?.toInt()
}

/** Runs blocking library code on a background thread and translates its errors. */
internal suspend fun <T> askYouTube(question: () -> T): T = runInterruptible(Dispatchers.IO) {
    try {
        question()
    } catch (error: ExtractionException) {
        throw translate(error)
    } catch (error: RuntimeException) {
        throw ReadingException("The library stopped", isUnavailable = false, error)
    }
}

private fun translate(error: ExtractionException): Exception {
    val message = error.message ?: error.javaClass.simpleName
    val causes = generateSequence<Throwable>(error) { it.cause }
    val isRefused = causes.any { it is ReCaptchaException || it is SignInConfirmNotBotException }

    if (isRefused) {
        return YouTubeRefusedException(message, error)
    }

    return ReadingException(message, error is ContentNotAvailableException, error)
}

internal suspend fun readAllPages(
    firstPage: InfoItemsPage<StreamInfoItem>,
    readNext: suspend (Page) -> InfoItemsPage<StreamInfoItem>,
): List<InfoItemsPage<StreamInfoItem>> {
    val pages = mutableListOf(firstPage)

    while (true) {
        val next = pages.last().nextPage?.takeIf(Page::isValid) ?: break
        pages += readNext(next)
    }

    return pages
}

/** The library reports a private or removed song as an error without an ID. */
internal fun collectSongs(
    playlistId: String,
    title: String,
    reportedSongs: Int?,
    pages: List<InfoItemsPage<StreamInfoItem>>,
): FoundPlaylist {
    val name = readPlaylistTitle(title)
    val album = if (playlistId.startsWith(ALBUM_ID_START)) name else null

    val items = pages.flatMap { it.items }
    val songs = items.mapNotNull { readItem(it, album) }
    val hiddenSongs = pages.sumOf { it.errors.size } + items.size - songs.size

    return FoundPlaylist(name, songs, hiddenSongs, reportedSongs)
}

private fun readItem(item: StreamInfoItem, album: String?): FoundSong? {
    val link = readYouTubeLink(item.url)

    if (link !is PastedLink.Song) {
        return null
    }

    return FoundSong(
        videoId = link.videoId,
        title = item.name,
        artist = readArtist(item.uploaderName),
        album = album,
        seconds = readSeconds(item.duration),
    )
}

private const val ALBUM_ID_START = "OLAK5uy_"
private val albumTitleStart = Regex("^Album [–-] ")

private fun readPlaylistTitle(title: String): String = title.replace(albumTitleStart, "")

/** The channel of an official song is called "Artist - Topic". */
internal fun readArtist(channel: String?): String? =
    channel?.removeSuffix(" - Topic")?.takeIf { it.isNotBlank() }

private fun readSeconds(length: Long): Int? = length.takeIf { it > 0 }?.toInt()
