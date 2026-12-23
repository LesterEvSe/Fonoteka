package app.musicapp.match

import app.musicapp.source.FoundSong

/** Finds songs by text. The matching does not know which site answers. */
fun interface SongSearch {
    /**
     * Returns official songs, best first, or an empty list.
     *
     * Can throw the same exceptions as [app.musicapp.source.PlaylistReader].
     */
    suspend fun findSongs(text: String): List<FoundSong>
}
