package app.musicapp.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.musicapp.R
import app.musicapp.library.PlaylistSummary
import app.musicapp.library.Problem
import app.musicapp.library.Track
import java.time.Instant

@Composable
fun PlaylistRow(summary: PlaylistSummary) {
    val playlist = summary.playlist
    val time = playlist.lastSync

    Column(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        Text(playlist.name, maxLines = 1, overflow = TextOverflow.Ellipsis)

        if (time == null) {
            Detail(stringResource(R.string.never_read))
        } else {
            Detail(stringResource(R.string.ready_of, summary.readySongs, countSongs(summary.songs)))
            Detail(stringResource(R.string.last_sync, formatDate(Instant.ofEpochMilli(time))))
        }

        if (playlist.hiddenSongs > 0) {
            Detail(stringResource(R.string.hidden_songs, countSongs(playlist.hiddenSongs)))
        }

        if (playlist.problem != null) {
            ErrorText(explainPlaylist(playlist.problem))
        }
    }
}

@Composable
fun FailedSongRow(track: Track, onRetry: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(track.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
            ErrorText(explainSong(track.problem))
        }

        TextButton(onClick = onRetry) { Text(stringResource(R.string.retry)) }
    }
}

@Composable
private fun Detail(text: String) {
    Text(
        text = text,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
    )
}

@Composable
private fun ErrorText(text: Int) {
    Text(
        text = stringResource(text),
        color = MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.bodyMedium,
    )
}

private fun explainSong(problem: Problem?): Int = when (problem) {
    Problem.NO_CONNECTION -> R.string.song_no_connection
    Problem.UNAVAILABLE -> R.string.song_unavailable
    Problem.NOT_FOUND, null -> R.string.song_not_found
}

private fun explainPlaylist(problem: Problem): Int = when (problem) {
    Problem.NO_CONNECTION -> R.string.playlist_no_connection
    Problem.UNAVAILABLE -> R.string.playlist_unavailable
    Problem.NOT_FOUND -> R.string.playlist_not_readable
}
