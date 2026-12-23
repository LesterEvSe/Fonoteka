package app.musicapp.library

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class RestoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val files by lazy { MusicFiles(folder.root) }

    /** Copies of the files on the disk before every command. A killed app leaves exactly such files. */
    private val killedAt = mutableListOf<String>()
    private var isWatching = false

    private val database = Room.databaseBuilder(context, MusicDatabase::class.java, "music.db")
        .setQueryCallback({ _, _ -> copyFilesOnDisk() }, { it.run() })
        .build()
    private val library = Library(database)
    private val backup = LibraryBackup(context, database)

    @AfterTest
    fun close() = database.close()

    @Test
    fun `restores into an empty library`() = runBlocking {
        val copy = createCopy()
        library.replaceAll(copy, files)

        assertEquals(listOf("one", "two", "one"), library.songsOf("PL1"))
        assertEquals("Title one", library.trackOf("one").title)
        assertEquals(copy.links.toSet(), library.readAll().links.toSet())
        assertEquals(copy.playlists, library.readAll().playlists)
    }

    @Test
    fun `replaces a full library`() = runBlocking {
        val copy = createCopy()
        fillWithOtherMusic()
        library.replaceAll(copy, files)

        assertEquals(copy.tracks.size, library.readAll().tracks.size)
        assertEquals(listOf("one", "two", "one"), library.songsOf("PL1"))
        assertTrue(!library.hasSong("old1") && !library.hasPlaylist("PL2"))
    }

    @Test
    fun `restores imported songs with their matches, instead of another import`() = runBlocking {
        database.fillImport()
        val copied = database.dump()
        val copy = backup.readBytes(backup.saveBytes())

        SpotifyImport(database).save(listOf(spotifyPlaylist("Other", "x", "sure")))
        Matches(database, library).choose("unsure", song("c"))
        library.replaceAll(copy, files)

        assertEquals(copied, database.dump())
        assertEquals("waiting", Matches(database, library).nextWaiting()?.id)
    }

    @Test
    fun `new songs can be added after a restore`() = runBlocking {
        library.replaceAll(createCopy(), files)
        library.addSong(song("new"))

        assertEquals("Title new", library.trackOf("new").title)
        assertEquals("Title one", library.trackOf("one").title)
    }

    @Test
    fun `missing songs return to the queue, and files on the phone are used again`() = runBlocking {
        val copy = createCopy()
        val music = saveFile("one.webm")
        val cover = saveFile("one.jpg", files.coverFolder)
        val unknown = saveFile("unknown.webm")
        saveFile("three.webm")

        library.replaceAll(copy, files)

        assertEquals(TrackState.READY, library.stateOf("one"))
        assertEquals("one.jpg", library.trackOf("one").coverFile)
        assertEquals(TrackState.QUEUED, library.stateOf("two"))

        // The copy did not know that this song was downloaded, and its cover is missing.
        assertEquals(TrackState.READY, library.stateOf("three"))
        assertEquals("three.webm", library.trackOf("three").audioFile)
        assertNull(library.trackOf("three").coverFile)

        assertTrue(music.exists() && cover.exists() && unknown.exists())
    }

    @Test
    fun `a song saved in another format than in the copy can be played`() = runBlocking {
        val copy = createCopy()
        saveFile("one.m4a")

        library.replaceAll(copy, files)

        assertEquals(TrackState.READY, library.stateOf("one"))
        assertEquals("one.m4a", library.trackOf("one").audioFile)
    }

    @Test
    fun `a kill at any moment leaves the old or the new library`() = runBlocking {
        val copy = createCopy()
        fillWithOtherMusic()
        val old = database.dump()

        isWatching = true
        library.replaceAll(copy, files)
        copyFilesOnDisk()
        isWatching = false

        val new = database.dump()
        val found = killedAt.map(::openAfterKill)

        // Everything changes in one moment. Room itself asks something after that, so there can be
        // several moments with the new library.
        val names = found.map { state ->
            when (state) {
                old -> "old"
                new -> "new"
                else -> "mixed"
            }
        }
        val commands = names.count { it == "old" }

        assertEquals(List(commands) { "old" } + List(names.size - commands) { "new" }, names)
        assertEquals("new", names.last())
        assertTrue(commands > 10, "Only $commands moments were tested")
    }

    @Test
    fun `an error in the middle leaves the old library`() = runBlocking {
        fillWithOtherMusic()
        val old = database.dump()

        val lostSong = PlaylistTrack(playlistId = 1, position = 0, trackId = 999)
        val playlist = Playlist(id = 1, name = "My list", source = Source.YOUTUBE, sourceId = "PL1")
        val broken = emptyMusicList.copy(playlists = listOf(playlist), playlistTracks = listOf(lostSong))

        assertFails { library.replaceAll(broken, files) }
        assertEquals(old, database.dump())
    }

    /** Song "one" and "two" were downloaded, "three" was not. Leaves the library empty. */
    private suspend fun createCopy(): MusicList {
        library.addPlaylist("PL1", "My list")
        val playlist = checkNotNull(library.playlists.find(Source.YOUTUBE, "PL1"))
        library.savePlaylist(playlist, playlistOf("one", "two", "one"), time = 1)
        library.addSong(song("three"))

        library.tracks.setReady(library.trackOf("one").id, "one.webm", "one.jpg")
        library.tracks.setReady(library.trackOf("two").id, "two.webm", "two.jpg")
        library.tracks.setCover(library.trackOf("three").id, "three.jpg")

        val copy = backup.readBytes(backup.saveBytes())
        database.backup().replaceAll(emptyMusicList)

        return copy
    }

    private suspend fun fillWithOtherMusic() {
        library.addPlaylist("PL2", "Other list")
        val playlist = checkNotNull(library.playlists.find(Source.YOUTUBE, "PL2"))
        library.savePlaylist(playlist, playlistOf("old1", "old2"), time = 1)
        library.addSong(song("old3"))
    }

    private fun saveFile(name: String, place: File = files.audioFolder): File =
        File(place, name).apply { writeText("finished") }

    /** Room can call it from two threads. */
    @Synchronized
    private fun copyFilesOnDisk() {
        if (!isWatching) {
            return
        }

        val name = "killed-${killedAt.size}.db"

        for (ending in listOf("", "-wal")) {
            val original = context.getDatabasePath("music.db$ending")
            original.copyTo(context.getDatabasePath(name + ending))
        }

        killedAt += name
    }

    private fun openAfterKill(name: String): Map<String, Set<List<String?>>> {
        val opened = MusicDatabase.open(context, name)

        try {
            return opened.dump()
        } finally {
            opened.close()
        }
    }
}
