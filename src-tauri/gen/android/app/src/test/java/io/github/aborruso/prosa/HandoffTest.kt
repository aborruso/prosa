package io.github.aborruso.prosa

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HandoffTest {
    private var time = 0L
    private val handoff = Handoff { time }

    @Test
    fun aLinkOfTheSameSiteComingBackSoonIsABounce() {
        handoff.sent("https://claude.ai/artifact/abc")
        time += 2_000
        assertTrue(handoff.isBounce("https://claude.ai/artifact/abc"))
        assertTrue(handoff.isBounce("https://www.claude.ai/artifact/abc?from=app"))
    }

    @Test
    fun anotherSiteOrALaterLinkIsNot() {
        assertFalse(handoff.isBounce("https://claude.ai/artifact/abc"))
        handoff.sent("https://claude.ai/artifact/abc")
        assertFalse(handoff.isBounce("https://example.test/page"))
        time += 10_000
        assertFalse(handoff.isBounce("https://claude.ai/artifact/abc"))
    }
}
