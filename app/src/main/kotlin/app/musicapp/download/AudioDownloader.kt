package app.musicapp.download

import app.musicapp.source.AudioLink
import app.musicapp.source.YouTubeRefusedException
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.Duration
import java.time.Instant

/**
 * Saves the audio of one song.
 *
 * Data goes to a temporary file first. The song appears in the folder only when it is complete,
 * so an interrupted download never leaves a broken song. The next try continues where it stopped.
 */
class AudioDownloader(
    private val http: OkHttpClient,
    private val partSize: Long = 10L * 1024 * 1024,
    private val waitUntil: (Instant) -> Unit = ::sleepUntil,
) {
    fun save(link: AudioLink, folder: File): File {
        val finished = File(folder, "${link.videoId}.${link.format.fileExtension}")

        if (finished.exists()) {
            return finished
        }

        folder.mkdirs()
        val temporary = temporaryFile(link, folder)

        if (temporary.length() > link.format.size) {
            temporary.delete()
        }

        waitUntil(link.availableAt)

        while (temporary.length() < link.format.size) {
            savePart(link, temporary)
        }

        if (temporary.length() != link.format.size) {
            val got = temporary.length()
            temporary.delete()
            throw IOException("Got $got bytes instead of ${link.format.size}")
        }

        Files.move(temporary.toPath(), finished.toPath(), StandardCopyOption.ATOMIC_MOVE)
        return finished
    }

    /** The name describes the exact version of the file, so two versions are never mixed. */
    private fun temporaryFile(link: AudioLink, folder: File): File {
        val format = link.format
        val version = "${format.itag}-${format.lastModified}-${format.size}"

        return File(folder, "${link.videoId}.$version.part")
    }

    private fun savePart(link: AudioLink, temporary: File) {
        val start = temporary.length()
        val end = minOf(start + partSize, link.format.size) - 1

        val request = Request.Builder()
            .url(link.url)
            .header("User-Agent", link.userAgent)
            .header("Range", "bytes=$start-$end")
            .build()

        http.newCall(request).execute().use { answer ->
            checkAnswer(answer, "bytes $start-$end/${link.format.size}")

            FileOutputStream(temporary, true).use { output ->
                answer.body.byteStream().copyTo(output)
                output.fd.sync()
            }
        }

        if (temporary.length() == start) {
            throw IOException("YouTube sent an empty part")
        }
    }

    private fun checkAnswer(answer: Response, expectedRange: String) {
        if (answer.code == 403 || answer.code == 429) {
            throw YouTubeRefusedException("HTTP ${answer.code} for the audio file")
        }

        if (answer.code != 206) {
            throw IOException("HTTP ${answer.code} for the audio file")
        }

        val range = answer.header("Content-Range")

        if (range != expectedRange) {
            throw IOException("Asked for $expectedRange, got $range")
        }
    }
}

private fun sleepUntil(time: Instant) {
    val left = Duration.between(Instant.now(), time).toMillis()

    if (left > 0) {
        Thread.sleep(left)
    }
}
