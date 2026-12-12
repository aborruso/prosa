package io.github.aborruso.prosa

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigationTest {
    private fun page(letter: String) = "https://example.test/$letter"

    @Test
    fun aColdOrWarmExternalRequestStartsInReaderMode() {
        val nav = Navigation()
        assertTrue(nav.finishExtraction(nav.navigate(page("a"), Origin.EXTERNAL), true))
        assertEquals(PageView.READER, nav.view)
        nav.switchMode(Mode.ORIGINAL)
        assertEquals(PageView.ORIGINAL, nav.view)
        nav.navigate(page("b"), Origin.EXTERNAL)
        assertEquals(Mode.READER, nav.mode)
        assertEquals(PageView.LOADING, nav.view)
    }

    @Test
    fun internalLinksFollowTheChosenModeAndTogglesKeepTheUrl() {
        val nav = Navigation()
        nav.finishExtraction(nav.navigate(page("a"), Origin.EXTERNAL), true)
        nav.switchMode(Mode.ORIGINAL)
        nav.navigate(page("b"), Origin.INTERNAL)
        assertEquals(PageView.ORIGINAL, nav.view)
        nav.finishExtraction(nav.switchMode(Mode.READER), true)
        assertEquals(page("b"), nav.url)
        assertEquals(PageView.READER, nav.view)
        nav.finishExtraction(nav.navigate(page("c"), Origin.INTERNAL), true)
        assertEquals(PageView.READER, nav.view)
    }

    @Test
    fun aFailedOrTimedOutExtractionFallsBackForThatPageOnly() {
        val nav = Navigation()
        val attempt = nav.navigate(page("a"), Origin.EXTERNAL)
        nav.finishExtraction(attempt, false)
        assertEquals(PageView.ORIGINAL, nav.view)
        assertEquals(Mode.READER, nav.mode)
        assertFalse(nav.finishExtraction(attempt, true))
        nav.finishExtraction(nav.navigate(page("b"), Origin.INTERNAL), true)
        assertEquals(PageView.READER, nav.view)
    }

    @Test
    fun aConsentWallAfterTheArticleShowsTheOriginalForThatPageOnly() {
        val nav = Navigation()
        val a = nav.navigate(page("a"), Origin.EXTERNAL)
        nav.finishExtraction(a, true)
        assertTrue(nav.consentWall(a))
        assertEquals(PageView.ORIGINAL, nav.view)
        assertEquals(Mode.READER, nav.mode)
        assertFalse(nav.consentWall(a))
        val b = nav.navigate(page("b"), Origin.INTERNAL)
        assertFalse(nav.consentWall(a))
        nav.finishExtraction(b, true)
        assertEquals(PageView.READER, nav.view)
        nav.switchMode(Mode.ORIGINAL)
        assertFalse(nav.consentWall(b))
    }

    @Test
    fun extractionResultsAreInvalidatedByANewPageOrMode() {
        val nav = Navigation()
        val a = nav.navigate(page("a"), Origin.EXTERNAL)
        val b = nav.navigate(page("b"), Origin.INTERNAL)
        assertFalse(nav.finishExtraction(a, true))
        nav.switchMode(Mode.ORIGINAL)
        assertFalse(nav.finishExtraction(b, true))
        assertEquals(PageView.ORIGINAL, nav.view)
    }

    @Test
    fun searchResultsShowAsTheOriginalAndAResultOpensInReading() {
        val nav = Navigation()
        nav.navigate("https://duckduckgo.com/?q=readability+mozilla&kae=d", Origin.INTERNAL)
        assertEquals(PageView.ORIGINAL, nav.view)
        assertEquals(Mode.READER, nav.mode)
        nav.navigate("https://github.com/mozilla/readability", Origin.INTERNAL)
        assertEquals(PageView.LOADING, nav.view)
    }

    @Test
    fun aSitePreferredInReadingOpensInReadingEvenFromTheOriginal() {
        val nav = Navigation(preferred = { if (it.startsWith("https://news.test/")) Mode.READER else null })
        nav.navigate(page("a"), Origin.EXTERNAL)
        nav.switchMode(Mode.ORIGINAL)
        nav.navigate("https://news.test/article", Origin.INTERNAL)
        assertEquals(Mode.READER, nav.mode)
        assertEquals(PageView.LOADING, nav.view)
    }

    @Test
    fun anUnmarkedSiteKeepsTheChosenOriginalMode() {
        val nav = Navigation(preferred = { if (it.startsWith("https://news.test/")) Mode.READER else null })
        nav.navigate(page("a"), Origin.EXTERNAL)
        nav.switchMode(Mode.ORIGINAL)
        nav.navigate(page("b"), Origin.INTERNAL)
        assertEquals(Mode.ORIGINAL, nav.mode)
        assertEquals(PageView.ORIGINAL, nav.view)
    }

    @Test
    fun aSitePreferredAsTheOriginalOpensAsTheOriginalEvenFromAnotherApp() {
        val nav = Navigation(preferred = { if (it.startsWith("https://news.test/")) Mode.ORIGINAL else null })
        nav.navigate("https://news.test/article", Origin.EXTERNAL)
        assertEquals(Mode.ORIGINAL, nav.mode)
        assertEquals(PageView.ORIGINAL, nav.view)
    }

    @Test
    fun aTapSwitchesOnePageAndTheNextPageOfTheSiteFollowsThePreferenceAgain() {
        val nav = Navigation(preferred = { if (it.startsWith("https://news.test/")) Mode.ORIGINAL else null })
        nav.navigate("https://news.test/one", Origin.EXTERNAL)
        nav.finishExtraction(nav.switchMode(Mode.READER), true)
        assertEquals(PageView.READER, nav.view)
        nav.navigate("https://news.test/two", Origin.INTERNAL)
        assertEquals(PageView.ORIGINAL, nav.view)
    }

    @Test
    fun aPreferenceDoesNotCarryOverToAnotherSite() {
        val nav = Navigation(preferred = { if (it.startsWith("https://news.test/")) Mode.ORIGINAL else null })
        nav.navigate("https://news.test/article", Origin.EXTERNAL)
        assertEquals(PageView.ORIGINAL, nav.view)
        nav.navigate(page("b"), Origin.INTERNAL)
        assertEquals(Mode.READER, nav.mode)
        assertEquals(PageView.LOADING, nav.view)
    }

    @Test
    fun aPageThatReloadsItselfAfterAFailedExtractionIsTriedAgain() {
        // As on hdblog.it: a "checking your connection" page, then the same URL again with the article.
        val nav = Navigation()
        nav.finishExtraction(nav.navigate(page("a"), Origin.EXTERNAL), false)
        assertEquals(PageView.ORIGINAL, nav.view)
        val again = nav.reloaded()
        assertEquals(PageView.LOADING, nav.view)
        assertTrue(nav.finishExtraction(again, true))
        assertEquals(PageView.READER, nav.view)
        // A reload changes nothing while reading, or on the original page chosen by hand.
        val revision = nav.revision
        nav.reloaded()
        assertEquals(PageView.READER, nav.view)
        nav.switchMode(Mode.ORIGINAL)
        nav.reloaded()
        assertEquals(PageView.ORIGINAL, nav.view)
        assertFalse(nav.revision == revision)
    }

    @Test
    fun reloadFromTheMenuReadsTheArticleAgain() {
        val nav = Navigation()
        nav.finishExtraction(nav.navigate(page("a"), Origin.EXTERNAL), true)
        val again = nav.reload()
        assertEquals(PageView.LOADING, nav.view)
        assertTrue(nav.finishExtraction(again, true))
        assertEquals(PageView.READER, nav.view)
        nav.switchMode(Mode.ORIGINAL)
        nav.reload()
        assertEquals(PageView.ORIGINAL, nav.view)
        assertEquals(page("a"), nav.url)
    }

    @Test
    fun aFinishWhileALoadIsAwaitedCountsOnlyForTheAddressAskedFor() {
        // Same page, another #part: the WebView only scrolls, with no onPageStarted (#284).
        assertTrue(finishCounts(awaitingStart = true, finished = "${page("a")}#part", asked = "${page("a")}#part"))
        // The previous page finishing after a new load was asked for.
        assertFalse(finishCounts(awaitingStart = true, finished = page("a"), asked = page("b")))
        assertTrue(finishCounts(awaitingStart = false, finished = page("a"), asked = page("a")))
    }

    @Test
    fun homeLeavesNoPage() {
        val nav = Navigation()
        val attempt = nav.navigate(page("file.apk"), Origin.EXTERNAL)
        nav.home()
        assertEquals(null, nav.url)
        assertEquals(PageView.ORIGINAL, nav.view)
        assertFalse(nav.finishExtraction(attempt, true))
    }
}
