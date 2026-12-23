package app.musicapp.player

import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import app.musicapp.library.MusicFiles
import app.musicapp.library.Track
import java.io.File

/** A song as the player needs it. The notification reads the title and the cover from here. */
fun toMediaItem(track: Track, files: MusicFiles): MediaItem {
    // A song without a file name is skipped by the player, like a song whose file is gone.
    val audio = File(files.audioFolder, track.audioFile ?: "missing")
    val cover = track.coverFile?.let { Uri.fromFile(File(files.coverFolder, it)) }

    val details = MediaMetadata.Builder()
        .setTitle(track.title)
        .setArtist(track.artist)
        .setArtworkUri(cover)
        .build()

    return MediaItem.Builder()
        .setMediaId(track.id.toString())
        .setUri(Uri.fromFile(audio))
        .setMediaMetadata(details)
        .build()
}
