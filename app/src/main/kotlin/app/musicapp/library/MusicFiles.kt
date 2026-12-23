package app.musicapp.library

import java.io.File

/** In bytes. */
data class Space(val usedByMusic: Long, val free: Long)

/**
 * The files of the songs, inside the app's own folder.
 *
 * A file is named after the video. Upper and lower case letters are different in video IDs, so the
 * files must stay in internal storage: on shared storage "abc" and "ABC" can be the same file.
 */
class MusicFiles(root: File) {
    val audioFolder = File(root, "audio")
    val coverFolder = File(root, "covers")

    init {
        audioFolder.mkdirs()
        coverFolder.mkdirs()
    }

    /** A finished song. Unfinished ones end with .part. */
    fun findAudio(videoId: String): File? {
        val possible = AUDIO_EXTENSIONS.map { File(audioFolder, "$videoId.$it") }
        return possible.firstOrNull { it.exists() }
    }

    fun coverOf(videoId: String): File = File(coverFolder, "$videoId.jpg")

    fun measureSpace() = Space(
        usedByMusic = allFiles().sumOf { it.length() },
        free = audioFolder.usableSpace,
    )

    /** Deletes unfinished downloads that will not be continued. Finished songs are never touched. */
    fun deleteUnusedParts(videosInQueue: Set<String>) {
        for (part in unfinishedFiles()) {
            val videoId = part.name.substringBefore('.')

            if (videoId !in videosInQueue) {
                part.delete()
            }
        }
    }

    fun deletePartsOf(videoId: String) {
        unfinishedFiles()
            .filter { it.name.substringBefore('.') == videoId }
            .forEach { it.delete() }
    }

    private fun unfinishedFiles(): List<File> = allFiles().filter { it.name.endsWith(".part") }

    private fun allFiles(): List<File> =
        listOf(audioFolder, coverFolder).flatMap { it.listFiles().orEmpty().toList() }

    private companion object {
        val AUDIO_EXTENSIONS = listOf("webm", "m4a")
    }
}
