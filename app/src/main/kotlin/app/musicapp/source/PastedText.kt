package app.musicapp.source

import app.musicapp.source.PastedLink.NotSupported
import app.musicapp.source.PastedLink.Reason
import app.musicapp.spotify.isSpotifyLink

/** One link from the text field, as the user wrote it. */
data class PastedLine(
    val text: String,
    val link: PastedLink,
)

private val spaces = Regex("""\s+""")
private val linkStart = Regex("""^(https?://|www\.|m\.|music\.|youtu|spotify:|open\.spotify)""", RegexOption.IGNORE_CASE)

/** Splits the text into links. A shared line can also have a title before the link. */
fun readPastedText(text: String): List<PastedLine> {
    val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }

    return lines.flatMap(::readLine)
}

private fun readLine(line: String): List<PastedLine> {
    val links = line.split(spaces).filter { linkStart.containsMatchIn(it) }

    if (links.isEmpty()) {
        return listOf(PastedLine(line, NotSupported(Reason.NOT_A_LINK)))
    }

    return links.map { PastedLine(it, readLink(it)) }
}

private fun readLink(text: String): PastedLink {
    if (isSpotifyLink(text)) {
        return NotSupported(Reason.SPOTIFY)
    }

    return readYouTubeLink(text)
}
