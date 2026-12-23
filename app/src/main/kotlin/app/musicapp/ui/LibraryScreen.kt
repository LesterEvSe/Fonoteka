package app.musicapp.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.musicapp.R

@Composable
fun LibraryScreen(model: LibraryViewModel) {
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
                Songs(state, model, emptyText = R.string.empty_playlist)
            }

            state.showsPlaylists -> Playlists(state.playlists, onOpen = model::open)

            else -> Songs(state, model, emptyText = R.string.empty_library)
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
private fun Songs(state: LibraryState, model: LibraryViewModel, emptyText: Int) {
    if (state.allSongs.isEmpty()) {
        Message(emptyText)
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
