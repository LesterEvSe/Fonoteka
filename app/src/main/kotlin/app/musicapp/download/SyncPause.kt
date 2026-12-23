package app.musicapp.download

import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.time.Clock
import java.time.Duration
import java.time.Instant

enum class PauseReason {
    /** YouTube does not want to answer now: HTTP 403, HTTP 429 or "you're not a bot". */
    REFUSED,

    /** Many songs in a row failed, so the problem is not in the songs. */
    NOT_WORKING,
    NO_SPACE,
}

data class Pause(val reason: PauseReason, val until: Instant)

private val FIRST_PAUSE = Duration.ofMinutes(30)
private const val LONGEST_PAUSE_DOUBLINGS = 4
private val LONGEST_PAUSE = FIRST_PAUSE.multipliedBy(1L shl LONGEST_PAUSE_DOUBLINGS)

private const val REASON = "pauseReason"
private const val UNTIL = "pauseUntil"
private const val COUNT = "pauseCount"

/** A break for the whole queue. Every next one is twice as long: 30 minutes, 1 hour, up to 8 hours. */
class SyncPause(
    private val saved: SharedPreferences,
    private val clock: Clock = Clock.systemUTC(),
) {
    private val currentState = MutableStateFlow(readSaved())

    /** It can be over already. Compare its time with now. */
    val current: StateFlow<Pause?> = currentState

    fun begin(reason: PauseReason): Pause {
        val earlierPauses = saved.getInt(COUNT, 0)
        val doublings = minOf(earlierPauses, LONGEST_PAUSE_DOUBLINGS)
        val length = FIRST_PAUSE.multipliedBy(1L shl doublings)
        val pause = Pause(reason, clock.instant().plus(length))

        saved.edit {
            putString(REASON, reason.name)
            putLong(UNTIL, pause.until.toEpochMilli())
            putInt(COUNT, earlierPauses + 1)
        }
        currentState.value = pause

        return pause
    }

    /** Zero if there is no pause now. */
    fun timeLeft(): Duration {
        val pause = currentState.value ?: return Duration.ZERO
        val left = Duration.between(clock.instant(), pause.until)

        // No pause is so long, so the clock of the phone was wrong when it began.
        if (left > LONGEST_PAUSE) {
            return Duration.ZERO
        }

        return maxOf(left, Duration.ZERO)
    }

    /** The user wants to try now. If it does not work, the next pause is still longer. */
    fun skip() {
        saved.edit { remove(UNTIL) }
        currentState.value = null
    }

    /** A song was downloaded, so everything works again. */
    fun forget() {
        if (saved.contains(COUNT)) {
            saved.edit { clear() }
            currentState.value = null
        }
    }

    private fun readSaved(): Pause? {
        val reason = saved.getString(REASON, null) ?: return null
        val until = saved.getLong(UNTIL, 0)

        if (until == 0L) {
            return null
        }

        return Pause(PauseReason.valueOf(reason), Instant.ofEpochMilli(until))
    }
}
