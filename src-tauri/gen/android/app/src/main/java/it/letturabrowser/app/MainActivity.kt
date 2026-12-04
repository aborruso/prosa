package it.letturabrowser.app

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Intent
import android.content.res.ColorStateList
import android.content.res.Configuration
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
import android.view.accessibility.AccessibilityEvent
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
import androidx.core.animation.doOnEnd
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature

private const val EXTRACTION_TIMEOUT_MS = 10_000L
private const val WALL_CHECKS = 10 // one a second after the article is shown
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
    private lateinit var toTop: ImageButton
    private lateinit var progress: View
    private val extractBundle by lazy { assets.open("extract.js").bufferedReader().use { it.readText() } }
    private val extractScript by lazy { "(function(){$extractBundle\nreturn LetturaExtract.extract();})()" }
    private val wallScript by lazy { "(function(){$extractBundle\nreturn LetturaExtract.wall();})()" }

    private var reader: WebView? = null
    private var readerReady = false
    private var article: String? = null // JSON of the article extracted for the current revision
    private var pageLoaded = false
    private var awaitingStart = false // a load was requested but its page has not started yet
    private var extractingRevision = -1
    private val readerScroll = HashMap<String, Int>() // reader position (CSS px) of the pages left while reading
    private var goingBack = false // the next page start comes from the Back key
    private var articleScroll = 0 // where the reader view opens the current article
    private var newHistory = false // a link from another app: Back goes through its pages only, then to that app
    private var shownView: PageView? = null // last reader/original view announced to accessibility services
    private var scrollKey = "" // revision and view the back-to-top state belongs to
    private var scrollRun = 0 // px scrolled in the current direction: + down, - up
    private var toTopShown = false
    private var scrollingToTop = false // our own scroll to the top must not bring the button back

    override val handleBackNavigation = false

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        site = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            webViewClient = SiteClient()
            setOnScrollChangeListener { v, _, y, _, oldY -> onScroll(v, y, oldY) }
        }
        allowZoom(site)
        urlBar = EditText(this).apply {
            hint = getString(R.string.address_hint)
            isSingleLine = true
            imeOptions = EditorInfo.IME_ACTION_GO
            inputType = android.text.InputType.TYPE_TEXT_VARIATION_URI
            textSize = 16f
            setTextColor(getColor(R.color.text))
            setHintTextColor(getColor(R.color.textMuted))
            background = addressBackground(false)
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
                background = addressBackground(hasFocus)
                if (hasFocus) {
                    // On search results the searched text comes back, ready to be corrected.
                    setCompoundDrawablesRelativeWithIntrinsicBounds(getDrawable(R.drawable.ic_search), null, null, null)
                    setText(searchQuery(nav.url) ?: nav.url ?: "")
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
            contentDescription = getString(R.string.more_options)
            setOnClickListener { showMenu(it) }
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (site.canGoBack()) {
                    goingBack = true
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
        allowZoom(webView)
        webView.setOnScrollChangeListener { v, _, y, _, oldY -> onScroll(v, y, oldY) }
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

    /** Pinch zoom everywhere, without the on-screen zoom buttons. */
    private fun allowZoom(view: WebView) {
        view.settings.builtInZoomControls = true
        view.settings.displayZoomControls = false
    }

    // The manifest keeps the activity alive on a font size change (recreating it would lose the page): apply it here.
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val zoom = (newConfig.fontScale * 100).toInt()
        site.settings.textZoom = zoom
        reader?.settings?.textZoom = zoom
        urlBar.textSize = 16f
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
        toTop = ImageButton(this).apply {
            setImageResource(R.drawable.ic_arrow_up)
            imageTintList = ColorStateList.valueOf(getColor(R.color.text))
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(getColor(R.color.pill))
                setStroke(dp(1).toInt(), getColor(R.color.border))
            }
            elevation = dp(4)
            contentDescription = getString(R.string.back_to_top)
            visibility = View.GONE
            setOnClickListener { scrollToTop() }
        }
        // Reading progress: a 2dp line on the top edge of the bar, scaled from the left.
        progress = View(this).apply {
            setBackgroundColor(getColor(R.color.accent))
            pivotX = 0f
            scaleX = 0f
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        val views = FrameLayout(this).apply {
            addView(view, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
            addView(site, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
            addView(toTop, FrameLayout.LayoutParams(control, control, Gravity.BOTTOM or Gravity.END).apply { setMargins(0, 0, dp(16).toInt(), dp(16).toInt()) })
            addView(progress, FrameLayout.LayoutParams(MATCH_PARENT, dp(2).toInt(), Gravity.BOTTOM))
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
        // Opened from the icon, without a link: ready to type an address.
        if (nav.url == null) urlBar.requestFocus()
        update()
    }

    /** Pill behind the address; a 2dp accent ring while typing. */
    private fun addressBackground(focused: Boolean) = GradientDrawable().apply {
        cornerRadius = dp(24)
        setColor(getColor(R.color.pill))
        if (focused) setStroke(dp(2).toInt(), getColor(R.color.accent))
    }

    private fun showMenu(anchor: View) {
        val url = nav.url ?: ""
        PopupMenu(this, anchor).apply {
            menu.add(R.string.share).setEnabled(nav.url != null).setOnMenuItemClickListener {
                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, url)
                startActivity(Intent.createChooser(send, null))
                true
            }
            menu.add(R.string.copy_link).setEnabled(nav.url != null).setOnMenuItemClickListener {
                (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("link", url))
                true
            }
            menu.add(R.string.open_elsewhere).setEnabled(nav.url != null).setOnMenuItemClickListener {
                // Leave this app out of the list, or the link would come straight back here.
                val view = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                val chooser = Intent.createChooser(view, null)
                    .putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, arrayOf(ComponentName(this@MainActivity, MainActivity::class.java)))
                startActivity(chooser)
                true
            }
            menu.add(R.string.about).setOnMenuItemClickListener {
                startActivity(Intent(this@MainActivity, InfoActivity::class.java))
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
        val url = webUrl(typedAddress(text) ?: searchUrl(text) ?: return) ?: return
        urlBar.clearFocus()
        (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(urlBar.windowToken, 0)
        open(url, Origin.INTERNAL)
    }

    private fun open(url: String, origin: Origin) {
        if (origin == Origin.EXTERNAL) {
            newHistory = true
            readerScroll.clear()
        }
        urlBar.clearFocus() // the focus given on an empty start must not stay once a page opens
        leavePage(url)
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
        announceView()
        resetScrollState()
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
            nav.url == null -> getString(R.string.reader_mode)
            nav.view == PageView.READER -> getString(R.string.reader_active)
            nav.view == PageView.LOADING -> getString(R.string.reader_preparing)
            unavailable -> getString(R.string.reader_unavailable)
            else -> getString(R.string.original_page)
        }
    }

    /** Tells TalkBack when the page switches between reading and original (also when the app switches by itself). */
    private fun announceView() {
        val view = nav.view
        if (view == PageView.LOADING || view == shownView) return
        val first = shownView == null
        shownView = view
        if (first) return
        val text = when {
            view == PageView.READER -> getString(R.string.announce_reader)
            nav.mode == Mode.READER -> getString(R.string.announce_unavailable)
            else -> getString(R.string.announce_original)
        }
        toggle.announceForAccessibility(text)
    }

    private fun visibleView(): WebView? = if (site.visibility == View.VISIBLE) site else reader

    /** A new page, a mode switch or loading: the button goes away and counting starts again. */
    private fun resetScrollState() {
        if (!::toTop.isInitialized) return
        val key = "${nav.revision}/${nav.view}"
        if (key == scrollKey) return
        scrollKey = key
        scrollRun = 0
        showToTop(false)
        progress.scaleX = 0f
    }

    /** Back-to-top shows after 1.5 screens when scrolling up by 24dp, hides when scrolling down by 24dp. */
    private fun onScroll(view: View, y: Int, oldY: Int) {
        if (view != visibleView() || !::toTop.isInitialized || nav.view == PageView.LOADING || scrollingToTop) return
        val delta = y - oldY
        if (delta != 0 && (delta > 0) != (scrollRun > 0)) scrollRun = 0
        scrollRun += delta
        val height = view.height
        when {
            y < height / 2 -> showToTop(false)
            scrollRun >= dp(24) -> showToTop(false)
            scrollRun <= -dp(24) && y > height * 3 / 2 -> showToTop(true)
        }
        // Only in reading: on original pages the user can zoom, and contentHeight no longer matches.
        if (view == reader) {
            val web = view as WebView
            val range = web.contentHeight * resources.displayMetrics.density - height
            progress.scaleX = (y / maxOf(1f, range)).coerceIn(0f, 1f)
        }
    }

    private fun showToTop(show: Boolean) {
        if (show == toTopShown) return
        toTopShown = show
        toTop.animate().cancel()
        if (!ValueAnimator.areAnimatorsEnabled()) {
            toTop.alpha = 1f
            toTop.translationY = 0f
            toTop.visibility = if (show) View.VISIBLE else View.GONE
            return
        }
        if (show) {
            toTop.visibility = View.VISIBLE
            toTop.alpha = 0f
            toTop.translationY = dp(8)
            toTop.animate().alpha(1f).translationY(0f).setDuration(150).start()
        } else {
            toTop.animate().alpha(0f).translationY(dp(8)).setDuration(150).withEndAction { toTop.visibility = View.GONE }.start()
        }
    }

    private fun scrollToTop() {
        val view = visibleView() ?: return
        if (ValueAnimator.areAnimatorsEnabled()) {
            scrollingToTop = true
            ObjectAnimator.ofInt(view, "scrollY", 0).setDuration(300).apply {
                doOnEnd { scrollingToTop = false; scrollRun = 0 }
                start()
            }
        } else {
            view.scrollTo(0, 0)
        }
        showToTop(false)
        view.sendAccessibilityEvent(AccessibilityEvent.TYPE_VIEW_FOCUSED)
    }

    /** Address without scheme: host in semibold, the rest muted; a lock only for https. */
    /**
     * DuckDuckGo results for the text, coloured like Prosa through DuckDuckGo's documented URL parameters
     * for the app's current theme. Never k1 (ads) or ko (header): their documentation asks apps to keep them.
     */
    private fun searchUrl(text: String): String? {
        val query = text.trim().ifEmpty { return null }
        val dark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val look = if (dark) {
            listOf("kae" to "d", "k7" to "141417", "kj" to "141417", "k8" to "E7E4DD", "k9" to "8FD0C5", "kx" to "A29E95", "kaa" to "A29E95")
        } else {
            listOf("kae" to "-1", "k7" to "FAF8F4", "kj" to "FAF8F4", "k8" to "22201C", "k9" to "1E6A61", "kx" to "6B665D", "kaa" to "6B665D")
        }
        val builder = Uri.Builder().scheme("https").authority("duckduckgo.com").path("/").appendQueryParameter("q", query)
        for ((key, value) in look + listOf("kt" to "g", "kaf" to "1", "kac" to "-1")) builder.appendQueryParameter(key, value)
        if (resources.configuration.locales[0].language == "it") builder.appendQueryParameter("kl", "it-it")
        return builder.build().toString()
    }

    private fun showAddress() {
        val url = nav.url
        val query = searchQuery(url)
        if (query != null) {
            urlBar.setCompoundDrawablesRelativeWithIntrinsicBounds(getDrawable(R.drawable.ic_search), null, null, null)
            urlBar.setText(query)
            return
        }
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

    /** Remembers how far the page being left was read; a page reached with Back opens there again. */
    private fun leavePage(next: String) {
        val current = nav.url
        val view = reader
        if (current != null && view != null && nav.view == PageView.READER) {
            readerScroll[current] = (view.scrollY / resources.displayMetrics.density).toInt()
        }
        articleScroll = if (goingBack) readerScroll[next] ?: 0 else 0
        goingBack = false
    }

    private fun syncReader() {
        if (!readerReady || nav.url == null) return
        val script = when (nav.view) {
            PageView.READER -> article?.let { "lettura.show($it, $articleScroll)" }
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
                if (found) watchForWall(revision, WALL_CHECKS)
            }
        }
    }

    /** Checks once a second, for a while, whether a consent wall appeared behind the article being read. */
    private fun watchForWall(revision: Int, checks: Int) {
        handler.postDelayed({
            if (nav.revision != revision || nav.view != PageView.READER) return@postDelayed
            site.evaluateJavascript(wallScript) { result ->
                if (result == "true") {
                    if (nav.consentWall(revision)) update()
                } else if (checks > 1) {
                    watchForWall(revision, checks - 1)
                }
            }
        }, 1_000L)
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
                leavePage(url)
                nav.navigate(url, Origin.INTERNAL)
                update()
            }
            goingBack = false
        }

        // The external page is now the current entry: drop the pages visited before it.
        override fun doUpdateVisitedHistory(view: WebView, url: String, isReload: Boolean) {
            if (newHistory && !awaitingStart) {
                view.clearHistory()
                newHistory = false
            }
        }

        override fun onPageFinished(view: WebView, url: String) {
            if (awaitingStart) return // the previous page finished after a new load was requested
            pageLoaded = true
            maybeExtract()
        }
    }
}
