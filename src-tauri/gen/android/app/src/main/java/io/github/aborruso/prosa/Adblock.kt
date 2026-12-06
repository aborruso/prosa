package io.github.aborruso.prosa

import android.content.res.AssetManager
import android.webkit.WebResourceRequest
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Blocks trackers always and ads unless allowed for the site (issue #191), with adblock-rust in Prosa's native library.
 * The two engines are built at start, on a background thread, from the filter lists in assets/adblock.
 */
object Adblock {
    init { System.loadLibrary("lettura_browser_lib") }

    @JvmStatic private external fun build(names: Array<String>, contents: Array<ByteArray>): Boolean
    @JvmStatic private external fun check(url: String, source: String, type: String, ads: Boolean): Int

    const val NONE = 0
    const val TRACKER = 1
    const val AD = 2

    private val ready = CountDownLatch(1)
    private val loading = AtomicBoolean()

    /** Once per process: a new MainActivity in the same process keeps the engines. */
    fun load(assets: AssetManager) {
        if (loading.getAndSet(true)) return
        Thread {
            try {
                val names = listOf("", "ubo/").flatMap { dir ->
                    assets.list("adblock/$dir".trimEnd('/')).orEmpty().filter { it.endsWith(".txt") }.map { dir + it }
                }
                build(names.toTypedArray(), names.map { name -> assets.open("adblock/$name").use { it.readBytes() } }.toTypedArray())
            } finally {
                ready.countDown() // without engines, check() lets everything through rather than holding requests
            }
        }.start()
    }

    /**
     * [TRACKER] or [AD] to block a request of the page `page`, [NONE] to let it load: never the page itself. Until the engines are built (a fraction of a
     * second after start) requests wait for them, so that the first page loads no tracker either.
     */
    fun verdict(request: WebResourceRequest, page: String?, ads: Boolean): Int {
        if (request.isForMainFrame) return NONE
        val url = request.url.toString()
        if (!url.startsWith("http")) return NONE
        val source = request.requestHeaders["Referer"] ?: page ?: return NONE
        if (!ready.await(5, TimeUnit.SECONDS)) return NONE
        return check(url, source, type(request), ads)
    }

    /**
     * The image addresses of an article that the reading view may load (issue #189): those blocking lets through, as an
     * image of `page`. The reading view's requests are not checked one by one: it is Tauri's WebView.
     */
    fun allowedImages(urls: List<String>, page: String, blockAds: Boolean): List<String> {
        if (!ready.await(5, TimeUnit.SECONDS)) return emptyList()
        return urls.filter { it.startsWith("https:") && check(it, page, "image", blockAds) == NONE }
    }

    /**
     * The request type for the filters' options ($script, $image...): from the Accept header, then the extension. The
     * WebView does not pass Sec-Fetch-Dest to shouldInterceptRequest (checked on a Pixel, 2026-12-06).
     */
    private fun type(request: WebResourceRequest): String {
        val accept = request.requestHeaders["Accept"] ?: ""
        val path = request.url.path?.lowercase() ?: ""
        return when {
            accept.startsWith("text/css") -> "stylesheet"
            accept.startsWith("image/") -> "image"
            accept.startsWith("text/html") -> "sub_frame"
            path.endsWith(".js") || path.endsWith(".mjs") -> "script"
            path.endsWith(".css") -> "stylesheet"
            Regex("\\.(png|jpe?g|gif|webp|avif|svg|ico)$").containsMatchIn(path) -> "image"
            Regex("\\.(woff2?|ttf|otf)$").containsMatchIn(path) -> "font"
            else -> "other"
        }
    }
}
