package app.musicapp.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.musicapp.R

@Composable
fun SyncScreen(model: SyncViewModel) {
    val state by model.state.collectAsState()
    val askForNotifications = rememberNotificationQuestion()

    if (!state.isLoaded) {
        return
    }

    val sync = {
        askForNotifications()
        model.sync()
    }

    LazyColumn(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { ScreenTitle(R.string.sync) }

        if (state.isEmpty) {
            item { Text(stringResource(R.string.no_music)) }
        } else {
            item { SyncStatusCard(state, onSync = sync, onStop = model::stop) }
        }

        item { WifiSwitch(state.wifiOnly, model::changeWifiOnly) }

        if (state.failedSongs.isNotEmpty()) {
            item { SectionTitle(R.string.not_downloaded) }

            items(state.failedSongs) { track ->
                FailedSongRow(track, onRetry = { model.retry(track) })
                HorizontalDivider()
            }
        }

        if (state.playlists.isNotEmpty()) {
            item { SectionTitle(R.string.playlists_title) }

            items(state.playlists) { summary ->
                PlaylistRow(summary)
                HorizontalDivider()
            }
        }
    }
}

@Composable
private fun ScreenTitle(title: Int) {
    Text(
        text = stringResource(title),
        style = MaterialTheme.typography.headlineMedium,
        modifier = Modifier.padding(top = 16.dp),
    )
}

@Composable
private fun SectionTitle(title: Int) {
    Text(
        text = stringResource(title),
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(top = 8.dp),
    )
}

@Composable
private fun WifiSwitch(isOn: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = isOn, role = Role.Switch, onValueChange = onChange),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.wifi_only))
        Switch(checked = isOn, onCheckedChange = null)
    }
}
