package com.umeonigiri.chargescreensaver.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v2.3.0 の回帰テスト。
 *
 * ① lrcmux の KuGou（および削除済み QQ Music / NetEase 相当）由来の除外
 * ② Unison の ETag / `If-None-Match` / `304 Not Modified` 対応
 */
class ChargeClockV230LyricsTest {

    private class FakeHttp(private val handler: (String, Map<String, String>) -> LyricsHttpResponse?) : LyricsHttp {
        val urls = mutableListOf<String>()
        val headers = mutableListOf<Map<String, String>>()

        override fun get(url: String, headers: Map<String, String>): LyricsHttpResponse? {
            urls += url
            this.headers += headers
            return handler(url, headers)
        }

        fun headersFor(url: String): Map<String, String> =
            headers[urls.indexOf(url)]
    }

    private val request = LyricsRequest.of("夜明けのテスト曲", "Aozora Band", 324_000L)

    // ================================================================ ① lrcmux

    private fun lrcMuxBody(sourceId: String, sourceName: String, sourceUrl: String): String =
        """
        {
          "track": {"title":"夜明けのテスト曲","artist":"Aozora Band","duration":324,"isrc":"JPPC01900000"},
          "meta": {"level":"word","source":{"id":"$sourceId","name":"$sourceName","url":"$sourceUrl"}},
          "lines": [
            {"text":"光のしずく","start":1000,"end":3000,
             "words":[{"text":"光","start":1000,"end":2000},{"text":"のしずく","start":2000,"end":3000}]}
          ]
        }
        """.trimIndent()

    @Test
    fun `lrcmux parser drops kugou source`() {
        // KuGou 由来は id / name / url のどれで分かっても除外する。
        assertNull(LrcMuxResponseParser.parse(lrcMuxBody("kugou", "KuGou", "https://kugou.com")))
        assertNull(LrcMuxResponseParser.parse(lrcMuxBody("", "酷狗", "https://www.kugou.com")))
        assertNull(LrcMuxResponseParser.parse(lrcMuxBody("unknown", "Unknown", "https://kugou.com/song/1")))
        assertEquals(
            "KuGou",
            LrcMuxResponseParser.excludedSourceLabel("kugou", "KuGou", "https://kugou.com")
        )
    }

    @Test
    fun `lrcmux parser drops qq music and netease sources as well`() {
        // v2.2.10 で削除した QQ Music / NetEase に相当する値も念のため除外する。
        assertNull(LrcMuxResponseParser.parse(lrcMuxBody("qq", "QQ Music", "https://y.qq.com")))
        assertNull(LrcMuxResponseParser.parse(lrcMuxBody("qqmusic", "QQMusic", "https://y.qq.com")))
        assertNull(LrcMuxResponseParser.parse(lrcMuxBody("netease", "NetEase", "https://music.163.com")))
        assertNull(LrcMuxResponseParser.parse(lrcMuxBody("163", "网易云音乐", "https://music.163.com")))
        assertNotNull(LrcMuxResponseParser.excludedSourceLabel("qq", "QQ Music", null))
        assertNotNull(LrcMuxResponseParser.excludedSourceLabel("netease", "NetEase", null))
    }

    @Test
    fun `lrcmux parser keeps deezer and youtube music sources`() {
        val deezer = LrcMuxResponseParser.parse(lrcMuxBody("deezer", "Deezer", "https://www.deezer.com"))
        assertNotNull(deezer)
        assertEquals("Deezer", deezer!!.metadata.sourceName)
        assertEquals(LyricsProvider.LRCMUX, deezer.provider)

        val yt = LrcMuxResponseParser.parse(lrcMuxBody("ytmusic", "YouTube Music", "https://music.youtube.com"))
        assertNotNull(yt)
        assertEquals("YouTube Music", yt!!.metadata.sourceName)

        assertNull(LrcMuxResponseParser.excludedSourceLabel("deezer", "Deezer", "https://www.deezer.com"))
        assertNull(LrcMuxResponseParser.excludedSourceLabel("ytmusic", "YouTube Music", "https://music.youtube.com"))
    }

