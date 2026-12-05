package io.github.aborruso.prosa

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import java.util.Locale

/** Image sizes, margins and starting quote size, as in the canvas. A story is centred, for the story apps' controls. */
enum class CardFormat(val key: String, val width: Int, val height: Int, val marginX: Int, val marginY: Int, val quoteSize: Int, val centred: Boolean) {
    SQUARE("square", 1080, 1080, 96, 96, 64, false),
    POST("post", 1080, 1350, 104, 104, 68, false),
    STORY("story", 1080, 1920, 120, 260, 76, true),
}

enum class CardTheme(val key: String, val bg: Int, val text: Int, val mark: Int, val muted: Int) {
    DARK("dark", 0xFF141417.toInt(), 0xFFE7E4DD.toInt(), 0xFF8FD0C5.toInt(), 0xFFA29E95.toInt()),
    LIGHT("light", 0xFFFAF8F4.toInt(), 0xFF22201C.toInt(), 0xFF1E6A61.toInt(), 0xFF6B665D.toInt()),
    ACCENT("accent", 0xFF1E6A61.toInt(), 0xFFFFFFFF.toInt(), 0xFF8FD0C5.toInt(), 0xFFCFE9E4.toInt()),
}

/** Where the quote comes from; only for a selection found in the article being read. */
data class CardSource(val title: String, val url: String)

private const val MIN_QUOTE = 40
private const val QUOTE_STEP = 4

/** The card's typefaces, loaded once. Glyphs they lack (Arabic) come from the system fonts. */
class CardFonts(assets: AssetManager) {
    val quote: Typeface = Typeface.Builder(assets, "fonts/Literata-Italic.ttf").setFontVariationSettings("'wght' 400, 'opsz' 72").build()
    val mark: Typeface = Typeface.Builder(assets, "fonts/Literata.ttf").setFontVariationSettings("'wght' 400, 'opsz' 72").build()
    val title: Typeface = Typeface.Builder(assets, "fonts/AtkinsonHyperlegibleNext.ttf").setFontVariationSettings("'wght' 600").build()
    val domain: Typeface = Typeface.Builder(assets, "fonts/AtkinsonHyperlegibleNext.ttf").setFontVariationSettings("'wght' 400").build()
}

/**
 * Draws the card: the quote mark, the quote in italics, then (with a source) a short bar, the article title
 * and its site. The quote shrinks 4px at a time, down to 40px, until everything fits within the margins;
 * if it still does not fit, the image grows taller rather than cut the words.
 */
fun drawCard(fonts: CardFonts, quote: String, source: CardSource?, format: CardFormat, theme: CardTheme, lang: String): Bitmap {
    val width = format.width
    val inner = width - 2 * format.marginX
    val locale = Locale.forLanguageTag(lang.ifBlank { "it" })

    fun paint(typeface: Typeface, size: Float, color: Int) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        this.typeface = typeface
        textSize = size
        this.color = color
        textLocale = locale
    }

    // [lineHeight] as in CSS, a multiple of the text size; Android multiplies the font's own line height instead.
    fun layout(text: String, paint: TextPaint, maxLines: Int, lineHeight: Float): StaticLayout =
        StaticLayout.Builder.obtain(text, 0, text.length, paint, inner)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setBreakStrategy(Layout.BREAK_STRATEGY_HIGH_QUALITY)
            .setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NORMAL)
            .setLineSpacing(0f, lineHeight * paint.textSize / (paint.fontMetrics.descent - paint.fontMetrics.ascent))
            .setIncludePad(false)
            .setMaxLines(maxLines)
            .setEllipsize(TextUtils.TruncateAt.END)
            .build()

    val title = source?.title?.takeIf { it.isNotBlank() }?.let { layout(it, paint(fonts.title, 34f, theme.text), 2, 1.2f) }
    val domain = source?.let { layout(siteOf(it.url) ?: it.url, paint(fonts.domain, 30f, theme.muted), 1, 1f) }
    val sourceHeight = if (domain == null) 0 else 4 + 16 + (title?.let { it.height + 8 } ?: 0) + domain.height
    val sourceGap = if (domain == null) 0 else 72

    // The largest quote size, from the format's own down to 40px, at which the whole block fits.
    var size = format.quoteSize
    lateinit var markPaint: TextPaint
    lateinit var quoteLayout: StaticLayout
    val mark = Rect()
    var total: Int
    while (true) {
        markPaint = paint(fonts.mark, size * 2.6f, theme.mark)
        markPaint.getTextBounds("“", 0, 1, mark)
        quoteLayout = layout(quote, paint(fonts.quote, size.toFloat(), theme.text), Int.MAX_VALUE, 1.32f)
        total = mark.height() + 12 + quoteLayout.height + sourceGap + sourceHeight
        if (total <= format.height - 2 * format.marginY || size <= MIN_QUOTE) break
        size = maxOf(MIN_QUOTE, size - QUOTE_STEP)
    }

    val height = maxOf(format.height, total + 2 * format.marginY)
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(theme.bg)
    val top = if (format.centred) maxOf(format.marginY, (height - total) / 2) else format.marginY
    val x = format.marginX.toFloat()
    canvas.drawText("“", x - mark.left, (top - mark.top).toFloat(), markPaint)
    val quoteTop = top + mark.height() + 12
    canvas.save()
    canvas.translate(x, quoteTop.toFloat())
    quoteLayout.draw(canvas)
    canvas.restore()

    if (domain != null) {
        // The source sits at the bottom margin, or right under the quote in a story (or when the quote is long).
        val underQuote = quoteTop + quoteLayout.height + sourceGap
        var y = if (format.centred) underQuote else maxOf(underQuote, height - format.marginY - sourceHeight)
        canvas.drawRect(x, y.toFloat(), x + 64, (y + 4).toFloat(), Paint().apply { color = theme.mark })
        y += 4 + 16
        if (title != null) {
            canvas.save(); canvas.translate(x, y.toFloat()); title.draw(canvas); canvas.restore()
            y += title.height + 8
        }
        canvas.save(); canvas.translate(x, y.toFloat()); domain.draw(canvas); canvas.restore()
    }
    return bitmap
}
