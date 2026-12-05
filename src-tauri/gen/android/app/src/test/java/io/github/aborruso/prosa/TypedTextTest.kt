package io.github.aborruso.prosa

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TypedTextTest {
    @Test
    fun addressesOpenAsTheyAre() {
        assertEquals("https://ilpost.it", typedAddress("ilpost.it"))
        assertEquals("https://it.wikipedia.org/wiki/Roma", typedAddress("  it.wikipedia.org/wiki/Roma "))
        assertEquals("https://example.com", typedAddress("https://example.com"))
        assertEquals("http://example.com/a", typedAddress("http://example.com/a"))
        assertEquals("https://localhost:1420", typedAddress("localhost:1420"))
        assertEquals("https://192.168.1.10", typedAddress("192.168.1.10"))
    }

    @Test
    fun anythingElseIsASearch() {
        for (text in listOf("elezioni 2027", "meteo", "readability mozilla", "3.14", "v1.2", "ilpost.it e repubblica.it", "   ")) {
            assertNull(text, typedAddress(text))
        }
    }

    @Test
    fun duckDuckGoResultsAreRecognisedByHostAndQuery() {
        assertEquals("elezioni 2027", searchQuery("https://duckduckgo.com/?q=elezioni+2027&kae=d"))
        assertEquals("caffè & città", searchQuery("https://duckduckgo.com/?kae=-1&q=caff%C3%A8%20%26%20citt%C3%A0"))
        assertNull(searchQuery("https://duckduckgo.com/about"))
        assertNull(searchQuery("https://www.duckduckgo.com/?q=x"))
        assertNull(searchQuery("https://example.com/?q=x"))
    }
}
