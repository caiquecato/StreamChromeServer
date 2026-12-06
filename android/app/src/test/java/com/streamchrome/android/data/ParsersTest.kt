package com.streamchrome.android.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.SocketTimeoutException

class ParsersTest {

    @Test
    fun decodeHtmlEntities_decodesApostrophesAndCommonEntities() {
        assertEquals("Kate O'Flynn & Tom \"X\" <1>", Parsers.decodeHtmlEntities("Kate O&apos;Flynn &amp; Tom &quot;X&quot; &lt;1&gt;"))
        assertEquals("It's", Parsers.decodeHtmlEntities("It&#39;s"))
        assertEquals("O'Connor", Parsers.decodeHtmlEntities("O&#x27;Connor"))
    }

    @Test
    fun normalizeManifestUrl_convertsStremioSchemeAndValidates() {
        val url = Parsers.normalizeManifestUrl("stremio://addons.example.com/abc123/manifest.json")
        assertEquals("https://addons.example.com/abc123/manifest.json", url)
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
        val masked = Parsers.maskManifestUrl("https://addons.example.com/secret-token-xyz/manifest.json")
        assertEquals("https://addons.example.com/••••/manifest.json", masked)
    }

    @Test
    fun parseAddonManifest_extractsNameAndResources() {
        val json = """
            {
              "id": "com.example.addon",
              "name": "Stremio Test Addon",
              "description": "Unified streams",
              "resources": ["catalog", {"name": "stream"}, {"name": "subtitles"}]
            }
        """.trimIndent()
        val cfg = Parsers.parseAddonManifest("https://addons.example.com/tok/manifest.json", json)
        assertEquals("Stremio Test Addon", cfg.name)
        assertEquals("https://addons.example.com/tok", cfg.baseUrl)
        assertEquals(listOf("catalog", "stream", "subtitles"), cfg.resources)
    }

    @Test
    fun parseCinemetaMeta_decodesCastEntitiesAndSortsSeasonsAndEpisodes() {
        val json = """
            {
              "meta": {
                "name": "Widow&apos;s Bay",
                "releaseInfo": "2026-",
                "imdbRating": "8.1",
                "description": null,
                "genres": ["Horror", "Mystery"],
                "cast": ["Matthew Rhys", "Kate O&apos;Flynn"],
                "videos": [
                  {"id": "tt1234567:2:2", "season": 2, "episode": 2, "title": "Episode Two"},
                  {"id": "tt1234567:1:2", "season": 1, "episode": 2, "name": "Lodging"},
                  {"id": "tt1234567:1:1", "season": 1, "episode": 1, "name": "Welcome"},
                  {"id": "tt1234567:0:0", "season": 0, "episode": 0, "name": "Ignored"}
                ]
              }
            }
        """.trimIndent()
        val meta = Parsers.parseCinemetaMeta(json, "series", "tt1234567")
        assertEquals("Widow's Bay", meta.title)
        assertEquals("", meta.description)
        assertEquals(listOf("Matthew Rhys", "Kate O'Flynn"), meta.cast)
        assertEquals(2, meta.seasons.size)
        assertEquals(1, meta.seasons[0].season)
        assertEquals(listOf("Welcome", "Lodging"), meta.seasons[0].episodes.map { it.title })
        assertEquals(2, meta.seasons[1].season)
        assertEquals(1, meta.seasons[1].episodes.size)
    }

