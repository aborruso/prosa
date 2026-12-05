package io.github.aborruso.prosa

import android.content.ClipData
import android.content.ContentValues
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.snackbar.Snackbar
import java.io.File
import java.util.concurrent.Executors

private const val LONG_QUOTE = 300 // characters: past this, a gentle warning
private const val MAX_QUOTE = 1_000 // characters: past this, no card; it would not fit even at the smallest type, and the image would grow with it
private const val DAY_MS = 24 * 60 * 60 * 1000L

// This screen is always dark, whatever the theme: colours of the dark palette.
private const val SCREEN_BG = 0xFF0E0E10.toInt()
private const val TEXT = 0xFFE7E4DD.toInt()
private const val MUTED = 0xFFA29E95.toInt()
private const val PILL = 0xFF26262C.toInt()
private const val ACCENT = 0xFF8FD0C5.toInt()
private const val ON_ACCENT = 0xFF0E2B27.toInt()

/**
 * "Quote card", from the text selection menu (ACTION_PROCESS_TEXT), in this app or any other.
 * The selection is never changed. The source is named only when the text comes from the article being read.
 */
class CartolinaActivity : AppCompatActivity() {
    private val prefs by lazy { Prefs(this) }
    private val fonts by lazy { CardFonts(assets) }
    private val io = Executors.newSingleThreadExecutor()
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var preview: ImageView
    private lateinit var quote: String
    private var source: CardSource? = null
    private var lang = ""
    private var card: Bitmap? = null
    private var drawing = 0 // the latest request: older images are dropped

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        quote = cleanQuote(intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString() ?: "")
        if (quote.length > MAX_QUOTE) {
            Toast.makeText(this, getString(R.string.card_quote_too_long, MAX_QUOTE), Toast.LENGTH_LONG).show()
            finish()
            return
        }
        synchronized(CurrentArticle) {
            val url = CurrentArticle.url
            if (url != null && quoteInText(quote, CurrentArticle.text)) {
                source = CardSource(CurrentArticle.title, url)
                lang = CurrentArticle.lang
            }
        }
        io.execute { cleanOldCards() }

