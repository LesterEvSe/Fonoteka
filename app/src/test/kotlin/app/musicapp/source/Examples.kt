package app.musicapp.source

fun readExample(name: String): String =
    checkNotNull(PlayerScriptTest::class.java.getResource("/$name")).readText()

/** An answer in the form YouTube used on 23 December 2026, without personal values. */
fun playerAnswer(
    videoId: String = "song1",
    playability: String = """{"status": "OK"}""",
    formats: String = OPUS,
    ads: String = "",
): String = """
    {
        "playabilityStatus": $playability,
        "videoDetails": {
            "videoId": "$videoId", "title": "Carefree", "author": "Kevin MacLeod - Topic", "lengthSeconds": "205"
        },
        "streamingData": {"adaptiveFormats": [$formats]}
        $ads
    }
"""

fun audioFormat(itag: Int, mimeType: String, bitrate: Int, extra: String = ""): String = """
    {
        "itag": $itag,
        "mimeType": "$mimeType",
        "averageBitrate": $bitrate,
        "contentLength": "1000",
        "lastModified": "17",
        "signatureCipher": "s=Xab%3D&sp=sig&url=https://a.example/play%3Fn%3Dabc%26itag%3D$itag"
        $extra
    }
"""

val OPUS = audioFormat(251, "audio/webm; codecs=\\\"opus\\\"", 140_000)
val AAC = audioFormat(140, "audio/mp4; codecs=\\\"mp4a.40.2\\\"", 160_000)

fun adBeforeSong(ad: String): String = """
    , "adPlacements": [
        {"adPlacementRenderer": {
            "config": {"adPlacementConfig": {"kind": "AD_PLACEMENT_KIND_START"}},
            "renderer": {"instreamVideoAdRenderer": $ad}
        }},
        {"adPlacementRenderer": {
            "config": {"adPlacementConfig": {"kind": "AD_PLACEMENT_KIND_END"}},
            "renderer": {"instreamVideoAdRenderer": {"playerVars": "length_seconds=99"}}
        }}
    ]
"""