    @Test
    fun `lrcmux client rejects a kugou result and the chain falls back to the next provider`() {
        val kuGouBody = lrcMuxBody("kugou", "KuGou", "https://kugou.com")
        val lrclibBody = """
            {"trackName":"夜明けのテスト曲","artistName":"Aozora Band","duration":324.0,
             "instrumental":false,"plainLyrics":null,"syncedLyrics":"[00:01.00]光のしずく"}
        """.trimIndent()
        val http = FakeHttp { url, _ ->
            when {
                url.startsWith("https://api.lrcmux.dev/get") -> LyricsHttpResponse(200, kuGouBody)
                url.startsWith("https://lrclib.net/api/get") -> LyricsHttpResponse(200, lrclibBody)
                else -> LyricsHttpResponse(404, null)
            }
        }
        val client = LyricsProviderClient(http)

        val attempt = client.attempt(LyricsProvider.LRCMUX, request)
        assertEquals(LyricsLookup.NotFound, attempt.lookup)
        assertTrue(attempt.steps.toString(), attempt.steps.any { it.contains("KuGou 由来のため除外") })

        // チェーンでは lrcmux の KuGou 由来を飛ばし、次の提供元（LRCLIB）を採用する。
        val chainRequest = request.copy(providers = listOf(LyricsProvider.LRCMUX, LyricsProvider.LRCLIB))
        val (lookup, entry) = LyricsDiagnosedLookup.resolve(chainRequest, client)
        assertTrue(lookup is LyricsLookup.Found)
        assertEquals(LyricsProvider.LRCLIB, (lookup as LyricsLookup.Found).song.provider)
        assertEquals(LyricsProvider.LRCLIB, entry.adopted)
        assertTrue(
            entry.rows().first { it.first == LyricsProvider.LRCMUX }.second.contains("KuGou 由来のため除外")
        )
    }

    // ================================================================ ② Unison ETag

    private fun quote(text: String): String =
        "\"" + text.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + "\""

    private val ttml = """
        <tt xmlns="http://www.w3.org/ns/ttml" xmlns:ttm="http://www.w3.org/ns/ttml#metadata"><body dur="05:24.000">
        <div begin="00:30.000" end="05:24.000">
        <p begin="00:30.000" end="00:35.000" ttm:agent="v1"><span begin="00:30.000" end="00:31.000">光</span><span begin="00:31.000" end="00:32.000">の</span><span begin="00:32.000" end="00:35.000">しずく</span></p>
        </div></body></tt>
    """.trimIndent()

    private fun searchBody(withLyrics: Boolean = true, videoId: String = "abc123"): String {
        val lyrics = if (withLyrics) quote(ttml) else "null"
        return """
            {"success":true,"data":[{"id":1584,"videoId":"$videoId","song":"夜明けのテスト曲",
             "artist":"Aozora Band","album":"夜明けのテスト曲","isrc":"JPPC01900000",
             "lyrics":$lyrics,"format":"ttml","syncType":"richsync","language":"ja",
             "submitter":{"displayName":"投稿者A","keyId":"KEY1"}}]}
        """.trimIndent()
    }

    private fun detailBody(lyrics: String = ttml, videoId: String = "abc123"): String =
        """
            {"success":true,"data":{"id":1584,"videoId":"$videoId","song":"夜明けのテスト曲",
             "artist":"Aozora Band","lyrics":${quote(lyrics)},"format":"ttml","syncType":"richsync",
             "submitter":{"displayName":"投稿者A","keyId":"KEY1"}}}
        """.trimIndent()

    private fun cachedUnison(etag: String? = "W/\"tag-1\""): LyricsSong =
        LyricsSong(
            synced = listOf(LyricLine(1000L, "前の行", endMs = 2000L)),
            plain = null,
            instrumental = false,
            trackName = "夜明けのテスト曲",
            artistName = "Aozora Band",
            durationSec = 324,
            provider = LyricsProvider.UNISON,
            metadata = LyricsMetadata.forProvider(LyricsProvider.UNISON, fetchedAtMs = 1_000L).copy(
                songId = "abc123",
                providerUrl = "https://unison.betterlyrics.org/song/abc123",
                submitter = "投稿者A",
                submitterUrl = "https://unison.betterlyrics.org/curator/KEY1",
                etag = etag
            )
        )

