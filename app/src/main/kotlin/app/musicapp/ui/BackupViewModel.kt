package app.musicapp.ui

import android.content.ContentResolver
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.musicapp.download.SyncRun
import app.musicapp.download.SyncScheduler
import app.musicapp.library.BadCopyException
import app.musicapp.library.Library
import app.musicapp.library.LibraryBackup
import app.musicapp.library.MusicList
import app.musicapp.library.NewerCopyException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class BackupState(
    val isWorking: Boolean = false,
    val message: BackupMessage? = null,
    /** The user must say if it may replace the library. */
    val question: RestoreQuestion? = null,
)

class RestoreQuestion(val current: MusicList, val copy: MusicList)

enum class BackupMessage {
    SAVED,
    NOT_SAVED,
    RESTORED,
    NOT_RESTORED,
    BAD_COPY,
    NEWER_COPY,
}

class BackupViewModel(
    private val library: Library,
    private val backup: LibraryBackup,
    private val syncRun: SyncRun,
    private val scheduler: SyncScheduler,
    private val resolver: ContentResolver,
) : ViewModel() {
    private val currentState = MutableStateFlow(BackupState())
    val state: StateFlow<BackupState> = currentState

    fun save(file: Uri) = work(BackupMessage.NOT_SAVED) {
        withContext(Dispatchers.IO) {
            // "t" empties the file first, if the user chose an old copy.
            val output = checkNotNull(resolver.openOutputStream(file, "wt"))
            output.use { backup.save(it) }
        }

        BackupState(message = BackupMessage.SAVED)
    }

    /** Checks the copy. A library that is not empty is replaced only after the user agrees. */
    fun open(file: Uri) = work(BackupMessage.NOT_RESTORED) {
        val copy = withContext(Dispatchers.IO) {
            val input = checkNotNull(resolver.openInputStream(file))
            input.use { backup.read(it) }
        }
        val current = library.readAll()

        if (current.isEmpty) restore(copy) else BackupState(question = RestoreQuestion(current, copy))
    }

    fun replace(question: RestoreQuestion) = work(BackupMessage.NOT_RESTORED) { restore(question.copy) }

    fun cancel() {
        currentState.value = BackupState()
    }

    private suspend fun restore(copy: MusicList): BackupState {
        scheduler.stop()
        syncRun.replaceLibrary(copy)
        scheduler.start()

        return BackupState(message = BackupMessage.RESTORED)
    }

    private fun work(messageIfFailed: BackupMessage, action: suspend () -> BackupState) {
        currentState.value = BackupState(isWorking = true)

        viewModelScope.launch {
            currentState.value = try {
                action()
            } catch (_: NewerCopyException) {
                BackupState(message = BackupMessage.NEWER_COPY)
            } catch (_: BadCopyException) {
                BackupState(message = BackupMessage.BAD_COPY)
            } catch (error: Exception) {
                // The file belongs to another app, for example Google Drive, so any error is possible.
                ensureActive()
                Log.w("Backup", "Did not work: ${error.javaClass.name}")
                BackupState(message = messageIfFailed)
            }
        }
    }
}
