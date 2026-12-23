package app.musicapp.library

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * The list of your music.
 *
 * To change a table, increase [version] and add a migration. Never use destructive migration:
 * it would empty the library. The old versions are saved in app/schemas to test migrations.
 */
@Database(
    entities = [Track::class, TrackLink::class, Playlist::class, PlaylistTrack::class],
    version = 1,
    exportSchema = true,
)
abstract class MusicDatabase : RoomDatabase() {
    abstract fun tracks(): TrackDao
    abstract fun playlists(): PlaylistDao

    companion object {
        fun open(context: Context): MusicDatabase =
            Room.databaseBuilder(context, MusicDatabase::class.java, "music.db").build()
    }
}
