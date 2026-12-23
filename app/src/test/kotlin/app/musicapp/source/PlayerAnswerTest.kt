package app.musicapp.source

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class PlayerAnswerTest {
    @Test
    fun `reads a locked link`() {
        val audio = readPlayerAnswer(playerAnswer(), "song1").audio.single()

        assertEquals("https://a.example/play?n=abc&itag=251", audio.url)
        assertEquals("Xab=", audio.lockedSignature)
        assertEquals("sig", audio.signatureParameter)
        assertEquals(1000, audio.format.size)
    }

    @Test
    fun `reads the details of the song`() {
        val details = readPlayerAnswer(playerAnswer(), "song1").details

        assertEquals(SongDetails("Carefree", "Kevin MacLeod", 205), details)
    }

    @Test
    fun `prefers Opus even when AAC has more bits`() {
        val answer = readPlayerAnswer(playerAnswer(formats = "$AAC, $OPUS"), "song1")

        assertEquals(251, chooseBest(answer.audio).format.itag)
    }

    @Test
    fun `takes AAC when there is no Opus`() {
        val answer = readPlayerAnswer(playerAnswer(formats = AAC), "song1")

        assertEquals("m4a", chooseBest(answer.audio).format.fileExtension)
    }

    @Test
    fun `leaves out video, changed loudness and dubbed voices`() {
        val video = audioFormat(136, "video/mp4", 900_000)
        val quiet = audioFormat(251, "audio/webm", 900_000, """, "isDrc": true""")
        val dubbed = audioFormat(251, "audio/webm", 900_000, """, "audioTrack": {"audioIsDefault": false}""")
        val answer = readPlayerAnswer(playerAnswer(formats = "$video, $quiet, $dubbed, $OPUS"), "song1")

        assertEquals(140_000, answer.audio.single().format.averageBitrate)
    }

    @Test
    fun `an answer about another song is not accepted`() {
        assertFailsWith<AudioNotFoundException> { readPlayerAnswer(playerAnswer("other"), "song1") }
    }

    @Test
    fun `a bot check stops the queue`() {
        val check = """{"status": "LOGIN_REQUIRED", "reason": "Sign in to confirm you’re not a bot"}"""

        assertFailsWith<YouTubeRefusedException> {
            readPlayerAnswer(playerAnswer(playability = check), "song1")
        }
    }

    /** The same signs as in yt-dlp, see YoutubeIE._real_extract. */
    @Test
    fun `too many requests and a captcha stop the queue, whatever the status is`() {
        val text = "This content isn't available, try again later"
        val inReason = """"reason": "$text""""
        val inDetails = """"reason": "Video unavailable", "errorScreen": {
            "playerErrorMessageRenderer": {"subreason": {"simpleText": "$text."}}
        }"""
        val inParts = """"reason": "Video unavailable", "errorScreen": {
            "playerErrorMessageRenderer": {"subreason": {"runs": [{"text": "$text"}, {"text": "."}]}}
        }"""
        val captcha = """"reason": "Video unavailable", "errorScreen": {"playerCaptchaViewModel": {}}"""

        for (status in listOf("ERROR", "UNPLAYABLE")) {
            for (problem in listOf(inReason, inDetails, inParts, captcha)) {
                val playability = """{"status": "$status", $problem}"""

                assertFailsWith<YouTubeRefusedException>(playability) {
                    readPlayerAnswer(playerAnswer(playability = playability), "song1")
                }
            }
        }
    }

    @Test
    fun `removed and private songs are unavailable`() {
        val removed = """{"status": "ERROR", "reason": "This video is unavailable"}"""
        val private = """{"status": "LOGIN_REQUIRED", "reason": "This is a private video"}"""

        for (playability in listOf(removed, private)) {
            assertFailsWith<SongUnavailableException> {
                readPlayerAnswer(playerAnswer(playability = playability), "song1")
            }
        }
    }

    @Test
    fun `an unknown problem never marks a song as unavailable`() {
        val unknown = """{"status": "UNPLAYABLE", "reason": "Something new"}"""

        assertFailsWith<AudioNotFoundException> {
            readPlayerAnswer(playerAnswer(playability = unknown), "song1")
        }
        assertFailsWith<AudioNotFoundException> { readPlayerAnswer("<html>", "song1") }
        assertFailsWith<AudioNotFoundException> { readPlayerAnswer(playerAnswer(formats = ""), "song1") }
    }
}
