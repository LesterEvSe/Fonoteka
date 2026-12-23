package app.musicapp.library

import app.musicapp.source.FoundPlaylist
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class LibraryTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val database = openTestDatabase()
    private val library = Library(database)

    @AfterTest
    fun close() = database.close()

    @Test
    fun `the same link is added once`() = runBlocking {
        val first = library.addSong(song("a"))
        val second = library.addSong(song("a"))

        assertEquals(first, second)
        assertEquals(1, library.tracks.getAllWithVideo().size)
    }

    @Test
    fun `adding a known song does not change its state`() = runBlocking {
        library.addSong(song("a"))
        library.tracks.setReady(library.trackOf("a").id, "a.webm", "a.jpg")
        save(playlistOf("a", "b"))

        assertEquals(TrackState.READY, library.stateOf("a"))
        assertEquals(TrackState.QUEUED, library.stateOf("b"))
    }

    @Test
    fun `a song can be in a playlist twice, but it is one song`() = runBlocking {
        save(playlistOf("a", "a", "b"))

        assertEquals(listOf("a", "a", "b"), library.songsOf("PL1"))
        assertEquals(2, library.tracks.getAllWithVideo().size)
    }

    @Test
    fun `a song that left the playlist stays in the library`() = runBlocking {
        save(playlistOf("a", "b"))
        save(playlistOf("b"))

        assertEquals(listOf("b"), library.songsOf("PL1"))
        assertTrue(library.hasSong("a"))
    }

    @Test
    fun `an incomplete answer takes nothing out of the playlist`() = runBlocking {
        save(playlistOf("a", "b", "c"))
        save(playlistOf("d", "b", reported = 4))

        assertEquals(listOf("d", "b", "a", "c"), library.songsOf("PL1"))
    }

    @Test
    fun `a playlist is added once`() = runBlocking {
        library.addPlaylist("PL1", "My list")
        library.addPlaylist("PL1", "Other name")

        assertEquals("My list", library.playlists.getWaiting().single().name)
    }

    @Test
    fun `an interrupted song goes back to the queue and keeps its part`() = runBlocking {
        val files = MusicFiles(folder.root)
        library.addSong(song("a"))
        library.tracks.setState(library.trackOf("a").id, TrackState.DOWNLOADING)
        val part = File(files.audioFolder, "a.251-1-100.part").apply { writeText("half") }

        library.repair(files)

        assertEquals(TrackState.QUEUED, library.stateOf("a"))
        assertTrue(part.exists())
    }

    @Test
    fun `a finished file is found when the app stopped before saving the state`() = runBlocking {
        val files = MusicFiles(folder.root)
        library.addSong(song("a"))
        File(files.audioFolder, "a.webm").writeText("finished")

        library.repair(files)

        assertEquals(TrackState.READY, library.stateOf("a"))
        assertEquals("a.webm", library.trackOf("a").audioFile)
    }

    @Test
    fun `a song without its file is downloaded again`() = runBlocking {
        library.addSong(song("a"))
        library.tracks.setReady(library.trackOf("a").id, "a.webm", null)

        library.repair(MusicFiles(folder.root))

        assertEquals(TrackState.QUEUED, library.stateOf("a"))
    }

    @Test
    fun `only unused parts are deleted`() = runBlocking {
        val files = MusicFiles(folder.root)
        library.addSong(song("waiting"))
        library.addSong(song("ready"))
        val used = File(files.audioFolder, "waiting.251-1-100.part").apply { writeText("half") }
        val unused = File(files.audioFolder, "unknown.251-1-100.part").apply { writeText("half") }
        val leftover = File(files.audioFolder, "ready.140-1-100.part").apply { writeText("half") }
        val music = File(files.audioFolder, "ready.webm").apply { writeText("finished") }
        val unknownMusic = File(files.audioFolder, "unknown.webm").apply { writeText("finished") }

        library.repair(files)

        assertTrue(used.exists() && music.exists() && unknownMusic.exists())
        assertFalse(unused.exists() || leftover.exists())
    }

    private suspend fun save(found: FoundPlaylist) {
        library.addPlaylist("PL1", found.name)
        val playlist = checkNotNull(library.playlists.find(Source.YOUTUBE, "PL1"))
        library.savePlaylist(playlist, found, time = 1)
    }
}
