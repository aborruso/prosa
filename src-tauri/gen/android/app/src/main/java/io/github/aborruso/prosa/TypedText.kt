package io.github.aborruso.prosa

import java.net.URI
import java.net.URLDecoder

private val IPV4 = Regex("""\d{1,3}(\.\d{1,3}){3}""")
private val LETTER_EXTENSION = Regex(""".*\.[A-Za-z]{2,}""")

/**
 * The address the typed text stands for, with https:// added when it has no scheme;
 * null when the text is a search. An address starts with http(s)://, or has no spaces and a host
 * that is localhost, an IP address or a name ending in a letters-only extension ("3.14" is a search).
 */
fun typedAddress(text: String): String? {
    val value = text.trim()
    if (value.startsWith("http://", ignoreCase = true) || value.startsWith("https://", ignoreCase = true)) return value
    if (value.isEmpty() || value.any { it.isWhitespace() }) return null
    val host = value.substringBefore('/').substringBefore('?').substringBefore('#').substringBefore(':')
    val address = host.equals("localhost", ignoreCase = true) || IPV4.matches(host) || LETTER_EXTENSION.matches(host)
    return if (address) "https://$value" else null
}

/** The searched text when the URL is a DuckDuckGo results page (host duckduckgo.com with a q parameter), else null. */
fun searchQuery(url: String?): String? {
    val uri = try { URI(url ?: return null) } catch (e: Exception) { return null }
    if (uri.host != "duckduckgo.com") return null
    val q = uri.rawQuery?.split('&')?.firstOrNull { it.startsWith("q=") } ?: return null
    return URLDecoder.decode(q.removePrefix("q="), Charsets.UTF_8)
}
