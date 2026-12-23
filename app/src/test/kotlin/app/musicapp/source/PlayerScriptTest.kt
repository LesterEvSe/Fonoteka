package app.musicapp.source

import okhttp3.HttpUrl.Companion.toHttpUrl
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class PlayerScriptTest {
    private val source = readExample("player-script.js")
    private val format = AudioFormat(251, "audio/webm; codecs=\"opus\"", 140_000, 100, "1")

    @Test
    fun `finds the timestamp and the link function`() {
        assertEquals(20802, findSignatureTimestamp(source))
        assertEquals("open", findLinkFunction(source))
    }

    @Test
    fun `unlocks n and the signature`() {
        val audio = OfferedAudio(format, "https://a.example/play?n=abc&itag=251", "Xsign=ature", "sig")
        val url = PlayerScript(source).unlock(audio).toHttpUrl()

        assertEquals("cba-ok", url.queryParameter("n"))
        assertEquals("sign=ature", url.queryParameter("sig"))
        assertEquals("251", url.queryParameter("itag"))
    }

    @Test
    fun `an open link gets only a new n`() {
        val audio = OfferedAudio(format, "https://a.example/play?n=abc&sig=ready", null, "sig")
        val url = PlayerScript(source).unlock(audio).toHttpUrl()

        assertEquals("cba-ok", url.queryParameter("n"))
        assertEquals("ready", url.queryParameter("sig"))
    }

    @Test
    fun `a link without n stays without n`() {
        val audio = OfferedAudio(format, "https://a.example/play?itag=251", null, "sig")
        val url = PlayerScript(source).unlock(audio).toHttpUrl()

        assertNull(url.queryParameter("n"))
    }

    @Test
    fun `a changed script gives a clear error`() {
        assertFailsWith<AudioNotFoundException> { PlayerScript("var changed;") }
        assertFailsWith<AudioNotFoundException> { findLinkFunction("var changed;") }
    }

    @Test
    fun `a script that stops gives a clear error`() {
        val broken = source.replace("var Link,open;", "missing.call();")
        val audio = OfferedAudio(format, "https://a.example/play?n=abc", null, "sig")

        assertFailsWith<AudioNotFoundException> { PlayerScript(broken).unlock(audio) }
    }
}
