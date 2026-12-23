package app.musicapp.ui

import androidx.annotation.OptIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.media3.common.util.UnstableApi
import app.musicapp.R
import androidx.media3.session.R as MediaIcons

/** A round button with one of the icons that come with Media3. */
@Composable
fun PlayerButton(icon: Int, name: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick = onClick, modifier = modifier) {
        Icon(painterResource(icon), contentDescription = stringResource(name))
    }
}

@Composable
fun PlayPauseButton(showPlay: Boolean, onClick: () -> Unit) {
    PlayerButton(playIcon(showPlay), playName(showPlay), onClick)
}

/** The main button of the Now playing screen. */
@Composable
fun BigPlayPauseButton(showPlay: Boolean, onClick: () -> Unit) {
    FilledIconButton(onClick = onClick, modifier = Modifier.size(72.dp)) {
        Icon(
            painter = painterResource(playIcon(showPlay)),
            contentDescription = stringResource(playName(showPlay)),
            modifier = Modifier.size(36.dp),
        )
    }
}

@OptIn(UnstableApi::class)
private fun playIcon(showPlay: Boolean): Int =
    if (showPlay) MediaIcons.drawable.media3_icon_play else MediaIcons.drawable.media3_icon_pause

private fun playName(showPlay: Boolean): Int = if (showPlay) R.string.play else R.string.pause
