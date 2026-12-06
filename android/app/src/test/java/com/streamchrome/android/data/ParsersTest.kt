package com.streamchrome.android.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ParsersTest {

    @Test
    fun normalizeManifestUrl_convertsStremioSchemeAndValidates() {
        val url = Parsers.normalizeManifestUrl("stremio://aiostreams.elfhosted.com/abc123/manifest.json")
        assertEquals("https://aiostreams.elfhosted.com/abc123/manifest.json", url)
    }

    @Test(expected = IllegalArgumentException::class)
    fun normalizeManifestUrl_rejectsHttp() {
        Parsers.normalizeManifestUrl("http://example.com/manifest.json")
    }

    @Test(expected = IllegalArgumentException::class)
    fun normalizeManifestUrl_rejectsMissingManifestSuffix() {
        Parsers.normalizeManifestUrl("https://example.com/addon")
    }

    @Test
    fun maskManifestUrl_hidesSecretTokenPath() {
        val masked = Parsers.maskManifestUrl("https://aiostreams.example.com/secret-token-xyz/manifest.json")
        assertEquals("https://aiostreams.example.com/••••/manifest.json", masked)
    }

    @Test
    fun parseAddonManifest_extractsNameAndResources() {
        val json = """
            {
              "id": "com.example.aio",
              "name": "AIOStreams",
              "description": "Unified streams",
              "resources": ["catalog", {"name": "stream"}, {"name": "subtitles"}]
            }
        """.trimIndent()
        val cfg = Parsers.parseAddonManifest("https://aio.example.com/tok/manifest.json", json)
        assertEquals("AIOStreams", cfg.name)
        assertEquals("https://aio.example.com/tok", cfg.baseUrl)
        assertEquals(listOf("catalog", "stream", "subtitles"), cfg.resources)
    }

    @Test
    fun parseCinemetaMeta_groupsAndSortsSeasonsAndEpisodes() {
        val json = """
            {
              "meta": {
                "name": "Breaking Bad",
                "releaseInfo": "2008-2013",
                "imdbRating": "9.5",
                "description": null,
                "genres": ["Crime", "Drama"],
                "videos": [
                  {"id": "tt0903747:2:2", "season": 2, "episode": 2, "title": "Grilled"},
                  {"id": "tt0903747:1:2", "season": 1, "episode": 2, "name": "Cat's in the Bag..."},
                  {"id": "tt0903747:1:1", "season": 1, "episode": 1, "name": "Pilot"},
                  {"id": "tt0903747:0:0", "season": 0, "episode": 0, "name": "Ignored"}
                ]
              }
            }
        """.trimIndent()
        val meta = Parsers.parseCinemetaMeta(json, "series", "tt0903747")
        assertEquals("Breaking Bad", meta.title)
        assertEquals("", meta.description)
        assertEquals(2, meta.seasons.size)
        assertEquals(1, meta.seasons[0].season)
        assertEquals(listOf("Pilot", "Cat's in the Bag..."), meta.seasons[0].episodes.map { it.title })
        assertEquals(2, meta.seasons[1].season)
        assertEquals(1, meta.seasons[1].episodes.size)
    }

    @Test
    fun parseAddonStreams_extractsQualitySizeLanguageHeadersAndSorts() {
        val json = """
            {
              "streams": [
                {
                  "name": "TorrentOnly 720p",
                  "description": "English 1.5 GB",
                  "infoHash": "0123456789abcdef0123456789abcdef01234567"
                },
                {
                  "name": "[TB⚡] AIOStreams 4K",
                  "description": "Portuguese Dual Audio\nSub: English",
                  "url": "https://cdn.example.com/video.mkv",
                  "behaviorHints": {
                    "videoSize": 5368709120,
                    "filename": "Movie.2160p.REMUX.mkv",
                    "proxyHeaders": {
                      "request": {
                        "User-Agent": "TestPlayer/1.0",
                        "Referer": "https://ref.example.com"
                      }
                    }
                  }
                }
              ]
            }
        """.trimIndent()
        val parsed = Parsers.sortStreams(Parsers.parseAddonStreams(json, "AIO"))
        assertEquals(2, parsed.size)

        val top = parsed[0]
        assertTrue(top.isPlayable)
        assertTrue(top.isCached)
        assertEquals("4K", top.resolution)
        assertEquals("5.00 GB", top.sizeLabel)
        assertTrue("Português" in top.languages)
        assertEquals("TestPlayer/1.0", top.proxyHeaders["User-Agent"])
        assertEquals("https://ref.example.com", top.proxyHeaders["Referer"])

        val second = parsed[1]
        assertFalse(second.isPlayable)
        assertEquals("720p", second.resolution)
    }

    @Test
    fun parseAndSortSubtitles_prioritizesPortugueseThenEnglish() {
        val json = """
            {
              "subtitles": [
                {"id": "en1", "lang": "eng", "url": "https://subs.example.com/en.srt"},
                {"id": "pt1", "lang": "pob", "url": "https://subs.example.com/ptbr.srt"},
                {"id": "bad", "lang": "por", "url": "http://insecure.example.com/bad.srt"}
              ]
            }
        """.trimIndent()
        val subs = Parsers.sortSubtitles(Parsers.parseAddonSubtitles(json, "OpenSubtitles"))
        assertEquals(2, subs.size)
        assertEquals("pob", subs[0].lang)
        assertEquals("eng", subs[1].lang)
    }
}
