package com.sano.fasting.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdaterTest {

    @Test
    fun cleanVersionStripsPrefixesSuffixesAndWhitespace() {
        assertEquals("1.0.2", AppUpdater.cleanVersion("v1.0.2"))
        assertEquals("1.0.2", AppUpdater.cleanVersion("V1.0.2"))
        assertEquals("1.2.3", AppUpdater.cleanVersion("  v1.2.3-debug  "))
        assertEquals("2.0.10", AppUpdater.cleanVersion("V2.0.10-rc1"))
        assertEquals("1.4.5", AppUpdater.cleanVersion("Kairo v1.4.5"))
        assertEquals("1.0.22", AppUpdater.cleanVersion("1.0.22"))
        assertEquals("", AppUpdater.cleanVersion("   "))
    }

    @Test
    fun isNewerVersionHandlesMultiDigitSegmentsAndSuffixes() {
        assertTrue(AppUpdater.isNewerVersion("1.0.9", "1.0.22"))
        assertTrue(AppUpdater.isNewerVersion("1.9.0", "1.10.0"))
        assertTrue(AppUpdater.isNewerVersion("1.0.2-debug", "v1.0.3"))
        assertTrue(AppUpdater.isNewerVersion("1.0", "1.0.1"))

        assertFalse(AppUpdater.isNewerVersion("1.0.2-debug", "v1.0.2"))
        assertFalse(AppUpdater.isNewerVersion("1.0.2", "1.0.2"))
        assertFalse(AppUpdater.isNewerVersion("1.0.0", "1.0"))
        assertFalse(AppUpdater.isNewerVersion("1.2.0", "1.1.9"))
        assertFalse(AppUpdater.isNewerVersion("1.0.22", "1.0.9"))
    }

    @Test
    fun isNewerVersionUsesVersionCodeWhenNamesMatchOrRemoteVersionMissing() {
        assertTrue(AppUpdater.isNewerVersion("1.0.2", "1.0.2", currentCode = 10, remoteCode = 11))
        assertTrue(AppUpdater.isNewerVersion("1.0.2", null, currentCode = 10, remoteCode = 11))
        assertTrue(AppUpdater.isNewerVersion("1.0.2", "   ", currentCode = 10, remoteCode = 11))

        assertFalse(AppUpdater.isNewerVersion("1.0.2", "1.0.2", currentCode = 10, remoteCode = 10))
        assertFalse(AppUpdater.isNewerVersion("1.0.2", "1.0.2", currentCode = 10, remoteCode = 9))
        assertFalse(AppUpdater.isNewerVersion("1.0.2", null, currentCode = 10, remoteCode = null))
        assertFalse(AppUpdater.isNewerVersion("1.0.2", "1.0.2", currentCode = 0, remoteCode = 5))

        // Semantic version bump takes precedence even if remoteCode is lower
        assertTrue(AppUpdater.isNewerVersion("1.0.2", "1.0.3", currentCode = 20, remoteCode = 10))
    }

    @Test
    fun normalizeFeedUrlHandlesGitHubAndCustomUrls() {
        assertEquals(AppUpdater.DEFAULT_SOURCE_URL, AppUpdater.normalizeFeedUrl(""))
        assertEquals(AppUpdater.DEFAULT_SOURCE_URL, AppUpdater.normalizeFeedUrl("   "))

        assertEquals(
            "https://api.github.com/repos/merchanthasan2/SANO/releases/latest",
            AppUpdater.normalizeFeedUrl("https://github.com/merchanthasan2/SANO"),
        )
        assertEquals(
            "https://api.github.com/repos/merchanthasan2/SANO/releases/latest",
            AppUpdater.normalizeFeedUrl("https://github.com/merchanthasan2/SANO.git"),
        )
        assertEquals(
            "https://api.github.com/repos/merchanthasan2/SANO/releases/latest",
            AppUpdater.normalizeFeedUrl("https://github.com/merchanthasan2/SANO/releases"),
        )
        assertEquals(
            "https://api.github.com/repos/merchanthasan2/SANO/releases/latest",
            AppUpdater.normalizeFeedUrl("https://github.com/merchanthasan2/SANO/releases/latest"),
        )
        assertEquals(
            "https://api.github.com/repos/merchanthasan2/SANO/releases/tags/v1.0.2",
            AppUpdater.normalizeFeedUrl("https://github.com/merchanthasan2/SANO/releases/tag/v1.0.2"),
        )

        val rawApi = "https://api.github.com/repos/merchanthasan2/SANO/releases/latest"
        assertEquals(rawApi, AppUpdater.normalizeFeedUrl("  $rawApi  "))

        val customJson = "https://example.com/kairo/update.json"
        assertEquals(customJson, AppUpdater.normalizeFeedUrl(customJson))

        val customWeb = "https://example.com/kairo/download.html"
        assertEquals(customWeb, AppUpdater.normalizeFeedUrl(customWeb))
    }

    @Test
    fun fallbackPageUrlConvertsApiUrlsAndPreservesCustomPages() {
        assertEquals(AppUpdater.DEFAULT_GITHUB_REPO_URL, AppUpdater.fallbackPageUrl(""))
        assertEquals(AppUpdater.DEFAULT_GITHUB_REPO_URL, AppUpdater.fallbackPageUrl("   "))

        assertEquals(
            "https://github.com/merchanthasan2/SANO/releases/latest",
            AppUpdater.fallbackPageUrl("https://api.github.com/repos/merchanthasan2/SANO/releases/latest"),
        )
        assertEquals(
            "https://github.com/acme/kairo/releases/latest",
            AppUpdater.fallbackPageUrl("https://api.github.com/repos/acme/kairo/releases/tags/v1.0.2"),
        )
        assertEquals(
            "https://example.com/kairo/releases.html",
            AppUpdater.fallbackPageUrl("  https://example.com/kairo/releases.html  "),
        )
    }

    @Test
    fun parseReleasePayloadParsesGitHubReleaseAndFiltersDebugAndTestApks() {
        val payload = """
            {
              "tag_name": "v1.0.5",
              "name": "Kairo 1.0.5",
              "body": "  - Improved fasting chart\n  - Bug fixes  ",
              "html_url": "https://github.com/merchanthasan2/SANO/releases/tag/v1.0.5",
              "published_at": "2026-12-01T10:00:00Z",
              "assets": [
                {
                  "name": "kairo-1.0.5-debug.apk",
                  "browser_download_url": "https://github.com/merchanthasan2/SANO/releases/download/v1.0.5/kairo-1.0.5-debug.apk",
                  "size": 11111111
                },
                {
                  "name": "kairo-1.0.5-androidTest.apk",
                  "browser_download_url": "https://github.com/merchanthasan2/SANO/releases/download/v1.0.5/kairo-1.0.5-androidTest.apk",
                  "size": 2222222
                },
                {
                  "name": "checksums.txt",
                  "browser_download_url": "https://github.com/merchanthasan2/SANO/releases/download/v1.0.5/checksums.txt",
                  "size": 128
                },
                {
                  "name": "kairo-1.0.5-release.apk",
                  "browser_download_url": "https://github.com/merchanthasan2/SANO/releases/download/v1.0.5/kairo-1.0.5-release.apk",
                  "size": 18452992
                }
              ]
            }
        """.trimIndent()

        val info = AppUpdater.parseReleasePayload(
            payload,
            "https://api.github.com/repos/merchanthasan2/SANO/releases/latest",
        )
        assertNotNull(info)
        info!!
        assertEquals("1.0.5", info.version)
        assertEquals("Kairo 1.0.5", info.title)
        assertEquals("- Improved fasting chart\n  - Bug fixes", info.notes)
        assertEquals("https://github.com/merchanthasan2/SANO/releases/tag/v1.0.5", info.pageUrl)
        assertEquals("2026-12-01T10:00:00Z", info.publishedAt)
        assertEquals(
            "https://github.com/merchanthasan2/SANO/releases/download/v1.0.5/kairo-1.0.5-release.apk",
            info.apkUrl,
        )
        assertEquals(18452992L, info.sizeBytes)
    }

    @Test
    fun parseReleasePayloadSupportsCustomJsonObjectAndArrayForms() {
        val objectManifest = """
            {
              "latestVersion": "v2.1.0",
              "versionCode": 42,
              "apkUrl": "builds/kairo-2.1.0.apk",
              "changelog": "Added hydration streak alerts",
              "sizeBytes": 12345678,
              "publishedAt": "2026-12-10"
            }
        """.trimIndent()

        val objInfo = AppUpdater.parseReleasePayload(
            objectManifest,
            "https://cdn.example.com/kairo/manifest.json",
        )
        assertNotNull(objInfo)
        objInfo!!
        assertEquals("2.1.0", objInfo.version)
        assertEquals(42, objInfo.versionCode)
        assertEquals("https://cdn.example.com/kairo/builds/kairo-2.1.0.apk", objInfo.apkUrl)
        assertEquals("https://cdn.example.com/kairo/manifest.json", objInfo.pageUrl)
        assertEquals("VitaSync 2.1.0", objInfo.title)
        assertEquals("Added hydration streak alerts", objInfo.notes)
        assertEquals(12345678L, objInfo.sizeBytes)
        assertEquals("2026-12-10", objInfo.publishedAt)

        val arrayManifest = """
            [
              {
                "versionName": "1.9.0",
                "build": 39,
                "downloadUrl": "https://cdn.example.com/kairo-1.9.0.apk",
                "pageUrl": "https://cdn.example.com/kairo/releases",
                "notes": "Latest release"
              },
              {
                "versionName": "1.8.0",
                "build": 35,
                "downloadUrl": "https://cdn.example.com/kairo-1.8.0.apk"
              }
            ]
        """.trimIndent()

        val arrInfo = AppUpdater.parseReleasePayload(
            arrayManifest,
            "https://cdn.example.com/kairo/releases.json",
        )
        assertNotNull(arrInfo)
        arrInfo!!
        assertEquals("1.9.0", arrInfo.version)
        assertEquals(39, arrInfo.versionCode)
        assertEquals("https://cdn.example.com/kairo-1.9.0.apk", arrInfo.apkUrl)
        assertEquals("https://cdn.example.com/kairo/releases", arrInfo.pageUrl)
        assertEquals("Latest release", arrInfo.notes)
    }

    @Test
    fun parseReleasePayloadParsesHtmlMetaTagsAndResolvesRelativeAndAbsoluteApkUrls() {
        val htmlRelative = """
            <!doctype html>
            <html>
              <head>
                <meta name="kairo-version" content="v1.3.0">
              </head>
              <body>
                <a href="downloads/kairo-1.3.0-release.apk">Download APK</a>
              </body>
            </html>
        """.trimIndent()

        val relInfo = AppUpdater.parseReleasePayload(
            htmlRelative,
            "https://example.com/kairo/index.html",
        )
        assertNotNull(relInfo)
        relInfo!!
        assertEquals("1.3.0", relInfo.version)
        assertEquals("https://example.com/kairo/downloads/kairo-1.3.0-release.apk", relInfo.apkUrl)
        assertEquals("https://example.com/kairo/index.html", relInfo.pageUrl)
        assertEquals("VitaSync 1.3.0", relInfo.title)

        val htmlAbsoluteAndAppVersion = """
            <html>
              <head><meta name='app-version' content='1.4.2'></head>
              <body><a href='https://downloads.example.com/kairo.apk?source=web'>Get Kairo</a></body>
            </html>
        """.trimIndent()

        val absInfo = AppUpdater.parseReleasePayload(
            htmlAbsoluteAndAppVersion,
            "https://example.com/kairo/",
        )
        assertNotNull(absInfo)
        absInfo!!
        assertEquals("1.4.2", absInfo.version)
        assertEquals("https://downloads.example.com/kairo.apk?source=web", absInfo.apkUrl)

        val htmlVersionFromApkHref = """
            <html><body><a href="/files/kairo-1.5.8.apk">Download</a></body></html>
        """.trimIndent()

        val hrefVerInfo = AppUpdater.parseReleasePayload(
            htmlVersionFromApkHref,
            "https://example.com/app/download.html",
        )
        assertNotNull(hrefVerInfo)
        hrefVerInfo!!
        assertEquals("1.5.8", hrefVerInfo.version)
        assertEquals("https://example.com/files/kairo-1.5.8.apk", hrefVerInfo.apkUrl)
    }

    @Test
    fun parseReleasePayloadReturnsNullForEmptyInvalidOrVersionlessPayloads() {
        val source = "https://example.com/update"
        assertNull(AppUpdater.parseReleasePayload("", source))
        assertNull(AppUpdater.parseReleasePayload("   \n\t ", source))
        assertNull(AppUpdater.parseReleasePayload("{not valid json", source))
        assertNull(AppUpdater.parseReleasePayload("[not valid json", source))
        assertNull(AppUpdater.parseReleasePayload("[]", source))
        assertNull(AppUpdater.parseReleasePayload("[123, \"str\"]", source))
        assertNull(AppUpdater.parseReleasePayload("""{"notes":"no version here"}""", source))
        assertNull(AppUpdater.parseReleasePayload("<html><body><h1>Kairo</h1><a href=\"kairo.apk\">DL</a></body></html>", source))
        assertNull(AppUpdater.parseReleasePayload("<html><body><p>Plain webpage with no download</p></body></html>", source))
    }
}
