package app.musicapp.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.musicapp.R
import app.musicapp.library.MusicList
import java.time.LocalDate

/** Not a database type: then Android could add a second ending to the name. */
private const val ANY_FILE = "application/octet-stream"

/** Saves the list of music to a file that the user chooses, and reads it back. */
@Composable
fun BackupCard(model: BackupViewModel) {
    val state by model.state.collectAsState()

    val chooseNewFile = rememberLauncherForActivityResult(CreateDocument(ANY_FILE)) { file ->
        file?.let(model::save)
    }
    val chooseCopy = rememberLauncherForActivityResult(OpenDocument()) { file ->
        file?.let(model::open)
    }

    Card(Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(stringResource(R.string.backup), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.backup_explained), style = MaterialTheme.typography.bodyMedium)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    enabled = !state.isWorking,
                    onClick = { chooseNewFile.launch("MusicApp ${LocalDate.now()}.db") },
                ) {
                    Text(stringResource(R.string.save_copy))
                }

                OutlinedButton(
                    enabled = !state.isWorking,
                    onClick = { chooseCopy.launch(arrayOf("*/*")) },
                ) {
                    Text(stringResource(R.string.restore))
                }
            }

            state.message?.let { Text(stringResource(explain(it))) }
        }
    }

    state.question?.let { question ->
        ReplaceDialog(question, onReplace = { model.replace(question) }, onCancel = model::cancel)
    }
}

@Composable
private fun ReplaceDialog(question: RestoreQuestion, onReplace: () -> Unit, onCancel: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(R.string.replace_question)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.list_now, describe(question.current)))
                Text(stringResource(R.string.list_in_copy, describe(question.copy)))
                Text(stringResource(R.string.replace_explained))
            }
        },
        confirmButton = { TextButton(onClick = onReplace) { Text(stringResource(R.string.replace)) } },
        dismissButton = { TextButton(onClick = onCancel) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun describe(list: MusicList): String {
    val songs = countSongs(list.tracks.size)
    val playlists = countPlaylists(list.playlists.size)

    return "$songs, $playlists"
}

private fun explain(message: BackupMessage): Int = when (message) {
    BackupMessage.SAVED -> R.string.copy_saved
    BackupMessage.NOT_SAVED -> R.string.copy_not_saved
    BackupMessage.RESTORED -> R.string.restored
    BackupMessage.NOT_RESTORED -> R.string.not_restored
    BackupMessage.BAD_COPY -> R.string.bad_copy
    BackupMessage.NEWER_COPY -> R.string.newer_copy
}
