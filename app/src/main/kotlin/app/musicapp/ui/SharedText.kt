package app.musicapp.ui

import app.musicapp.source.PastedLink
import app.musicapp.source.readPastedText

/**
 * Adds a text shared by another app to the links field. What is in the field stays.
 *
 * Only the links of the shared text are taken, because YouTube can put a title before the link.
 * A text without a link is added whole, so that the user sees what was wrong.
 */
fun addSharedText(field: String, shared: String): String {
    val notALink = PastedLink.NotSupported(PastedLink.Reason.NOT_A_LINK)
    val links = readPastedText(shared).filter { it.link != notALink }.map { it.text }
    val found = links.ifEmpty { listOf(shared.trim()) }

    val lines = field.lines().map { it.trim() }.filter { it.isNotEmpty() }
    val added = found.filter { it.isNotEmpty() && it !in lines }

    return (lines + added).joinToString("\n")
}
