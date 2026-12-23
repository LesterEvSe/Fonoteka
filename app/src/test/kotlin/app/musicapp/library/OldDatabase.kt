package app.musicapp.library

import android.content.Context
import com.grack.nanojson.JsonObject
import com.grack.nanojson.JsonParser
import java.io.File

/** A database file of an older version, made from the structure that is saved in git. */
fun createOldDatabase(context: Context, version: Int, vararg commands: String): ByteArray {
    val file = File("schemas/app.musicapp.library.MusicDatabase/$version.json")
    val structure = JsonParser.`object`().from(file.readText()).getObject("database")

    val tables = structure.getArray("entities").filterIsInstance<JsonObject>().flatMap(::createTable)
    val setup = structure.getArray("setupQueries").filterIsInstance<String>()

    return createDatabaseFile(context, *(tables + setup + commands + "PRAGMA user_version = $version").toTypedArray())
}

private fun createTable(entity: JsonObject): List<String> {
    val name = entity.getString("tableName")
    val indices = entity.getArray("indices").orEmpty().filterIsInstance<JsonObject>()
    val commands = listOf(entity) + indices

    return commands.map { it.getString("createSql").replace("\${TABLE_NAME}", name) }
}
