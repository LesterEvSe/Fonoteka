package app.musicapp.player

import kotlin.random.Random

/**
 * The order of a shuffled queue: the current song first, then all others in random order.
 *
 * Media3 puts the current song somewhere in the middle. Then the songs before it are never played.
 */
fun shuffledOrder(size: Int, current: Int, random: Random = Random): IntArray {
    val others = (0 until size).filter { it != current }.shuffled(random)
    return (listOf(current) + others).toIntArray()
}
