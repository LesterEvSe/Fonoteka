package app.musicapp.spotify

import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlinx.coroutines.runBlocking

/** The example files are invented. They have the structure of Spotify's files, but no real data. */
fun exampleFile(name: String): ByteArray = checkNotNull(object {}.javaClass.getResourceAsStream("/$name")).readBytes()

fun assertProblem(expected: SpotifyProblem, read: suspend () -> Unit) {
    val error = assertFailsWith<SpotifyException> { runBlocking { read() } }

    assertEquals(expected, error.problem)
}
