package com.yushala.app

import com.yushala.app.audio.SamplePackManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SamplePackManagerTest {
    @Test
    fun parsesPackCatalogAndTracksInstalledState() {
        val json = """
            {
              "packs": [
                {
                  "id": "core-1",
                  "name": "Core Pack",
                  "instrument": "tabla",
                  "bundled": true,
                  "format": "wav",
                  "sizeBytes": 1200,
                  "contributor": "Oormi",
                  "license": "MIT"
                },
                {
                  "id": "miraj-tanpura-v1",
                  "name": "Miraj Tanpura",
                  "instrument": "tanpura",
                  "bundled": false,
                  "format": "ogg",
                  "sizeBytes": 4200000,
                  "contributor": "Artist",
                  "creditUrl": "https://example.com",
                  "license": "CC-BY-4.0",
                  "downloadUrl": "https://example.com/miraj.zip"
                }
              ]
            }
        """.trimIndent()
        val packs = SamplePackManager.parsePacksJson(json, setOf("miraj-tanpura-v1"))
        assertEquals(2, packs.size)
        assertTrue(packs[0].isInstalled)
        assertTrue(packs[1].isInstalled)

        val fresh = SamplePackManager.parsePacksJson(json, emptySet())
        assertTrue(fresh[0].isInstalled)
        assertFalse(fresh[1].isInstalled)
    }

    @Test
    fun computesExpectedSha256() {
        val tmp = File.createTempFile("yushala_sha", ".bin")
        try {
            tmp.writeBytes("yushala".toByteArray(Charsets.UTF_8))
            val hex = SamplePackManager.sha256Hex(tmp)
            assertEquals(64, hex.length)
            assertEquals(hex, SamplePackManager.sha256Hex(tmp))
        } finally {
            tmp.delete()
        }
    }
}
