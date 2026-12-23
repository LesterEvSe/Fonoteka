package app.musicapp.match

import app.musicapp.source.YouTubeSearch
import app.musicapp.source.describeError
import app.musicapp.spotify.SpotifySong
import app.musicapp.spotify.spotifyReaders
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.Assume.assumeTrue

private const val PAUSE_MILLIS = 5000L

/**
 * Tries the matching on the user's own songs with the real YouTube Music. It is skipped in usual
 * test runs. `scripts/try-matching.sh` starts it and explains the settings.
 *
 * Titles are personal, so they are written only to the file that the user names.
 */
class RealSongsTest {
    @Test
    fun `match songs from a Spotify data file`() = runBlocking {
        val spotifyFile = System.getenv("MATCH_FILE").orEmpty()
        assumeTrue(spotifyFile.isNotEmpty())

        val count = System.getenv("MATCH_COUNT").orEmpty().ifEmpty { "50" }.toInt()
        val listFile = System.getenv("MATCH_LIST").orEmpty()

        val http = OkHttpClient()
        val playlists = File(spotifyFile).inputStream().use { spotifyReaders(http).dataFile.read(it) }
        val songs = chooseSongs(playlists.flatMap { it.songs }, count)
        val lines = matchAll(songs, SongMatcher(YouTubeSearch(http)))

        if (listFile.isNotEmpty()) {
            File(listFile).writeText(lines.joinToString("\n\n"))
        }
    }

    /** Always the same songs, so that two runs can be compared. */
    private fun chooseSongs(songs: List<SpotifySong>, count: Int): List<SpotifySong> =
        songs.distinctBy { it.title to it.artist }.shuffled(Random(1)).take(count)

    private suspend fun matchAll(songs: List<SpotifySong>, matcher: SongMatcher): List<String> {
        val counts = sortedMapOf<String, Int>()
        val lines = mutableListOf<String>()

        for (song in songs) {
            val match = try {
                matcher.match(song)
            } catch (error: Exception) {
                // Another try could make a refusal longer. What we already have is still useful.
                println("matching: stopped, ${describeError(error)}")
                break
            }

            val decision = match.javaClass.simpleName
            counts.merge(decision, 1, Int::plus)
            lines += "$decision: ${song.artist} | ${song.title} | ${song.album}\n" + describe(match)

            delay(PAUSE_MILLIS)
        }

        println("matching: ${lines.size} of ${songs.size} songs, $counts")
        return lines
    }

    private fun describe(match: Match): String {
        val songs = when (match) {
            is Match.Sure -> listOf(match.song)
            is Match.NotSure -> match.songs.take(5)
            Match.NothingFound -> emptyList()
        }

        return songs.joinToString("\n") {
            "    ${it.artist} | ${it.title} | ${it.seconds} s | https://music.youtube.com/watch?v=${it.videoId}"
        }
    }
}
