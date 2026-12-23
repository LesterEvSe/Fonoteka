package app.musicapp.match

private val partBorder = Regex("""[()\[\];]|\s[-–—/]\s""")

private val guestStart = Regex("""(?:^|\s)(?:feat\.?|ft\.?|featuring)\s+""", RegexOption.IGNORE_CASE)

/** Additions that do not mean another recording. Everything else in a title is important. */
private val sameRecording = listOf(
    Regex("""(\d{4} )?(digital )?remaster(ed)?( version| \d{4})*"""),
    Regex("""ремастер( \d{4})?"""),
    Regex("""(single|album|mono|stereo) version"""),
    Regex("""(альбомная|альбомна) верс(ия|ія)"""),
    Regex("""mono|stereo"""),
)

/**
 * Splits "Song (feat. Guest) - Live - Remastered 2011" into the name "Song Live" and the guests.
 *
 * Words like "Live" and "Remix" stay in the name, so another version has another name. This also
 * works for words that we did not think of.
 */
internal class SongTitle(title: String) {
    private val parts = title.split(partBorder)
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .ifEmpty { listOf(title) }
        .map(::TitlePart)

    /** "Song" */
    val beginning: String = parts.first().text

    /** "Live" */
    val additions: List<String> = parts.drop(1).map { it.text }.filterNot { it.isEmpty() || isSameRecording(it) }

    /** "Song Live" */
    val name: String = (listOf(beginning) + additions).joinToString(" ")

    val guests: List<String> = parts.flatMap { it.guests }

    private fun isSameRecording(addition: String): Boolean {
        val text = plainText(addition)
        return sameRecording.any { it.matches(text) }
    }
}

/** "Song feat. Guest" or "feat. Guest". In "feat. Guest Remix" nothing is a guest. */
private class TitlePart(part: String) {
    private val halves = part.split(guestStart, limit = 2)
    private val hasGuests = halves.size == 2 && !hasVersionWord(halves[1])

    val text: String = if (hasGuests) halves[0].trim() else part
    val guests: List<String> = if (hasGuests) splitPeople(halves[1]) else emptyList()
}

/** After [plainText], so "й" is written as "и". */
private val versionWord = Regex(
    "live|unplugged|наживо|вживую|живои|живии|" +
        "(concert|acoustic|remix|karaoke|instrumental|концерт|акусти|ремикс|ремікс|караоке|инструментал|інструментал).*",
)

/** True if the text names a version, for example "Live at Wembley". */
internal fun hasVersionWord(text: String): Boolean = plainText(text).split(" ").any(versionWord::matches)
