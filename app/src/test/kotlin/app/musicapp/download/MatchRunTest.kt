package app.musicapp.download

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.musicapp.library.Library
import app.musicapp.library.MatchState
import app.musicapp.library.Matches
import app.musicapp.library.MusicFiles
import app.musicapp.library.SpotifyImport
import app.musicapp.library.TrackState
import app.musicapp.library.openTestDatabase
import app.musicapp.library.playlistOf
import app.musicapp.library.song
import app.musicapp.library.spotifyLists
import app.musicapp.library.spotifyPlaylist
import app.musicapp.library.spotifySong
import app.musicapp.library.stateOf
import app.musicapp.match.SongMatcher
import app.musicapp.match.SongSearch
import app.musicapp.source.AudioNotFoundException
import app.musicapp.source.FakeReader
import app.musicapp.source.FoundSong
import app.musicapp.source.ReadingException
import app.musicapp.source.YouTubeRefusedException
import app.musicapp.spotify.SpotifyItem
import app.musicapp.spotify.SpotifyType
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The search for Spotify songs as a part of Sync. Only YouTube is replaced. */
@RunWith(RobolectricTestRunner::class)
class MatchRunTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val database = openTestDatabase()
    private val library = Library(database)
    private val matches = Matches(database, library)
    private val audio = FakeAudio()
    private val reader = FakeReader()
    private val search = FakeSearch()
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val pause = SyncPause(context.getSharedPreferences("pause", Context.MODE_PRIVATE))

    /** Searches, downloads and pauses in their real order. */
    private val steps = mutableListOf<String>()

    @BeforeTest
    fun start() = audio.start()

    @AfterTest
    fun stop() {
        audio.stop()
        database.close()
    }

    @Test
    fun `a sure song is downloaded, the others wait for the user`() = runBlocking {
        search.answers["Artist Title unsure"] = listOf(song("a").copy(title = "Title unsure - Live"))
        search.answers["Artist Title unknown"] = emptyList()
        import(spotifyPlaylist("One", "unsure", "sure", "unknown"))

        assertEquals(SyncResult.FINISHED, createRun().run())

        assertEquals(TrackState.READY, library.stateOf("sure"))
        assertEquals(listOf("sure"), audio.asked)
        assertEquals(MatchState.NEEDS_REVIEW, stateOf("unsure"))
        assertEquals(MatchState.NEEDS_REVIEW, stateOf("unknown"))
        assertEquals(mapOf("One" to listOf("sure")), database.spotifyLists())
    }

    @Test
    fun `there is a pause between all searches and downloads`() = runBlocking {
        import(spotifyPlaylist("One", "a", "b"))
        createRun().run()

        assertEquals(listOf("search a", "wait", "wait", "search b", "wait"), steps)
        assertEquals(listOf("a", "b"), audio.asked)
    }

    @Test
    fun `the same song in two playlists is searched and downloaded once`() = runBlocking {
        import(spotifyPlaylist("One", "a", "b", "a"), spotifyPlaylist("Two", "b", "a"))
        createRun().run()

        assertEquals(listOf("a", "b"), search.asked)
        assertEquals(listOf("a", "b"), audio.asked)
        assertEquals(mapOf("One" to listOf("a", "b", "a"), "Two" to listOf("b", "a")), database.spotifyLists())
    }

    @Test
    fun `a song that YouTube brought earlier is not downloaded again`() = runBlocking {
        reader.playlists["PL1"] = playlistOf("a")
        library.addPlaylist("PL1", "My list")
        createRun().run()

        import(spotifyPlaylist("One", "a"))
        library.checkEverythingAgain()
        createRun().run()

        assertEquals(listOf("a"), audio.asked)
        assertEquals(listOf("PL1", "PL1"), reader.asked)
        assertEquals(mapOf("One" to listOf("a")), database.spotifyLists())
    }

    @Test
    fun `a stopped search continues later, and nothing is searched twice`() = runBlocking {
        import(spotifyPlaylist("One", "a", "b", "c"))
        val isSearching = CompletableDeferred<Unit>()
        search.beforeAnswer = { id ->
            if (id == "b") {
                isSearching.complete(Unit)
                awaitCancellation()
            }
        }

        val run = launch(Dispatchers.Default) { createRun().run() }
        isSearching.await()
        run.cancelAndJoin()

        assertEquals(MatchState.MATCHED, stateOf("a"))
        assertEquals(MatchState.WAITING, stateOf("b"))

        search.beforeAnswer = {}
        assertEquals(SyncResult.FINISHED, createRun().run())
        assertEquals(listOf("a", "b", "b", "c"), search.asked)
        assertEquals(listOf("a", "b", "c"), audio.asked)
        assertEquals(mapOf("One" to listOf("a", "b", "c")), database.spotifyLists())
    }

    @Test
    fun `a refused search pauses Sync, and the song keeps waiting`() = runBlocking {
        import(spotifyPlaylist("One", "a", "b"))
        search.errors["a"] = YouTubeRefusedException("HTTP 429")

        assertEquals(SyncResult.PAUSED, createRun().run())
        assertEquals(PauseReason.REFUSED, pause.current.value?.reason)
        assertEquals(listOf("a"), search.asked)
        assertEquals(MatchState.WAITING, stateOf("a"))

        search.errors.clear()
        assertEquals(SyncResult.FINISHED, createRun().run())
        assertEquals(listOf("a", "a", "b"), search.asked)
        assertNull(pause.current.value)
    }

    @Test
    fun `a refused search does not hold up songs that are in the queue`() = runBlocking {
        library.addSong(song("queued"))
        import(spotifyPlaylist("One", "a"))
        search.errors["a"] = YouTubeRefusedException("HTTP 429")

        assertEquals(SyncResult.PAUSED, createRun().run())
        assertEquals(TrackState.READY, library.stateOf("queued"))
    }

    @Test
    fun `a search without connection is repeated soon`() = runBlocking {
        import(spotifyPlaylist("One", "a"))
        search.errors["a"] = lostConnection()

        assertEquals(SyncResult.TRY_AGAIN_SOON, createRun().run())
        assertEquals(MatchState.WAITING, stateOf("a"))
    }

    @Test
    fun `an error of ours is not nothing found, and the next Sync tries again`() = runBlocking {
        import(spotifyPlaylist("One", "changed", "bug", "good"))
        search.errors["changed"] = ReadingException("new answer", isUnavailable = false)
        search.errors["bug"] = NullPointerException()

        assertEquals(SyncResult.FINISHED, createRun().run())
        assertEquals(MatchState.FAILED, stateOf("changed"))
        assertEquals(MatchState.FAILED, stateOf("bug"))
        assertEquals(MatchState.MATCHED, stateOf("good"))

        search.errors.clear()
        library.checkEverythingAgain()
        createRun().run()
        assertEquals(listOf("changed", "bug", "good", "changed", "bug"), search.asked)
        assertEquals(mapOf("One" to listOf("changed", "bug", "good")), database.spotifyLists())
    }

    @Test
    fun `many failed searches in a row pause Sync`() = runBlocking {
        val ids = List(12) { "s$it" }
        import(spotifyPlaylist("One", *ids.toTypedArray()))
        ids.forEach { search.errors[it] = ReadingException("new answer", isUnavailable = false) }

        assertEquals(SyncResult.PAUSED, createRun().run())
        assertEquals(10, search.asked.size)
        assertEquals(PauseReason.NOT_WORKING, pause.current.value?.reason)
    }

    @Test
    fun `working searches do not hide that downloads do not work`() = runBlocking {
        val ids = List(12) { "s$it" }
        import(spotifyPlaylist("One", *ids.toTypedArray()))
        ids.forEach { audio.errors[it] = AudioNotFoundException("YouTube changed") }

        assertEquals(SyncResult.PAUSED, createRun().run())
        assertEquals(10, audio.asked.size)
        assertEquals(PauseReason.NOT_WORKING, pause.current.value?.reason)
    }

    @Test
    fun `a song from a link has no artist, so it always goes to the review`() = runBlocking {
        val shared = spotifySong("a").copy(artist = null, album = null, coverUrl = "https://example.com/a.jpg")
        import(SpotifyItem(SpotifyType.SONG, shared.title, shared.coverUrl, "a", listOf(shared)))
        search.answers["Title a"] = listOf(song("a"))

        assertEquals(SyncResult.FINISHED, createRun().run())

        assertEquals(MatchState.NEEDS_REVIEW, stateOf("a"))
        assertEquals("https://example.com/a.jpg", database.imports().find("a")?.coverUrl)
        assertEquals(emptyList(), audio.asked)
        assertEquals(emptyList(), library.readAll().tracks + library.readAll().playlists)
    }

    private suspend fun import(vararg items: SpotifyItem) {
        SpotifyImport(database).save(items.toList())
    }

    private suspend fun stateOf(id: String): MatchState? = database.imports().find(id)?.state

    /** A new object every time, as after a restart of the app. */
    private fun createRun(): SyncRun {
        val files = MusicFiles(folder.root)
        val songs = SongDownloader(audio, audio.downloader, files, freeSpace = { Long.MAX_VALUE })
        val covers = CoverDownloader(OkHttpClient(), source = { emptyList() }, files)

        return SyncRun(
            library = library,
            files = files,
            playlists = PlaylistSync(library, reader),
            queue = DownloadQueue(library, songs, covers, isNetworkAllowed = { true }),
            matching = MatchQueue(matches, SongMatcher(search)),
            songs = songs,
            pause = pause,
            waitBetweenSongs = { steps += "wait" },
        )
    }

    /** Finds "Title a" by "Artist" as the video "a", if a test does not say something else. */
    private inner class FakeSearch : SongSearch {
        val answers = mutableMapOf<String, List<FoundSong>>()
        val errors = mutableMapOf<String, Exception>()
        val asked = mutableListOf<String>()
        var beforeAnswer: suspend (id: String) -> Unit = {}

        override suspend fun findSongs(text: String): List<FoundSong> {
            val id = text.substringAfter("Title ")
            asked += id
            steps += "search $id"

            beforeAnswer(id)
            errors[id]?.let { throw it }

            return answers[text] ?: listOf(song(id))
        }
    }
}
