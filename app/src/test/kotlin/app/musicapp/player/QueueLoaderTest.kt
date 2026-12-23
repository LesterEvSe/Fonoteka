package app.musicapp.player

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.musicapp.library.Library
import app.musicapp.library.MusicDatabase
import app.musicapp.library.MusicFiles
import app.musicapp.library.openTestDatabase
import app.musicapp.library.song
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.runBlocking
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class QueueLoaderTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val database: MusicDatabase = openTestDatabase()
    private val library = Library(database)
    private val files = MusicFiles(context.filesDir)
    private val store = QueueStore.open(context)

    @AfterTest
    fun close() = database.close()

    @Test
    fun `nothing was saved`() = runBlocking {
        assertNull(store.read())
        assertNull(loadQueue(store, library, files))
    }

    @Test
    fun `a saved queue is read back`() {
        val queue = SavedQueue(listOf(3, 1, 3), index = 2, positionMs = 1234, shuffle = true)

        store.write(queue)

        assertEquals(queue, store.read())
    }

    @Test
    fun `only downloaded songs are loaded, also one that is in the list twice`() = runBlocking {
        val first = addReady("aaa")
        val waiting = library.addSong(song("bbb"))
        val last = addReady("ccc")
        val deleted = 999L
        store.write(SavedQueue(listOf(first, waiting, deleted, last, first), 3, 7000, shuffle = false))

        val loaded = checkNotNull(loadQueue(store, library, files))

        val ids = loaded.mediaItems.map { it.mediaId.toLong() }
        assertEquals(listOf(first, last, first), ids)
        assertEquals(1, loaded.startIndex)
        assertEquals(7000, loaded.startPositionMs)
    }

    @Test
    fun `a long list`() = runBlocking {
        val trackIds = (1..1000).map { addReady("video$it") }
        store.write(SavedQueue(trackIds, index = 999, positionMs = 0, shuffle = true))

        val loaded = checkNotNull(loadQueue(store, library, files))

        assertEquals(1000, loaded.mediaItems.size)
        assertEquals(999, loaded.startIndex)
    }

    private suspend fun addReady(videoId: String): Long {
        val trackId = library.addSong(song(videoId))
        library.tracks.setReady(trackId, "$videoId.webm", coverFile = null)

        return trackId
    }
}
