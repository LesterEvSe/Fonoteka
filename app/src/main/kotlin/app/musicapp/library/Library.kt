package app.musicapp.library

import androidx.room.withTransaction
import app.musicapp.source.FoundPlaylist
import app.musicapp.source.FoundSong
import app.musicapp.source.SongDetails

/** Changes to the list of music. Every change is saved completely or not at all. */
class Library(private val database: MusicDatabase) {
    val tracks: TrackDao = database.tracks()
    val playlists: PlaylistDao = database.playlists()
    val songList: SongListDao = database.songList()

    suspend fun hasSong(videoId: String): Boolean =
        tracks.findTrackId(Source.YOUTUBE, videoId) != null

    suspend fun hasPlaylist(playlistId: String): Boolean =
        playlists.find(Source.YOUTUBE, playlistId) != null

    /** A song that is already in the library is not added again. */
    suspend fun addSong(song: FoundSong): Long = database.withTransaction {
        val known = tracks.findTrackId(Source.YOUTUBE, song.videoId)
        known ?: insertSong(song)
    }

    /** The songs are added later, when Sync reads the playlist. */
    suspend fun addPlaylist(playlistId: String, name: String) = database.withTransaction {
        if (!hasPlaylist(playlistId)) {
            playlists.insert(Playlist(name = name, source = Source.YOUTUBE, sourceId = playlistId))
        }
    }

    /**
     * Saves what was read from YouTube. Songs that left the playlist stay in the library.
     *
     * If YouTube gave fewer songs than it promised, nothing is taken out of the playlist.
     */
    suspend fun savePlaylist(playlist: Playlist, found: FoundPlaylist, time: Long) = database.withTransaction {
        val trackIds = found.songs.map { addSong(it) }.toMutableList()

        if (!found.isComplete) {
            val missing = playlists.getTrackIds(playlist.id) - trackIds.toSet()
            trackIds += missing
        }

        val rows = trackIds.mapIndexed { position, trackId ->
            PlaylistTrack(playlist.id, position, trackId)
        }

        playlists.clearRows(playlist.id)
        playlists.insert(rows)

        val updated = playlist.copy(
            name = found.name,
            lastSync = time,
            hiddenSongs = found.hiddenSongs,
            mustBeRead = false,
            problem = null,
        )
        playlists.update(updated)
    }

    suspend fun addMissingDetails(song: QueuedSong, details: SongDetails) =
        tracks.addMissingDetails(song.trackId, song.videoId, details.title, details.artist, details.seconds)

    /** Playlists are read again, and failed songs and searches get a new chance. */
    suspend fun checkEverythingAgain() = database.withTransaction {
        playlists.readAllAgain()
        tracks.putBackInQueue(listOf(TrackState.FAILED))
        database.imports().tryFailedAgain()
    }

    suspend fun readAll(): MusicList = database.backup().readAll()

    /**
     * Puts a saved list in the place of this one. Songs without a file go back into the queue.
     * No song file is deleted. Call it only when nothing is being downloaded.
     */
    suspend fun replaceAll(list: MusicList, files: MusicFiles) = database.withTransaction {
        database.backup().replaceAll(list)
        repair(files)
    }

    /**
     * Makes the list and the files agree again after the app was stopped in the middle of a download.
     * Also finds songs whose file is missing. Call it only when nothing is being downloaded.
     */
    suspend fun repair(files: MusicFiles) {
        tracks.resetInterrupted()

        for (item in tracks.getAllWithVideo()) {
            repairSong(item, files)
        }

        val unfinished = tracks.getAllWithVideo().filter { it.track.state in UNFINISHED_STATES }
        files.deleteUnusedParts(unfinished.map { it.videoId }.toSet())
    }

    private suspend fun repairSong(item: TrackWithVideo, files: MusicFiles) {
        val audio = files.findAudio(item.videoId)
        val isReady = item.track.state == TrackState.READY

        // A restored list can have the name of a file in another format.
        val hasOtherName = audio != null && item.track.audioFile != audio.name

        if (audio != null && (!isReady || hasOtherName)) {
            tracks.setReady(item.track.id, audio.name, item.track.coverFile)
        }

        if (audio == null && isReady) {
            tracks.setState(item.track.id, TrackState.QUEUED)
        }

        // Sync looks for covers of songs that have none.
        if (item.track.coverFile != null && !files.coverOf(item.videoId).exists()) {
            tracks.setCover(item.track.id, null)
        }
    }

    private suspend fun insertSong(song: FoundSong): Long {
        val track = Track(
            title = song.title,
            artist = song.artist,
            album = song.album,
            seconds = song.seconds,
        )

        val trackId = tracks.insert(track)
        tracks.insert(TrackLink(Source.YOUTUBE, song.videoId, trackId))

        return trackId
    }

    private companion object {
        /** Their downloads can still be continued. */
        val UNFINISHED_STATES = setOf(TrackState.QUEUED, TrackState.DOWNLOADING, TrackState.FAILED)
    }
}
