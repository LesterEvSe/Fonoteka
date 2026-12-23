package app.musicapp.ui

import androidx.annotation.OptIn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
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

@OptIn(UnstableApi::class)
@Composable
fun PlayPauseButton(showPlay: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val icon = if (showPlay) MediaIcons.drawable.media3_icon_play else MediaIcons.drawable.media3_icon_pause
    val name = if (showPlay) R.string.play else R.string.pause

    PlayerButton(icon, name, onClick, modifier)
}
