package app.musicapp.match

import java.text.Normalizer

private val accents = Regex("[\\u0300-\\u036F]")
private val punctuation = Regex("""[^\p{L}\p{M}\p{N}]+""")

/** Lower case words without accents and punctuation: "Déjà Vu!" is "deja vu", "й" is "и". */
internal fun plainText(text: String): String {
    val withWords = text.lowercase().replace("&", " and ").replace(" + ", " and ")
    val letters = Normalizer.normalize(withWords, Normalizer.Form.NFKD).replace(accents, "")
    val words = letters.replace(punctuation, " ").trim()

    // A name can consist only of signs, for example "???".
    return words.ifEmpty { text.trim() }
}

/**
 * The same name, possibly once in Cyrillic and once in Latin letters. In one alphabet every letter
 * is important: "Кіт" is a cat, "Кит" is a whale.
 */
internal fun isSameName(first: String, second: String): Boolean {
    val one = plainText(first).replace(" ", "")
    val other = plainText(second).replace(" ", "")

    if (one == other) {
        return true
    }

    return hasCyrillic(one) != hasCyrillic(other) && toSimpleLatin(one) == toSimpleLatin(other)
}

/** True if one name has all words of the other: "Song" and "Song Live". */
internal fun isPartOfOther(first: String, second: String): Boolean {
    val one = toSimpleLatin(plainText(first)).split(" ").toSet()
    val other = toSimpleLatin(plainText(second)).split(" ").toSet()

    return one.containsAll(other) || other.containsAll(one)
}

private val article = Regex("^The ", RegexOption.IGNORE_CASE)

/** YouTube knows only the first artist, so it is enough if the first one is the same. */
internal fun isSameArtist(first: String?, second: String?): Boolean {
    if (first == null || second == null) {
        return false
    }

    val one = first.replace(article, "")
    val other = second.replace(article, "")

    return isSameName(one, other) || isSameName(firstPerson(one), other) || isSameName(one, firstPerson(other))
}

private val betweenPeople = Regex("""\s*[,;&]\s*|\s+(?:and|x|и|і)\s+""", RegexOption.IGNORE_CASE)

internal fun splitPeople(names: String): List<String> = names.split(betweenPeople).filter { it.isNotBlank() }

private fun firstPerson(names: String): String = splitPeople(names).firstOrNull() ?: names

private fun hasCyrillic(text: String): Boolean = text.any { it in '\u0400'..'\u04FF' }

private val latinLetters = mapOf(
    'а' to "a", 'б' to "b", 'в' to "v", 'г' to "g", 'ґ' to "g", 'д' to "d", 'е' to "e", 'є' to "ie",
    'ж' to "zh", 'з' to "z", 'и' to "i", 'і' to "i", 'к' to "k", 'л' to "l", 'м' to "m", 'н' to "n",
    'о' to "o", 'п' to "p", 'р' to "r", 'с' to "s", 'т' to "t", 'у' to "u", 'ф' to "f", 'х' to "h",
    'ц' to "ts", 'ч' to "ch", 'ш' to "sh", 'щ' to "shch", 'ъ' to "", 'ы' to "i", 'ь' to "", 'э' to "e",
    'ю' to "iu", 'я' to "ia",
)

/** People write the same Cyrillic letter differently: "Serhiy", "Sergij". */
private val sameSounds = listOf(
    Regex("kh") to "h",
    Regex("g") to "h",
    Regex("x") to "ks",
    Regex("oo") to "u",
    Regex("[yij]+") to "i",
)

private fun toSimpleLatin(text: String): String {
    val latin = text.map { latinLetters[it] ?: it.toString() }.joinToString("")
    return sameSounds.fold(latin) { name, (spelling, sound) -> name.replace(spelling, sound) }
}
