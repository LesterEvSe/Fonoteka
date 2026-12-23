package app.musicapp.library

import app.musicapp.match.Match
import app.musicapp.spotify.SpotifyItem
import kotlinx.coroutines.runBlocking
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class SpotifyImportTest {
    private val database = openTestDatabase()
    private val library = Library(database)
    private val matches = Matches(database, library)
    private val import = SpotifyImport(database)

    @AfterTest
    fun close() = database.close()

    @Test
    fun `saves playlists, and a repeated song once`() = runBlocking {
        val result = save(spotifyPlaylist("One", "a", "b", "a"), spotifyPlaylist("Two", "b", "c"))

        assertEquals(ImportResult(newPlaylists = 2, newSongs = 3), result)
        assertEquals(mapOf("One" to listOf("a", "b", "a"), "Two" to listOf("b", "c")), importedLists())
        assertEquals(listOf("a", "b", "c"), library.readAll().importedSongs.map { it.id })
        assertEquals(emptyList(), library.readAll().tracks)
    }

    @Test
    fun `an item without songs adds nothing`() = runBlocking {
        val link = spotifyPlaylist("Only a name").copy(spotifyId = "x")

        assertEquals(ImportResult(0, 0), save(link, spotifyPlaylist("Empty")))
        assertTrue(library.readAll().isEmpty)
    }

    @Test
    fun `songs without an ID are recognised by title, artist and album`() = runBlocking {
        val song = spotifySong("a").copy(spotifyId = null)
        val otherAlbum = song.copy(album = "Live")
        val noAlbum = song.copy(album = null)

        assertEquals(3, save(spotifyPlaylist("One", listOf(song, otherAlbum, noAlbum, song))).newSongs)
        assertEquals(0, save(spotifyPlaylist("One", listOf(song, otherAlbum, noAlbum, song))).newSongs)
    }

    @Test
    fun `the same file again changes nothing`() = runBlocking {
        val file = arrayOf(spotifyPlaylist("One", "a", "b", "a"), spotifyPlaylist("Two", "c"))
        save(*file)
        decideAll()
        val before = database.dump() - "playlists"

        assertEquals(ImportResult(0, 0), save(*file))
        assertEquals(before, database.dump() - "playlists")
        assertEquals(listOf("One", "Two"), library.readAll().playlists.map { it.name })
    }

    @Test
    fun `a newer file adds only new songs and takes nothing away`() = runBlocking {
        save(spotifyPlaylist("One", "a", "b", "c"))
        decideAll()

        val result = save(spotifyPlaylist("One", "new", "c", "a"), spotifyPlaylist("Two", "a"))

        assertEquals(ImportResult(newPlaylists = 1, newSongs = 1), result)
        assertEquals(mapOf("One" to listOf("new", "c", "a", "b"), "Two" to listOf("a")), importedLists())
        assertEquals(mapOf("One" to listOf("c", "a", "b"), "Two" to listOf("a")), database.spotifyLists())
        assertEquals("new", matches.nextWaiting()?.id)
    }

    @Test
    fun `a newer file does not ask again about decided songs`() = runBlocking {
        save(spotifyPlaylist("One", "chosen", "rejected", "waiting"))
        matches.choose("chosen", song("other"))
        matches.reject("rejected")

        save(spotifyPlaylist("One", "chosen", "rejected", "waiting"))

        val states = library.readAll().importedSongs.associate { it.id to it.state }
        assertEquals(MatchState.MATCHED, states["chosen"])
        assertEquals(MatchState.REJECTED, states["rejected"])
        assertEquals(MatchState.WAITING, states["waiting"])
        assertTrue(library.readAll().links.single { it.source == Source.SPOTIFY }.chosenByUser)
        assertEquals(mapOf("One" to listOf("other")), database.spotifyLists())
    }

    @Test
    fun `playlists with the same name stay apart, also in another order`() = runBlocking {
        save(spotifyPlaylist("Mix", "a", "b"), spotifyPlaylist("Mix", "c", "d", "e"))
        assertEquals(listOf(listOf("a", "b"), listOf("c", "d", "e")), listsNamed("Mix"))

        val result = save(
            spotifyPlaylist("Mix", "x"),
            spotifyPlaylist("Mix", "c", "d", "e", "f"),
            spotifyPlaylist("Mix", "b", "a"),
        )

        assertEquals(1, result.newPlaylists)
        assertEquals(listOf(listOf("b", "a"), listOf("c", "d", "e", "f"), listOf("x")), listsNamed("Mix"))
    }

    @Test
    fun `a renamed playlist is a new one, and its songs are not searched again`() = runBlocking {
        save(spotifyPlaylist("Old name", "a", "b"))
        decideAll()

        val result = save(spotifyPlaylist("New name", "a", "b"))

        assertEquals(ImportResult(newPlaylists = 1, newSongs = 0), result)
        assertEquals(mapOf("Old name" to listOf("a", "b"), "New name" to listOf("a", "b")), database.spotifyLists())
    }

    @Test
    fun `YouTube is never asked about a Spotify playlist`() = runBlocking {
        library.addPlaylist("PL1", "My list")
        save(spotifyPlaylist("Evening", "a"))
        library.checkEverythingAgain()

        assertEquals(listOf("PL1"), library.playlists.getWaiting().map { it.sourceId })
        assertFalse(library.readAll().playlists.single { it.source == Source.SPOTIFY }.mustBeRead)
    }

    @Test
    fun `an error in the middle saves nothing`() = runBlocking {
        database.openHelper.writableDatabase.execSQL(
            """
            CREATE TRIGGER stop BEFORE INSERT ON imported_playlist_songs WHEN NEW.position = 1
            BEGIN SELECT RAISE(ABORT, 'stop'); END
            """,
        )

        assertFails { save(spotifyPlaylist("One", "a", "b")) }
        assertTrue(library.readAll().isEmpty)
    }

    private suspend fun save(vararg items: SpotifyItem): ImportResult = import.save(items.toList())

    /** Every waiting song gets the YouTube song with the same name. */
    private suspend fun decideAll() {
        while (true) {
            val next = matches.nextWaiting() ?: break
            matches.save(next, Match.Sure(song(next.id)))
        }
    }

    private suspend fun importedLists(): Map<String, List<String>> =
        library.readAll().playlists.associate { it.name to database.imports().getSongIds(it.id) }

    private suspend fun listsNamed(name: String): List<List<String>> =
        database.imports().findPlaylists(name).map { database.imports().getSongIds(it.id) }
}
