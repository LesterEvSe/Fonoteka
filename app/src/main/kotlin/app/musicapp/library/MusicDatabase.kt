package app.musicapp.library

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * The list of your music.
 *
 * To change a table, increase [MusicDatabase.VERSION] and add a migration. Never use destructive migration:
 * it would empty the library. The old versions are saved in app/schemas to test migrations.
 */
@Database(
    entities = [
        Track::class, TrackLink::class, Playlist::class, PlaylistTrack::class,
        ImportedSong::class, PossibleSong::class, ImportedPlaylistSong::class,
    ],
    version = MusicDatabase.VERSION,
    // Version 2 has only new tables, so Room can write the migration itself.
    autoMigrations = [AutoMigration(from = 1, to = 2)],
    exportSchema = true,
)
abstract class MusicDatabase : RoomDatabase() {
    abstract fun tracks(): TrackDao
    abstract fun playlists(): PlaylistDao
    abstract fun imports(): ImportDao
    abstract fun backup(): BackupDao
    abstract fun songList(): SongListDao

    companion object {
        const val VERSION = 2

        fun open(context: Context, name: String = "music.db"): MusicDatabase =
            Room.databaseBuilder(context, MusicDatabase::class.java, name).build()
    }
}
