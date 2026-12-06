package io.github.aborruso.prosa

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.TypefaceSpan
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.snackbar.Snackbar
import org.json.JSONArray

private const val EXTRA_LIST = "list" // "fonts" or "all": a list of licences
private const val EXTRA_FILE = "file" // one licence text, from assets/licenses
private const val EXTRA_TITLE = "title"

/** "About Prosa", the list of licences and each licence text, all in one screen with the bar's theme. */
class InfoActivity : AppCompatActivity() {
    private lateinit var content: LinearLayout
    private lateinit var footer: LinearLayout // below the scrolling content, always visible

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), 0, dp(20), dp(24))
        }
        val scroll = ScrollView(this).apply { addView(content, MATCH_PARENT, WRAP_CONTENT) }
        footer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), 0, dp(20), 0)
        }
        val screen = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(getColor(R.color.bar))
            addView(scroll, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
            addView(footer, MATCH_PARENT, WRAP_CONTENT)
        }
        ViewCompat.setOnApplyWindowInsetsListener(screen) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            WindowInsetsCompat.CONSUMED
        }
        setContentView(screen)

        val file = intent.getStringExtra(EXTRA_FILE)
        val list = intent.getStringExtra(EXTRA_LIST)
        when {
            file != null -> showLicence(intent.getStringExtra(EXTRA_TITLE) ?: "", file)
            list != null -> showList(list)
            else -> showAbout()
        }
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private fun literata(weight: Int, opsz: Int): Typeface =
        Typeface.Builder(assets, "fonts/Literata.ttf").setFontVariationSettings("'wght' $weight, 'opsz' $opsz").build()

    private fun atkinson(weight: Int): Typeface =
        Typeface.Builder(assets, "fonts/AtkinsonHyperlegibleNext.ttf").setFontVariationSettings("'wght' $weight").build()

    private fun header(label: String) {
        val back = ImageButton(this).apply {
            setImageResource(R.drawable.ic_arrow_back)
            imageTintList = ColorStateList.valueOf(getColor(R.color.text))
            val ripple = TypedValue()
            theme.resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, ripple, true)
            setBackgroundResource(ripple.resourceId)
            contentDescription = getString(R.string.back)
            setOnClickListener { finish() }
        }
        val title = TextView(this).apply {
            text = label
            textSize = 16f
            setTextColor(getColor(R.color.textMuted))
            setPaddingRelative(dp(4), 0, 0, 0)
            ViewCompat.setAccessibilityHeading(this, true)
        }
        content.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPaddingRelative(0, dp(8), 0, dp(8))
            addView(back, dp(48), dp(48))
            addView(title, WRAP_CONTENT, WRAP_CONTENT)
        }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { marginStart = -dp(12) })
    }

    private fun showAbout() {
        header(getString(R.string.about_label))
        // The wordmark: a high quote in the accent colour, then "Prosa" in Literata 600. Text, not an image.
        val mark = SpannableString("“Prosa")
        mark.setSpan(ForegroundColorSpan(getColor(R.color.accent)), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        content.addView(TextView(this).apply {
            text = mark
            contentDescription = "Prosa"
            typeface = literata(600, 72)
            textSize = 44f
            letterSpacing = -0.02f
            includeFontPadding = false
            setTextColor(getColor(R.color.text))
            setPadding(0, dp(16), 0, dp(8))
            ViewCompat.setAccessibilityHeading(this, true)
        })
        val version = packageManager.getPackageInfo(packageName, 0).versionName ?: ""
        content.addView(TextView(this).apply {
            text = getString(R.string.tagline_version, version)
            textSize = 15f
            setTextColor(getColor(R.color.textMuted))
        })
        val body = literata(400, 18)
        for (paragraph in listOf(R.string.about_reading, R.string.about_original, R.string.about_limits, R.string.about_private)) {
            content.addView(TextView(this).apply {
                setText(paragraph)
                typeface = body
                textSize = 18f
                lineHeight = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 18f * 1.55f, resources.displayMetrics).toInt()
                setTextColor(getColor(R.color.text))
            }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(20) })
        }
        content.addView(View(this), LinearLayout.LayoutParams(MATCH_PARENT, dp(16)))
        // The user guide, in Prosa itself (issue #135).
        row(getString(R.string.about_guide), null) {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(getString(R.string.guide_url)), this, MainActivity::class.java))
        }
        row(getString(R.string.about_fonts), null) { startActivity(Intent(this, InfoActivity::class.java).putExtra(EXTRA_LIST, "fonts")) }
        row(getString(R.string.about_licenses), null) { startActivity(Intent(this, InfoActivity::class.java).putExtra(EXTRA_LIST, "all")) }
        signature(version)
    }

    /** "An idea by Andrea Borruso", with a round button that writes to the author: a footer that stays while the rest scrolls. */
    private fun signature(version: String) {
        val by = getString(R.string.signature_by)
        val line = SpannableString("$by Andrea Borruso")
        line.setSpan(ForegroundColorSpan(getColor(R.color.textMuted)), 0, by.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        line.setSpan(TypefaceSpan(atkinson(600)), by.length + 1, line.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        val text = TextView(this).apply {
            this.text = line
            typeface = atkinson(400)
            textSize = 15f
            setTextColor(getColor(R.color.text))
        }
        val mail = ImageButton(this).apply {
            setImageResource(R.drawable.ic_mail)
            imageTintList = ColorStateList.valueOf(getColor(R.color.text))
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(getColor(R.color.pill)) }
            contentDescription = getString(R.string.write_to)
            setOnClickListener { writeToAuthor(this, version) }
        }
        footer.addView(View(this).apply { setBackgroundColor(getColor(R.color.border)) }, LinearLayout.LayoutParams(MATCH_PARENT, dp(1)))
        footer.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(16), dp(8), dp(16))
            addView(text, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            addView(mail, dp(48), dp(48))
        })
    }

    private fun writeToAuthor(anchor: View, version: String) {
        val address = "aborruso+prosa@gmail.com"
        // "+" is valid in a mailto: URI and stays as it is.
        val mail = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$address")).putExtra(Intent.EXTRA_SUBJECT, "Prosa $version")
        try {
            startActivity(Intent.createChooser(mail, null))
        } catch (e: ActivityNotFoundException) {
            Snackbar.make(anchor, address, Snackbar.LENGTH_LONG)
                .setBackgroundTint(getColor(R.color.text)).setTextColor(getColor(R.color.bar)).setActionTextColor(getColor(R.color.bar))
                .setAction(R.string.copy) {
                (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("email", address))
            }.show()
        }
    }

    /** Licences as listed in assets/licenses/index.json, written at build time from each component's files. */
    private fun showList(which: String) {
        header(getString(if (which == "fonts") R.string.about_fonts else R.string.about_licenses))
        val entries = JSONArray(assets.open("licenses/index.json").bufferedReader().use { it.readText() })
        for (i in 0 until entries.length()) {
            val entry = entries.getJSONObject(i)
            val license = entry.getString("license")
            if (which == "fonts" && !license.startsWith("OFL")) continue
            val name = entry.getString("name")
            row(name, license) {
                startActivity(Intent(this, InfoActivity::class.java).putExtra(EXTRA_FILE, entry.getString("file")).putExtra(EXTRA_TITLE, name))
            }
        }
        divider()
    }

    private fun showLicence(title: String, file: String) {
        header(title)
        content.addView(TextView(this).apply {
            text = assets.open("licenses/$file").bufferedReader().use { it.readText() }
            textSize = 13f
            typeface = Typeface.MONOSPACE
            setTextColor(getColor(R.color.text))
            setTextIsSelectable(true)
        })
    }

    private fun divider() {
        content.addView(View(this).apply { setBackgroundColor(getColor(R.color.border)) }, LinearLayout.LayoutParams(MATCH_PARENT, dp(1)))
    }

    /** A 52dp row (taller when it has a second line), with a line above it. */
    private fun row(label: String, detail: String?, onClick: () -> Unit) {
        divider()
        val ripple = TypedValue()
        theme.resolveAttribute(android.R.attr.selectableItemBackground, ripple, true)
        content.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(52)
            setPadding(0, dp(8), 0, dp(8))
            setBackgroundResource(ripple.resourceId)
            isClickable = true
            setOnClickListener { onClick() }
            addView(TextView(this@InfoActivity).apply {
                text = label
                textSize = 16f
                setTextColor(getColor(R.color.text))
            })
            if (detail != null) addView(TextView(this@InfoActivity).apply {
                text = detail
                textSize = 14f
                setTextColor(getColor(R.color.textMuted))
            })
        }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
    }
}