    @Test
    fun parseAddonStreams_extractsQualitySizeCanonicalLanguagesAndSorts() {
        val json = """
            {
              "streams": [
                {
                  "name": "TorrentOnly 720p",
                  "description": "English 1.5 GB",
                  "infoHash": "0123456789abcdef0123456789abcdef01234567"
                },
                {
                  "name": "[TB⚡] Torrent 4K",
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
        val parsed = Parsers.sortStreams(Parsers.parseAddonStreams(json, "Addon"), "pt")
        assertEquals(2, parsed.size)

        val top = parsed[0]
        assertTrue(top.isPlayable)
        assertTrue(top.isCached)
        assertEquals("4K", top.resolution)
        assertEquals("5.00 GB", top.sizeLabel)
        assertTrue("pt" in top.languages)
        assertEquals("TestPlayer/1.0", top.proxyHeaders["User-Agent"])
        assertEquals("https://ref.example.com", top.proxyHeaders["Referer"])

        val second = parsed[1]
        assertFalse(second.isPlayable)
        assertEquals("720p", second.resolution)
    }

    @Test
    fun parseAndSortSubtitles_stripsV3PrefixAndNormalizesPtBr() {
        val json = """
            {
              "subtitles": [
                {"id": "en1", "lang": "eng", "url": "https://subs.example.com/en.srt"},
                {"id": "v3+113124032|MobLand.S01E01.WEB-DL.srt", "lang": "Portuguese (br)", "url": "https://subs.example.com/ptbr.srt"},
                {"id": "pt2", "lang": "pob", "url": "https://subs.example.com/ptbr2.srt"},
                {"id": "bad", "lang": "por", "url": "http://insecure.example.com/bad.srt"}
              ]
            }
        """.trimIndent()
        val subs = Parsers.sortSubtitles(Parsers.parseAddonSubtitles(json, "OpenSubtitles"))
        assertEquals(3, subs.size)
        assertEquals("pt-br", subs[0].lang)
        assertEquals("MobLand.S01E01.WEB-DL.srt", subs[0].label)
        assertEquals("pt-br", subs[1].lang)
        assertEquals("eng", subs[2].lang)
    }

    @Test
    fun filterStreams_filtersByResolutionAndLanguage() {
        val s1 = StreamSource("A", "4K PT", "sum", "a.mkv", "https://a", "", "4K", "5 GB", 1, listOf("pt", "en"), true)
        val s2 = StreamSource("A", "4K EN", "sum", "b.mkv", "https://b", "", "4K", "4 GB", 1, listOf("en"), true)
        val s3 = StreamSource("A", "1080 PT", "sum", "c.mkv", "https://c", "", "1080p", "2 GB", 1, listOf("pt"), true)
        val all = listOf(s1, s2, s3)

        assertEquals(3, Parsers.filterStreams(all, "", "").size)
        assertEquals(listOf(s1, s2), Parsers.filterStreams(all, "4K", ""))
        assertEquals(listOf(s1, s3), Parsers.filterStreams(all, "", "pt"))
        assertEquals(listOf(s1), Parsers.filterStreams(all, "4K", "pt"))
    }

    @Test
    fun appStrings_localizesGenresAndAudioAcrossLanguages() {
        assertEquals("Action", AppStrings.genreLabel("Action", AppLanguage.EN))
        assertEquals("Ação", AppStrings.genreLabel("Action", AppLanguage.PT))
        assertEquals("Acción", AppStrings.genreLabel("Action", AppLanguage.ES))
        assertEquals("Portuguese", AppStrings.audioLangLabel("pt", AppLanguage.EN))
        assertEquals("Português", AppStrings.audioLangLabel("pt", AppLanguage.PT))
        assertEquals("Portugués", AppStrings.audioLangLabel("pt", AppLanguage.ES))
    }

    @Test
    fun parseAddonStreams_supportsEmojiFlagsQhdFhdHdAndOverSixtyStreams() {
        val extras = (0 until 71).joinToString(",") { i ->
            """{"name":"🚀 FHD","description":"🗣️ 🇬🇧 | ⚡Ready (TB)","url":"https://cdn.example.invalid/$i.mkv"}"""
        }
        val json = """
            {
              "streams": [
                {"name":"🔥4K UHD","description":"🎧 DTS-HD MA | TrueHD","url":"https://cdn.example.invalid/4k.mkv"},
                {"name":"✨ QHD","description":"🗣️ 🇬🇧 Dublado","url":"https://cdn.example.invalid/qhd.mkv"},
                {"name":"🚀 FHD","description":"🗣️ 🇬🇧📝 🇧🇷 | WEB-DL","url":"https://cdn.example.invalid/fhd.mkv"},
                {"name":"💿 HD","description":"🗣️ 🇬🇧 / 🇧🇷📝 🇧🇷 / 🇨🇿 | 📦 2 GB | 📡 Comando | ⚡Ready (TB)","url":"https://cdn.example.invalid/hd-pt.mkv"},
                $extras
              ]
            }
        """.trimIndent()
        val parsed = Parsers.parseAddonStreams(json, "AIOStreams")
        assertEquals(75, parsed.size)
        assertEquals("4K", parsed[0].resolution)
        assertEquals("1440p", parsed[1].resolution)
        assertTrue("pt" in parsed[1].languages)
        assertEquals("1080p", parsed[2].resolution)
        assertFalse("pt" in parsed[2].languages)
        assertFalse(parsed[2].isCached)

        val hdPt = parsed[3]
        assertEquals("720p", hdPt.resolution)
        assertEquals("💿 HD", hdPt.name)
        assertTrue("pt" in hdPt.languages)
        assertTrue("en" in hdPt.languages)
        assertTrue(hdPt.isCached)
        assertTrue(hdPt.summary.contains("🇧🇷"))
        assertTrue(hdPt.summary.contains("🇨🇿"))
        assertTrue(hdPt.summary.contains("⚡Ready (TB)"))
        assertEquals(listOf(hdPt), Parsers.filterStreams(parsed, "720p", "pt"))
    }

    @Test
    fun parseAddonManifest_stripsQueryAndHandlesPlaceholderAndErrors() {
        val manifestJson = """{"id":"a","name":"TestAddon","resources":["stream"]}"""
        val cfg = Parsers.parseAddonManifest("https://addons.example.com/tok/manifest.json?preset=1", manifestJson)
        assertEquals("https://addons.example.com/tok", cfg.baseUrl)

        val streamJson = """
            {
              "streams": [
                {"name":"🔥4K UHD","description":"🎬 Movie | 🎥 BluRay REMUX 🎞️ HEVC | 🗣️ 🇬🇧 | 📦 60 GB | ⚡Ready (TB) 🔍StremThru Torz","url":"https://cdn.example.invalid/remux.mkv"},
                {"name":"💩 Unknown","description":"🎬 Too Many Requests, Please Try In 26 Minute(s)","url":"#"}
              ]
            }
        """.trimIndent()
        val streams = Parsers.parseAddonStreams(streamJson, "TestAddon")
        assertEquals(2, streams.size)
        assertTrue(streams[0].isPlayable)
        assertEquals("4K", streams[0].resolution)
        assertTrue(streams[0].isCached)
        assertFalse(streams[1].isPlayable)

        assertEquals(
            "TestAddon: timed out (>60s)",
            StremioRepository.formatAddonError("TestAddon", SocketTimeoutException("timeout")),
        )
        assertEquals(
            "TestAddon: HTTP 403 (Cloudflare / VPN block)",
            StremioRepository.formatAddonError("TestAddon", IOException("HTTP 403")),
        )
        assertEquals(
            "TestAddon: HTTP 429 (rate limit, retry soon)",
            StremioRepository.formatAddonError("TestAddon", IOException("HTTP 429")),
        )
    }

    @Test
    fun parseAddonStreams_detectsExtendedAudioAndSubtitlesWithoutCuttingFilename() {
        val json = """
            {
              "streams": [
                {
                  "name": "🔥4K UHD",
                  "description": "🗣️ 🇬🇧 / 🇷🇺 / 🇺🇦📝 🇬🇧 / 🇷🇺\n📦 50 GB",
                  "url": "https://cdn.example.invalid/ru-uk.mkv"
                },
                {
                  "name": "💿 HD",
                  "description": "🗣️ 🇬🇧 / 🇹🇷📝 🇹🇷 | 📦 6 GB",
                  "url": "https://cdn.example.invalid/tr.mkv",
                  "behaviorHints": {"filename": "Movie 2012 720p Bluray x264 DuaL-TURKO.mkv"}
                },
                {
                  "name": "🔥4K UHD",
                  "description": "🗣️ 🇬🇧📝 🇧🇷 / 🇵🇹 / 🇲🇾 / 🇸🇦 / 🇮🇱 / 🇹🇭 | 📦 60 GB",
                  "url": "https://cdn.example.invalid/pt-sub.mkv"
                },
                {
                  "name": "🚀 FHD",
                  "description": "🎬 Ron May Find Neither Nor Tha Slo | 📦 4 GB",
                  "url": "https://cdn.example.invalid/neutral.mkv"
                }
              ]
            }
        """.trimIndent()
        val parsed = Parsers.parseAddonStreams(json, "AIOStreams")
        assertEquals(4, parsed.size)

        val ruUk = parsed[0]
        assertTrue(listOf("en", "ru", "uk").all { it in ruUk.languages })
        assertEquals(listOf("en", "ru"), ruUk.subtitleLanguages)

        val trDual = parsed[1]
        assertTrue(listOf("en", "tr", "dual").all { it in trDual.languages })
        assertEquals(listOf("tr"), trDual.subtitleLanguages)

        val ptSubOnly = parsed[2]
        assertEquals(listOf("en"), ptSubOnly.languages)
        assertFalse("pt" in ptSubOnly.languages)
        assertTrue(listOf("pt", "ar", "he", "th", "ms").all { it in ptSubOnly.subtitleLanguages })
        assertEquals(listOf(ptSubOnly), Parsers.filterStreams(parsed, "", "sub:pt"))
        assertTrue(Parsers.filterStreams(parsed, "", "pt").isEmpty())

        val neutral = parsed[3]
        assertTrue(neutral.languages.isEmpty())
        assertTrue(neutral.subtitleLanguages.isEmpty())

        assertEquals("Russian", AppStrings.audioLangLabel("ru", AppLanguage.EN))
        assertEquals("Russo", AppStrings.audioLangLabel("ru", AppLanguage.PT))
        assertEquals("Ruso", AppStrings.audioLangLabel("ru", AppLanguage.ES))
        assertEquals("Ukrainian", AppStrings.audioLangLabel("uk", AppLanguage.EN))
        assertEquals("Ucraniano", AppStrings.audioLangLabel("uk", AppLanguage.PT))
        assertEquals("Ucraniano", AppStrings.audioLangLabel("uk", AppLanguage.ES))
        assertEquals("Turkish", AppStrings.audioLangLabel("tr", AppLanguage.EN))
        assertEquals("Turco", AppStrings.audioLangLabel("tr", AppLanguage.PT))
        assertEquals("Turco", AppStrings.audioLangLabel("tr", AppLanguage.ES))
    }
}
