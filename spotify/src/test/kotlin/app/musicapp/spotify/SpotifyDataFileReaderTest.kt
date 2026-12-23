package app.musicapp.spotify

import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

class SpotifyDataFileReaderTest {
    private val folder = "Spotify Account Data"

    private val fullZip = zipOf(
        "$folder/ReadMeFirst.pdf" to "not needed".toByteArray(),
        "$folder/Playlist1.json" to exampleFile("Playlist1.json"),
        "$folder/Userdata.json" to "{ not even JSON".toByteArray(),
        "$folder/Playlist2.json" to exampleFile("Playlist2.json"),
        "$folder/YourLibrary.json" to exampleFile("YourLibrary.json"),
    )

    @Test
    fun `reads all playlists and saved songs from the ZIP file`() {
        val items = read(fullZip)

        assertEquals(listOf("Evening", "Nothing here yet", "Evening", "夜の音楽", "Liked Songs"), items.map { it.name })
        assertTrue(items.all { it.type == SpotifyType.PLAYLIST })
        assertEquals("Glass Kite", items.last().songs.single().title)
    }

    @Test
    fun `playlists with the same name stay separate`() {
        val evenings = read(fullZip).filter { it.name == "Evening" }

        assertEquals(listOf(3, 1), evenings.map { it.songs.size })
    }

    @Test
    fun `reads a single JSON file`() {
        val withMark = "\uFEFF".toByteArray() + exampleFile("Playlist2.json")

        assertEquals(2, read(exampleFile("Playlist1.json")).size)
        assertEquals(2, read(withMark).size)
        assertEquals("Liked Songs", read(exampleFile("YourLibrary.json")).single().name)
    }

    @Test
    fun `keeps the order and repeated songs, and counts podcasts and audiobooks`() {
        val playlist = read(exampleFile("Playlist1.json")).first()

        val song = SpotifySong(
            title = "Paper Boats",
            artist = "The Example Band",
            album = "Invented Songs",
            seconds = null,
            coverUrl = null,
            spotifyId = "0000000000000000000001",
        )

        assertEquals(song, playlist.songs.first())
        assertEquals(song, playlist.songs.last())
        assertEquals(2, playlist.skipped)
    }

    @Test
    fun `a local file has no ID but has a length`() {
        val song = read(exampleFile("Playlist1.json")).first().songs[1]

        assertEquals(SpotifySong("Garage Demo: Take 2", "My Friend", null, 125, null, null), song)
    }

    @Test
    fun `a badly written local file does not stop the others`() {
        val uris = listOf("spotify:local:::100%:7", "spotify:local:", "something new")
        val items = uris.joinToString { uri -> """{"localTrack": {"uri": "$uri"}}""" }
        val playlist = read("""{"playlists": [{"name": "A", "items": [$items]}]}""".toByteArray()).single()

        assertEquals("100%", playlist.songs.single().title)
        assertEquals(2, playlist.skipped)
    }

    @Test
    fun `missing fields do not stop the import`() {
        val (first, second) = read(exampleFile("Playlist2.json"))

        assertEquals("Вигадана пісня", first.songs.single().title)
        assertEquals(SpotifySong("Only a title", null, null, null, null, null), second.songs.single())
        assertEquals(1, second.skipped)

        val unnamed = read("""{"playlists": [{}]}""".toByteArray()).single()

        assertEquals("", unnamed.name)
        assertEquals(emptyList(), unnamed.songs)
    }

    @Test
    fun `a file from somewhere else is refused`() {
        val otherZip = zipOf("photos/cat.json" to "{}".toByteArray())
        val files = listOf(ByteArray(0), "hello".toByteArray(), "[]".toByteArray(), "{}".toByteArray(), otherZip)

        for (file in files) {
            assertProblem(SpotifyProblem.NOT_SPOTIFY_FILE) { read(file) }
        }
    }

    @Test
    fun `a file cut at any place never looks complete`() {
        for (size in 4 until fullZip.size - 22) {
            assertProblem(SpotifyProblem.DAMAGED_FILE) { read(fullZip.copyOf(size)) }
        }
    }

    @Test
    fun `a damaged JSON file is refused without showing its content`() {
        val json = """{"playlists": [{"name": secret"""
        val zip = zipOf("Playlist1.json" to exampleFile("Playlist1.json"), "Playlist2.json" to json.toByteArray())

        assertProblem(SpotifyProblem.DAMAGED_FILE) { read(json.toByteArray()) }
        assertProblem(SpotifyProblem.DAMAGED_FILE) { read(zip) }

        val error = runCatching { read(json.toByteArray()) }.exceptionOrNull()

        assertNull(error?.cause)
    }

    @Test
    fun `changed bytes inside the ZIP file are noticed`() {
        val zip = zipOf("Playlist1.json" to exampleFile("Playlist1.json"))
        val middle = zip.size / 2
        zip[middle] = (zip[middle] + 1).toByte()

        assertProblem(SpotifyProblem.DAMAGED_FILE) { read(zip) }
    }

    @Test
    fun `an unreasonably large file in the ZIP is refused`() {
        val zip = zipOf("Playlist1.json" to ByteArray(17 * 1024 * 1024))

        assertTrue(zip.size < 100_000)
        assertProblem(SpotifyProblem.FILE_TOO_LARGE) { read(zip) }
    }

    private fun read(file: ByteArray): List<SpotifyItem> = runBlocking {
        SpotifyDataFileReader().read(file.inputStream())
    }

    private fun zipOf(vararg files: Pair<String, ByteArray>): ByteArray {
        val bytes = ByteArrayOutputStream()

        ZipOutputStream(bytes).use { zip ->
            for ((name, content) in files) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(content)
            }
        }

        return bytes.toByteArray()
    }
}
