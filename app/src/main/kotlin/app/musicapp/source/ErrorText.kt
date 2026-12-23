package app.musicapp.source

private val linkPattern = Regex("""https?://\S+""")
private val addressPattern = Regex("""\b\d{1,3}(\.\d{1,3}){3}\b|\b[0-9a-fA-F]{1,4}(:[0-9a-fA-F]{0,4}){3,}""")

/** The type and message of an error for the log, without links and internet addresses. */
fun describeError(error: Throwable): String {
    val causes = generateSequence(error) { it.cause }.take(4)
    val text = causes.joinToString(" <- ") { "${it.javaClass.simpleName}: ${it.message}" }

    return text.replace(linkPattern, "(link)").replace(addressPattern, "(address)")
}
