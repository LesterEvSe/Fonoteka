package app.musicapp.source

/**
 * One of YouTube's own apps, as it introduces itself to YouTube.
 *
 * YouTube changes what each app may do. When downloads stop working, compare these values with
 * INNERTUBE_CLIENTS in yt-dlp: yt_dlp/extractor/youtube/_base.py
 */
data class YouTubeClient(
    val name: String,
    val number: Int,
    val version: String,
    val userAgent: String,
    val deviceMake: String,
    val deviceModel: String,
    val osName: String,
    val osVersion: String,
    /** The links of this app are locked, and the key is in YouTube's player script. */
    val needsPlayerScript: Boolean,
    /** The question that makes YouTube give us a visitor number. Not every app may ask all of them. */
    val visitorMethod: String,
)

object YouTubeClients {
    /** Checked on 23 December 2026. */
    val SAMSUNG_TV = YouTubeClient(
        name = "TVHTML5",
        number = 7,
        version = "5.20260707",
        userAgent = "Mozilla/5.0 (SMART-TV; Linux; Tizen 2.4.0) AppleWebKit/538.1 " +
            "(KHTML, like Gecko) Version/2.4.0 TV Safari/538.1",
        deviceMake = "Samsung",
        deviceModel = "UKS9800",
        osName = "Tizen",
        osVersion = "2.4.0",
        needsPlayerScript = true,
        visitorMethod = "guide",
    )

    /** Gives only AAC. */
    val IOS_PRODUCER = YouTubeClient(
        name = "IOS_PRODUCER",
        number = 92,
        version = "0.147.945",
        userAgent = "com.google.ios.youtubeproducer/0.147.945 " +
            "(iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)",
        deviceMake = "Apple",
        deviceModel = "iPhone16,2",
        osName = "iPhone",
        osVersion = "18.3.2.22D82",
        needsPlayerScript = false,
        visitorMethod = "visitor_id",
    )
}
