package app.musicapp.download

import android.app.Notification
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.musicapp.library.Library
import app.musicapp.library.Matches
import app.musicapp.library.SpotifyImport
import app.musicapp.library.openTestDatabase
import app.musicapp.library.song
import app.musicapp.library.spotifyPlaylist
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.UUID
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class SyncNotificationTest {
    @get:Rule
    val work = WorkManagerRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val database = openTestDatabase()
    private val library = Library(database)
    private val matches = Matches(database, library)

    @AfterTest
    fun close() = database.close()

    @Test
    fun `says what Sync does now`() = runBlocking {
        assertEquals("Reading playlists", readTitle())

        SpotifyImport(database).save(listOf(spotifyPlaylist("One", "a")))
        assertEquals("Searching for songs", readTitle())

        library.addSong(song("b"))
        assertEquals("Downloading 1 of 1", readTitle())
    }

    private suspend fun readTitle(): String {
        val notification = SyncNotification(context, library, matches, UUID.randomUUID())
        val progress = notification.watch().first()
        val shown = notification.createForegroundInfo(progress).notification

        return shown.extras.getCharSequence(Notification.EXTRA_TITLE).toString()
    }
}
