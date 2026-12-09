package io.github.aborruso.prosa

import org.junit.Assert.assertEquals
import org.junit.Test

class ChosenFilesTest {
    private val own = "io.github.aborruso.prosa.fileprovider"
    private val taken = "content://$own/camera/photo-1.jpg"

    @Test
    fun filesFromThePickedAppReachThePage() {
        val picked = listOf("content://com.android.providers.media.documents/document/image%3A12", "CONTENT://com.example.files/a.pdf")
        assertEquals(picked, chosenFiles(picked, own, null))
    }

    @Test
    fun thePhotoJustTakenReachesThePage() {
        assertEquals(listOf(taken), chosenFiles(listOf(taken), own, taken))
    }

    @Test
    fun prosasOwnFilesAndLocalPathsNeverDo() {
        val picked = listOf(
            "content://$own/cartoline/cartolina-1.png",
            "content://$own/camera/photo-0.jpg",
            "content://0@$own/cartoline/cartolina-1.png",
            "content://${own.uppercase()}/cartoline/cartolina-1.png",
            "content://%69o.github.aborruso.prosa.fileprovider/cartoline/cartolina-1.png",
            "content://0%40$own/cartoline/cartolina-1.png",
            "content://%zz/a.pdf",
            "file:///data/data/io.github.aborruso.prosa/databases/history.db",
            "https://example.com/a.pdf",
            "content://",
        )
        assertEquals(emptyList<String>(), chosenFiles(picked, own, taken))
    }
}
