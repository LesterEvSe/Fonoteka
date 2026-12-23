package app.musicapp.player

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SavedQueueTest {
    private val queue = SavedQueue(listOf(10, 20, 30, 40), index = 2, positionMs = 5000, shuffle = true)

    @Test
    fun `nothing changes while all songs exist`() {
        assertEquals(queue, queue.keepOnly(setOf(10, 20, 30, 40)))
    }

    @Test
    fun `the current song keeps its position when an earlier one is gone`() {
        val expected = queue.copy(trackIds = listOf(20, 30, 40), index = 1)

        assertEquals(expected, queue.keepOnly(setOf(20, 30, 40)))
    }

    @Test
    fun `the next song starts from the beginning when the current one is gone`() {
        val expected = queue.copy(trackIds = listOf(10, 20, 40), positionMs = 0)

        assertEquals(expected, queue.keepOnly(setOf(10, 20, 40)))
    }

    @Test
    fun `the last song is taken when nothing is after the missing one`() {
        val expected = queue.copy(trackIds = listOf(10, 20), index = 1, positionMs = 0)

        assertEquals(expected, queue.keepOnly(setOf(10, 20)))
    }

    @Test
    fun `no song is left`() {
        assertNull(queue.keepOnly(emptySet()))
    }
}
