package app.musicapp.player

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

class QueueOrderTest {
    @Test
    fun `the current song is first and every song is in the order once`() {
        val order = shuffledOrder(size = 10, current = 6, random = Random(1))

        assertEquals(6, order.first())
        assertEquals((0 until 10).toList(), order.sorted())
    }

    @Test
    fun `one song`() {
        assertEquals(listOf(0), shuffledOrder(size = 1, current = 0).toList())
    }
}
