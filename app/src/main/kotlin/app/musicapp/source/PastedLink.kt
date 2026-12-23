package app.musicapp.source

/** What one pasted line turned out to be. */
sealed interface PastedLink {
    data class Song(val videoId: String) : PastedLink

    data class Playlist(val playlistId: String) : PastedLink

    data class NotSupported(val reason: Reason) : PastedLink

    enum class Reason {
        SPOTIFY,

        /** Liked videos and Watch later can be read only after signing in. */
        NEEDS_SIGN_IN,

        /** YouTube makes a new endless list for every visitor. */
        ENDLESS_MIX,
        OTHER_YOUTUBE_PAGE,
        NOT_A_LINK,
    }
}