    @Test
    fun `etag header is trimmed and a weak etag is kept as is`() {
        val response = LyricsHttpResponse(200, "{}", mapOf("etag" to "  W/\"abc123\"  "))
        assertEquals("W/\"abc123\"", response.etag())
        assertEquals("\"strong-tag\"", LyricsHttpResponse(200, "{}", mapOf("ETag" to " \"strong-tag\" ")).etag())
        assertNull(LyricsHttpResponse(200, "{}").etag())
        assertNull(LyricsHttpResponse(200, "{}", mapOf("ETag" to "   ")).etag())
        // 弱い ETag も If-None-Match にそのまま入れる。
        assertEquals("W/\"abc123\"", LyricsApi.unisonHeaders("W/\"abc123\"")["If-None-Match"])
    }

    @Test
    fun `unison stores the etag from a search response`() {
        val http = FakeHttp { _, _ ->
            LyricsHttpResponse(200, searchBody(), mapOf("ETag" to "  W/\"search-tag\"  "))
        }
        val song = (LyricsProviderClient(http).fetch(LyricsProvider.UNISON, request) as LyricsLookup.Found).song
        assertEquals("W/\"search-tag\"", song.metadata.etag)
        assertEquals("abc123", song.metadata.songId)
        assertEquals("投稿者A", song.metadata.submitter)
        assertTrue(http.headersFor(http.urls.first())["If-None-Match"] == null)
    }

    @Test
    fun `unison stores the etag from the lyrics detail response`() {
        val http = FakeHttp { url, _ ->
            when {
                url.startsWith("https://unison.betterlyrics.org/lyrics/search") ->
                    LyricsHttpResponse(200, searchBody(withLyrics = false))

                url == "https://unison.betterlyrics.org/lyrics/1584" ->
                    LyricsHttpResponse(200, detailBody(), mapOf("ETag" to "\"detail-tag\""))

                else -> LyricsHttpResponse(404, null)
            }
        }
        val song = (LyricsProviderClient(http).fetch(LyricsProvider.UNISON, request) as LyricsLookup.Found).song
        assertEquals("\"detail-tag\"", song.metadata.etag)
    }

    @Test
    fun `unison sends If-None-Match and reuses the cached lyrics on 304`() {
        val now = 9_999_000L
        val cached = cachedUnison(etag = "W/\"tag-1\"")
        val http = FakeHttp { url, _ ->
            when (url) {
                "https://unison.betterlyrics.org/lyrics?v=abc123" -> LyricsHttpResponse(304, null)
                else -> LyricsHttpResponse(404, null)
            }
        }
        val client = LyricsProviderClient(http, nowMs = { now })

        val attempt = client.attempt(LyricsProvider.UNISON, request, cached)

        assertTrue(attempt.lookup is LyricsLookup.Found)
        val song = (attempt.lookup as LyricsLookup.Found).song
        // 歌詞本文とメタデータ（ETag を含む）はそのまま、取得日時だけ新しくする。
        assertEquals(cached.synced, song.synced)
        assertEquals("投稿者A", song.metadata.submitter)
        assertEquals("https://unison.betterlyrics.org/curator/KEY1", song.metadata.submitterUrl)
        assertEquals("abc123", song.metadata.songId)
        assertEquals("W/\"tag-1\"", song.metadata.etag)
        assertEquals(now, song.metadata.fetchedAtMs)
        assertEquals(LyricsTraceStatus.ADOPTED, attempt.status)

        // 再検証リクエストに If-None-Match を付けて送る（追加の検索はしない）。
        assertEquals(listOf("https://unison.betterlyrics.org/lyrics?v=abc123"), http.urls)
        assertEquals("W/\"tag-1\"", http.headers.single()["If-None-Match"])
        assertTrue(attempt.steps.toString(), attempt.steps.any { it.contains("304") })
    }

