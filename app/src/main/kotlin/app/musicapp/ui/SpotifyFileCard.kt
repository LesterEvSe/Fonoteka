package app.musicapp.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.musicapp.R

/** Spotify sends a ZIP file. One JSON file from it also works. */
private val fileTypes = arrayOf("application/zip", "application/json", "application/octet-stream")

@Composable
fun SpotifyFileCard(model: SpotifyFileViewModel) {
    val state by model.state.collectAsState()
    val askForNotifications = rememberNotificationQuestion()

    val chooseFile = rememberLauncherForActivityResult(OpenDocument()) { file ->
        if (file != null) {
            askForNotifications()
            model.open(file)
        }
    }

    Card(Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(stringResource(R.string.spotify_file), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.spotify_file_explained), style = MaterialTheme.typography.bodyMedium)

            OutlinedButton(enabled = !state.isReading, onClick = { chooseFile.launch(fileTypes) }) {
                Text(stringResource(R.string.spotify_open_file))
            }

            if (state.isReading) {
                Text(stringResource(R.string.spotify_reading))
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }

            state.result?.let { FileResultText(it) }
        }
    }
}

@Composable
private fun FileResultText(result: FileResult) {
    when (result) {
        is FileResult.Imported -> ImportedText(result)

        is FileResult.Failed ->
            Text(stringResource(explainSpotify(result.problem)), color = MaterialTheme.colorScheme.error)

        FileResult.NotImported ->
            Text(stringResource(R.string.spotify_not_imported), color = MaterialTheme.colorScheme.error)
    }
}

@Composable
private fun ImportedText(result: FileResult.Imported) {
    val songs = countSongs(result.newSongs)
    val playlists = countPlaylists(result.newPlaylists)

    Text(stringResource(R.string.spotify_imported, playlists, songs), color = MaterialTheme.colorScheme.primary)

    if (result.skipped > 0) {
        Text(stringResource(R.string.spotify_skipped, result.skipped))
    }
}
