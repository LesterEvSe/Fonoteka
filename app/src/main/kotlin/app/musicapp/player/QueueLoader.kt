package app.musicapp.player

import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession.MediaItemsWithStartPosition
import app.musicapp.library.Library
import app.musicapp.library.MusicFiles
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** The saved queue as the player needs it, or null if there is nothing to continue. */
@OptIn(UnstableApi::class)
suspend fun loadQueue(store: QueueStore, library: Library, files: MusicFiles): MediaItemsWithStartPosition? {
    val saved = store.read() ?: return null

    // One query for all songs, so that a long list is not slow.
    val tracks = library.songList.watchReady().first().associateBy { it.id }
    val queue = saved.keepOnly(tracks.keys) ?: return null

    val items = withContext(Dispatchers.Default) {
        queue.trackIds.map { toMediaItem(tracks.getValue(it), files) }
    }

    return MediaItemsWithStartPosition(items, queue.index, queue.positionMs)
}

/** Android's own player card cannot read the app's files, so the picture itself goes with the song. */
suspend fun withCoverPicture(item: MediaItem): MediaItem = withContext(Dispatchers.IO) {
    val cover = item.mediaMetadata.artworkUri?.path?.let(::File)

    if (cover == null || !cover.exists()) {
        return@withContext item
    }

    val details = item.mediaMetadata.buildUpon()
        .setArtworkData(cover.readBytes(), MediaMetadata.PICTURE_TYPE_FRONT_COVER)
        .build()

    item.buildUpon().setMediaMetadata(details).build()
}
