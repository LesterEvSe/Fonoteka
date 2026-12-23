package app.musicapp.download

import app.musicapp.library.MusicFiles
import app.musicapp.source.CoverSource
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** Saves the cover of a song as a square picture. */
class CoverDownloader(
    private val http: OkHttpClient,
    private val source: CoverSource,
    private val files: MusicFiles,
) {
    /** Returns null if there is no cover. A song without a cover is still a good song. */
    fun save(videoId: String): File? {
        val finished = files.coverOf(videoId)

        if (finished.exists()) {
            return finished
        }

        for (address in source.findCovers(videoId)) {
            val square = readPicture(address)?.let(::cropToSquare) ?: continue
            write(square, finished)
            return finished
        }

        return null
    }

    private fun readPicture(address: String): ByteArray? {
        val request = Request.Builder().url(address).build()

        http.newCall(request).execute().use { answer ->
            return if (answer.isSuccessful) answer.body.bytes() else null
        }
    }

    /** Like a song, a cover appears only when it is complete. */
    private fun write(picture: ByteArray, finished: File) {
        val temporary = File(finished.path + ".part")
        temporary.writeBytes(picture)

        if (temporary.length() != picture.size.toLong()) {
            throw IOException("The cover was not saved completely")
        }

        Files.move(temporary.toPath(), finished.toPath(), StandardCopyOption.ATOMIC_MOVE)
    }
}
