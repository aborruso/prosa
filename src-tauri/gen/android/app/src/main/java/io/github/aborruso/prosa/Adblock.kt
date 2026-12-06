package io.github.aborruso.prosa

import android.content.res.AssetManager
import android.util.Log
import android.webkit.WebResourceRequest
import java.util.concurrent.atomic.AtomicInteger

/** Research build for issue #183: blocking measured, not designed. Logs under the tag "ProsaBlock". */
object Adblock {
    init { System.loadLibrary("lettura_browser_lib") }

    @JvmStatic private external fun build(which: Int, text: String): Long
    @JvmStatic private external fun check(url: String, source: String, type: String, ads: Boolean): Int

    @Volatile var mode = "on" // "on", "trackers" (ads allowed), "off"; set with: am start ... --es adblock <mode>
    val requests = AtomicInteger()
    val trackers = AtomicInteger()
    val ads = AtomicInteger()

    fun load(assets: AssetManager) {
        Thread {
            fun text(vararg names: String) = names.joinToString("\n") { assets.open("adblock/$it").bufferedReader().readText() }
            val unbreak = text("ubo-unbreak.txt")
            val exceptions = unbreak.lineSequence().filter { it.startsWith("@@") || it.contains("badfilter") }.joinToString("\n")
            var start = System.nanoTime()
            val trackerSize = build(0, text("easyprivacy.txt", "ubo-privacy.txt") + "\n" + exceptions)
            val trackerMs = (System.nanoTime() - start) / 1_000_000
            start = System.nanoTime()
            val adSize = build(1, text("easylist.txt", "ubo-ads.txt", "easylistitaly.txt") + "\n" + unbreak)
            val adMs = (System.nanoTime() - start) / 1_000_000
            Log.i("ProsaBlock", "built trackers in $trackerMs ms ($trackerSize bytes serialized), ads in $adMs ms ($adSize bytes serialized)")
        }.start()
    }

    /** null: let it load. An empty response: blocked (a 404 for that resource). */
    fun verdict(request: WebResourceRequest, page: String?): Int {
        if (request.isForMainFrame || mode == "off") return 0
        val url = request.url.toString()
        if (!url.startsWith("http")) return 0
        requests.incrementAndGet()
        val source = request.requestHeaders["Referer"] ?: page ?: return 0
        val start = System.nanoTime()
        val result = check(url, source, type(request), mode == "on")
        val micros = (System.nanoTime() - start) / 1000
        if (micros > 2000) Log.i("ProsaBlock", "slow check: $micros µs")
        when (result) {
            1 -> trackers.incrementAndGet()
            2 -> ads.incrementAndGet()
        }
        return result
    }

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