        val close = ImageButton(this).apply {
            setImageResource(R.drawable.ic_close)
            imageTintList = ColorStateList.valueOf(TEXT)
            val ripple = TypedValue()
            theme.resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, ripple, true)
            setBackgroundResource(ripple.resourceId)
            contentDescription = getString(R.string.card_close)
            setOnClickListener { finish() }
        }
        val title = label(getString(R.string.cartolina), 18f, TEXT, 600).also { ViewCompat.setAccessibilityHeading(it, true) }
        val header = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(close, dp(48), dp(48))
            addView(title, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { marginStart = dp(8) })
        }
        preview = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = quote
        }

        val formats = listOf(CardFormat.SQUARE to R.string.card_square, CardFormat.POST to R.string.card_post, CardFormat.STORY to R.string.card_story)
        val formatRow = LinearLayout(this)
        val formatPills = formats.map { (format, text) -> label(getString(text), 15f, TEXT).apply { gravity = Gravity.CENTER; tag = format } }
        for (pill in formatPills) {
            pill.setOnClickListener {
                prefs.cardFormat = (pill.tag as CardFormat).key
                styleFormats(formatPills)
                draw()
            }
            formatRow.addView(pill, LinearLayout.LayoutParams(0, dp(48), 1f).apply { if (pill != formatPills.first()) marginStart = dp(8) })
        }
        styleFormats(formatPills)

        val themes = listOf(CardTheme.DARK to R.string.card_dark, CardTheme.LIGHT to R.string.card_light, CardTheme.ACCENT to R.string.card_accent)
        val themeRow = LinearLayout(this).apply { gravity = Gravity.CENTER }
        val circles = themes.map { (theme, text) -> View(this).apply { tag = theme; contentDescription = getString(text) } }
        for (circle in circles) {
            circle.setOnClickListener {
                prefs.cardTheme = (circle.tag as CardTheme).key
                styleThemes(circles)
                draw()
            }
            themeRow.addView(circle, LinearLayout.LayoutParams(dp(48), dp(48)).apply { setMargins(dp(10), 0, dp(10), 0) })
        }
        styleThemes(circles)

        val save = label(getString(R.string.card_save), 16f, ACCENT, 600).apply {
            gravity = Gravity.CENTER
            background = GradientDrawable().apply { cornerRadius = dp(26).toFloat(); setStroke(dp(2), ACCENT) }
            setOnClickListener { save(this) }
        }
        val share = label(getString(R.string.share), 16f, ON_ACCENT, 600).apply {
            gravity = Gravity.CENTER
            background = GradientDrawable().apply { cornerRadius = dp(26).toFloat(); setColor(ACCENT) }
            setOnClickListener { share() }
        }
        val buttons = LinearLayout(this).apply {
            addView(save, LinearLayout.LayoutParams(0, dp(52), 1f))
            addView(share, LinearLayout.LayoutParams(0, dp(52), 1f).apply { marginStart = dp(12) })
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(SCREEN_BG)
            addView(header, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { marginStart = -dp(8) })
            addView(preview, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f).apply { setMargins(0, dp(8), 0, dp(8)) })
            if (quote.length > LONG_QUOTE) addView(label(getString(R.string.card_too_long), 14f, MUTED).apply { gravity = Gravity.CENTER; setPadding(0, 0, 0, dp(12)) })
            addView(formatRow)
            addView(themeRow, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { setMargins(0, dp(16), 0, dp(16)) })
            addView(buttons)
            if (source != null) addView(label(getString(R.string.card_link_note), 14f, MUTED).apply { gravity = Gravity.CENTER; setPadding(0, dp(12), 0, 0) })
        }
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left + dp(20), bars.top + dp(4), bars.right + dp(20), bars.bottom + dp(16))
            WindowInsetsCompat.CONSUMED
        }
        setContentView(root)
        draw()
    }

    override fun onDestroy() {
        super.onDestroy()
        io.shutdown()
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private fun label(text: String, size: Float, color: Int, weight: Int = 400) = TextView(this).apply {
        this.text = text
        textSize = size
        setTextColor(color)
        if (weight != 400) typeface = Typeface.create(Typeface.DEFAULT, weight, false)
    }

    private fun format() = CardFormat.entries.firstOrNull { it.key == prefs.cardFormat } ?: CardFormat.SQUARE

    /** The last theme chosen; at first, the system's (dark or light). */
    private fun theme(): CardTheme {
        val dark = (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
        return CardTheme.entries.firstOrNull { it.key == prefs.cardTheme } ?: if (dark) CardTheme.DARK else CardTheme.LIGHT
    }

    private fun styleFormats(pills: List<TextView>) {
        for (pill in pills) {
            val selected = pill.tag == format()
            pill.isSelected = selected
            pill.setTextColor(if (selected) ON_ACCENT else TEXT)
            pill.background = GradientDrawable().apply { cornerRadius = dp(24).toFloat(); setColor(if (selected) ACCENT else PILL) }
        }
    }

    /** Circles in each theme's background colour; the chosen one has a 3dp accent ring. */
    private fun styleThemes(circles: List<View>) {
        for (circle in circles) {
            val theme = circle.tag as CardTheme
            val selected = theme == theme()
            circle.isSelected = selected
            circle.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(theme.bg)
                if (selected) setStroke(dp(3), ACCENT) else setStroke(dp(1), MUTED)
            }
        }
    }

    /** Composes the full-size image off the main thread; the preview shows that same image. */
    private fun draw() {
        val request = ++drawing
        val format = format()
        val theme = theme()
        io.execute {
            val image = drawCard(fonts, quote, source, format, theme, lang)
            handler.post {
                if (request == drawing && !isDestroyed) {
                    card = image
                    preview.setImageBitmap(image)
                }
            }
        }
    }

    private fun cardsDir() = File(cacheDir, "cartoline").apply { mkdirs() }

    /** Shared images are kept a day, then removed when a new card opens. */
    private fun cleanOldCards() {
        val limit = System.currentTimeMillis() - DAY_MS
        cardsDir().listFiles()?.filter { it.lastModified() < limit }?.forEach { it.delete() }
    }

    private fun share() {
        val image = card ?: return
        io.execute {
            val file = File(cardsDir(), "cartolina-${System.currentTimeMillis()}.png")
            file.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
            val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
            val send = Intent(Intent.ACTION_SEND)
                .setType("image/png")
                .putExtra(Intent.EXTRA_STREAM, uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            send.clipData = ClipData.newRawUri(null, uri)
            source?.let { send.putExtra(Intent.EXTRA_TEXT, "${it.title} — ${it.url}") }
            handler.post { startActivity(Intent.createChooser(send, null)) }
        }
    }

    /** Into Pictures/Prosa through MediaStore: no permission needed from Android 10. */
    private fun save(anchor: View) {
        val image = card ?: return
        io.execute {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "prosa-${System.currentTimeMillis()}.png")
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Prosa")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return@execute
            contentResolver.openOutputStream(uri)?.use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
            contentResolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
            handler.post {
                Snackbar.make(anchor, R.string.card_saved, Snackbar.LENGTH_LONG)
                    .setBackgroundTint(TEXT).setTextColor(SCREEN_BG)
                    .show()
            }
        }
    }
}
