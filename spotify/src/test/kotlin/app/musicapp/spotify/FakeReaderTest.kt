package app.musicapp.spotify

import java.io.InputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking

/** The app can work with any reader, so replacing one does not change the app. */
class FakeReaderTest {
    private class FakeReader<Input>(private val name: String) : SpotifyReader<Input> {
        override suspend fun read(input: Input) =
            listOf(SpotifyItem(SpotifyType.PLAYLIST, name, coverUrl = null, spotifyId = null, songs = emptyList()))
    }

    @Test
    fun `other readers can take the place of the real ones`() {
        val readers = SpotifyReaders(link = FakeReader("from a link"), dataFile = FakeReader("from a file"))

        assertEquals(listOf("from a link", "from a file"), namesOf(readers, "any text", InputStream.nullInputStream()))
    }

    /** Stands for the app: it sees only the interface. */
    private fun namesOf(readers: SpotifyReaders, link: String, file: InputStream): List<String> = runBlocking {
        val items = readers.link.read(link) + readers.dataFile.read(file)

        items.map { it.name }
    }
}
