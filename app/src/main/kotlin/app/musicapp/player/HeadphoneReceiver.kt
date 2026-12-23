package app.musicapp.player

import android.content.Context
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaButtonReceiver

/** Gets the play button of headphones while the app is not running, and starts [PlaybackService]. */
@OptIn(UnstableApi::class)
class HeadphoneReceiver : MediaButtonReceiver() {
    // Android stops the app if the service starts and then has nothing to play.
    override fun shouldStartForegroundService(context: Context, intent: Intent): Boolean =
        QueueStore.open(context).read() != null
}
