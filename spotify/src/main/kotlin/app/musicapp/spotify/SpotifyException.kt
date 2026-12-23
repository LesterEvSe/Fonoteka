package app.musicapp.spotify

enum class SpotifyProblem {
    /** The link is not a Spotify song, album or playlist. */
    LINK_NOT_SUPPORTED,

    /** A spotify.link address. The user has to open it and copy the long link. */
    SHORT_LINK,

    /** The link looks right, but Spotify has nothing there. It can also be private. */
    NOT_FOUND,

    /** No connection, or it was lost. */
    NO_INTERNET,

    /** Too many requests, or Spotify does not allow them. Try later. */
    REFUSED,

    /** Spotify answered something new. The reader probably needs a fix. */
    UNKNOWN_ANSWER,

    /** The file has no playlists or saved songs from Spotify. */
    NOT_SPOTIFY_FILE,

    /** The file is incomplete or broken. */
    DAMAGED_FILE,

    /** The file is much larger than a real one. */
    FILE_TOO_LARGE,
}

class SpotifyException(val problem: SpotifyProblem, cause: Throwable? = null) : Exception(problem.name, cause)
