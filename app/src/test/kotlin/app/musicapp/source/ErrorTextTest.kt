package app.musicapp.source

import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals

class ErrorTextTest {
    @Test
    fun `keeps the type and message of every cause`() {
        val error = YouTubeRefusedException("stopped", IOException("Sign in to confirm you're not a bot"))

        assertEquals(
            "YouTubeRefusedException: stopped <- IOException: Sign in to confirm you're not a bot",
            describeError(error),
        )
    }

    @Test
    fun `hides links and internet addresses`() {
        val error = IOException("failed https://a.example/b?ip=192.0.2.1 from /192.0.2.1:443 and 2001:db8:0:1:2:3:4:5 at 10:20:30")

        assertEquals("IOException: failed (link) from /(address):443 and (address) at 10:20:30", describeError(error))
    }
}
