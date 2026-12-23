package app.musicapp.match

import app.musicapp.source.FoundSong
import app.musicapp.spotify.SpotifySong
import kotlin.math.abs

private const val MAX_DIFFERENCE_SECONDS = 10

/** A wrong song is worse than one more question, so every doubt means [Match.NotSure]. */
internal fun decide(song: SpotifySong, results: List<FoundSong>): Match {
    val possible = results
        .distinctBy { it.videoId }
        .map { Comparison(song, it) }
        .filter { it.isPossible }
        .sortedByDescending { it.agreements }

    if (possible.isEmpty()) {
        return Match.NothingFound
    }

    val songs = possible.map { it.result }
    val recording = findOneRecording(possible.filter { it.isClear })

    if (recording == null || isUnclear(song)) {
        return Match.NotSure(songs)
    }

    return Match.Sure(recording, others = songs - recording)
}

/**
 * Songs with exactly the same title win over the ones with small differences. If they have
 * different lengths, they are different recordings, and only the user knows the right one.
 */
private fun findOneRecording(clear: List<Comparison>): FoundSong? {
    val closest = clear.filter { it.hasSameFullTitle }.ifEmpty { clear }.map { it.result }
    val first = closest.firstOrNull() ?: return null
    val others = closest.drop(1)

    return first.takeIf { others.all { isLengthClose(first.seconds, it.seconds) } }
}

private fun isLengthClose(first: Int?, second: Int?): Boolean =
    first != null && second != null && abs(first - second) <= MAX_DIFFERENCE_SECONDS

/** What a Spotify song and one search result have in common. */
private class Comparison(song: SpotifySong, val result: FoundSong) {
    private val wanted = SongTitle(song.title)
    private val found = SongTitle(result.title)

    private val hasSameArtist = isSameArtist(song.artist, result.artist)
    private val hasSameTitle = isSameName(wanted.name, found.name)
    private val hasSimilarTitle = hasSameTitle || isPartOfOther(wanted.name, found.name)
    private val hasSameLength = isLengthClose(song.seconds, result.seconds)
    private val hasKnownGuests = found.guests.all { guest -> isKnownGuest(song, guest) }

    val hasSameFullTitle = isSameName(song.title, result.title)

    val isPossible = hasSameArtist || hasSimilarTitle

    val isClear = hasSameArtist && hasSameTitle && hasKnownGuests && (song.seconds == null || hasSameLength)

    /** The review screen shows the songs with more of them first. */
    val agreements = listOf(hasSameArtist, hasSameTitle, hasSimilarTitle).count { it }

    private fun isKnownGuest(song: SpotifySong, guest: String): Boolean {
        val guests = wanted.guests + splitPeople(song.artist.orEmpty())
        return guests.any { isSameName(it, guest) }
    }
}

private val repeatedTitles = setOf("intro", "outro", "interlude", "skit", "інтро", "интро", "вступ", "вступление")

/** The title and the artist do not always say which recording it is. */
private fun isUnclear(song: SpotifySong): Boolean {
    val title = SongTitle(song.title)

    // An artist can have an "Intro" on every album.
    if (plainText(title.name) in repeatedTitles) {
        return true
    }

    // Songs of a concert album often have usual titles. YouTube does not tell us the album.
    val album = " ${plainText(song.album.orEmpty())} "
    val restOfAlbum = album.replace(" ${plainText(title.beginning)} ", " ")

    return hasVersionWord(restOfAlbum) && title.additions.none(::hasVersionWord)
}
