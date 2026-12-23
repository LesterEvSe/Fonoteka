package app.musicapp.library

import app.musicapp.match.Match
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class MatchesTest {
    private val database = openTestDatabase()
    private val library = Library(database)
    private val matches = Matches(database, library)

    @BeforeTest
    fun importSongs() = runBlocking<Unit> {
        val lists = listOf(spotifyPlaylist("One", "a", "b", "c", "a"), spotifyPlaylist("Two", "c", "a"))
        SpotifyImport(database).save(lists)
    }

    @AfterTest
    fun close() = database.close()

    @Test
    fun `songs keep the order of Spotify, whenever they are decided`() = runBlocking {
        save("c", Match.Sure(song("c")))
        assertEquals(mapOf("One" to listOf("c"), "Two" to listOf("c")), database.spotifyLists())

        save("a", Match.NotSure(listOf(song("a1"), song("a2"))))
        save("b", Match.NothingFound)
        assertEquals(listOf("c"), database.spotifyLists()["One"])

        matches.choose("a", song("a2"))
        assertEquals(mapOf("One" to listOf("a2", "c", "a2"), "Two" to listOf("c", "a2")), database.spotifyLists())

        matches.choose("b", song("pasted"))
        assertEquals(listOf("a2", "pasted", "c", "a2"), database.spotifyLists()["One"])
    }

    @Test
    fun `the review has the possible songs, best first`() = runBlocking {
        save("a", Match.NotSure(listOf(song("a2"), song("a1"))))
        save("b", Match.NothingFound)
        save("c", Match.Sure(song("c")))

        val review = matches.watchReview().first()

        assertEquals(listOf("a", "b"), review.map { it.song.id })
        assertEquals(listOf(song("a2"), song("a1")), review[0].choices)
        assertEquals(emptyList(), review[1].choices)
        assertEquals(0, matches.watchWaiting().first())
    }

    @Test
    fun `a decision removes the song from the review`() = runBlocking {
        save("a", Match.NotSure(listOf(song("a1"))))
        save("b", Match.NothingFound)

        matches.choose("a", song("a1"))
        matches.reject("b")

        assertEquals(emptyList(), matches.watchReview().first())
        assertEquals(TrackState.QUEUED, library.stateOf("a1"))
        assertTrue(linkOf("a")!!.chosenByUser)
        assertNull(linkOf("b"))
    }

    @Test
    fun `a song that is in the library already is used again`() = runBlocking {
        library.addSong(song("a"))
        library.tracks.setReady(library.trackOf("a").id, "a.webm", "a.jpg")

        save("a", Match.Sure(song("a")))
        save("b", Match.Sure(song("a")))

        assertEquals(1, library.readAll().tracks.size)
        assertEquals(TrackState.READY, library.stateOf("a"))
        assertEquals(listOf("a", "a", "a"), database.spotifyLists()["One"])
    }

    @Test
    fun `a new song gets the album from Spotify`() = runBlocking {
        save("a", Match.Sure(song("a")))

        assertEquals("Album a", library.trackOf("a").album)
    }

    @Test
    fun `a wrong match can be corrected, and its song stays`() = runBlocking {
        save("a", Match.Sure(song("wrong"), others = listOf(song("right"))))
        val wrong = library.trackOf("wrong")
        library.tracks.setReady(wrong.id, "wrong.webm", null)

        val found = matches.findByTrack(wrong.id).single()
        assertEquals("a", found.song.id)
        assertEquals(listOf(song("wrong"), song("right")), found.choices)

        matches.choose("a", song("right"))

        assertEquals(mapOf("One" to listOf("right", "right"), "Two" to listOf("right")), database.spotifyLists())
        assertEquals(TrackState.READY, library.stateOf("wrong"))
        assertEquals(emptyList(), matches.findByTrack(wrong.id))
    }

    @Test
    fun `none of these takes a matched song out of the playlists, but not out of the library`() = runBlocking {
        save("a", Match.Sure(song("a")))
        save("c", Match.Sure(song("c")))

        matches.reject("a")

        assertEquals(mapOf("One" to listOf("c"), "Two" to listOf("c")), database.spotifyLists())
        assertTrue(library.hasSong("a"))
        assertNull(linkOf("a"))
    }

    @Test
    fun `a late search result does not change the choice of the user`() = runBlocking {
        val asked = checkNotNull(database.imports().find("a"))
        matches.choose("a", song("mine"))
        matches.save(asked, Match.Sure(song("other")))
        matches.setFailed(asked)

        assertEquals("mine", videoOf("a"))
        assertTrue(!library.hasSong("other"))

        val rejected = checkNotNull(database.imports().find("b"))
        matches.reject("b")
        matches.save(rejected, Match.Sure(song("other")))
        assertNull(linkOf("b"))
    }

    @Test
    fun `a song that is gone after a restore is ignored`() = runBlocking {
        val asked = checkNotNull(matches.nextWaiting())
        database.backup().replaceAll(emptyMusicList)

        matches.save(asked, Match.Sure(song("a")))
        matches.choose("a", song("a"))
        matches.reject("a")

        assertTrue(library.readAll().isEmpty)
    }

    private suspend fun save(id: String, match: Match) = matches.save(checkNotNull(database.imports().find(id)), match)

    private suspend fun linkOf(id: String): TrackLink? =
        library.readAll().links.singleOrNull { it.source == Source.SPOTIFY && it.sourceId == id }

    private suspend fun videoOf(id: String): String {
        val trackId = checkNotNull(linkOf(id)).trackId
        return library.tracks.getAllWithVideo().single { it.track.id == trackId }.videoId
    }
}
