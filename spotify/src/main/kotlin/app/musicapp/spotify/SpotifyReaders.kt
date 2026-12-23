package app.musicapp.spotify

import java.io.InputStream
import okhttp3.OkHttpClient

class SpotifyReaders(
    /** Knows only the name and the cover. */
    val link: SpotifyReader<String>,
    /** Takes the ZIP file from Spotify or one JSON file from it. The caller closes the stream. */
    val dataFile: SpotifyReader<InputStream>,
)

/** The readers that the app uses. To replace one, change its line here. */
fun spotifyReaders(http: OkHttpClient) = SpotifyReaders(
    link = SpotifyLinkReader(http),
    dataFile = SpotifyDataFileReader(),
)
