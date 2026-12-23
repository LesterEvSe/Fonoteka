package app.musicapp.library

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.musicapp.source.FoundPlaylist
import app.musicapp.source.FoundSong

/** A real database that exists only during one test. */
fun openTestDatabase(): MusicDatabase {
    val context = ApplicationProvider.getApplicationContext<Context>()
    return Room.inMemoryDatabaseBuilder(context, MusicDatabase::class.java).build()
}

fun song(videoId: String) = FoundSong(videoId, "Title $videoId", "Artist", album = null, seconds = 100)

fun playlistOf(vararg videoIds: String, hidden: Int = 0, reported: Int? = videoIds.size + hidden) =
    FoundPlaylist("My list", videoIds.map(::song), hidden, reported)

val emptyMusicList = MusicList(
    tracks = emptyList(),
    links = emptyList(),
    playlists = emptyList(),
    playlistTracks = emptyList(),
    importedSongs = emptyList(),
    possibleSongs = emptyList(),
    importedPlaylistSongs = emptyList(),
)

suspend fun Library.stateOf(videoId: String): TrackState = trackOf(videoId).state

suspend fun Library.trackOf(videoId: String): Track =
    tracks.get(checkNotNull(tracks.findTrackId(Source.YOUTUBE, videoId)))

suspend fun Library.songsOf(playlistId: String): List<String> {
    val playlist = checkNotNull(playlists.find(Source.YOUTUBE, playlistId))
    val videoIds = tracks.getAllWithVideo().associate { it.track.id to it.videoId }

    return playlists.getTrackIds(playlist.id).map(videoIds::getValue)
}
