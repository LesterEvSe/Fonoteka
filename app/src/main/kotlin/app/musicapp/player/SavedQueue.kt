package app.musicapp.player

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

/** The list in the player and the place where it stopped. */
data class SavedQueue(
    val trackIds: List<Long>,
    /** The current song in [trackIds]. */
    val index: Int,
    val positionMs: Long,
    val shuffle: Boolean,
)

/**
 * The queue without the songs that are not in [existing], or null if no song is left.
 *
 * If the current song is gone, the next one starts from the beginning.
 */
fun SavedQueue.keepOnly(existing: Set<Long>): SavedQueue? {
    val kept = trackIds.filter { it in existing }

    if (kept.isEmpty()) {
        return null
    }

    val keptBefore = trackIds.take(index).count { it in existing }
    val currentIsKept = trackIds.getOrNull(index) in existing

    return copy(
        trackIds = kept,
        index = keptBefore.coerceAtMost(kept.lastIndex),
        positionMs = if (currentIsKept) positionMs else 0,
    )
}

private const val SONGS = "songs"
private const val CURRENT = "current"
private const val POSITION = "position"
private const val SHUFFLE = "shuffle"

/** Keeps the queue while the app is closed. Only song IDs are saved, the rest is in the library. */
class QueueStore(private val saved: SharedPreferences) {
    fun read(): SavedQueue? {
        val text = saved.getString(SONGS, null) ?: return null
        val trackIds = text.split(',').mapNotNull { it.toLongOrNull() }

        if (trackIds.isEmpty()) {
            return null
        }

        return SavedQueue(
            trackIds = trackIds,
            index = saved.getInt(CURRENT, 0),
            positionMs = saved.getLong(POSITION, 0),
            shuffle = saved.getBoolean(SHUFFLE, false),
        )
    }

    fun write(queue: SavedQueue) = saved.edit {
        putString(SONGS, queue.trackIds.joinToString(","))
        putInt(CURRENT, queue.index)
        putLong(POSITION, queue.positionMs)
        putBoolean(SHUFFLE, queue.shuffle)
    }

    companion object {
        fun open(context: Context) = QueueStore(context.getSharedPreferences("queue", Context.MODE_PRIVATE))
    }
}
