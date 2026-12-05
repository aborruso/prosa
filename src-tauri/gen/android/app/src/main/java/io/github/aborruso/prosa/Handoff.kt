package io.github.aborruso.prosa

import java.net.URI

private const val BOUNCE_MS = 10_000L

/**
 * The last site whose link Prosa handed to an app. An app verified for a whole domain may still send
 * some of its links back to the default browser (Prosa): a link of that site arriving soon after is
 * such a bounce, and is read here instead of being handed to the app again, which would loop.
 */
class Handoff(private val now: () -> Long) {
    private var site: String? = null
    private var at = 0L

    fun sent(url: String) {
        site = host(url)
        at = now()
    }

    fun isBounce(url: String) = site != null && host(url) == site && now() - at < BOUNCE_MS

    private fun host(url: String) = runCatching { URI(url).host?.removePrefix("www.") }.getOrNull()
}
