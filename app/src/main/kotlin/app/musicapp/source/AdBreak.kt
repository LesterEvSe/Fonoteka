package app.musicapp.source

import com.grack.nanojson.JsonObject
import okhttp3.HttpUrl.Companion.toHttpUrl

/** Used when YouTube announces an ad without its length. */
private const val UNKNOWN_AD_SECONDS = 30.0

/**
 * YouTube gives the audio only after the ad before the song would have ended. We do not show ads,
 * so we wait for the same time: until the ad can be skipped, or until its end.
 *
 * The same rule in yt-dlp is called _get_available_at_timestamp.
 */
internal fun readSecondsToWait(answer: JsonObject): Double {
    val ads = adsFromPlacements(answer) + adsFromSlots(answer)
    return ads.sumOf(::secondsOf)
}

/** The older form of the ad list. */
private fun adsFromPlacements(answer: JsonObject): List<JsonObject> {
    val placements = answer.getArray("adPlacements")
        .filterIsInstance<JsonObject>()
        .map { it.getObject("adPlacementRenderer") }

    val beforeSong = placements.filter { placement ->
        val config = placement.getObject("config").getObject("adPlacementConfig")
        config.getString("kind") == "AD_PLACEMENT_KIND_START"
    }

    return beforeSong.mapNotNull { findAd(it.getObject("renderer")) }
}

/** The newer form of the ad list. One slot can hold several ads. */
private fun adsFromSlots(answer: JsonObject): List<JsonObject> {
    val slots = answer.getArray("adSlots")
        .filterIsInstance<JsonObject>()
        .map { it.getObject("adSlotRenderer") }

    val beforeSong = slots.filter { slot ->
        val trigger = slot.getObject("adSlotMetadata").getString("triggerEvent")
        trigger == "SLOT_TRIGGER_EVENT_BEFORE_CONTENT"
    }

    return beforeSong.flatMap { slot ->
        val layout = slot.getObject("fulfillmentContent").getObject("fulfilledLayout")
        val content = contentOf(layout)
        val sequence = content.getObject("playerBytesSequentialLayoutRenderer").getArray("sequentialLayouts")
        val contents = listOf(content) + sequence.filterIsInstance<JsonObject>().map(::contentOf)

        contents.mapNotNull(::findAd)
    }
}

private fun contentOf(layout: JsonObject): JsonObject =
    layout.getObject("playerBytesAdLayoutRenderer").getObject("renderingContent")

private fun findAd(renderer: JsonObject): JsonObject? {
    if (!renderer.has("instreamVideoAdRenderer")) {
        return null
    }

    return renderer.getObject("instreamVideoAdRenderer")
}

private fun secondsOf(ad: JsonObject): Double {
    if (ad.isNumber("skipOffsetMilliseconds")) {
        return ad.getDouble("skipOffsetMilliseconds") / 1000
    }

    val parameters = "https://localhost/?${ad.getString("playerVars", "")}".toHttpUrl()
    val length = parameters.queryParameter("length_seconds")?.toDoubleOrNull()

    return length ?: UNKNOWN_AD_SECONDS
}
