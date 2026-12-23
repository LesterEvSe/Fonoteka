package app.musicapp.source

import kotlin.test.Test
import kotlin.test.assertEquals

class AdBreakTest {
    @Test
    fun `no ad means no waiting`() {
        assertEquals(0.0, secondsFor(ads = ""))
    }

    @Test
    fun `waits for the whole ad, but not for the ad after the song`() {
        assertEquals(6.0, secondsFor(adBeforeSong("""{"playerVars": "length_seconds=6&noiba=1"}""")))
    }

    @Test
    fun `waits only until the ad can be skipped`() {
        val ad = """{"skipOffsetMilliseconds": 5000, "playerVars": "length_seconds=60"}"""
        assertEquals(5.0, secondsFor(adBeforeSong(ad)))
    }

    @Test
    fun `an ad without a length gets a long wait`() {
        assertEquals(30.0, secondsFor(adBeforeSong("{}")))
    }

    @Test
    fun `adds up several ads in the newer form`() {
        val layouts = listOf(6, 15).joinToString { seconds ->
            """{"playerBytesAdLayoutRenderer": {"renderingContent": {
                "instreamVideoAdRenderer": {"playerVars": "length_seconds=$seconds"}
            }}}"""
        }
        val slot = """
            , "adSlots": [{"adSlotRenderer": {
                "adSlotMetadata": {"triggerEvent": "SLOT_TRIGGER_EVENT_BEFORE_CONTENT"},
                "fulfillmentContent": {"fulfilledLayout": {"playerBytesAdLayoutRenderer": {
                    "renderingContent": {
                        "playerBytesSequentialLayoutRenderer": {"sequentialLayouts": [$layouts]}
                    }
                }}}
            }}]
        """

        assertEquals(21.0, secondsFor(slot))
    }

    private fun secondsFor(ads: String): Double =
        readPlayerAnswer(playerAnswer(ads = ads), "song1").secondsToWait
}
