package app.musicapp.download

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class SyncPauseTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val saved = context.getSharedPreferences("pause", Context.MODE_PRIVATE)
    private val start = Instant.parse("2026-12-23T10:00:00Z")

    @Test
    fun `every next pause is longer, up to 8 hours`() {
        val pause = pauseAt(start)

        val minutes = List(6) {
            pause.begin(PauseReason.REFUSED)
            pause.timeLeft().toMinutes()
        }

        assertEquals(listOf<Long>(30, 60, 120, 240, 480, 480), minutes)
    }

    @Test
    fun `a pause is remembered after a restart`() {
        pauseAt(start).begin(PauseReason.REFUSED)
        val restarted = pauseAt(start.plusSeconds(600))

        assertEquals(Duration.ofMinutes(20), restarted.timeLeft())
        assertEquals(Duration.ZERO, pauseAt(start.plusSeconds(7200)).timeLeft())
    }

    @Test
    fun `a skipped pause makes the next one longer, a downloaded song does not`() {
        val pause = pauseAt(start)
        pause.begin(PauseReason.REFUSED)
        pause.skip()
        assertEquals(Duration.ZERO, pause.timeLeft())

        pause.begin(PauseReason.REFUSED)
        assertEquals(60, pause.timeLeft().toMinutes())

        pause.forget()
        pause.begin(PauseReason.REFUSED)
        assertEquals(30, pause.timeLeft().toMinutes())
    }

    @Test
    fun `a clock that was wrong does not make a pause of years`() {
        pauseAt(Instant.parse("2031-01-01T00:00:00Z")).begin(PauseReason.REFUSED)

        assertEquals(Duration.ZERO, pauseAt(start).timeLeft())
    }

    private fun pauseAt(time: Instant) = SyncPause(saved, Clock.fixed(time, ZoneOffset.UTC))
}
