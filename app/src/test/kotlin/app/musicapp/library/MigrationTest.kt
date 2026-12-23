package app.musicapp.library

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.musicapp.match.Match
import kotlinx.coroutines.runBlocking
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.Test
import kotlin.test.assertEquals

private val versionOneRows = arrayOf(
    "INSERT INTO tracks VALUES (7, 'Title a', 'Artist', NULL, 100, 'a.webm', 'a.jpg', 'READY', NULL, 0)",
    "INSERT INTO links VALUES ('YOUTUBE', 'a', 7, 1)",
    "INSERT INTO playlists VALUES (3, 'My list', 'YOUTUBE', 'PL1', 5, 2, 0, NULL)",
    "INSERT INTO playlist_tracks VALUES (3, 0, 7)",
)

/** Room itself compares the structure after a migration and refuses a wrong one. */
@RunWith(RobolectricTestRunner::class)
class MigrationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    private val track = Track(7, "Title a", "Artist", null, 100, "a.webm", "a.jpg", TrackState.READY)
    private val playlist =
        Playlist(3, "My list", Source.YOUTUBE, "PL1", lastSync = 5, hiddenSongs = 2, mustBeRead = false)

    private val expected = emptyMusicList.copy(
        tracks = listOf(track),
        links = listOf(TrackLink(Source.YOUTUBE, "a", 7, chosenByUser = true)),
        playlists = listOf(playlist),
        playlistTracks = listOf(PlaylistTrack(3, 0, 7)),
    )

    @Test
    fun `version 1 keeps all its music, and an import works`() = runBlocking {
        val file = context.getDatabasePath("music.db")
        file.parentFile!!.mkdirs()
        file.writeBytes(createOldDatabase(context, version = 1, *versionOneRows))

        val database = MusicDatabase.open(context)
        val library = Library(database)
        assertEquals(expected, library.readAll())

        val matches = Matches(database, library)
        SpotifyImport(database).save(listOf(spotifyPlaylist("Evening", "a")))
        matches.save(checkNotNull(matches.nextWaiting()), Match.Sure(song("a")))

        assertEquals(mapOf("Evening" to listOf("a")), database.spotifyLists())
        assertEquals(track, library.readAll().tracks.single())
        database.close()
    }

    @Test
    fun `a copy of version 1 can be restored`() = runBlocking {
        val copy = createOldDatabase(context, version = 1, *versionOneRows)
        val database = MusicDatabase.open(context)
        val library = Library(database)
        SpotifyImport(database).save(listOf(spotifyPlaylist("Evening", "x")))

        val list = LibraryBackup(context, database).readBytes(copy)
        assertEquals(expected, list)

        database.backup().replaceAll(list)
        assertEquals(expected, library.readAll())
        database.close()
    }
}
