package it.letturabrowser.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.TypefaceSpan
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.PopupMenu
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature

private const val EXTRACTION_TIMEOUT_MS = 10_000L
private const val READER_ORIGIN = "http://tauri.localhost"

/** Only http(s) URLs without credentials may reach the site view. */
private fun webUrl(value: String?): String? {
    val uri = Uri.parse(value ?: return null)
    val web = uri.scheme == "http" || uri.scheme == "https"
    return if (web && !uri.host.isNullOrEmpty() && uri.userInfo == null) uri.toString() else null
}

class MainActivity : TauriActivity() {
    private val nav = Navigation()
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var site: WebView
    private lateinit var urlBar: EditText
    private lateinit var toggle: ImageButton
    private lateinit var menu: ImageButton
    private lateinit var bar: LinearLayout
    private val extractScript by lazy {
        val bundle = assets.open("extract.js").bufferedReader().use { it.readText() }
        "(function(){$bundle\nreturn LetturaExtract.extract();})()"
    }

    private var reader: WebView? = null
    private var readerReady = false
    private var article: String? = null // JSON of the article extracted for the current revision
    private var pageLoaded = false
    private var awaitingStart = false // a load was requested but its page has not started yet
    private var extractingRevision = -1

    override val handleBackNavigation = false

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        site = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            webViewClient = SiteClient()
        }
        urlBar = EditText(this).apply {
            hint = "Indirizzo"
            isSingleLine = true
            imeOptions = EditorInfo.IME_ACTION_GO
            inputType = android.text.InputType.TYPE_TEXT_VARIATION_URI
            textSize = 16f
            setTextColor(getColor(R.color.text))
            setHintTextColor(getColor(R.color.textMuted))
            background = GradientDrawable().apply { cornerRadius = dp(24); setColor(getColor(R.color.pill)) }
            setPaddingRelative(dp(16).toInt(), 0, dp(16).toInt(), 0)
            compoundDrawablePadding = dp(8).toInt()
            compoundDrawableTintList = ColorStateList.valueOf(getColor(R.color.textMuted))
            setOnEditorActionListener { _, actionId, event ->
                val go = actionId == EditorInfo.IME_ACTION_GO || event?.keyCode == KeyEvent.KEYCODE_ENTER
                if (go) openTyped(text.toString())
                go
            }
            // Full URL, all selected, while editing; the short form otherwise.
            setOnFocusChangeListener { _, hasFocus ->
                if (hasFocus) {
                    setText(nav.url ?: "")
                    selectAll()
                } else {
                    showAddress()
                }
            }
        }
        toggle = ImageButton(this).apply {
            setImageResource(R.drawable.ic_reader)
            setOnClickListener {
                nav.switchMode(if (nav.view == PageView.ORIGINAL) Mode.READER else Mode.ORIGINAL)
                update()
            }
        }

        menu = ImageButton(this).apply {
            setImageResource(R.drawable.ic_more_vert)
            imageTintList = ColorStateList.valueOf(getColor(R.color.text))
            val ripple = TypedValue()
            theme.resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, ripple, true)
            setBackgroundResource(ripple.resourceId)
            contentDescription = "Altre opzioni"
            setOnClickListener { showMenu(it) }
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (site.canGoBack()) {
                    site.goBack()
                } else {
                    // Finishing would destroy the activity in a live process, which crashes Tauri.
                    moveTaskToBack(true)
                }
            }
        })

        handleIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    // Tauri creates its WebView (the reader view) before loading the local page.
    override fun onWebViewCreate(webView: WebView) {
        reader = webView
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) return
        WebViewCompat.addWebMessageListener(webView, "letturaNative", setOf(READER_ORIGIN)) { _, message, _, isMainFrame, _ ->
            val data = message.data
            if (!isMainFrame || data == null) return@addWebMessageListener
            if (data == "ready") {
                readerReady = true
                syncReader()
            } else {
                webUrl(data)?.let { open(it, Origin.INTERNAL) }
            }
        }
    }

    // Tauri hands over its WebView here: wrap it with the URL bar, the toggle and the site view.
    override fun setContentView(view: View?) {
        val control = dp(48).toInt()
        val gap = dp(8).toInt()
        bar = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(getColor(R.color.bar))
            addView(urlBar, LinearLayout.LayoutParams(0, control, 1f))
            addView(toggle, LinearLayout.LayoutParams(control, control).apply { marginStart = gap })
            addView(menu, LinearLayout.LayoutParams(control, control).apply { marginStart = gap })
        }
        val views = FrameLayout(this).apply {
            addView(view, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
            addView(site, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        }
        val line = View(this).apply { setBackgroundColor(getColor(R.color.border)) }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(views, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
            addView(line, LinearLayout.LayoutParams(MATCH_PARENT, dp(1).toInt()))
            addView(bar, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        }
        // The bottom inset (gesture bar, or keyboard while typing) goes inside the bar, so its colour fills it.
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            v.setPadding(bars.left, bars.top, bars.right, 0)
            bar.setPadding(dp(12).toInt(), dp(10).toInt(), dp(12).toInt(), dp(10).toInt() + bars.bottom)
            WindowInsetsCompat.CONSUMED
        }
        super.setContentView(root)
        update()
    }

    private fun showMenu(anchor: View) {
        val url = nav.url ?: return
        PopupMenu(this, anchor).apply {
            menu.add("Condividi").setOnMenuItemClickListener {
                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, url)
                startActivity(Intent.createChooser(send, null))
                true
            }
            menu.add("Copia link").setOnMenuItemClickListener {
                (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("link", url))
                true
            }
            menu.add("Apri in altro browser").setOnMenuItemClickListener {
                // Leave this app out of the list, or the link would come straight back here.
                val view = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                val chooser = Intent.createChooser(view, null)
                    .putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, arrayOf(ComponentName(this@MainActivity, MainActivity::class.java)))
                startActivity(chooser)
                true
            }
            show()
        }
    }

    private fun handleIntent(intent: Intent?) {
        val link = when (intent?.action) {
            Intent.ACTION_VIEW -> intent.dataString
            Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)?.let { Regex("https?://\\S+").find(it)?.value }
            else -> null
        }
        webUrl(link)?.let { open(it, Origin.EXTERNAL) }
    }

    private fun openTyped(text: String) {
        val value = text.trim()
        val url = webUrl(if (value.contains("://")) value else "https://$value") ?: return
        urlBar.clearFocus()
        (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(urlBar.windowToken, 0)
        open(url, Origin.INTERNAL)
    }

    private fun open(url: String, origin: Origin) {
        nav.navigate(url, origin)
        pageLoaded = false
        awaitingStart = true
        site.loadUrl(url)
        update()
    }

    /** Applies the navigation state to the views; call after every change of `nav`. */
    private fun update() {
        if (nav.view == PageView.LOADING) {
            article = null
            val revision = nav.revision
            handler.postDelayed({ if (nav.finishExtraction(revision, false)) update() }, EXTRACTION_TIMEOUT_MS)
            maybeExtract()
        }
        val showSite = nav.view == PageView.ORIGINAL && nav.url != null
        site.visibility = if (showSite) View.VISIBLE else View.INVISIBLE
        reader?.visibility = if (showSite) View.INVISIBLE else View.VISIBLE
        styleToggle()
        menu.isEnabled = nav.url != null
        if (!urlBar.hasFocus()) showAddress()
        syncReader()
    }

    private fun dp(value: Int) = value * resources.displayMetrics.density

    /** Reader/original button: filled while reading, outlined on the original page, grey when reading is unavailable. */
    private fun styleToggle() {
        val accent = getColor(R.color.accent)
        val reading = nav.view != PageView.ORIGINAL
        val unavailable = nav.view == PageView.ORIGINAL && nav.mode == Mode.READER
        val circle = GradientDrawable().apply { shape = GradientDrawable.OVAL }
        val stroke = (1.5f * resources.displayMetrics.density).toInt()
        val icon: Int
        when {
            reading -> { circle.setColor(accent); icon = getColor(R.color.onAccent) }
            unavailable -> { circle.setColor(Color.TRANSPARENT); circle.setStroke(stroke, getColor(R.color.border)); icon = getColor(R.color.textMuted) }
            else -> { circle.setColor(Color.TRANSPARENT); circle.setStroke(stroke, accent); icon = accent }
        }
        toggle.background = circle
        toggle.imageTintList = ColorStateList.valueOf(icon)
        toggle.imageAlpha = if (nav.view == PageView.LOADING) 153 else 255
        toggle.isEnabled = nav.url != null
        toggle.alpha = if (nav.url != null) 1f else 0.4f
        toggle.isSelected = reading
        toggle.isActivated = reading
        toggle.contentDescription = when {
            nav.url == null -> "Modalità lettura"
            nav.view == PageView.READER -> "Modalità lettura attiva. Tocca per la pagina originale"
            nav.view == PageView.LOADING -> "Preparazione della lettura…"
            unavailable -> "Lettura non disponibile per questa pagina"
            else -> "Pagina originale. Tocca per la modalità lettura"
        }
    }

    /** Address without scheme: host in semibold, the rest muted; a lock only for https. */
    private fun showAddress() {
        val url = nav.url
        val uri = url?.let { Uri.parse(it) }
        val lock = if (uri?.scheme == "https") getDrawable(R.drawable.ic_lock) else null
        urlBar.setCompoundDrawablesRelativeWithIntrinsicBounds(lock, null, null, null)
        val host = uri?.host
        if (url == null || host == null) {
            urlBar.setText(url ?: "")
            return
        }
        val rest = url.substringAfter(host).let { if (it == "/") "" else it }
        val text = SpannableString(host + rest)
        text.setSpan(TypefaceSpan(Typeface.create(Typeface.DEFAULT, 600, false)), 0, host.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        text.setSpan(ForegroundColorSpan(getColor(R.color.textMuted)), host.length, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        urlBar.setText(text)
    }

    private fun syncReader() {
        if (!readerReady || nav.url == null) return
        val script = when (nav.view) {
            PageView.READER -> article?.let { "lettura.show($it)" }
            PageView.LOADING -> "lettura.loading()"
            PageView.ORIGINAL -> null
        }
        script?.let { reader?.evaluateJavascript(it, null) }
    }

    /** Extracts from the page already loaded in the site view; it never reloads it. */
    private fun maybeExtract() {
        if (nav.view != PageView.LOADING || !pageLoaded || extractingRevision == nav.revision) return
        val revision = nav.revision
        extractingRevision = revision
        site.evaluateJavascript(extractScript) { json ->
            val found = json != null && json.startsWith("{")
            if (nav.finishExtraction(revision, found)) {
                if (found) article = json
                update()
            }
        }
    }

    private inner class SiteClient : WebViewClient() {
        // Keep non-web schemes (intent:, javascript:, file:...) out of the site view.
        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) =
            webUrl(request.url.toString()) == null

        // Links, redirects and back/forward inside the site are internal navigation.
        override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
            pageLoaded = false
            awaitingStart = false
            if (url != nav.url) {
                nav.navigate(url, Origin.INTERNAL)
                update()
            }
        }

        override fun onPageFinished(view: WebView, url: String) {
            if (awaitingStart) return // the previous page finished after a new load was requested
            pageLoaded = true
            maybeExtract()
        }
    }
}
