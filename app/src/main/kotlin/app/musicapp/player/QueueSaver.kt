package app.musicapp.player

import androidx.media3.common.Player

/** Saves the queue when something in it changes. The service also saves it while music plays. */
class QueueSaver(private val player: Player, private val store: QueueStore) : Player.Listener {
    override fun onEvents(player: Player, events: Player.Events) {
        val changed = events.containsAny(
            Player.EVENT_TIMELINE_CHANGED,
            Player.EVENT_MEDIA_ITEM_TRANSITION,
            Player.EVENT_POSITION_DISCONTINUITY,
            Player.EVENT_PLAYBACK_STATE_CHANGED,
            Player.EVENT_IS_PLAYING_CHANGED,
            Player.EVENT_SHUFFLE_MODE_ENABLED_CHANGED,
        )

        if (changed) {
            save()
        }
    }

    fun save() {
        // An empty player must not erase the queue that is not restored yet.
        if (player.mediaItemCount == 0) {
            return
        }

        val trackIds = mutableListOf<Long>()

        for (index in 0 until player.mediaItemCount) {
            val trackId = player.getMediaItemAt(index).mediaId.toLongOrNull() ?: return
            trackIds += trackId
        }

        // After the last song, Play starts that song again.
        var position = player.currentPosition

        if (player.playbackState == Player.STATE_ENDED) {
            position = 0
        }

        store.write(
            SavedQueue(trackIds, player.currentMediaItemIndex, position, player.shuffleModeEnabled)
        )
    }
}
