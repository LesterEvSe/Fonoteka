package app.musicapp.match

import app.musicapp.source.FoundSong
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking

class MatchTest {
    @Test
    fun `the usual cases`() = check(usualCases)

    @Test
    fun `the cases that were written before the rules`() = check(asideCases)

    @Test
    fun `sends one search and decides`() = runBlocking {
        val asked = mutableListOf<String>()
        val song = foundSong(1, "Queen | Bohemian Rhapsody | 5:55")
        val search = SongSearch { text ->
            asked += text
            listOf(song)
        }

        val match = SongMatcher(search).match(spotifySong("Queen | Bohemian Rhapsody - Remastered 2011"))

        assertEquals(listOf("Queen Bohemian Rhapsody"), asked)
        assertEquals(Match.Sure(song), match)
    }

    @Test
    fun `the search text has everything that helps to find the right version`() {
        val expected = mapOf(
            "Muse | Starlight - Live from Wembley" to "Muse Starlight Live from Wembley",
            "Eminem | Stan (feat. Dido)" to "Eminem Stan Dido",
            "Бумбокс | Вахтерам" to "Бумбокс Вахтерам",
            " | Beyoncé's Song?" to "Beyoncé's Song?",
        )

        for ((song, text) in expected) {
            assertEquals(text, searchText(spotifySong(song)))
        }
    }

    @Test
    fun `recognises albums with other versions`() {
        val versions = listOf(
            "Live in Paris", "Unplugged", "The Remixes", "Acoustic Sessions", "Karaoke Hits", "Instrumentals",
            "Концерт у Києві", "Концертный альбом", "Наживо", "Живой", "Живий звук", "Вживую", "Акустика",
            "Акустичний", "Ремиксы", "Ремікси", "Караоке", "Инструментальный", "Інструментал",
        )
        val usual = listOf("Alive", "Delivery", "Живи", "Rumours (Deluxe Version)", "Remastered")

        assertEquals(emptyList(), versions.filterNot(::hasVersionWord))
        assertEquals(emptyList(), usual.filter(::hasVersionWord))
    }

    @Test
    fun `one video that is listed twice is one song`() {
        val song = FoundSong("1", "Porcelain", "Moby", album = null, seconds = null)

        assertEquals(Match.Sure(song), decide(spotifySong("Moby | Porcelain"), listOf(song, song)))
    }

    @Test
    fun `a sure match keeps the other possible songs for a correction`() {
        val right = foundSong(1, "Moby | Porcelain")
        val live = foundSong(2, "Moby | Porcelain (Live)")
        val unrelated = foundSong(3, "Somebody | Something")

        val match = decide(spotifySong("Moby | Porcelain"), listOf(live, unrelated, right))

        assertEquals(Match.Sure(right, others = listOf(live)), match)
    }

    private fun check(cases: List<MatchCase>) {
        val wrong = cases.mapNotNull { it.run() }

        assertEquals("", wrong.joinToString("\n"), "${wrong.size} of ${cases.size} cases are wrong")
    }
}
