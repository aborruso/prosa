package io.github.aborruso.prosa

import android.content.Context
import android.net.Uri
import androidx.appcompat.app.AppCompatDelegate
import org.json.JSONObject

const val SIZE_MIN = 16
const val SIZE_MAX = 24

/** The site a URL belongs to, for "always open in reading": its host without "www.". */
fun siteOf(url: String): String? = Uri.parse(url).host?.removePrefix("www.")

/** Text appearance and per-site reading choices, kept in SharedPreferences. */
class Prefs(context: Context) {
    private val store = context.getSharedPreferences("prosa", Context.MODE_PRIVATE)

    var size: Int
        get() = store.getInt("size", 19)
        set(value) = store.edit().putInt("size", value.coerceIn(SIZE_MIN, SIZE_MAX)).apply()

    /** "literata" or "atkinson". */
    var font: String
        get() = store.getString("font", "literata")!!
        set(value) = store.edit().putString("font", value).apply()

    /** "system", "light" or "dark", for the whole app. */
    var theme: String
        get() = store.getString("theme", "system")!!
        set(value) { store.edit().putString("theme", value).apply(); applyTheme() }

    /** Last quote card format: "square", "post" or "story". */
    var cardFormat: String
        get() = store.getString("cardFormat", "square")!!
        set(value) = store.edit().putString("cardFormat", value).apply()

    /** Last quote card theme: "dark", "light" or "accent"; null until one is chosen. */
    var cardTheme: String?
        get() = store.getString("cardTheme", null)
        set(value) = store.edit().putString("cardTheme", value).apply()

    fun applyTheme() = AppCompatDelegate.setDefaultNightMode(
        when (theme) {
            "light" -> AppCompatDelegate.MODE_NIGHT_NO
            "dark" -> AppCompatDelegate.MODE_NIGHT_YES
            else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        }
    )

    private fun readerSites() = store.getStringSet("alwaysReader", emptySet())!!

    fun alwaysReader(url: String) = siteOf(url) in readerSites()

    fun setAlwaysReader(url: String, on: Boolean) {
        val site = siteOf(url) ?: return
        store.edit().putStringSet("alwaysReader", if (on) readerSites() + site else readerSites() - site).apply()
    }

    /** For links that have a verified app: "app" (always open it), "read" (always read here), or null (ask). */
    fun appChoice(url: String): String? = siteOf(url)?.let { store.getString("app:$it", null) }

    fun setAppChoice(url: String, choice: String) {
        val site = siteOf(url) ?: return
        store.edit().putString("app:$site", choice).apply()
    }

    /** Every saved choice, site to "app" or "read", sorted by site. */
    fun appChoices(): List<Pair<String, String>> =
        store.all.mapNotNull { (key, value) -> if (key.startsWith("app:") && value is String) key.removePrefix("app:") to value else null }
            .sortedBy { it.first }

    fun forgetAppChoice(site: String) = store.edit().remove("app:$site").apply()

    /** What the reader view needs: lettura.show(article, prefs) and lettura.style(prefs). */
    fun json(): String = JSONObject().put("size", size).put("font", font).put("theme", theme).toString()
}
