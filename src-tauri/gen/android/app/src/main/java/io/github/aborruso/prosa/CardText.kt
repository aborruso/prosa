package io.github.aborruso.prosa

private const val OUTER_QUOTES = "\"“”«»'‘’„"
private val SPACES = Regex("""\s+""")

/** The selection as the card shows it: trimmed, single spaces, without the quotes it already had (the card adds its own). */
fun cleanQuote(text: String): String = text.replace(SPACES, " ").trim { it.isWhitespace() || it in OUTER_QUOTES }

/** Whether the selection comes from this article's text, so the card may name its source. */
fun quoteInText(quote: String, text: String): Boolean {
    val clean = cleanQuote(quote)
    return clean.isNotEmpty() && text.replace(SPACES, " ").contains(clean)
}

/** The page being read in MainActivity, for the card's source; empty when there is none. Written off the main thread: read it inside synchronized(CurrentArticle). */
object CurrentArticle {
    var title = ""
    var url: String? = null
    var text = ""
    var lang = ""

    @Synchronized
    fun clear() {
        title = ""; url = null; text = ""; lang = ""
    }

    /**
     * Adds a text of the page at [pageUrl]: the extracted article and the original page's text both count,
     * so a selection from either finds its source. The extracted article's title and language win.
     */
    @Synchronized
    fun add(pageUrl: String, pageTitle: String, pageText: String, pageLang: String, extracted: Boolean) {
        if (url != pageUrl) clear()
        url = pageUrl
        if (!text.contains(pageText)) text = if (text.isEmpty()) pageText else text + "\n" + pageText // a reload adds nothing
        if (extracted || title.isEmpty()) title = pageTitle
        if (extracted || lang.isEmpty()) lang = pageLang
    }
}
