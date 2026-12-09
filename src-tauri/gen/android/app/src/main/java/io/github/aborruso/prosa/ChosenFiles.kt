package io.github.aborruso.prosa

import java.net.URLDecoder

/**
 * The files a form's "Choose file" may hand to the page: content: addresses from the app the person picked, and the
 * photo Prosa just had taken ([taken]). Never Prosa's own files ([own] is its FileProvider) nor a file: path, which
 * the picked app could return to read Prosa's data through the page.
 */
fun chosenFiles(picked: List<String>, own: String, taken: String?): List<String> = picked.filter { uri ->
    val authority = uri.takeIf { it.startsWith("content://", ignoreCase = true) }?.substring(10)
        ?.substringBefore('/')?.substringBefore('?')?.substringBefore('#')
        // Android finds the provider by the decoded name (%69o is io); one that does not decode is refused.
        ?.let { runCatching { URLDecoder.decode(it.replace("+", "%2B"), "UTF-8") }.getOrNull() }
        ?.substringAfterLast('@') // 0@authority is the same provider, for user 0
    uri == taken || (!authority.isNullOrEmpty() && !authority.equals(own, ignoreCase = true))
}
