package app.musicapp.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.musicapp.R

@Composable
fun LibraryScreen(model: LibraryViewModel, onAdd: () -> Unit) {
    val state by model.state.collectAsState()

    if (!state.isLoaded) {
        Message(R.string.loading)
        return
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        PrimaryTabRow(selectedTabIndex = if (state.showsPlaylists) 1 else 0) {
            Tab(
                selected = !state.showsPlaylists,
                onClick = model::showSongs,
                text = { Text(stringResource(R.string.songs_tab)) },
            )
            Tab(
                selected = state.showsPlaylists,
                onClick = model::showPlaylists,
                text = { Text(stringResource(R.string.playlists_title)) },
            )
        }

        val playlist = state.openPlaylist

        when {
            playlist != null -> {
                BackHandler(onBack = model::showPlaylists)
                PlaylistHeader(playlist.playlist.name, onBack = model::showPlaylists)
                Songs(state, model) { Message(R.string.empty_playlist) }
            }

            state.showsPlaylists -> Playlists(state.playlists, onOpen = model::open)

            else -> Songs(state, model) { EmptyLibrary(onAdd) }
        }
    }
}

@Composable
private fun PlaylistHeader(name: String, onBack: () -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp)) {
        TextButton(onClick = onBack) { Text(stringResource(R.string.back_to_playlists)) }
        Text(name, style = MaterialTheme.typography.titleLarge, maxLines = 2)
    }
}

@Composable
private fun Songs(state: LibraryState, model: LibraryViewModel, whenEmpty: @Composable () -> Unit) {
    if (state.allSongs.isEmpty()) {
        whenEmpty()
        return
    }

    SearchField(model.query, onChange = model::search)

    if (state.songs.isEmpty()) {
        Message(R.string.nothing_found)
    } else {
        SongList(state.songs, coverOf = model::coverOf, onPlay = model::play)
    }
}

@Composable
private fun EmptyLibrary(onAdd: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_library),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(72.dp),
        )
        Text(stringResource(R.string.empty_library), style = MaterialTheme.typography.titleMedium)
        Button(onClick = onAdd) { Text(stringResource(R.string.add_music)) }
    }
}

@Composable
private fun SearchField(query: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = query,
        onValueChange = onChange,
        label = { Text(stringResource(R.string.search)) },
        singleLine = true,
        trailingIcon = {
            if (query.isNotEmpty()) {
                TextButton(onClick = { onChange("") }) { Text(stringResource(R.string.clear_search)) }
            }
        },
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

@Composable
fun Message(text: Int) {
    Text(stringResource(text), modifier = Modifier.padding(16.dp))
}
