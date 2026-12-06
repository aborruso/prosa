package io.github.aborruso.prosa

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.text.format.DateFormat
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import android.widget.BaseAdapter
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.doAfterTextChanged
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

const val EXTRA_URL = "url" // the result: the URL of the entry tapped

/** The history, newest first, grouped by day. Tapping an entry returns its URL to MainActivity. */
class HistoryActivity : AppCompatActivity() {
    private val history by lazy { HistoryDb(this) }
    private val io = Executors.newSingleThreadExecutor()
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var search: EditText
    private lateinit var list: ListView
    private lateinit var empty: TextView
    private var items: List<Any> = emptyList() // day labels (String) and visits
    private val reload = Runnable { load() }

    private val adapter = object : BaseAdapter() {
        override fun getCount() = items.size
        override fun getItem(position: Int) = items[position]
        override fun getItemId(position: Int) = position.toLong()
        override fun getViewTypeCount() = 2
        override fun getItemViewType(position: Int) = if (items[position] is Visit) 1 else 0
        override fun isEnabled(position: Int) = items[position] is Visit
        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View =
            when (val item = items[position]) {
                is Visit -> row(item)
                else -> dayHeader(item as String)
            }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val back = iconButton(R.drawable.ic_arrow_back, R.string.back) { finish() }
        val title = TextView(this).apply {
            setText(R.string.history)
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, 600, false)
            setTextColor(getColor(R.color.text))
            ViewCompat.setAccessibilityHeading(this, true)
        }
        val clear = iconButton(R.drawable.ic_delete, R.string.history_clear) { confirmClear() }
        val header = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(8), dp(4), dp(8))
            addView(back, dp(48), dp(48))
            addView(title, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginStart = dp(4) })
            addView(clear, dp(48), dp(48))
        }
        search = EditText(this).apply {
            setHint(R.string.history_search_hint)
            isSingleLine = true
            textSize = 16f
            setTextColor(getColor(R.color.text))
            setHintTextColor(getColor(R.color.textMuted))
            background = GradientDrawable().apply { cornerRadius = dp(24).toFloat(); setColor(getColor(R.color.pill)) }
            setPaddingRelative(dp(16), 0, dp(16), 0)
            setCompoundDrawablesRelativeWithIntrinsicBounds(getDrawable(R.drawable.ic_search), null, null, null)
            compoundDrawablePadding = dp(8)
            compoundDrawableTintList = ColorStateList.valueOf(getColor(R.color.textMuted))
            // Filters as you type, 200ms after the last key.
            doAfterTextChanged { handler.removeCallbacks(reload); handler.postDelayed(reload, 200) }
        }
        val footer = TextView(this).apply {
            setText(R.string.history_footer)
            textSize = 14f
            setTextColor(getColor(R.color.textMuted))
            setPadding(dp(20), dp(24), dp(20), dp(24))
        }
        val clearSites = TextView(this).apply {
            setText(R.string.site_data_clear)
            textSize = 16f
            setTextColor(getColor(R.color.accent))
            setPadding(dp(20), dp(12), dp(20), dp(12))
            setOnClickListener { confirmClearSites() }
        }
        val forgetPermissions = TextView(this).apply {
            setText(R.string.site_permissions_forget)
            textSize = 16f
            setTextColor(getColor(R.color.accent))
            setPadding(dp(20), dp(12), dp(20), dp(24))
            setOnClickListener {
                Prefs(this@HistoryActivity).forgetSitePermissions()
                Snackbar.make(list, R.string.site_permissions_forgotten, Snackbar.LENGTH_SHORT)
                    .setBackgroundTint(getColor(R.color.text))
                    .setTextColor(getColor(R.color.bar))
                    .show()
            }
        }
        val appChoices = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        fillAppChoices(appChoices)
        list = ListView(this).apply {
            divider = null
            adapter = this@HistoryActivity.adapter
            addFooterView(footer, null, false)
            addFooterView(clearSites, null, false)
            addFooterView(forgetPermissions, null, false)
            addFooterView(appChoices, null, false)
            setOnItemClickListener { _, _, position, _ ->
                (items.getOrNull(position) as? Visit)?.let {
                    setResult(RESULT_OK, Intent().putExtra(EXTRA_URL, it.url))
                    finish()
                }
            }
            setOnItemLongClickListener { _, _, position, _ ->
                (items.getOrNull(position) as? Visit)?.let { remove(it) }
                true
            }
        }
        empty = TextView(this).apply {
            setText(R.string.history_empty)
            textSize = 16f
            setTextColor(getColor(R.color.textMuted))
            gravity = Gravity.CENTER
            visibility = View.GONE
        }
        val body = FrameLayout(this).apply {
            addView(list, MATCH_PARENT, MATCH_PARENT)
            addView(empty, MATCH_PARENT, MATCH_PARENT)
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(getColor(R.color.bar))
            addView(header)
            addView(search, LinearLayout.LayoutParams(MATCH_PARENT, dp(48)).apply { setMargins(dp(16), 0, dp(16), dp(8)) })
            addView(body, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        }
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            WindowInsetsCompat.CONSUMED
        }
        setContentView(root)
        load()
    }

    override fun onDestroy() {
        super.onDestroy()
        io.shutdown()
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private fun iconButton(icon: Int, label: Int, onClick: () -> Unit) = ImageButton(this).apply {
        setImageResource(icon)
        imageTintList = ColorStateList.valueOf(getColor(R.color.text))
        val ripple = TypedValue()
        theme.resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, ripple, true)
        setBackgroundResource(ripple.resourceId)
        contentDescription = getString(label)
        setOnClickListener { onClick() }
    }

    private fun load() {
        val text = search.text.toString().trim()
        io.execute {
            val visits = history.search(text)
            handler.post { show(visits, text) }
        }
    }

    private fun show(visits: List<Visit>, text: String) {
        val grouped = mutableListOf<Any>()
        var day: String? = null
        for (visit in visits) {
            val label = dayLabel(visit.visitedAt)
            if (label != day) {
                grouped += label
                day = label
            }
            grouped += visit
        }
        items = grouped
        adapter.notifyDataSetChanged()
        val nothing = visits.isEmpty() && text.isEmpty()
        empty.visibility = if (nothing) View.VISIBLE else View.GONE
        list.visibility = if (nothing) View.GONE else View.VISIBLE
    }

    /** "Today", "Yesterday", then the full date ("lunedì 1 dicembre"). */
    private fun dayLabel(time: Long): String {
        val today = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        if (time >= today.timeInMillis) return getString(R.string.history_today)
        today.add(Calendar.DAY_OF_MONTH, -1)
        if (time >= today.timeInMillis) return getString(R.string.history_yesterday)
        return SimpleDateFormat("EEEE d MMMM", Locale.getDefault()).format(Date(time))
    }

    private fun dayHeader(label: String) = TextView(this).apply {
        text = label
        isAllCaps = true
        letterSpacing = 0.06f
        textSize = 13f
        setTextColor(getColor(R.color.textMuted))
        setPadding(dp(20), dp(20), dp(20), dp(8))
        ViewCompat.setAccessibilityHeading(this, true)
    }

    /** At least 64dp: a 36dp circle with the site's initial (a lens for searches), the title, then "site · time". */
    private fun row(visit: Visit): View {
        val query = searchQuery(visit.url)
        val site = siteOf(visit.url) ?: visit.url
        val circle = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(getColor(R.color.pill)) }
        val badge: View = if (query != null) {
            ImageView(this).apply {
                setImageResource(R.drawable.ic_search)
                imageTintList = ColorStateList.valueOf(getColor(R.color.textMuted))
                scaleType = ImageView.ScaleType.CENTER
                background = circle
            }
        } else {
            TextView(this).apply {
                text = site.take(1).uppercase()
                gravity = Gravity.CENTER
                textSize = 15f
                typeface = Typeface.create(Typeface.DEFAULT, 600, false)
                setTextColor(getColor(R.color.text))
                background = circle
            }
        }
        badge.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        val title = TextView(this).apply {
            text = if (query != null) getString(R.string.history_search_title, query) else visit.title.ifBlank { visit.url }
            textSize = 16f
            typeface = Typeface.create(Typeface.DEFAULT, 600, false)
            setTextColor(getColor(R.color.text))
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        val detail = TextView(this).apply {
            text = "$site · ${DateFormat.getTimeFormat(this@HistoryActivity).format(Date(visit.visitedAt))}"
            textSize = 14f
            setTextColor(getColor(R.color.textMuted))
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        return LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(64)
            setPadding(dp(20), dp(8), dp(20), dp(8))
            addView(badge, dp(36), dp(36))
            addView(LinearLayout(this@HistoryActivity).apply {
                orientation = LinearLayout.VERTICAL
                addView(title)
                addView(detail)
            }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginStart = dp(12) })
        }
    }

    /** Long press: the entry goes, with 5 seconds to undo. */
    private fun remove(visit: Visit) {
        io.execute { history.delete(visit.id); handler.post { load() } }
        // Inverted bar colours instead of Material's default purple.
        Snackbar.make(list, R.string.history_deleted, 5_000)
            .setBackgroundTint(getColor(R.color.text))
            .setTextColor(getColor(R.color.bar))
            .setActionTextColor(getColor(R.color.bar))
            .setAction(R.string.undo) { io.execute { history.restore(visit); handler.post { load() } } }
            .show()
    }

    // Cookies, web storage and cache of every site: consent choices too, so walls show again. History stays.
    /**
     * What Prosa remembers per site: whose links open in their app or in Prosa, as answered when Prosa asked, and
     * each site's preferred view, and the sites where ads are allowed. Each can be removed.
     */
    private fun fillAppChoices(box: LinearLayout) {
        box.removeAllViews()
        val prefs = Prefs(this)
        val choices = prefs.appChoices()
        val views = prefs.preferredViews()
        val ads = prefs.adsAllowedSites()
        if (choices.isEmpty() && views.isEmpty() && ads.isEmpty()) return
        box.addView(dayHeader(getString(R.string.app_choices)))
        val groups = listOf("app" to R.string.app_choices_app, "read" to R.string.app_choices_read).map { (choice, label) ->
            Triple(label, choices.filter { it.second == choice }.map { it.first }) { site: String ->
                prefs.forgetAppChoice(site)
                getString(R.string.app_choice_forgotten, site)
            }
        } + listOf(Mode.READER to R.string.view_choices_reader, Mode.ORIGINAL to R.string.view_choices_original).map { (mode, label) ->
            Triple(label, views.filter { it.second == mode }.map { it.first }) { site: String ->
                prefs.forgetPreferredView(site)
                getString(R.string.preferred_view_removed, site)
            }
        } + listOf(Triple(R.string.ads_allowed_group, ads) { site: String ->
            prefs.forgetAdsAllowed(site)
            getString(R.string.ads_allowed_removed, site)
        })
        for ((label, sites, forget) in groups) {
            if (sites.isEmpty()) continue
            box.addView(TextView(this).apply {
                setText(label)
                textSize = 14f
                setTextColor(getColor(R.color.textMuted))
                setPadding(dp(20), dp(8), dp(20), dp(4))
            })
            for (site in sites) {
                val app = if (label == R.string.app_choices_app) verifiedApp("https://$site/")?.applicationInfo?.loadLabel(packageManager) else null
                val name = TextView(this).apply {
                    text = if (app != null) "$site · $app" else site
                    textSize = 16f
                    setTextColor(getColor(R.color.text))
                }
                val remove = iconButton(R.drawable.ic_close, R.string.app_choice_remove) {
                    val message = forget(site)
                    fillAppChoices(box)
                    Snackbar.make(list, message, Snackbar.LENGTH_SHORT)
                        .setBackgroundTint(getColor(R.color.text))
                        .setTextColor(getColor(R.color.bar))
                        .show()
                }
                remove.contentDescription = getString(R.string.app_choice_remove, site)
                box.addView(LinearLayout(this).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    minimumHeight = dp(48)
                    setPaddingRelative(dp(20), 0, dp(8), 0)
                    addView(name, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
                    addView(remove, dp(48), dp(48))
                })
            }
        }
        box.addView(View(this), MATCH_PARENT, dp(24))
    }

    private fun confirmClearSites() {
        val dialog = MaterialAlertDialogBuilder(this)
            .setMessage(R.string.site_data_clear_confirm)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.clear) { _, _ ->
                CookieManager.getInstance().removeAllCookies { CookieManager.getInstance().flush() }
                WebStorage.getInstance().deleteAllData()
                WebView(this).apply { clearCache(true); destroy() }
                Snackbar.make(list, R.string.site_data_cleared, Snackbar.LENGTH_SHORT)
                    .setBackgroundTint(getColor(R.color.text))
                    .setTextColor(getColor(R.color.bar))
                    .show()
            }
            .show()
        for (which in listOf(android.content.DialogInterface.BUTTON_POSITIVE, android.content.DialogInterface.BUTTON_NEGATIVE)) {
            dialog.getButton(which).setTextColor(getColor(R.color.accent))
        }
    }

    private fun confirmClear() {
        val dialog = MaterialAlertDialogBuilder(this)
            .setMessage(R.string.history_clear_confirm)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.clear) { _, _ -> io.execute { history.clear(); handler.post { load() } } }
            .show()
        for (which in listOf(android.content.DialogInterface.BUTTON_POSITIVE, android.content.DialogInterface.BUTTON_NEGATIVE)) {
            dialog.getButton(which).setTextColor(getColor(R.color.accent))
        }
    }
}
