package com.yushala.app

import com.yushala.app.update.AppUpdater
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdaterTest {
    @Test
    fun comparesSemanticVersionsAccurately() {
        assertTrue(AppUpdater.isNewerVersion("v1.2.1", "1.2.0"))
        assertTrue(AppUpdater.isNewerVersion("v2.0.0", "1.9.9"))
        assertFalse(AppUpdater.isNewerVersion("v1.2.0", "1.2.0"))
        assertFalse(AppUpdater.isNewerVersion("v1.1.9", "1.2.0"))
        assertFalse(AppUpdater.isNewerVersion("1.2", "1.2.0"))
    }

    @Test
    fun prefersReleaseApkAssetOverDebug() {
        val sampleJson = """
            {
              "tag_name": "v1.3.0",
              "body": "Bug fixes",
              "assets": [
                {"name": "Yushala-v1.3.0-debug.apk", "browser_download_url": "https://example.com/debug.apk", "size": 100},
                {"name": "Yushala-v1.3.0-release.apk", "browser_download_url": "https://example.com/release.apk", "size": 200}
              ]
            }
        """.trimIndent()
        val info = AppUpdater.parseReleaseJson(sampleJson, "1.2.0")
        assertNotNull(info)
        assertEquals("1.3.0", info!!.version)
        assertEquals("Yushala-v1.3.0-release.apk", info.apkName)
        assertEquals("https://example.com/release.apk", info.apkUrl)
        assertEquals(200L, info.apkSizeBytes)
        assertNull(AppUpdater.parseReleaseJson(sampleJson, "1.3.0"))
    }
}
