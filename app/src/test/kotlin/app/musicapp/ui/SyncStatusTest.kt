package app.musicapp.ui

import androidx.work.WorkInfo.State
import app.musicapp.download.Pause
import app.musicapp.download.PauseReason
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals

class SyncStatusTest {
    private val now = Instant.parse("2026-12-23T10:00:00Z")
    private val pause = Pause(PauseReason.REFUSED, now.plusSeconds(60))

    @Test
    fun `finished work means that nothing happens`() {
        assertEquals(SyncStatus.Idle, status())
        assertEquals(SyncStatus.Idle, status(State.SUCCEEDED, State.CANCELLED))
    }

    @Test
    fun `running work is shown even if the next one waits`() {
        assertEquals(SyncStatus.Running, status(State.RUNNING, State.BLOCKED, isNetworkAllowed = false))
    }

    @Test
    fun `explains why the work waits`() {
        assertEquals(SyncStatus.Paused(pause), status(State.ENQUEUED, pause = pause))
        assertEquals(SyncStatus.WaitingForNetwork, status(State.ENQUEUED, isNetworkAllowed = false))
        assertEquals(SyncStatus.ContinuesSoon, status(State.ENQUEUED))
    }

    @Test
    fun `an old pause is not shown`() {
        val old = pause.copy(until = now.minusSeconds(1))

        assertEquals(SyncStatus.ContinuesSoon, status(State.ENQUEUED, pause = old))
    }

    private fun status(
        vararg work: State,
        pause: Pause? = null,
        isNetworkAllowed: Boolean = true,
    ): SyncStatus = findStatus(work.toList(), pause, isNetworkAllowed, now)
}
