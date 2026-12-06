package com.streamchrome.android.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdaterTest {

    @Test
    fun isTrustedUrl_acceptsOnlyHttpsGitHubHostsWithoutCredentials() {
        assertTrue(AppUpdater.isTrustedUrl("https://api.github.com/repos/caiquecato/StreamChromeServer/releases/latest"))
        assertTrue(AppUpdater.isTrustedUrl("https://github.com/caiquecato/StreamChromeServer/releases/download/v1.1.12/app.apk"))
        assertTrue(AppUpdater.isTrustedUrl("https://objects.githubusercontent.com/github-production-release-asset/foo.apk"))
        assertTrue(AppUpdater.isTrustedUrl("https://release-assets.githubusercontent.com/foo.apk"))

        assertFalse(AppUpdater.isTrustedUrl("http://github.com/caiquecato/StreamChromeServer"))
        assertFalse(AppUpdater.isTrustedUrl("https://evil.example.com/app.apk"))
        assertFalse(AppUpdater.isTrustedUrl("https://user:pass@github.com/app.apk"))
        assertFalse(AppUpdater.isTrustedUrl("https://github.com:8443/app.apk"))
    }

    @Test
    fun isNewerVersion_andExtractApkVersion_handleSemanticTuples() {
        assertEquals("1.2.4", AppUpdater.extractApkVersion("StreamChrome-android-v1.2.4-debug.apk", "v1.1.12"))
        assertEquals("1.1.12", AppUpdater.extractApkVersion("other.apk", "v1.1.12"))
        assertTrue(AppUpdater.isNewerVersion("1.2.4", "1.2.3"))
        assertTrue(AppUpdater.isNewerVersion("2.0.0", "1.9.9"))
        assertFalse(AppUpdater.isNewerVersion("1.2.3", "1.2.3"))
        assertFalse(AppUpdater.isNewerVersion("1.2.2", "1.2.3"))
    }

    @Test
    fun parseReleaseJson_detectsNewerApkWithDigest() {
        val digest = "a".repeat(64)
        val json = """
            {
              "tag_name": "v1.1.12",
              "html_url": "https://github.com/caiquecato/StreamChromeServer/releases/tag/v1.1.12",
              "draft": false,
              "prerelease": false,
              "assets": [
                {
                  "name": "StreamChromeServer-1.1.12-app.zip",
                  "browser_download_url": "https://github.com/caiquecato/StreamChromeServer/releases/download/v1.1.12/StreamChromeServer-1.1.12-app.zip",
                  "digest": "sha256:$digest"
                },
                {
                  "name": "StreamChrome-android-v1.2.4-debug.apk",
                  "browser_download_url": "https://github.com/caiquecato/StreamChromeServer/releases/download/v1.1.12/StreamChrome-android-v1.2.4-debug.apk",
                  "digest": "sha256:$digest"
                }
              ]
            }
        """.trimIndent()
        val info = AppUpdater.parseReleaseJson(json, "1.2.3")
        assertTrue(info.available)
        assertEquals("1.2.4", info.latestVersion)
        assertEquals("StreamChrome-android-v1.2.4-debug.apk", info.assetName)
        assertEquals(digest, info.sha256)
        assertEquals("", info.reason)
    }

    @Test
    fun parseReleaseJson_rejectsDraftOrUntrustedOrUpToDate() {
        val draftJson = """
            {
              "tag_name": "v1.1.12",
              "draft": true,
              "assets": [
                {
                  "name": "StreamChrome-android-v1.2.4-debug.apk",
                  "browser_download_url": "https://github.com/caiquecato/StreamChromeServer/releases/download/v1.1.12/StreamChrome-android-v1.2.4-debug.apk"
                }
              ]
            }
        """.trimIndent()
        assertFalse(AppUpdater.parseReleaseJson(draftJson, "1.2.3").available)

        val untrustedJson = """
            {
              "tag_name": "v1.1.12",
              "draft": false,
              "assets": [
                {
                  "name": "StreamChrome-android-v1.2.4-debug.apk",
                  "browser_download_url": "https://evil.example.com/app.apk"
                }
              ]
            }
        """.trimIndent()
        assertFalse(AppUpdater.parseReleaseJson(untrustedJson, "1.2.3").available)

        val currentJson = """
            {
              "tag_name": "v1.1.12",
              "draft": false,
              "assets": [
                {
                  "name": "StreamChrome-android-v1.2.4-debug.apk",
                  "browser_download_url": "https://github.com/caiquecato/StreamChromeServer/releases/download/v1.1.12/StreamChrome-android-v1.2.4-debug.apk"
                }
              ]
            }
        """.trimIndent()
        assertFalse(AppUpdater.parseReleaseJson(currentJson, "1.2.4").available)
    }
}
