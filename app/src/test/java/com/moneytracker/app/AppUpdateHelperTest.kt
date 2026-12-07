package com.moneytracker.app

import com.moneytracker.app.update.AppUpdateHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateHelperTest {

    @Test
    fun `compareVersions handles multi-digit semantic versions accurately`() {
        assertTrue(AppUpdateHelper.compareVersions("v1.8.0", "1.7.0") > 0)
        assertTrue(AppUpdateHelper.compareVersions("1.10.0", "1.9.9") > 0)
        assertEquals(0, AppUpdateHelper.compareVersions("v1.8.0", "1.8.0"))
        assertTrue(AppUpdateHelper.compareVersions("1.7.0", "1.8.0") < 0)
    }

    @Test
    fun `parseLatestReleaseJson extracts APK asset and skips drafts`() {
        val validJson = """
            {
              "tag_name": "v1.8.0",
              "name": "Money Tracker v1.8.0",
              "draft": false,
              "html_url": "https://github.com/Deekshithkr/Money-Tracker/releases/tag/v1.8.0",
              "body": "Added in-app update and mail transaction reader.",
              "assets": [
                {
                  "name": "checksums.txt",
                  "size": 128,
                  "browser_download_url": "https://example.com/checksums.txt"
                },
                {
                  "name": "app-release.apk",
                  "size": 12500000,
                  "browser_download_url": "https://github.com/Deekshithkr/Money-Tracker/releases/download/v1.8.0/app-release.apk"
                }
              ]
            }
        """.trimIndent()

        val info = AppUpdateHelper.parseLatestReleaseJson(validJson)
        assertNotNull(info)
        assertEquals("v1.8.0", info!!.tagName)
        assertEquals("1.8.0", info.versionName)
        assertEquals(12500000L, info.apkSizeBytes)
        assertTrue(info.apkUrl.endsWith("app-release.apk"))

        val draftJson = validJson.replace("\"draft\": false", "\"draft\": true")
        assertNull(AppUpdateHelper.parseLatestReleaseJson(draftJson))
    }
}
