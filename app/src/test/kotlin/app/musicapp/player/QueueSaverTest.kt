package app.musicapp.player

import android.content.Context
import android.os.Looper
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.test.core.app.ApplicationProvider
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

/** A real player that is never prepared, so no sound files are needed. */
@RunWith(RobolectricTestRunner::class)
class QueueSaverTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val store = QueueStore.open(context)
    private val player = ExoPlayer.Builder(context).build()
    private val saver = QueueSaver(player, store)

    @AfterTest
    fun release() = player.release()

    @Test
    fun `an empty player keeps the saved queue`() {
        val queue = SavedQueue(listOf(1, 2), index = 1, positionMs = 500, shuffle = false)
        store.write(queue)

        saver.save()

        assertEquals(queue, store.read())
    }

    @Test
    fun `a restored list is paused at its place and saved the same`() {
        player.shuffleModeEnabled = true
        player.addListener(saver)
        assertNull(store.read())

        player.setMediaItems(listOf(item(7), item(8), item(9)), 1, 4000)
        shadowOf(Looper.getMainLooper()).idle()

        assertFalse(player.playWhenReady)
        assertEquals(Player.STATE_IDLE, player.playbackState)
        assertEquals(SavedQueue(listOf(7, 8, 9), 1, 4000, shuffle = true), store.read())
    }

    private fun item(trackId: Long): MediaItem =
        MediaItem.Builder().setMediaId(trackId.toString()).setUri("file:///missing$trackId").build()
}
