package app.musicapp.ui

import app.musicapp.library.Track
import java.text.Collator

/** Songs whose title or artist contains the text. Letter case does not matter, also for Cyrillic. */
fun searchSongs(songs: List<Track>, query: String): List<Track> {
    val wanted = query.trim()

    if (wanted.isEmpty()) {
        return songs
    }

    return songs.filter { song ->
        val inTitle = song.title.contains(wanted, ignoreCase = true)
        val inArtist = song.artist?.contains(wanted, ignoreCase = true) == true

        inTitle || inArtist
    }
}

/** Alphabetical order of the user's language. */
fun sortByTitle(songs: List<Track>): List<Track> {
    val alphabet = Collator.getInstance()
    return songs.sortedWith { first, second -> alphabet.compare(first.title, second.title) }
}
