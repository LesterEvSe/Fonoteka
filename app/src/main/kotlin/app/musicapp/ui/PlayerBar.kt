package app.musicapp.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.musicapp.player.NowPlaying

/** The current song at the bottom of the pages. A tap opens the Now playing screen. */
@Composable
fun PlayerBar(song: NowPlaying, onPlayOrPause: () -> Unit, onOpen: () -> Unit) {
    ListItem(
        headlineContent = { Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        supportingContent = song.artist?.let { artist ->
            { Text(artist, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        },
        leadingContent = { Cover(song.cover, Modifier.size(48.dp)) },
        trailingContent = { PlayPauseButton(song.showPlayButton, onPlayOrPause) },
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        modifier = Modifier.clickable(onClick = onOpen),
    )
}
