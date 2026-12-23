package app.musicapp.ui

import android.os.Looper
import org.robolectric.Shadows.shadowOf

/** View models work on the main thread, and a test is on the same thread. */
fun waitUntil(isDone: () -> Boolean) {
    val end = System.currentTimeMillis() + 10_000

    while (!isDone()) {
        check(System.currentTimeMillis() < end) { "It did not happen in 10 seconds" }

        shadowOf(Looper.getMainLooper()).idle()
        Thread.sleep(1)
    }
}
