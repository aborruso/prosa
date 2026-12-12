package io.github.aborruso.prosa

import android.app.DownloadManager
import java.net.URI

/** GitHub's latest release of Prosa: drafts and pre-releases are never "latest". */
const val LATEST_RELEASE = "https://api.github.com/repos/ondata/prosa/releases/latest"

/** Stores that update Prosa themselves: there the check for updates is not offered. */
val STORES = setOf("com.android.vending", "org.fdroid.fdroid", "org.fdroid.basic")

/**
 * True when [latest] ("v0.15.0") is a later version than [installed] ("0.14.2"), compared number by number;
 * null when either is not made of numbers, so that the check cannot say "up to date".
 */
fun isNewer(latest: String, installed: String): Boolean? {
    val a = numbers(latest) ?: return null
    val b = numbers(installed) ?: return null
    for (i in 0 until maxOf(a.size, b.size)) {
        val x = a.getOrElse(i) { 0 }
        val y = b.getOrElse(i) { 0 }
        if (x != y) return x > y
    }
    return false
}

private fun numbers(version: String): List<Int>? =
    version.removePrefix("v").split('.').map { it.toIntOrNull() ?: return null }

/** A download's state from Android's download manager: true complete, false failed or gone, null still running. */
fun downloadResult(status: Int?): Boolean? = when (status) {
    DownloadManager.STATUS_SUCCESSFUL -> true
    DownloadManager.STATUS_PENDING, DownloadManager.STATUS_RUNNING, DownloadManager.STATUS_PAUSED -> null
    else -> false
}

/**
 * An app file. Opened from its download's notification, or from Prosa, it would not install: Android's installer checks
 * REQUEST_INSTALL_PACKAGES, which Prosa does not ask for, on the app that downloaded or opened it (#329).
 */
fun isApk(type: String, name: String) =
    type.equals("application/vnd.android.package-archive", ignoreCase = true) || name.endsWith(".apk", ignoreCase = true)

/** The answer comes from the network: only an APK of a release of ondata/prosa, over HTTPS, is downloaded. */
fun isReleaseApk(url: String): Boolean {
    val uri = runCatching { URI(url) }.getOrNull() ?: return false
    val path = uri.rawPath ?: return false
    return uri.scheme == "https" && uri.host == "github.com" && uri.port == -1 && uri.rawUserInfo == null && uri.rawQuery == null &&
        Regex("/ondata/prosa/releases/download/[^/]+/[^/]+\\.apk").matches(path)
}
