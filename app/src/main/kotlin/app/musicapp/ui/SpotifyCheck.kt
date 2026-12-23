package app.musicapp.ui

import app.musicapp.R
import app.musicapp.spotify.SpotifyItem
import app.musicapp.spotify.SpotifyProblem

/** What Spotify said about one pasted link. */
sealed interface SpotifyCheck {
    data class Found(val item: SpotifyItem) : SpotifyCheck

    data class Failed(val problem: SpotifyProblem) : SpotifyCheck

    /** Because of the connection or Spotify, not because of the link itself. */
    val canBeCheckedAgain: Boolean
        get() = this == Failed(SpotifyProblem.NO_INTERNET) || this == Failed(SpotifyProblem.REFUSED)
}

fun explainSpotify(problem: SpotifyProblem): Int = when (problem) {
    SpotifyProblem.LINK_NOT_SUPPORTED -> R.string.spotify_link_not_supported
    SpotifyProblem.SHORT_LINK -> R.string.spotify_short_link
    SpotifyProblem.NOT_FOUND -> R.string.spotify_not_found
    SpotifyProblem.NO_INTERNET -> R.string.link_no_connection
    SpotifyProblem.REFUSED -> R.string.spotify_refused
    SpotifyProblem.UNKNOWN_ANSWER -> R.string.spotify_unknown_answer
    SpotifyProblem.NOT_SPOTIFY_FILE -> R.string.spotify_not_a_file
    SpotifyProblem.DAMAGED_FILE -> R.string.spotify_damaged_file
    SpotifyProblem.FILE_TOO_LARGE -> R.string.spotify_file_too_large
}
