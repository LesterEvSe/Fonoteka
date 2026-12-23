package app.musicapp.spotify

private val spotifyLinkPattern =
    Regex("""(https?://)?((open|play)\.spotify\.com|spotify\.(link|app\.link))/.*|spotify:.+""", RegexOption.IGNORE_CASE)

/** Only recognises the link. Reading it comes later. */
fun isSpotifyLink(text: String): Boolean = spotifyLinkPattern.matches(text)
