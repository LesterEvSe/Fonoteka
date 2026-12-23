package app.musicapp.source

import app.musicapp.match.SongSearch
import okhttp3.OkHttpClient
import org.schabi.newpipe.extractor.InfoItem
import org.schabi.newpipe.extractor.ListExtractor.InfoItemsPage
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeSearchQueryHandlerFactory.MUSIC_SONGS
import org.schabi.newpipe.extractor.stream.StreamInfoItem

/**
 * Searches YouTube Music with the NewPipeExtractor library. Only official songs are returned.
 *
 * A search is one request. The first one after the app starts needs one more, because the library
 * checks its version of YouTube Music.
 */
class YouTubeSearch(http: OkHttpClient) : SongSearch {
    init {
        NewPipe.init(NewPipeHttp(http))
    }

    override suspend fun findSongs(text: String): List<FoundSong> = askYouTube {
        val extractor = ServiceList.YouTube.getSearchExtractor(text, listOf(MUSIC_SONGS), "")
        extractor.fetchPage()

        readResults(extractor.initialPage)
    }
}

private fun readResults(page: InfoItemsPage<InfoItem>): List<FoundSong> {
    val songs = page.items.filterIsInstance<StreamInfoItem>().mapNotNull(::readSong)

    // If YouTube changes its answer, this must not look like "nothing found".
    if (songs.isEmpty() && page.errors.isNotEmpty()) {
        throw ReadingException("No search result is readable", isUnavailable = false, page.errors.first())
    }

    return songs
}

private fun readSong(item: StreamInfoItem): FoundSong? {
    val link = readYouTubeLink(item.url) as? PastedLink.Song ?: return null

    return FoundSong(
        videoId = link.videoId,
        title = item.name,
        artist = readArtist(item.uploaderName),
        album = null,
        seconds = item.duration.takeIf { it > 0 }?.toInt(),
    )
}
