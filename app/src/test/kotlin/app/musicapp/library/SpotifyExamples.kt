package app.musicapp.library

import app.musicapp.match.Match
import app.musicapp.spotify.SpotifyItem
import app.musicapp.spotify.SpotifySong
import app.musicapp.spotify.SpotifyType

/** The YouTube songs made by [song] have the same names, so "a" here and "a" there are a sure match. */
fun spotifySong(id: String) =
    SpotifySong("Title $id", "Artist", album = "Album $id", seconds = null, coverUrl = null, spotifyId = id)

fun spotifyPlaylist(name: String, songs: List<SpotifySong>) =
    SpotifyItem(SpotifyType.PLAYLIST, name, coverUrl = null, spotifyId = null, songs)

fun spotifyPlaylist(name: String, vararg ids: String) = spotifyPlaylist(name, ids.map(::spotifySong))

/** Imports a playlist with a matched song, one that needs the user, and one that still waits. */
suspend fun MusicDatabase.fillImport() {
    val matches = Matches(this, Library(this))
    SpotifyImport(this).save(listOf(spotifyPlaylist("Evening", "sure", "unsure", "waiting")))

    val sure = checkNotNull(matches.nextWaiting())
    matches.save(sure, Match.Sure(song("a"), others = listOf(song("b"))))

    val unsure = checkNotNull(matches.nextWaiting())
    matches.save(unsure, Match.NotSure(listOf(song("c"))))
}

/** The video IDs in each Spotify playlist, as the player sees them. */
suspend fun MusicDatabase.spotifyLists(): Map<String, List<String>> {
    val videoIds = tracks().getAllWithVideo().associate { it.track.id to it.videoId }
    val lists = backup().readPlaylists().filter { it.source == Source.SPOTIFY }

    return lists.associate { list -> list.name to playlists().getTrackIds(list.id).map(videoIds::getValue) }
}
