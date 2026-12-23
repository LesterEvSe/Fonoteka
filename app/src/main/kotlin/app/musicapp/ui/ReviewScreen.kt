package app.musicapp.ui

import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.musicapp.R
import app.musicapp.library.SongToReview
import app.musicapp.source.FoundSong

private const val MOST_CHOICES = 5

/** A decided song leaves the list, and the next one moves under the finger. */
private const val PAUSE_AFTER_DECISION_MS = 700

/** All songs that wait for the user. A decided song leaves the list. */
@Composable
fun ReviewScreen(model: ReviewViewModel, onClose: () -> Unit) {
    val songs by model.songs.collectAsState()

    ChoiceList(
        title = R.string.review_title,
        songs = songs,
        onChoose = model::choose,
        onReject = model::reject,
        onClose = onClose,
    )
}

/** The same choices again, for a match that turned out to be wrong. One tap closes the screen. */
@Composable
fun CorrectMatchScreen(model: ReviewViewModel, trackId: Long, onClose: () -> Unit) {
    val songs by produceState<List<SongToReview>?>(null, trackId) {
        value = model.findByTrack(trackId)
    }

    ChoiceList(
        title = R.string.correct_title,
        songs = songs,
        onChoose = { songId, found ->
            model.choose(songId, found)
            onClose()
        },
        onReject = { songId ->
            model.reject(songId)
            onClose()
        },
        onClose = onClose,
    )
}

/** Shows the button only for a song that came from Spotify. */
@Composable
fun WrongSongButton(model: ReviewViewModel, trackId: Long, onClick: () -> Unit) {
    val changes by model.changes.collectAsState()

    val isFromSpotify by produceState(false, trackId, changes) {
        value = false
        value = model.findByTrack(trackId).isNotEmpty()
    }

    if (isFromSpotify) {
        TextButton(onClick = onClick) { Text(stringResource(R.string.wrong_song)) }
    }
}

@Composable
private fun ChoiceList(
    title: Int,
    songs: List<SongToReview>?,
    onChoose: (String, FoundSong) -> Unit,
    onReject: (String) -> Unit,
    onClose: () -> Unit,
) {
    var decidedAt by remember { mutableLongStateOf(0) }

    // So a double tap does not decide the next song too.
    fun decide(action: () -> Unit) {
        val now = SystemClock.elapsedRealtime()

        if (now - decidedAt > PAUSE_AFTER_DECISION_MS) {
            decidedAt = now
            action()
        }
    }

    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.systemBarsPadding()) {
            TextButton(onClick = onClose, modifier = Modifier.padding(horizontal = 8.dp)) {
                Text(stringResource(R.string.close))
            }
            Text(
                text = stringResource(title),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(horizontal = 16.dp),
            )

            when {
                songs == null -> Message(R.string.loading)
                songs.isEmpty() -> Message(R.string.nothing_to_decide)

                else -> LazyColumn(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(songs, key = { it.song.id }) { song ->
                        SongChoices(
                            song = song,
                            onChoose = { songId, found -> decide { onChoose(songId, found) } },
                            onReject = { songId -> decide { onReject(songId) } },
                        )
                    }
                }
            }
        }
    }
}

/** The Spotify song and what can be chosen for it. Its cover is on the internet, so it is not shown. */
@Composable
private fun SongChoices(
    song: SongToReview,
    onChoose: (String, FoundSong) -> Unit,
    onReject: (String) -> Unit,
) {
    val spotify = song.song
    val details = listOfNotNull(spotify.artist, spotify.album).joinToString(" · ")
    val choices = song.choices.take(MOST_CHOICES)

    Column(
        modifier = Modifier.padding(top = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(spotify.title, style = MaterialTheme.typography.titleMedium)

        if (details.isNotEmpty()) {
            Text(details, style = MaterialTheme.typography.bodyMedium)
        }

        if (choices.isEmpty()) {
            Text(stringResource(R.string.nothing_on_youtube))
        }

        for (choice in choices) {
            Choice(choice, onClick = { onChoose(spotify.id, choice) })
        }

        TextButton(onClick = { onReject(spotify.id) }) {
            val label = if (choices.isEmpty()) R.string.do_not_ask_again else R.string.none_of_these
            Text(stringResource(label))
        }

        HorizontalDivider()
    }
}

@Composable
private fun Choice(song: FoundSong, onClick: () -> Unit) {
    val details = listOfNotNull(song.artist, song.seconds?.let(::formatLength)).joinToString(" · ")

    OutlinedCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Text(song.title, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(details, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
