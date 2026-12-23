package app.musicapp.source

import app.musicapp.source.PastedLink.NotSupported
import app.musicapp.source.PastedLink.Reason
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

private val videoIdPattern = Regex("[A-Za-z0-9_-]{11}")
private val playlistIdPattern = Regex("[A-Za-z0-9_-]{13,}")

private val youTubeHosts = setOf("youtube.com", "www.youtube.com", "m.youtube.com", "music.youtube.com")
private val pathsWithVideo = setOf("shorts", "live", "embed", "v")
private val listsWithSignIn = setOf("LL", "LM", "WL")

/** Recognises YouTube and YouTube Music links. Works without internet. */
internal fun readYouTubeLink(text: String): PastedLink {
    val address = if ("://" in text) text else "https://$text"
    val url = address.toHttpUrlOrNull() ?: return NotSupported(Reason.NOT_A_LINK)

    if (url.host == "youtu.be") {
        return songOrProblem(url.pathSegments.first())
    }

    if (url.host !in youTubeHosts) {
        return NotSupported(Reason.NOT_A_LINK)
    }

    return readYouTubePage(url)
}

/** A song opened from a playlist has both IDs in its link. We take only the song. */
private fun readYouTubePage(url: HttpUrl): PastedLink {
    val page = url.pathSegments.first()
    val video = url.queryParameter("v")
    val list = url.queryParameter("list")

    return when {
        page == "watch" && video != null -> songOrProblem(video)
        page in pathsWithVideo && url.pathSize > 1 -> songOrProblem(url.pathSegments[1])
        page == "playlist" && list != null -> playlistOrProblem(list)
        else -> NotSupported(Reason.OTHER_YOUTUBE_PAGE)
    }
}

private fun songOrProblem(videoId: String): PastedLink {
    if (!videoIdPattern.matches(videoId)) {
        return NotSupported(Reason.NOT_A_LINK)
    }

    return PastedLink.Song(videoId)
}

/** YouTube Music adds "VL" to some playlist IDs. Without it the same playlist has one ID. */
private fun playlistOrProblem(list: String): PastedLink {
    val playlistId = list.removePrefix("VL")

    return when {
        playlistId in listsWithSignIn -> NotSupported(Reason.NEEDS_SIGN_IN)
        playlistId.startsWith("RD") -> NotSupported(Reason.ENDLESS_MIX)
        !playlistIdPattern.matches(playlistId) -> NotSupported(Reason.NOT_A_LINK)
        else -> PastedLink.Playlist(playlistId)
    }
}
