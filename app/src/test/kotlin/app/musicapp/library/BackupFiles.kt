package app.musicapp.library

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

suspend fun LibraryBackup.saveBytes(): ByteArray {
    val output = ByteArrayOutputStream()
    save(output)

    return output.toByteArray()
}

suspend fun LibraryBackup.readBytes(bytes: ByteArray): MusicList = read(ByteArrayInputStream(bytes))

/** All rows of all tables, also of tables that a backup could forget. */
fun MusicDatabase.dump(): Map<String, Set<List<String?>>> {
    val query = """
        SELECT name FROM sqlite_master
        WHERE type = 'table' AND name NOT LIKE 'sqlite_%' AND name NOT IN ('android_metadata', 'room_master_table')
    """
    val tables = mutableListOf<String>()

    openHelper.readableDatabase.query(query).use { rows ->
        while (rows.moveToNext()) {
            tables += rows.getString(0)
        }
    }

    return tables.associateWith(::dumpTable)
}

private fun MusicDatabase.dumpTable(table: String): Set<List<String?>> {
    val found = mutableSetOf<List<String?>>()

    openHelper.readableDatabase.query("SELECT * FROM $table").use { rows ->
        while (rows.moveToNext()) {
            found += List(rows.columnCount) { column -> rows.getString(column) }
        }
    }

    return found
}

/** A database file made with plain SQL, as another app would do it. */
fun createDatabaseFile(context: Context, vararg commands: String): ByteArray {
    val file = context.getDatabasePath("other.db")
    file.parentFile!!.mkdirs()

    SQLiteDatabase.openOrCreateDatabase(file, null).use { database ->
        commands.forEach(database::execSQL)
    }

    return file.readBytes().also { context.deleteDatabase("other.db") }
}
