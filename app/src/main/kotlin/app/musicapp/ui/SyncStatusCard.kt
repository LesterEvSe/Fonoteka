package app.musicapp.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.musicapp.R
import app.musicapp.download.Pause
import app.musicapp.download.PauseReason

/** What happens now, and the button to start or stop. */
@Composable
fun SyncStatusCard(state: SyncState, onSync: () -> Unit, onStop: () -> Unit) {
    val isRunning = state.status == SyncStatus.Running

    Card(Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(describe(state), style = MaterialTheme.typography.titleMedium)

            if (isRunning) {
                RunningSong(state)
            }

            val left = countSongs(state.songsLeft)
            Text(stringResource(R.string.ready_and_left, countSongs(state.readySongs), left))

            if (state.songsToSearch > 0) {
                Text(stringResource(R.string.to_search, countSongs(state.songsToSearch)))
            }

            if (isRunning) {
                OutlinedButton(onClick = onStop) { Text(stringResource(R.string.stop)) }
            } else {
                Button(onClick = onSync) { Text(stringResource(buttonText(state.status))) }
            }
        }
    }
}

@Composable
private fun RunningSong(state: SyncState) {
    if (state.currentSong != null) {
        Text(state.currentSong, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }

    LinearProgressIndicator(Modifier.fillMaxWidth())
}

private fun buttonText(status: SyncStatus): Int = when (status) {
    is SyncStatus.Paused, SyncStatus.ContinuesSoon -> R.string.try_now
    else -> R.string.sync
}

@Composable
private fun describe(state: SyncState): String = when (val status = state.status) {
    SyncStatus.Running -> stringResource(describeRunning(state))

    SyncStatus.Idle -> {
        val text = when {
            state.songsLeft + state.songsToSearch > 0 -> R.string.stopped
            state.failedSongs.isNotEmpty() -> R.string.finished_with_problems
            else -> R.string.nothing_to_download
        }
        stringResource(text)
    }

    SyncStatus.WaitingForNetwork ->
        stringResource(if (state.wifiOnly) R.string.waiting_for_wifi else R.string.waiting_for_internet)

    SyncStatus.ContinuesSoon -> stringResource(R.string.continues_soon)
    is SyncStatus.Paused -> describe(status.pause)
}

/** Downloads go first. Songs are searched when nothing is left to download. */
private fun describeRunning(state: SyncState): Int = when {
    state.currentSong != null || state.songsLeft > 0 -> R.string.downloading
    state.songsToSearch > 0 -> R.string.searching_songs
    else -> R.string.reading_playlists
}

@Composable
private fun describe(pause: Pause): String {
    val text = when (pause.reason) {
        PauseReason.REFUSED -> R.string.pause_refused
        PauseReason.NOT_WORKING -> R.string.pause_not_working
        PauseReason.NO_SPACE -> R.string.pause_no_space
    }

    return stringResource(text, formatTime(pause.until))
}
