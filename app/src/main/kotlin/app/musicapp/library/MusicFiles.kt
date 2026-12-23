package app.musicapp.library

import java.io.File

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

    private fun unfinishedFiles(): List<File> {
        val folders = listOf(audioFolder, coverFolder)
        val files = folders.flatMap { it.listFiles().orEmpty().toList() }

        return files.filter { it.name.endsWith(".part") }
    }

    private companion object {
        val AUDIO_EXTENSIONS = listOf("webm", "m4a")
    }
}
