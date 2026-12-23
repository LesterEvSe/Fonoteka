package app.musicapp.ui

import androidx.annotation.OptIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.util.UnstableApi
import app.musicapp.R
import app.musicapp.player.NowPlaying
import app.musicapp.player.PlayerConnection
import kotlinx.coroutines.delay
import androidx.media3.session.R as MediaIcons

@Composable
fun NowPlayingScreen(
    song: NowPlaying,
    player: PlayerConnection,
    onClose: () -> Unit,
    extraButton: @Composable () -> Unit,
) {
    Surface(Modifier.fillMaxSize()) {
        // Safe drawing also keeps away from the camera hole, which is on the side in landscape.
        BoxWithConstraints(Modifier.safeDrawingPadding().padding(horizontal = 24.dp)) {
            if (maxWidth > maxHeight) {
                WideLayout(song, player, onClose, extraButton)
            } else {
                TallLayout(song, player, onClose, extraButton)
            }
        }
    }
}

@Composable
private fun TallLayout(
    song: NowPlaying,
    player: PlayerConnection,
    onClose: () -> Unit,
    extraButton: @Composable () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CloseButton(onClose, Modifier.align(Alignment.Start))

        // The cover takes the space that the texts and buttons leave.
        Cover(song.cover, Modifier.weight(1f, fill = false).aspectRatio(1f))

        SongDetails(song, titleLines = 3, extraButton)
        PositionSlider(song, player)
        Controls(song, player)
    }
}

/** The cover on the left, the texts and controls on the right. */
@Composable
private fun WideLayout(
    song: NowPlaying,
    player: PlayerConnection,
    onClose: () -> Unit,
    extraButton: @Composable () -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
        Column(
            modifier = Modifier.weight(1f).fillMaxHeight().padding(bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CloseButton(onClose, Modifier.align(Alignment.Start))
            Cover(song.cover, Modifier.weight(1f, fill = false).aspectRatio(1f))
        }

        // It scrolls on a very low screen or with large text.
        Column(
            modifier = Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        ) {
            SongDetails(song, titleLines = 2, extraButton)
            PositionSlider(song, player)
            Controls(song, player)
        }
    }
}

@Composable
private fun CloseButton(onClose: () -> Unit, modifier: Modifier = Modifier) {
    TextButton(onClick = onClose, modifier = modifier) {
        Text(stringResource(R.string.close))
    }
}

@Composable
private fun ColumnScope.SongDetails(song: NowPlaying, titleLines: Int, extraButton: @Composable () -> Unit) {
    Text(
        text = song.title,
        style = MaterialTheme.typography.titleLarge,
        textAlign = TextAlign.Center,
        maxLines = titleLines,
        overflow = TextOverflow.Ellipsis,
    )
    song.artist?.let { Text(it, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    extraButton()

    if (song.cannotPlay) {
        Text(stringResource(R.string.cannot_play), color = MaterialTheme.colorScheme.error)
    }
}

@Composable
private fun PositionSlider(song: NowPlaying, player: PlayerConnection) {
    val position by produceState(player.positionMs(), song) {
        while (true) {
            value = player.positionMs()
            delay(500)
        }
    }

    // While the finger moves the slider, it does not follow the song.
    var dragged by remember { mutableStateOf<Float?>(null) }
    val shown = dragged ?: position.toFloat()

    Column(Modifier.fillMaxWidth()) {
        Slider(
            value = shown,
            valueRange = 0f..song.durationMs.toFloat(),
            onValueChange = { dragged = it },
            onValueChangeFinished = {
                dragged?.let { player.jumpTo(it.toLong()) }
                dragged = null
            },
        )

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatLength((shown / 1000).toInt()))
            Text(formatLength((song.durationMs / 1000).toInt()))
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun Controls(song: NowPlaying, player: PlayerConnection) {
    var shuffleIcon = MediaIcons.drawable.media3_icon_shuffle_off
    var shuffleName = R.string.shuffle_off

    if (song.shuffle) {
        shuffleIcon = MediaIcons.drawable.media3_icon_shuffle_on
        shuffleName = R.string.shuffle_on
    }

    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlayerButton(shuffleIcon, shuffleName, player::toggleShuffle)
        PlayerButton(MediaIcons.drawable.media3_icon_previous, R.string.previous, player::previous)
        BigPlayPauseButton(song.showPlayButton, player::playOrPause)
        PlayerButton(MediaIcons.drawable.media3_icon_next, R.string.next, player::next)
    }
}
