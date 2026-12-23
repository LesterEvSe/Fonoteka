package app.musicapp.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.musicapp.R
import app.musicapp.library.CheckedLink
import app.musicapp.library.LinkResult
import app.musicapp.source.PastedLink

/** What was found for one pasted link. */
@Composable
fun LinkRow(link: CheckedLink, spotify: SpotifyCheck?) {
    val result = link.result

    if (spotify != null) {
        SpotifyLinkRow(link.text, spotify)
        return
    }

    val title = when (result) {
        is LinkResult.SongFound -> result.song.title
        is LinkResult.PlaylistFound -> result.playlist.name
        else -> link.text
    }

    // A Spotify link without an answer is only waiting for its turn.
    val isWaiting = result == LinkResult.NotSupported(PastedLink.Reason.SPOTIFY)
    val isProblem = !isWaiting && (result is LinkResult.NotSupported || result is LinkResult.Failed)
    val color = if (isProblem) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant

    TwoLines(title, describe(result), color)
}

@Composable
private fun SpotifyLinkRow(text: String, check: SpotifyCheck) {
    when (check) {
        is SpotifyCheck.Found -> TwoLines(
            title = check.item.name,
            detail = stringResource(R.string.spotify_song),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        is SpotifyCheck.Failed -> TwoLines(
            title = text,
            detail = stringResource(explainSpotify(check.problem)),
            color = MaterialTheme.colorScheme.error,
        )
    }
}

@Composable
private fun TwoLines(title: String, detail: String, color: Color) {
    Column(Modifier.padding(bottom = 12.dp)) {
        Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(detail, color = color, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun describe(result: LinkResult): String = when (result) {
    LinkResult.NotChecked -> stringResource(R.string.not_checked)
    LinkResult.AlreadyAdded -> stringResource(R.string.already_added)
    LinkResult.Repeated -> stringResource(R.string.repeated)
    is LinkResult.NotSupported -> stringResource(explain(result.reason))
    is LinkResult.Failed -> stringResource(explain(result.failure))

    is LinkResult.SongFound -> {
        val details = listOfNotNull(
            stringResource(R.string.song),
            result.song.artist,
            result.song.seconds?.let(::formatLength),
        )
        details.joinToString(" · ")
    }

    is LinkResult.PlaylistFound -> {
        val count = result.playlist.songs?.let { countSongs(it) }
        listOfNotNull(stringResource(R.string.playlist), count).joinToString(" · ")
    }
}

private fun explain(reason: PastedLink.Reason): Int = when (reason) {
    PastedLink.Reason.SPOTIFY -> R.string.not_checked
    PastedLink.Reason.NEEDS_SIGN_IN -> R.string.link_needs_sign_in
    PastedLink.Reason.ENDLESS_MIX -> R.string.link_mix
    PastedLink.Reason.OTHER_YOUTUBE_PAGE -> R.string.link_other_page
    PastedLink.Reason.NOT_A_LINK -> R.string.link_broken
}

private fun explain(failure: LinkResult.Failure): Int = when (failure) {
    LinkResult.Failure.NO_CONNECTION -> R.string.link_no_connection
    LinkResult.Failure.UNAVAILABLE -> R.string.link_unavailable
    LinkResult.Failure.NOT_READABLE -> R.string.link_not_readable
    LinkResult.Failure.REFUSED -> R.string.link_refused
}
