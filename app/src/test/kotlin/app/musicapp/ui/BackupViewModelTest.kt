package app.musicapp.ui

import android.content.Context
import android.net.Uri
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import app.musicapp.AppParts
import app.musicapp.download.WorkManagerRule
import app.musicapp.library.TrackState
import app.musicapp.library.song
import app.musicapp.library.stateOf
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The whole way: the real parts of the app and a file chosen by the user. */
@RunWith(RobolectricTestRunner::class)
class BackupViewModelTest {
    @get:Rule
    val folder = TemporaryFolder()

    @get:Rule
    val work = WorkManagerRule()

    private val parts by lazy { AppParts(ApplicationProvider.getApplicationContext<Context>()) }
    private val library by lazy { parts.library }
    private val file by lazy { File(folder.root, "copy.db") }

    private val model by lazy {
        BackupViewModel(library, parts.backup, parts.syncRun, parts.scheduler, parts.resolver)
    }

    @Test
    fun `an empty library is restored without a question, and the download starts`() {
        saveCopyWith("a")
        runBlocking { library.replaceAll(library.readAll().copy(emptyList(), emptyList()), parts.files) }

        val state = run { model.open(Uri.fromFile(file)) }

        assertEquals(BackupMessage.RESTORED, state.message)
        assertEquals(TrackState.QUEUED, runBlocking { library.stateOf("a") })
        assertEquals(1, work.unfinished("sync").size)
    }

    @Test
    fun `a library with music is replaced only after a question`() {
        saveCopyWith("a")
        runBlocking { library.addSong(song("b")) }

        val asked = run { model.open(Uri.fromFile(file)) }
        val question = assertNotNull(asked.question)

        assertEquals(2, question.current.tracks.size)
        assertEquals(1, question.copy.tracks.size)
        assertTrue(hasSong("b"))

        model.cancel()
        assertNull(model.state.value.question)
        assertTrue(hasSong("b"))

        assertEquals(BackupMessage.RESTORED, run { model.replace(question) }.message)
        assertFalse(hasSong("b"))
        assertTrue(hasSong("a"))
    }

    @Test
    fun `a wrong or missing file gives a message and changes nothing`() {
        runBlocking { library.addSong(song("a")) }
        file.writeText("notes")
        val missing = File(folder.root, "missing.db")

        assertEquals(BackupMessage.BAD_COPY, run { model.open(Uri.fromFile(file)) }.message)
        assertEquals(BackupMessage.NOT_RESTORED, run { model.open(Uri.fromFile(missing)) }.message)
        assertEquals(BackupMessage.NOT_SAVED, run { model.save(Uri.fromFile(folder.root)) }.message)
        assertTrue(hasSong("a"))
    }

    private fun saveCopyWith(videoId: String) {
        runBlocking { library.addSong(song(videoId)) }
        val state = run { model.save(Uri.fromFile(file)) }

        assertEquals(BackupMessage.SAVED, state.message)
    }

    private fun hasSong(videoId: String): Boolean = runBlocking { library.hasSong(videoId) }

    /** The model works on the main thread, and the test is on the same thread. */
    private fun run(action: () -> Unit): BackupState {
        action()

        while (model.state.value.isWorking) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(1)
        }

        return model.state.value
    }
}
