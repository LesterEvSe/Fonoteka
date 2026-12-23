package app.musicapp.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.musicapp.R
import app.musicapp.library.LinkResult

@Composable
fun AddScreen(model: AddViewModel) {
    val state by model.state.collectAsState()
    val askForNotifications = rememberNotificationQuestion()

    LazyColumn(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { LinkField(state, model) }
        item { Summary(state, onContinue = model::continueChecking) }

        if (state.newSongs + state.newPlaylists > 0) {
            item {
                AddButton(isEnabled = !state.isChecking) {
                    askForNotifications()
                    model.add()
                }
            }
        }

        items(state.links) { link ->
            LinkRow(link)
            HorizontalDivider()
        }
    }
}

@Composable
private fun LinkField(state: AddState, model: AddViewModel) {
    val focus = LocalFocusManager.current

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = stringResource(R.string.add_music),
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(top = 16.dp),
        )

        OutlinedTextField(
            value = state.text,
            onValueChange = model::changeText,
            label = { Text(stringResource(R.string.links_hint)) },
            minLines = 3,
            maxLines = 6,
            modifier = Modifier.fillMaxWidth(),
        )

        Button(
            enabled = state.text.isNotBlank() && !state.isChecking,
            onClick = {
                focus.clearFocus()
                model.check()
            },
        ) {
            Text(stringResource(R.string.find))
        }
    }
}

@Composable
private fun Summary(state: AddState, onContinue: () -> Unit) {
    if (state.isChecking) {
        val checked = state.links.count { it.result != LinkResult.NotChecked }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.checking, checked, state.links.size))
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }
    }

    if (!state.isChecking && state.notChecked > 0) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(countLinks(state.notChecked))
            OutlinedButton(onClick = onContinue) { Text(stringResource(R.string.check_the_rest)) }
        }
    }

    if (state.added != null) {
        val songs = countSongs(state.added.songs)
        val playlists = countPlaylists(state.added.playlists)
        Text(stringResource(R.string.added, songs, playlists), color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun AddButton(isEnabled: Boolean, onClick: () -> Unit) {
    Button(
        enabled = isEnabled,
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(stringResource(R.string.add_and_download))
    }
}
