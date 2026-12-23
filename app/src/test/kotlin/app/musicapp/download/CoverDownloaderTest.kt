package app.musicapp.download

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import app.musicapp.library.MusicFiles
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import okio.Buffer
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CoverDownloaderTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val server = MockWebServer()

    @BeforeTest
    fun start() = server.start()

    @AfterTest
    fun stop() = server.close()

    @Test
    fun `cuts out the middle square`() {
        server.enqueue(pictureAnswer())
        val cover = assertNotNull(createDownloader().save("a"))
        val picture = BitmapFactory.decodeFile(cover.path)

        assertEquals("a.jpg", cover.name)
        assertEquals(72, picture.width)
        assertEquals(72, picture.height)
        assertTrue(Color.red(picture.getPixel(2, 36)) > 200, "the blue sides are cut off")
    }

    @Test
    fun `takes the next picture when the best one is missing`() {
        server.enqueue(MockResponse(code = 404))
        server.enqueue(pictureAnswer())

        assertNotNull(createDownloader().save("a"))
        assertEquals("/best", server.takeRequest().url.encodedPath)
        assertEquals("/small", server.takeRequest().url.encodedPath)
    }

    @Test
    fun `no picture is not an error and leaves no file`() {
        server.enqueue(MockResponse(code = 404))
        server.enqueue(MockResponse(body = "not a picture"))

        assertNull(createDownloader().save("a"))
        assertEquals(0, MusicFiles(folder.root).coverFolder.list()!!.size)
    }

    @Test
    fun `a saved cover is not downloaded again`() {
        server.enqueue(pictureAnswer())
        createDownloader().save("a")
        createDownloader().save("a")

        assertEquals(1, server.requestCount)
    }

    private fun createDownloader(): CoverDownloader {
        val addresses = listOf("/best", "/small").map { server.url(it).toString() }
        return CoverDownloader(OkHttpClient(), { addresses }, MusicFiles(folder.root))
    }

    /** 128x72, the middle square is red and the sides are blue. */
    private fun pictureAnswer(): MockResponse {
        val picture = Bitmap.createBitmap(128, 72, Bitmap.Config.ARGB_8888)
        picture.eraseColor(Color.BLUE)
        val red = IntArray(72 * 72) { Color.RED }
        picture.setPixels(red, 0, 72, 28, 0, 72, 72)

        val output = ByteArrayOutputStream()
        picture.compress(Bitmap.CompressFormat.PNG, 100, output)

        return MockResponse.Builder().body(Buffer().write(output.toByteArray())).build()
    }
}
