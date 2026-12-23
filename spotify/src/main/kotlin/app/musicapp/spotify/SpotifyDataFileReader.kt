package app.musicapp.spotify

import com.grack.nanojson.JsonObject
import com.grack.nanojson.JsonParser
import com.grack.nanojson.JsonParserException
import java.io.IOException
import java.io.InputStream
import java.net.URLDecoder
import java.util.zip.ZipInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible

// A song takes about 330 bytes, so even 40,000 songs in one file fit.
private const val MAX_JSON_BYTES = 16 * 1024 * 1024
private const val MAX_ZIP_BYTES = 32 * 1024 * 1024

private const val ZIP_START = "PK\u0003\u0004"
private const val ZIP_END = "PK\u0005\u0006"

// The end mark is followed by at most 18 bytes and a comment of up to 65,535 bytes.
private const val ZIP_END_BYTES = 22 + 65_535

private val neededFile = Regex("""(Playlist\d*|YourLibrary)\.json""", RegexOption.IGNORE_CASE)

/**
 * Reads the "Account data" package that Spotify sends on request. Playlists are in Playlist1.json,
 * Playlist2.json and so on, saved songs are in YourLibrary.json.
 *
 * The content is personal: it stays in memory, and errors do not repeat any of it.
 */
internal class SpotifyDataFileReader : SpotifyReader<InputStream> {
    override suspend fun read(input: InputStream): List<SpotifyItem> = runInterruptible(Dispatchers.IO) {
        val file = readLimited(input, MAX_ZIP_BYTES)
        val start = file.decodeToString(endIndex = minOf(ZIP_START.length, file.size))

        if (start == ZIP_START) readZip(file) else readJson(file)
    }

    private fun readZip(file: ByteArray): List<SpotifyItem> {
        // Without this check, a file cut between two entries would look complete and lose playlists.
        val endBytes = minOf(ZIP_END_BYTES, file.size)
        val end = String(file, file.size - endBytes, endBytes, Charsets.ISO_8859_1)

        if (ZIP_END !in end) {
            throw SpotifyException(SpotifyProblem.DAMAGED_FILE)
        }

        val jsonFiles = try {
            unpackNeeded(file)
        } catch (error: IOException) {
            throw SpotifyException(SpotifyProblem.DAMAGED_FILE, error)
        }

        if (jsonFiles.isEmpty()) {
            throw SpotifyException(SpotifyProblem.NOT_SPOTIFY_FILE)
        }

        return jsonFiles.flatMap(::readJson)
    }

    private fun unpackNeeded(file: ByteArray): List<ByteArray> {
        val zip = ZipInputStream(file.inputStream())
        val entries = generateSequence { zip.nextEntry }

        return entries
            .filter { entry -> neededFile.matches(entry.name.substringAfterLast('/')) }
            .map { readLimited(zip, MAX_JSON_BYTES) }
            .toList()
    }

    private fun readLimited(input: InputStream, limit: Int): ByteArray {
        val bytes = input.readNBytes(limit + 1)

        if (bytes.size > limit) {
            throw SpotifyException(SpotifyProblem.FILE_TOO_LARGE)
        }

        return bytes
    }

    private fun readJson(file: ByteArray): List<SpotifyItem> {
        val text = file.decodeToString().removePrefix("\uFEFF").trimStart()

        if (!text.startsWith("{")) {
            throw SpotifyException(SpotifyProblem.NOT_SPOTIFY_FILE)
        }

        val content = try {
            JsonParser.`object`().from(text)
        } catch (_: JsonParserException) {
            throw SpotifyException(SpotifyProblem.DAMAGED_FILE)
        }

        return when {
            content.isArray("playlists") -> content.objects("playlists").map(::readPlaylist)
            content.isArray("tracks") -> readSavedSongs(content)
            else -> throw SpotifyException(SpotifyProblem.NOT_SPOTIFY_FILE)
        }
    }

    private fun readPlaylist(playlist: JsonObject): SpotifyItem {
        val songs = playlist.objects("items").map(::readPlaylistSong)

        return playlistOf(playlist.getString("name").orEmpty(), songs)
    }

    /** Spotify has no name for this list in the file, so it gets the one from the Spotify app. */
    private fun readSavedSongs(library: JsonObject): List<SpotifyItem> {
        val songs = library.objects("tracks").map { song ->
            songOf(song.getString("track"), song.getString("artist"), song.getString("album"), song.getString("uri"))
        }

        return if (songs.isEmpty()) emptyList() else listOf(playlistOf("Liked Songs", songs))
    }

    private fun playlistOf(name: String, songs: List<SpotifySong?>): SpotifyItem {
        val found = songs.filterNotNull()

        return SpotifyItem(
            type = SpotifyType.PLAYLIST,
            name = name,
            coverUrl = null,
            spotifyId = null,
            songs = found,
            skipped = songs.size - found.size,
        )
    }

    /** An item is one of: track, localTrack, episode, audiobook. The others are null. */
    private fun readPlaylistSong(item: JsonObject): SpotifySong? {
        val track = item.getObject("track", JsonObject())
        val localUri = item.getObject("localTrack", JsonObject()).getString("uri")

        if (localUri != null) {
            return readLocalSong(localUri)
        }

        return songOf(
            track.getString("trackName"),
            track.getString("artistName"),
            track.getString("albumName"),
            track.getString("trackUri"),
        )
    }

    /** The user's own file has no ID, only spotify:local:artist:album:title:seconds. */
    private fun readLocalSong(uri: String): SpotifySong? {
        val parts = uri.removePrefix("spotify:local:").split(":").map(::decode)
        val song = songOf(title = parts.getOrNull(2), artist = parts[0], album = parts.getOrNull(1), uri = null)

        return song?.copy(seconds = parts.getOrNull(3)?.toIntOrNull())
    }

    private fun decode(text: String): String = try {
        URLDecoder.decode(text, "UTF-8")
    } catch (_: IllegalArgumentException) {
        text
    }

    private fun songOf(title: String?, artist: String?, album: String?, uri: String?): SpotifySong? {
        if (title.isNullOrBlank()) {
            return null
        }

        return SpotifySong(
            title = title,
            artist = artist?.ifBlank { null },
            album = album?.ifBlank { null },
            seconds = null,
            coverUrl = null,
            spotifyId = uri?.substringAfter("spotify:track:", "")?.ifBlank { null },
        )
    }

    private fun JsonObject.isArray(name: String) = getArray(name, null) != null

    private fun JsonObject.objects(name: String) = getArray(name).orEmpty().filterIsInstance<JsonObject>()
}
