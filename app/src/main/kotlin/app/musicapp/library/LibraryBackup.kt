package app.musicapp.library

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.io.OutputStream

/** The file is damaged or was not made by this app. */
open class BadCopyException : Exception("Not a complete MusicApp copy")

/** The file was made by a newer version of the app. */
class NewerCopyException : BadCopyException()

private const val SAVED_COPY = "saved-copy.db"
private const val OPENED_COPY = "opened-copy.db"

/**
 * Saves the list of music to one file and reads such a file. The file is an ordinary database.
 *
 * Never write its content to the log: it is the user's personal list.
 */
class LibraryBackup(private val context: Context, private val database: MusicDatabase) {
    /** SQLite makes the copy, so it is complete even if Sync is saving something at the same time. */
    suspend fun save(output: OutputStream) = withContext(Dispatchers.IO) {
        withTemporaryFile(SAVED_COPY) { copy ->
            database.openHelper.writableDatabase.execSQL("VACUUM INTO ?", arrayOf(copy.path))
            copy.inputStream().use { it.copyTo(output) }
        }
    }

    /** Checks the file and returns its content. The library itself is not changed. */
    suspend fun read(input: InputStream): MusicList = withContext(Dispatchers.IO) {
        withTemporaryFile(OPENED_COPY) { copy ->
            copy.outputStream().use { input.copyTo(it) }

            try {
                check(copy)
                readRows()
            } catch (_: RuntimeException) {
                // SQLite and Room have many different errors for a wrong file.
                ensureActive()
                throw BadCopyException()
            }
        }
    }

    private fun check(copy: File) {
        SQLiteDatabase.openDatabase(copy.path, null, SQLiteDatabase.OPEN_READWRITE).use { opened ->
            if (opened.version > MusicDatabase.VERSION) {
                throw NewerCopyException()
            }

            // Room would turn a file without a version into an empty library.
            if (opened.version < 1 || !opened.isDatabaseIntegrityOk) {
                throw BadCopyException()
            }
        }
    }

    /** Room updates a copy from an older version and refuses a database of another app. */
    private suspend fun readRows(): MusicList {
        val opened = MusicDatabase.open(context, OPENED_COPY)

        try {
            return opened.backup().readAll()
        } finally {
            opened.close()
        }
    }

    /** The file can also be left from last time, if the app was killed. */
    private suspend fun <T> withTemporaryFile(name: String, action: suspend (File) -> T): T {
        context.deleteDatabase(name)

        try {
            return action(context.getDatabasePath(name))
        } finally {
            context.deleteDatabase(name)
        }
    }
}
