package app.musicapp.library

import androidx.room.withTransaction
import app.musicapp.spotify.SpotifyItem
import app.musicapp.spotify.SpotifySong
import app.musicapp.spotify.SpotifyType
import java.time.Clock
import java.util.UUID

data class ImportResult(
    val newPlaylists: Int,
    val newSongs: Int,
)

/**
 * Saves what was read from Spotify. Sync then searches for the new songs.
 *
 * A newer file only adds. Known songs keep their matches and the choices of the user.
 */
class SpotifyImport(private val database: MusicDatabase, private val clock: Clock = Clock.systemUTC()) {
    private val imports = database.imports()
    private val playlists = database.playlists()

    private class NewList(val name: String, val songIds: List<String>)

    private class KnownList(val playlist: Playlist, val songIds: List<String>)

    /** Saved completely or not at all. An item without songs is skipped. */
    suspend fun save(items: List<SpotifyItem>): ImportResult = database.withTransaction {
        val songs = items.flatMap { it.songs }.map(::createSong).distinctBy { it.id }
        val newSongs = imports.insertNewSongs(songs).count { it != -1L }

        val lists = items
            .filter { it.type == SpotifyType.PLAYLIST && it.songs.isNotEmpty() }
            .map { item -> NewList(item.name, item.songs.map(::idOf)) }
        val newPlaylists = lists.groupBy { it.name }.values.sumOf { savePlaylists(it) }

        ImportResult(newPlaylists, newSongs)
    }

    /** Takes all playlists with one name. Returns how many of them are new. */
    private suspend fun savePlaylists(lists: List<NewList>): Int {
        val known = imports.findPlaylists(lists.first().name).map { KnownList(it, imports.getSongIds(it.id)) }
        val pairs = pairUp(lists, known)

        for (list in lists) {
            val old = pairs[list]
            val playlistId = old?.playlist?.id ?: createPlaylist(list.name)
            val missing = old?.songIds.orEmpty() - list.songIds.toSet()

            saveRows(playlistId, list.songIds + missing)
        }

        return lists.size - pairs.size
    }

    /**
     * Playlists in the file have no ID, and several can have the same name. Then the ones with the
     * most common songs belong together.
     */
    private fun pairUp(lists: List<NewList>, known: List<KnownList>): Map<NewList, KnownList> {
        val possible = lists.flatMap { list -> known.map { list to it } }
        val bestFirst = possible.sortedByDescending { (list, old) -> old.songIds.intersect(list.songIds.toSet()).size }
        val pairs = mutableMapOf<NewList, KnownList>()

        for ((list, old) in bestFirst) {
            if (list !in pairs && old !in pairs.values) {
                pairs[list] = old
            }
        }

        return pairs
    }

    private suspend fun createPlaylist(name: String): Long {
        val playlist = Playlist(
            name = name,
            source = Source.SPOTIFY,
            sourceId = UUID.randomUUID().toString(),
            mustBeRead = false,
        )

        return playlists.insert(playlist)
    }

    private suspend fun saveRows(playlistId: Long, songIds: List<String>) {
        val rows = songIds.mapIndexed { position, songId -> ImportedPlaylistSong(playlistId, position, songId) }

        imports.clearRows(playlistId)
        imports.insertRows(rows)
        playlists.clearRows(playlistId)
        imports.showMatched(playlistId)
        playlists.setRead(playlistId, clock.millis())
    }

    private fun createSong(song: SpotifySong) = ImportedSong(
        id = idOf(song),
        title = song.title,
        artist = song.artist,
        album = song.album,
        seconds = song.seconds,
        coverUrl = song.coverUrl,
    )

    /** The user's own files have no ID in Spotify. */
    private fun idOf(song: SpotifySong): String {
        val names = listOf(song.title, song.artist.orEmpty(), song.album.orEmpty())
        return song.spotifyId ?: names.joinToString("\n")
    }
}
