package io.github.aborruso.prosa

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Runs on the phone, on a database in memory: the real history is never touched. */
@RunWith(AndroidJUnit4::class)
class HistoryDbTest {
    private val db = HistoryDb(InstrumentationRegistry.getInstrumentation().targetContext, null)
    private val now = 1_800_000_000_000L
    private val day = 24 * 60 * 60 * 1000L

    @Test
    fun threePagesAreThreeEntriesAndAReloadWithinHalfAnHourIsNot() {
        db.record("https://a.test/1", "Uno", now)
        db.record("https://a.test/2", "Due", now + 1000)
        db.record("https://b.test/3", "Tre", now + 2000)
        db.record("https://a.test/1", "Uno", now + 20 * 60 * 1000)
        assertEquals(listOf("https://a.test/1", "https://b.test/3", "https://a.test/2"), db.search().map { it.url })
        db.record("https://a.test/1", "Uno", now + 20 * 60 * 1000 + SAME_VISIT_MS + 1)
        assertEquals(4, db.search().size)
    }

    @Test
    fun theArticleTitleReplacesThePageTitle() {
        db.record("https://a.test/1", "Uno | Sito con tanti dettagli", now)
        db.retitle("https://a.test/1", "Uno")
        assertEquals("Uno", db.search().single().title)
    }

    @Test
    fun searchFindsAWordOfTheTitleAndTheSite() {
        db.record("https://www.ilpost.it/a", "Le elezioni del 2027", now)
        db.record("https://example.com/b", "Altro", now + 1)
        assertEquals("Le elezioni del 2027", db.search("elezioni").single().title)
        assertEquals("Altro", db.search("example").single().title)
        assertEquals(0, db.search("100%").size)
    }

    @Test
    fun entriesOlderThanNinetyDaysAreDeleted() {
        db.record("https://a.test/old", "Vecchia", now - 91 * day)
        db.record("https://a.test/new", "Recente", now - 89 * day)
        db.prune(now)
        assertEquals(listOf("Recente"), db.search().map { it.title })
    }

    @Test
    fun aDeletedEntryComesBackWithUndoAndClearEmptiesEverything() {
        db.record("https://a.test/1", "Uno", now)
        val visit = db.search().single()
        db.delete(visit.id)
        assertEquals(0, db.search().size)
        db.restore(visit)
        assertEquals(listOf(visit), db.search())
        db.clear()
        assertEquals(0, db.search().size)
    }

    @Test
    fun aSearchIsKeptAsItsTextOnly() {
        val url = historyUrl("https://duckduckgo.com/?q=readability+mozilla&kae=d&k7=141417&ia=web")
        assertEquals("https://duckduckgo.com/?q=readability+mozilla", url)
        assertEquals("readability mozilla", searchQuery(url))
    }
}
