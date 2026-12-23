package app.musicapp.ui

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import app.musicapp.AppParts
import app.musicapp.download.WorkManagerRule
import app.musicapp.spotify.SpotifyProblem
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

private const val PLAYLISTS = """
{"playlists": [{"name": "Evening", "items": [
    {"track": {"trackName": "One", "artistName": "Artist", "albumName": "Album", "trackUri": "spotify:track:one"}},
    {"track": {"trackName": "Two", "artistName": "Artist", "albumName": "Album", "trackUri": "spotify:track:two"}},
    {"track": null, "episode": {"episodeName": "Talk"}}
]}]}
"""

@RunWith(RobolectricTestRunner::class)
class SpotifyFileViewModelTest {
    @get:Rule
    val folder = TemporaryFolder()

    @get:Rule
    val work = WorkManagerRule()

    private val parts by lazy { AppParts(ApplicationProvider.getApplicationContext<Context>()) }

    private val model by lazy {
        SpotifyFileViewModel(parts.spotify.dataFile, parts.spotifyImport, parts.scheduler, parts.resolver)
    }

    @Test
    fun `the songs are saved, and Sync starts`() {
        val result = open(PLAYLISTS)

        assertEquals(FileResult.Imported(newPlaylists = 1, newSongs = 2, skipped = 1), result)
        assertEquals(2, waiting())
        assertEquals(1, work.unfinished("sync").size)
    }

    @Test
    fun `a wrong, broken or missing file gives a message and saves nothing`() {
        assertEquals(FileResult.Failed(SpotifyProblem.NOT_SPOTIFY_FILE), open("notes"))
        assertEquals(FileResult.Failed(SpotifyProblem.DAMAGED_FILE), open(PLAYLISTS.take(60)))
        assertEquals(FileResult.NotImported, open(File(folder.root, "missing.zip")))
        assertEquals(0, waiting())
    }

    private fun open(content: String): FileResult? {
        val file = folder.newFile()
        file.writeText(content)

        return open(file)
    }

    private fun open(file: File): FileResult? {
        model.open(Uri.fromFile(file))
        waitUntil { !model.state.value.isReading }

        return model.state.value.result
    }

    private fun waiting(): Int = runBlocking { parts.matches.watchWaiting().first() }
}
