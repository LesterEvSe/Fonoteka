package app.musicapp.download

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.musicapp.library.Library
import app.musicapp.library.Matches
import app.musicapp.library.MusicFiles
import app.musicapp.library.MusicList
import app.musicapp.library.Problem
import app.musicapp.library.Source
import app.musicapp.library.TrackState
import app.musicapp.library.openTestDatabase
import app.musicapp.library.playlistOf
import app.musicapp.library.song
import app.musicapp.library.songsOf
import app.musicapp.library.stateOf
import app.musicapp.library.trackOf
import app.musicapp.match.SongMatcher
import app.musicapp.source.AudioNotFoundException
import app.musicapp.source.FakeReader
import app.musicapp.source.FoundSong
import app.musicapp.source.ReadingException
import app.musicapp.source.SongUnavailableException
import app.musicapp.source.YouTubeRefusedException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.SocketEffect
import okhttp3.OkHttpClient
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.util.concurrent.CountDownLatch
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Uses the real database, files and downloader. Only YouTube is replaced. */
@RunWith(RobolectricTestRunner::class)
class SyncRunTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val database = openTestDatabase()
    private val library = Library(database)
    private val reader = FakeReader()
    private val audio = FakeAudio()
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val pause = SyncPause(context.getSharedPreferences("pause", Context.MODE_PRIVATE))
    private val files by lazy { MusicFiles(folder.root) }

    private var isNetworkAllowed = true
    private var freeSpace = Long.MAX_VALUE
    private var waits = 0

    @BeforeTest
    fun start() = audio.start()

    @AfterTest
    fun stop() {
        audio.stop()
        database.close()
    }

    @Test
    fun `downloads a playlist, and the second sync downloads nothing`() = runBlocking {
        addPlaylist("a", "b", "c", hidden = 1)

        assertEquals(SyncResult.FINISHED, createRun().run())
        assertEquals(listOf("a.webm", "b.webm", "c.webm"), audioFiles())
        assertContentEquals(audio.expectedBytes, File(files.audioFolder, "a.webm").readBytes())
        assertEquals(listOf("a", "b", "c"), audio.asked)
        assertEquals(2, waits)

        library.playlists.readAllAgain()
        assertEquals(SyncResult.FINISHED, createRun().run())
        assertEquals(3, audio.asked.size)
        assertEquals(2, reader.asked.size)
    }

    @Test
    fun `the download fills only the missing details`() = runBlocking {
        library.addSong(FoundSong("noTitle", title = "noTitle", artist = null, album = null, seconds = null))
        library.addSong(FoundSong("known", title = "My title", artist = "My artist", album = null, seconds = null))
        createRun().run()

        val untitled = library.trackOf("noTitle")
        val known = library.trackOf("known")

        assertEquals(listOf("Real title", "Real artist", 205), listOf(untitled.title, untitled.artist, untitled.seconds))
        assertEquals(listOf("My title", "My artist", 205), listOf(known.title, known.artist, known.seconds))
    }

    @Test
    fun `a song in two places is downloaded once`() = runBlocking {
        library.addSong(song("a"))
        addPlaylist("a", "b", "a")
        createRun().run()

        assertEquals(listOf("a", "b"), audio.asked)
        assertEquals(listOf("a", "b", "a"), library.songsOf("PL1"))
    }

    @Test
    fun `a new song in the playlist is downloaded alone`() = runBlocking {
        addPlaylist("a")
        createRun().run()

        reader.playlists["PL1"] = playlistOf("a", "b")
        library.playlists.readAllAgain()
        createRun().run()

        assertEquals(listOf("a", "b"), audio.asked)
    }

    @Test
    fun `a refusal stops the whole queue, and no song becomes unavailable`() = runBlocking {
        addPlaylist("a", "b", "c")
        audio.errors["b"] = YouTubeRefusedException("HTTP 429")

        assertEquals(SyncResult.PAUSED, createRun().run())
        assertEquals(listOf("a", "b"), audio.asked)
        assertEquals(1, audio.sessionsForgotten)
        assertEquals(PauseReason.REFUSED, pause.current.value?.reason)
        assertEquals(TrackState.QUEUED, library.stateOf("b"))

        audio.errors.clear()
        assertEquals(SyncResult.FINISHED, createRun().run())
        assertEquals(listOf("a", "b", "c", "b"), audio.asked)
        assertNull(pause.current.value)
    }

    @Test
    fun `a song that is always refused does not hold up the others`() = runBlocking {
        library.addSong(song("bad"))
        library.addSong(song("good"))
        audio.errors["bad"] = YouTubeRefusedException("HTTP 403 for the audio file")

        repeat(3) { createRun().run() }

        assertEquals(TrackState.READY, library.stateOf("good"))
        assertEquals(TrackState.QUEUED, library.stateOf("bad"))
    }

    @Test
    fun `a refusal in the middle of a file continues later with a new link`() = runBlocking {
        library.addSong(song("a"))
        var requests = 0
        audio.onDownload = {
            requests += 1
            if (requests == 2) MockResponse(code = 403) else null
        }

        assertEquals(SyncResult.PAUSED, createRun().run())
        assertEquals(emptyList(), audioFiles())
        assertEquals(1000, partFiles().single().length())

        assertEquals(SyncResult.FINISHED, createRun().run())
        assertEquals(listOf("a", "a"), audio.asked)
        assertEquals(4, requests)
        assertContentEquals(audio.expectedBytes, File(files.audioFolder, "a.webm").readBytes())
    }

    @Test
    fun `a refusal while reading a playlist also stops the queue`() = runBlocking {
        library.addSong(song("a"))
        addPlaylist("b")
        reader.errors["PL1"] = YouTubeRefusedException("CAPTCHA")

        assertEquals(SyncResult.PAUSED, createRun().run())
        assertEquals(emptyList(), audio.asked)
        assertEquals(1, library.playlists.getWaiting().size)
    }

    @Test
    fun `a playlist that is always refused does not hold up songs and other playlists`() = runBlocking {
        addPlaylist("never")
        reader.errors["PL1"] = YouTubeRefusedException("HTTP 403")
        reader.playlists["PL2"] = playlistOf("b")
        library.addPlaylist("PL2", "Other list")
        library.addSong(song("a"))

        assertEquals(SyncResult.PAUSED, createRun().run())
        assertEquals(SyncResult.PAUSED, createRun().run())
        assertEquals(listOf("a.webm", "b.webm"), audioFiles())

        reader.errors.clear()
        assertEquals(SyncResult.FINISHED, createRun().run())
        assertEquals(listOf("never"), library.songsOf("PL1"))
        assertNull(library.playlists.find(Source.YOUTUBE, "PL1")?.problem)
    }

    @Test
    fun `a stopped download leaves no song and continues later`() = runBlocking {
        library.addSong(song("a"))
        library.addSong(song("b"))
        val isWaiting = CountDownLatch(1)
        var requests = 0
        audio.onDownload = {
            requests += 1

            if (requests == 2) {
                isWaiting.countDown()
                MockResponse.Builder().onResponseStart(SocketEffect.Stall).build()
            } else {
                null
            }
        }

        val run = launch(Dispatchers.Default) { createRun().run() }
        isWaiting.await()
        run.cancelAndJoin()

        assertEquals(emptyList(), audioFiles())
        assertEquals(TrackState.QUEUED, library.stateOf("a"))
        assertEquals(0, library.trackOf("a").attempts)

        assertEquals(SyncResult.FINISHED, createRun().run())
        assertEquals(listOf("a.webm", "b.webm"), audioFiles())
        assertEquals(emptyList(), partFiles())
        assertContentEquals(audio.expectedBytes, File(files.audioFolder, "a.webm").readBytes())
    }

    @Test
    fun `lost Wi-Fi is not a failed try of the song`() = runBlocking {
        library.addSong(song("a"))
        audio.errors["a"] = lostConnection()
        isNetworkAllowed = false

        assertEquals(SyncResult.TRY_AGAIN_SOON, createRun().run())
        assertEquals(TrackState.QUEUED, library.stateOf("a"))
        assertEquals(0, library.trackOf("a").attempts)
    }

    @Test
    fun `a song that always loses the connection does not hold up the others`() = runBlocking {
        library.addSong(song("bad"))
        library.addSong(song("good"))
        audio.errors["bad"] = lostConnection()

        repeat(6) { createRun().run() }

        assertEquals(TrackState.READY, library.stateOf("good"))
        assertEquals(TrackState.FAILED, library.stateOf("bad"))
        assertEquals(Problem.NO_CONNECTION, library.trackOf("bad").problem)
        assertEquals(SyncResult.FINISHED, createRun().run())
    }

    @Test
    fun `a removed song is marked and the queue goes on`() = runBlocking {
        library.addSong(song("removed"))
        library.addSong(song("strange"))
        library.addSong(song("good"))
        audio.errors["removed"] = SongUnavailableException("removed")
        audio.errors["strange"] = AudioNotFoundException("no links")

        assertEquals(SyncResult.FINISHED, createRun().run())
        assertEquals(TrackState.UNAVAILABLE, library.stateOf("removed"))
        assertEquals(TrackState.FAILED, library.stateOf("strange"))
        assertEquals(TrackState.READY, library.stateOf("good"))
    }

    @Test
    fun `the next sync tries failed songs again, but not removed ones`() = runBlocking {
        library.addSong(song("removed"))
        library.addSong(song("strange"))
        audio.errors["removed"] = SongUnavailableException("removed")
        audio.errors["strange"] = AudioNotFoundException("no links")
        createRun().run()

        library.tracks.putBackInQueue(listOf(TrackState.FAILED))
        createRun().run()
        assertEquals(listOf("removed", "strange", "strange"), audio.asked)

        audio.errors.clear()
        library.tracks.retry(library.trackOf("removed").id)
        createRun().run()
        assertEquals(TrackState.READY, library.stateOf("removed"))
    }

    @Test
    fun `an unexpected error concerns only one song`() = runBlocking {
        library.addSong(song("a"))
        library.addSong(song("b"))
        audio.errors["a"] = NullPointerException()

        assertEquals(SyncResult.FINISHED, createRun().run())
        assertEquals(TrackState.FAILED, library.stateOf("a"))
        assertEquals(TrackState.READY, library.stateOf("b"))
    }

    @Test
    fun `many failures in a row pause the queue`() = runBlocking {
        for (number in 1..12) {
            library.addSong(song("s$number"))
            audio.errors["s$number"] = AudioNotFoundException("YouTube changed")
        }

        assertEquals(SyncResult.PAUSED, createRun().run())
        assertEquals(10, audio.asked.size)
        assertEquals(PauseReason.NOT_WORKING, pause.current.value?.reason)
    }

    @Test
    fun `stops when the phone is full`() = runBlocking {
        library.addSong(song("a"))
        freeSpace = 1000

        assertEquals(SyncResult.PAUSED, createRun().run())
        assertEquals(PauseReason.NO_SPACE, pause.current.value?.reason)
        assertEquals(TrackState.QUEUED, library.stateOf("a"))
        assertEquals(emptyList(), audioFiles() + partFiles().map { it.name })
    }

    @Test
    fun `a song that is too big does not hold up the smaller ones`() = runBlocking {
        library.addSong(song("big"))
        library.addSong(song("small"))
        audio.sizes["big"] = 900L * 1024 * 1024
        freeSpace = 1000L * 1024 * 1024

        repeat(2) { createRun().run() }

        assertEquals(TrackState.READY, library.stateOf("small"))
        assertEquals(TrackState.QUEUED, library.stateOf("big"))
    }

    @Test
    fun `a playlist that cannot be read keeps its songs`() = runBlocking {
        addPlaylist("a", "b")
        createRun().run()

        val badAnswers = listOf(
            { reader.errors["PL1"] = ReadingException("private", isUnavailable = true) },
            { reader.errors["PL1"] = ReadingException("changed", isUnavailable = false) },
            { reader.errors["PL1"] = lostConnection() },
            { reader.playlists["PL1"] = playlistOf(hidden = 2) },
            { reader.playlists["PL1"] = playlistOf(reported = 2) },
            { reader.playlists["PL1"] = playlistOf(reported = null) },
        )

        for (makeBad in badAnswers) {
            reader.errors.clear()
            makeBad()
            library.playlists.readAllAgain()
            createRun().run()

            assertEquals(listOf("a", "b"), library.songsOf("PL1"))
        }

        assertEquals(2, audio.asked.size)
    }

    @Test
    fun `a stopped reading says nothing about the playlist`() = runBlocking {
        addPlaylist("a")
        reader.beforeAnswer = { currentCoroutineContext().cancel() }

        for (error in listOf(lostConnection(), ReadingException("half an answer", isUnavailable = false))) {
            reader.errors["PL1"] = error
            launch(Dispatchers.Default) { createRun().run() }.join()

            assertNull(library.playlists.getWaiting().single().problem)
        }
    }

    @Test
    fun `a playlist without connection is read again later`() = runBlocking {
        addPlaylist("a")
        reader.errors["PL1"] = lostConnection()
        assertEquals(SyncResult.TRY_AGAIN_SOON, createRun().run())

        reader.errors.clear()
        assertEquals(SyncResult.FINISHED, createRun().run())
        assertTrue(library.playlists.getWaiting().isEmpty())
        assertEquals(listOf("a.webm"), audioFiles())
    }

    @Test
    fun `two runs at the same time download every song once`() = runBlocking {
        addPlaylist("a", "b", "c")
        val run = createRun()

        val first = launch(Dispatchers.IO) { run.run() }
        val second = launch(Dispatchers.IO) { run.run() }
        first.join()
        second.join()

        assertEquals(listOf("a", "b", "c"), audio.asked)
    }

    @Test
    fun `a restore waits for the stopped download, so its file does not get to another song`() = runBlocking {
        library.addSong(song("new"))
        val copy = library.readAll()
        library.replaceAll(copy.copy(tracks = emptyList(), links = emptyList()), files)
        library.addSong(song("old"))
        library.replaceAll(withFirstId(library.readAll()), files)

        val started = CountDownLatch(1)
        val canContinue = CountDownLatch(1)
        audio.onDownload = {
            started.countDown()
            canContinue.await()
            null
        }

        val run = createRun()
        val download = launch(Dispatchers.IO) { run.run() }
        started.await()

        val restore = launch(Dispatchers.IO) { run.replaceLibrary(withFirstId(copy)) }
        delay(200)
        assertTrue(library.hasSong("old"))

        canContinue.countDown()
        download.join()
        restore.join()

        assertEquals(TrackState.QUEUED, library.stateOf("new"))
        assertNull(library.trackOf("new").audioFile)
        assertEquals(listOf("old.webm"), audioFiles())
    }

    /** One song in the old and one in the new library, with the same number in the database. */
    private fun withFirstId(list: MusicList) = list.copy(
        tracks = list.tracks.map { it.copy(id = 1) },
        links = list.links.map { it.copy(trackId = 1) },
    )

    private suspend fun addPlaylist(vararg videoIds: String, hidden: Int = 0) {
        reader.playlists["PL1"] = playlistOf(*videoIds, hidden = hidden)
        library.addPlaylist("PL1", "My list")
    }

    /** A new object every time, as after a restart of the app. */
    private fun createRun(): SyncRun {
        val songs = SongDownloader(audio, audio.downloader, files, freeSpace = { freeSpace })
        val covers = CoverDownloader(OkHttpClient(), source = { emptyList() }, files)

        return SyncRun(
            library = library,
            files = files,
            playlists = PlaylistSync(library, reader),
            queue = DownloadQueue(library, songs, covers, isNetworkAllowed = { isNetworkAllowed }),
            matching = MatchQueue(Matches(database, library), SongMatcher(search = { error("Nothing to search") })),
            songs = songs,
            pause = pause,
            waitBetweenSongs = { waits += 1 },
        )
    }

    private fun audioFiles(): List<String> =
        files.audioFolder.list()!!.filter { !it.endsWith(".part") }.sorted()

    private fun partFiles(): List<File> =
        files.audioFolder.listFiles()!!.filter { it.name.endsWith(".part") }
}
