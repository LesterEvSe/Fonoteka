package app.musicapp.library

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Uses a real database file, because recent changes are kept in a second file next to it. */
@RunWith(RobolectricTestRunner::class)
class LibraryBackupTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val database = MusicDatabase.open(context)
    private val library = Library(database)
    private val backup = LibraryBackup(context, database)

    @AfterTest
    fun close() = database.close()

    @Test
    fun `a copy has every row of every table`() = runBlocking {
        fillLibrary()
        val copy = backup.readBytes(backup.saveBytes())

        assertEquals(library.readAll(), copy)
        assertTrue(database.dump().values.none { it.isEmpty() }, "Fill every table in this test")
    }

    @Test
    fun `a copy made while Sync is writing is complete`() = runBlocking {
        val savedRounds = AtomicInteger()
        library.addPlaylist("PL1", "My list")

        val writer = launch(Dispatchers.IO) {
            while (isActive) {
                val round = savedRounds.get() + 1
                saveRound(round)
                savedRounds.set(round)
            }
        }

        repeat(20) {
            while (savedRounds.get() < it + 1) {
                Thread.sleep(1)
            }

            val before = savedRounds.get()
            val recentChanges = context.getDatabasePath("music.db-wal").length()
            val copy = backup.readBytes(backup.saveBytes())
            val roundInCopy = copy.playlists.single().lastSync!!.toInt()

            assertTrue(recentChanges > 0, "The test needs changes outside the main file")
            assertTrue(roundInCopy >= before, "Saved round $before, but the copy has $roundInCopy")
            assertEquals(SONGS_IN_ROUND, copy.playlistTracks.size)
            assertEquals(SONGS_IN_ROUND * roundInCopy, copy.tracks.size)
            assertEquals(copy.tracks.size, copy.links.size)
        }

        writer.cancelAndJoin()
    }

    @Test
    fun `damaged, foreign and newer files are refused and change nothing`() = runBlocking {
        fillLibrary()
        val before = database.dump()
        val good = backup.saveBytes()

        val broken = good.copyOf()
        broken.fill(7, fromIndex = 4096, toIndex = 3 * 4096)

        val badFiles = mapOf(
            "empty" to ByteArray(0),
            "text" to "Just some notes. ".repeat(500).toByteArray(),
            "cut in half" to good.copyOf(good.size / 2),
            "last page is missing" to good.copyOf(good.size - 4096),
            "broken in the middle" to broken,
            "empty database" to createDatabaseFile(context, "CREATE TABLE a (b)", "DROP TABLE a"),
            "no version" to createDatabaseFile(context, "CREATE TABLE tracks (id)"),
            "another app" to createDatabaseFile(context, "CREATE TABLE tracks (id)", "PRAGMA user_version = 1"),
        )

        for ((name, bytes) in badFiles) {
            val error = assertFailsWith<BadCopyException>(name) { backup.readBytes(bytes) }
            assertFalse(error is NewerCopyException, name)
        }

        assertFailsWith<NewerCopyException> { backup.readBytes(withVersion(good, MusicDatabase.VERSION + 1)) }
        assertEquals(before, database.dump())
        assertEquals(library.readAll(), backup.readBytes(good))
    }

    @Test
    fun `no temporary files are left`() = runBlocking {
        fillLibrary()
        backup.readBytes(backup.saveBytes())
        assertFailsWith<BadCopyException> { backup.readBytes(ByteArray(100)) }

        val otherFiles = context.databaseList().filter { !it.startsWith("music.db") && "copy" in it }
        assertEquals(emptyList(), otherFiles)
    }

    private suspend fun fillLibrary() {
        library.addPlaylist("PL1", "My list")
        saveRound(1)
        library.addSong(song("alone"))
        database.fillImport()
    }

    /** Every round has only new songs, and they are saved together. */
    private suspend fun saveRound(round: Int) {
        val videoIds = List(SONGS_IN_ROUND) { "r$round-$it" }
        val playlist = checkNotNull(library.playlists.find(Source.YOUTUBE, "PL1"))

        library.savePlaylist(playlist, playlistOf(*videoIds.toTypedArray()), time = round.toLong())
    }

    /** The version is a number of four bytes at a fixed place of every SQLite file. */
    private fun withVersion(file: ByteArray, version: Int): ByteArray =
        file.copyOf().also { it[63] = version.toByte() }

    private companion object {
        const val SONGS_IN_ROUND = 30
    }
}
