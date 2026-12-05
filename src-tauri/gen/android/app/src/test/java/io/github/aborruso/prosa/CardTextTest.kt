package io.github.aborruso.prosa

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CardTextTest {
    @Test
    fun spacesAndOuterQuotesGoTheWordsStay() {
        assertEquals("Il web, da leggere.", cleanQuote("  “Il web,\n\n  da   leggere.”  "))
        assertEquals("parole", cleanQuote("« parole »"))
        assertEquals("l'altro \"vero\" senso", cleanQuote("'l'altro \"vero\" senso'".drop(1).dropLast(1)))
        assertEquals("", cleanQuote("  \" \"  "))
    }

    @Test
    fun aSelectionFromTheArticleIsRecognisedEvenAcrossLines() {
        val article = "Prima riga del testo.\nSeconda   riga, con spazi."
        assertTrue(quoteInText("“testo. Seconda riga”", article))
        assertFalse(quoteInText("una frase da un'altra app", article))
        assertFalse(quoteInText("  ", article))
    }

    @Test
    fun bothTheOriginalPageAndTheExtractedArticleCount() {
        CurrentArticle.clear()
        CurrentArticle.add("https://a.it/x", "Pagina - Sito", "Disambiguazione. Corpo.", "", extracted = false)
        CurrentArticle.add("https://a.it/x", "Titolo", "Corpo.", "it", extracted = true)
        assertTrue(quoteInText("Disambiguazione", CurrentArticle.text))
        assertEquals("Titolo", CurrentArticle.title)
        assertEquals("it", CurrentArticle.lang)
        // Another page starts afresh.
        CurrentArticle.add("https://a.it/y", "Altra", "Altro testo.", "", extracted = false)
        assertFalse(quoteInText("Disambiguazione", CurrentArticle.text))
        assertEquals("Altra", CurrentArticle.title)
    }
}
