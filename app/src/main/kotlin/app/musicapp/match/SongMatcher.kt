package app.musicapp.match

import app.musicapp.source.FoundSong
import app.musicapp.spotify.SpotifySong

/** Finds the song that belongs to a Spotify song. */
class SongMatcher(private val search: SongSearch) {
    /** Sends one search. Its exceptions are the ones of [SongSearch]. */
    suspend fun match(song: SpotifySong): Match = decide(song, search.findSongs(searchText(song)))
}

sealed interface Match {
    /** Can be downloaded without a question. The others are kept for a correction by the user. */
    data class Sure(val song: FoundSong, val others: List<FoundSong> = emptyList()) : Match

    /** Possible songs for the review screen, best first. There is at least one. */
    data class NotSure(val songs: List<FoundSong>) : Match

    data object NothingFound : Match
}

/** For example "Queen Bohemian Rhapsody", without "Remastered 2011". */
internal fun searchText(song: SpotifySong): String {
    val title = SongTitle(song.title)
    val words = listOfNotNull(song.artist, title.name) + title.guests

    return words.joinToString(" ")
}
