package app.musicapp.download

import app.musicapp.library.MusicFiles
import app.musicapp.source.AudioLink
import app.musicapp.source.AudioSource
import java.io.File

/** There is not enough free space for the next song. */
class NoSpaceException : Exception("Not enough free space")

/** Finds the audio of one song and saves it. Both block the thread and can be interrupted. */
class SongDownloader(
    private val source: AudioSource,
    private val downloader: AudioDownloader,
    private val files: MusicFiles,
    private val freeSpace: (File) -> Long = File::getUsableSpace,
) {
    fun find(videoId: String): AudioLink = source.findAudio(videoId)

    fun save(link: AudioLink): File {
        if (freeSpace(files.audioFolder) < link.format.size + SPACE_TO_LEAVE) {
            throw NoSpaceException()
        }

        val finished = downloader.save(link, files.audioFolder)
        files.deletePartsOf(link.videoId)

        return finished
    }

    fun forgetSession() = source.forgetSession()

    private companion object {
        /** The phone needs some space for itself. */
        const val SPACE_TO_LEAVE = 500L * 1024 * 1024
    }
}