    @Test
    fun `unison updates lyrics and etag when revalidation returns 200`() {
        val now = 9_999_000L
        val cached = cachedUnison(etag = "\"old-tag\"")
        val updatedTtml = """
            <tt xmlns="http://www.w3.org/ns/ttml"><body><div>
            <p begin="00:01.000" end="00:03.000"><span begin="00:01.000" end="00:03.000">新しい行</span></p>
            </div></body></tt>
        """.trimIndent()
        val http = FakeHttp { url, _ ->
            when (url) {
                "https://unison.betterlyrics.org/lyrics?v=abc123" ->
                    LyricsHttpResponse(200, detailBody(updatedTtml), mapOf("ETag" to "W/\"new-tag\""))

                else -> LyricsHttpResponse(404, null)
            }
        }
        val client = LyricsProviderClient(http, nowMs = { now })

        val attempt = client.attempt(LyricsProvider.UNISON, request, cached)
        val song = (attempt.lookup as LyricsLookup.Found).song
        assertEquals("新しい行", song.synced.single().text)
        assertEquals("W/\"new-tag\"", song.metadata.etag)
        assertEquals(now, song.metadata.fetchedAtMs)
        assertEquals("投稿者A", song.metadata.submitter)
        assertEquals("\"old-tag\"", http.headers.single()["If-None-Match"])
    }

    @Test
    fun `unison falls back to search after 404 and reuses cached lyrics on detail 304`() {
        val now = 9_999_000L
        val cached = cachedUnison(etag = "W/\"tag-1\"")
        val http = FakeHttp { url, _ ->
            when {
                url == "https://unison.betterlyrics.org/lyrics?v=abc123" -> LyricsHttpResponse(404, null)
                url.startsWith("https://unison.betterlyrics.org/lyrics/search") ->
                    LyricsHttpResponse(200, searchBody(withLyrics = false))

                url == "https://unison.betterlyrics.org/lyrics/1584" -> LyricsHttpResponse(304, null)
                else -> LyricsHttpResponse(404, null)
            }
        }
        val client = LyricsProviderClient(http, nowMs = { now })

        val attempt = client.attempt(LyricsProvider.UNISON, request, cached)
        assertTrue(attempt.lookup is LyricsLookup.Found)
        val song = (attempt.lookup as LyricsLookup.Found).song
        assertEquals(cached.synced, song.synced)
        assertEquals(now, song.metadata.fetchedAtMs)
        assertEquals("W/\"tag-1\"", song.metadata.etag)

        val detailHeaders = http.headersFor("https://unison.betterlyrics.org/lyrics/1584")
        assertEquals("W/\"tag-1\"", detailHeaders["If-None-Match"])
    }

    @Test
    fun `unison revalidates without If-None-Match when the cached song has no etag`() {
        val cached = cachedUnison(etag = null)
        val http = FakeHttp { url, _ ->
            when {
                url.startsWith("https://unison.betterlyrics.org/lyrics/search") ->
                    LyricsHttpResponse(200, searchBody(), mapOf("ETag" to "\"fresh-tag\""))

                else -> LyricsHttpResponse(404, null)
            }
        }
        val client = LyricsProviderClient(http)

        val attempt = client.attempt(LyricsProvider.UNISON, request, cached)
        assertTrue(attempt.lookup is LyricsLookup.Found)
        // 再検証はせず、検索から取り直す。
        assertTrue(http.urls.first().startsWith("https://unison.betterlyrics.org/lyrics/search"))
        assertNull(http.headers.first()["If-None-Match"])
        assertEquals(
            "\"fresh-tag\"",
            (attempt.lookup as LyricsLookup.Found).song.metadata.etag
        )
    }

    @Test
    fun `refresh keeps every other metadata field unchanged`() {
        // 304 で再利用するとき、fetchedAtMs 以外（licenseStatus など）は変えない。
        val cached = cachedUnison()
        val http = FakeHttp { _, _ -> LyricsHttpResponse(304, null) }
        val client = LyricsProviderClient(http, nowMs = { 123_456L })
        val song = (client.attempt(LyricsProvider.UNISON, request, cached).lookup as LyricsLookup.Found).song
        assertEquals(
            cached.metadata.copy(fetchedAtMs = 123_456L),
            song.metadata
        )
        assertFalse(song.metadata.licenseStatus == LyricsLicenseStatus.UNKNOWN)
    }
}
