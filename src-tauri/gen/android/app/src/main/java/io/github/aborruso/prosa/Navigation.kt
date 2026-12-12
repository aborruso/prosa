package io.github.aborruso.prosa

enum class Mode { READER, ORIGINAL }
enum class PageView { LOADING, READER, ORIGINAL }
enum class Origin { EXTERNAL, INTERNAL }

/**
 * Whether a page that finished loading is the one asked for. While a load is awaited ([awaitingStart]), a finish is
 * the previous page's, unless it is for the address asked for: one that differs from the page on screen only after #
 * just scrolls, and the WebView sends no onPageStarted for it (#284).
 */
fun finishCounts(awaitingStart: Boolean, finished: String, asked: String?) = !awaitingStart || finished == asked

/**
 * [preferred] gives the preferred view of a URL's site, if the user chose one. It decides that page's [mode] and
 * does not carry over to other sites, which follow the mode the user last chose with the book.
 */
class Navigation(private val preferred: (String) -> Mode? = { null }) {
    var revision = 0; private set
    var mode = Mode.READER; private set
    var url: String? = null; private set
    var view = PageView.ORIGINAL; private set
    private var chosen = Mode.READER

    fun navigate(url: String, origin: Origin): Int {
        if (origin == Origin.EXTERNAL) chosen = Mode.READER
        mode = preferred(url) ?: chosen
        this.url = url
        return refresh()
    }

    fun switchMode(mode: Mode): Int {
        this.mode = mode
        chosen = mode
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

    /** Back to the start screen, with no page: after an APK opened from another app is downloaded (#329). */
    fun home(): Int {
        url = null
        return refresh()
    }

    /** Reload from the menu: the same URL, read again in reader mode. */
    fun reload(): Int = refresh()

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
