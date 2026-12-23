package app.musicapp.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.musicapp.R
import app.musicapp.library.PlaylistSummary
import app.musicapp.library.Track
import java.io.File

@Composable
fun SongList(songs: List<Track>, coverOf: (Track) -> File?, onPlay: (Int) -> Unit) {
    LazyColumn(Modifier.fillMaxSize()) {
        itemsIndexed(songs) { index, song ->
            SongRow(song, coverOf(song), onClick = { onPlay(index) })
        }
    }
}

@Composable
private fun SongRow(song: Track, cover: File?, onClick: () -> Unit) {
    val length = song.seconds?.let(::formatLength)

    ListItem(
        headlineContent = { Text(song.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        supportingContent = song.artist?.let { artist ->
            { Text(artist, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        },
        leadingContent = { Cover(cover, Modifier.size(56.dp)) },
        trailingContent = length?.let { { Text(it) } },
        modifier = Modifier.clickable(onClick = onClick),
    )
}

@Composable
fun Playlists(playlists: List<PlaylistSummary>, onOpen: (PlaylistSummary) -> Unit) {
    if (playlists.isEmpty()) {
        Message(R.string.empty_playlists)
        return
    }

    LazyColumn(Modifier.fillMaxSize()) {
        items(playlists) { summary ->
            val downloaded = stringResource(R.string.songs_ready, summary.readySongs, summary.songs)

            ListItem(
                headlineContent = { Text(summary.playlist.name, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                supportingContent = { Text(downloaded) },
                modifier = Modifier.clickable { onOpen(summary) },
            )
        }
    }
}
