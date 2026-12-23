package app.musicapp.download

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.NetworkType
import app.musicapp.library.Library
import app.musicapp.library.Problem
import app.musicapp.library.Settings
import app.musicapp.library.TrackState
import app.musicapp.library.openTestDatabase
import app.musicapp.library.song
import app.musicapp.library.stateOf
import app.musicapp.library.trackOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Duration
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class DailySyncTest {
    @get:Rule
    val work = WorkManagerRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val database = openTestDatabase()
    private val library = Library(database)
    private val settings = Settings(context.getSharedPreferences("settings", Context.MODE_PRIVATE))
    private val pause = SyncPause(context.getSharedPreferences("pause", Context.MODE_PRIVATE))
    private val scheduler by lazy { SyncScheduler(context, settings, pause) }
    private val daily by lazy { DailySync(context, library, scheduler) }

    @AfterTest
    fun close() = database.close()

    @Test
    fun `is off at first, and turning it on twice gives one daily work`() = runBlocking {
        assertFalse(daily.watchIsOn().first())

        daily.change(true)
        daily.change(true)
        val dailyWork = work.unfinished("daily sync").single()

        assertTrue(daily.watchIsOn().first())
        assertEquals(Duration.ofDays(1).toMillis(), dailyWork.periodicityInfo?.repeatIntervalMillis)
        assertEquals(Duration.ofDays(1).toMillis(), dailyWork.initialDelayMillis)

        daily.change(false)
        assertTrue(work.unfinished("daily sync").isEmpty())
        assertFalse(daily.watchIsOn().first())
    }

    @Test
    fun `starts one normal Sync, also when one is already waiting`() = runBlocking {
        scheduler.start()
        daily.startSync()
        daily.startSync()

        val syncWork = work.unfinished("sync").single()
        assertEquals(NetworkType.UNMETERED, syncWork.constraints.requiredNetworkType)
    }

    @Test
    fun `respects a pause`() = runBlocking {
        pause.begin(PauseReason.REFUSED)
        daily.startSync()

        val delay = Duration.ofMillis(work.unfinished("sync").single().initialDelayMillis)
        assertTrue(delay > Duration.ofMinutes(29), "Starts after $delay")
    }

    @Test
    fun `a pause does not add a third run behind a waiting one`() = runBlocking {
        scheduler.start()
        scheduler.continueAfterPause()

        // As if the first run was refused while the second one is already waiting.
        pause.begin(PauseReason.REFUSED)
        scheduler.continueAfterPause()

        assertEquals(2, work.unfinished("sync").size)
    }

    @Test
    fun `reads playlists again and retries failed songs, but not removed ones`() = runBlocking {
        library.addPlaylist("PL1", "My list")
        val playlist = library.playlists.getWaiting().single()
        library.playlists.update(playlist.copy(mustBeRead = false))

        library.addSong(song("failed"))
        library.addSong(song("removed"))
        library.tracks.setFailure(library.trackOf("failed").id, TrackState.FAILED, Problem.NOT_FOUND, 1)
        library.tracks.setFailure(library.trackOf("removed").id, TrackState.UNAVAILABLE, Problem.UNAVAILABLE, 1)

        daily.startSync()

        assertEquals(1, library.playlists.getWaiting().size)
        assertEquals(TrackState.QUEUED, library.stateOf("failed"))
        assertEquals(TrackState.UNAVAILABLE, library.stateOf("removed"))
    }
}
