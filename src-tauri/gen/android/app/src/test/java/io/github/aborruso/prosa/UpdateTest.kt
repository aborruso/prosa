package io.github.aborruso.prosa

import android.app.DownloadManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateTest {
    @Test
    fun versionsAreComparedAsNumbers() {
        assertEquals(true, isNewer("v0.14.0", "0.9.0"))
        assertEquals(true, isNewer("v0.15.1", "0.15.0"))
        assertEquals(true, isNewer("v1.0", "0.15.0"))
        assertEquals(false, isNewer("v0.9.0", "0.14.0"))
        assertEquals(false, isNewer("v0.15.0", "0.15.0"))
        assertEquals(false, isNewer("v0.15", "0.15.0"))
    }

    @Test
    fun aVersionThatIsNotNumbersCannotBeCompared() {
        assertNull(isNewer("v0.16.0-beta", "0.15.0"))
        assertNull(isNewer("nightly", "0.15.0"))
        assertNull(isNewer("v0.16.0", ""))
    }

    @Test
    fun onlyAnApkOfAReleaseOfProsaOverHttps() {
        assertTrue(isReleaseApk("https://github.com/ondata/prosa/releases/download/v0.15.0/Prosa-0.15.0.apk"))
        assertFalse(isReleaseApk("http://github.com/ondata/prosa/releases/download/v0.15.0/Prosa-0.15.0.apk"))
        assertFalse(isReleaseApk("https://github.com.evil.test/ondata/prosa/releases/download/v0.15.0/Prosa-0.15.0.apk"))
        assertFalse(isReleaseApk("https://github.com:8443/ondata/prosa/releases/download/v0.15.0/Prosa-0.15.0.apk"))
        assertFalse(isReleaseApk("https://github.com/someone/prosa/releases/download/v0.15.0/Prosa-0.15.0.apk"))
        assertFalse(isReleaseApk("https://github.com/ondata/prosa/releases/download/v0.15.0/notes.txt"))
        assertFalse(isReleaseApk("https://github.com/ondata/prosa/releases/download/v0.15.0/../../../x/y.apk"))
        assertFalse(isReleaseApk("https://user@github.com/ondata/prosa/releases/download/v0.15.0/Prosa-0.15.0.apk"))
        assertFalse(isReleaseApk("https://github.com/ondata/prosa/releases/download/v0.15.0/Prosa-0.15.0.apk?x=1"))
        assertFalse(isReleaseApk("not a url"))
    }

    @Test
    fun aFailedOrMissingDownloadIsNotComplete() {
        assertEquals(true, downloadResult(DownloadManager.STATUS_SUCCESSFUL))
        assertEquals(false, downloadResult(DownloadManager.STATUS_FAILED))
        assertEquals(false, downloadResult(null))
        assertNull(downloadResult(DownloadManager.STATUS_RUNNING))
        assertNull(downloadResult(DownloadManager.STATUS_PENDING))
        assertNull(downloadResult(DownloadManager.STATUS_PAUSED))
    }

    @Test
    fun anApkIsKnownByItsTypeOrItsName() {
        assertTrue(isApk("application/vnd.android.package-archive", "app.bin"))
        assertTrue(isApk("application/octet-stream", "Prosa-0.15.0.APK"))
        assertFalse(isApk("application/pdf", "report.pdf"))
        assertFalse(isApk("application/octet-stream", "apk-notes.txt"))
    }
}
