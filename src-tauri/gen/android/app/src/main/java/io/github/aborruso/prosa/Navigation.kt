package io.github.aborruso.prosa

enum class Mode { READER, ORIGINAL }
enum class PageView { LOADING, READER, ORIGINAL }
enum class Origin { EXTERNAL, INTERNAL }

/** [alwaysReader] tells whether the user chose "always open in reading" for a URL's site. */
class Navigation(private val alwaysReader: (String) -> Boolean = { false }) {
    var revision = 0; private set
    var mode = Mode.READER; private set
    var url: String? = null; private set
    var view = PageView.ORIGINAL; private set

    fun navigate(url: String, origin: Origin): Int {
        if (origin == Origin.EXTERNAL || alwaysReader(url)) mode = Mode.READER
        this.url = url
        return refresh()
    }

    fun switchMode(mode: Mode): Int {
        this.mode = mode
        return refresh()
    }

    fun finishExtraction(revision: Int, foundArticle: Boolean): Boolean {
        if (revision != this.revision || view != PageView.LOADING) return false
        view = if (foundArticle) PageView.READER else PageView.ORIGINAL
        return true
    }

    /**
     * The page loaded itself again at the same URL (a "checking your connection" page that reloads, for instance).
     * If reading had failed on it, try again: the reloaded page may be the article.
     */
    fun reloaded(): Int {
        if (mode == Mode.READER && view == PageView.ORIGINAL) return refresh()
        return revision
    }

    /** A consent wall appeared after the article was shown: the original page, for this page only. */
    fun consentWall(revision: Int): Boolean {
        if (revision != this.revision || view != PageView.READER) return false
        view = PageView.ORIGINAL
        return true
    }

    private fun refresh(): Int {
        // Search results are not an article: straight to the original, with no reading attempt.
        view = if (url != null && mode == Mode.READER && searchQuery(url) == null) PageView.LOADING else PageView.ORIGINAL
        return ++revision
    }
}
