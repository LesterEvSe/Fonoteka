package app.musicapp.match

import app.musicapp.source.FoundSong
import app.musicapp.spotify.SpotifySong

/**
 * One line of a table of cases.
 *
 * Spotify songs are written as "artist | title | album | length", YouTube results as
 * "artist | title | length". Missing fields are empty.
 */
class MatchCase(
    val name: String,
    val spotify: String,
    val youTube: List<String>,
    /** For example "sure 1", "ask 2, 1" (best first, the rest does not matter) or "nothing". */
    val expected: String,
) {
    fun run(): String? {
        val results = youTube.mapIndexed { index, line -> foundSong(index + 1, line) }
        val decision = describe(decide(spotifySong(spotify), results))

        if (decision == expected || decision.startsWith("$expected,")) {
            return null
        }

        return "$name: expected $expected, but got $decision"
    }

    private fun describe(match: Match): String = when (match) {
        is Match.Sure -> "sure ${match.song.videoId}"
        is Match.NotSure -> "ask " + match.songs.joinToString { it.videoId }
        Match.NothingFound -> "nothing"
    }
}

fun case(name: String, spotify: String, vararg youTube: String, expected: String) =
    MatchCase(name, spotify, youTube.toList(), expected)

fun spotifySong(line: String): SpotifySong {
    val fields = fields(line)

    return SpotifySong(
        title = fields[1]!!,
        artist = fields[0],
        album = fields.getOrNull(2),
        seconds = fields.getOrNull(3)?.let(::seconds),
        coverUrl = null,
        spotifyId = null,
    )
}

fun foundSong(number: Int, line: String): FoundSong {
    val fields = fields(line)

    return FoundSong(
        videoId = number.toString(),
        title = fields[1]!!,
        artist = fields[0],
        album = null,
        seconds = fields.getOrNull(2)?.let(::seconds),
    )
}

private fun fields(line: String): List<String?> = line.split("|").map { it.trim().ifEmpty { null } }

private fun seconds(length: String): Int {
    val (minutes, seconds) = length.split(":")
    return minutes.toInt() * 60 + seconds.toInt()
}
