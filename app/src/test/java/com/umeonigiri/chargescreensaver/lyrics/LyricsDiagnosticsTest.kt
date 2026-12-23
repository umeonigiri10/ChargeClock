package com.umeonigiri.chargescreensaver.lyrics

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.6.1: 「歌詞取得の診断」が各提供元のどこで止まったかを正しく残すか。
 *
 * 通信は [LyricsHttp] を差し替えて、URL ごとに決めた応答（または通信エラー名）を返す。
 * 本物のサイトへは行かない。
 */
class LyricsDiagnosticsTest {

    /**
     * [handler] が [LyricsHttpResponse] を返せばその応答、
     * [String] を返せば「その名前の例外で通信できなかった」、
     * null なら理由不明の通信失敗として扱う。
     */
    private class FakeHttp(private val handler: (String) -> Any?) : LyricsHttp {
        private var failure: String? = null

        override fun get(url: String, headers: Map<String, String>): LyricsHttpResponse? {
            failure = null
            return when (val result = handler(url)) {
                is LyricsHttpResponse -> result
                is String -> {
                    failure = result
                    null
                }

                else -> null
            }
        }

        override fun lastFailure(): String? = failure
    }

    private val request = LyricsRequest.of("夜明けのテスト曲", "Aozora Band", 261_013L)

    private fun row(entry: LyricsDiagnosticEntry, provider: LyricsProvider): String =
        entry.rows().first { it.first == provider }.second

    private fun resolve(http: LyricsHttp, request: LyricsRequest = this.request) =
        LyricsDiagnosedLookup.resolve(request, LyricsProviderClient(http))

    @After
    fun tearDown() {
        LyricsDiagnostics.clear()
    }

    // ------------------------------------------------------------ LRC.RED

    @Test
    fun `lrc_red success records the candidate count, the chosen id and the ttml size`() {
        val search = """
            {"hits":[
              {"isrc":"JPU902304046","title":"夜明けのテスト曲 - Demo Version","artist":"Aozora Band","duration":248.523},
              {"isrc":"JPP301900716","title":"夜明けのテスト曲","artist":"Aozora Band","duration":261.013}
            ]}
        """.trimIndent()
        val ttml = """
            <tt xmlns="http://www.w3.org/ns/ttml"><body><div>
              <p begin="0.789" end="5.392"><span begin="0.789" end="1.254">光</span><span begin="1.254" end="1.690">の</span><span begin="1.690" end="2.430">しずく</span></p>
              <p begin="8.159" end="14.150"><span begin="8.159" end="8.972">夜風</span><span begin="8.972" end="9.812">が歌う</span></p>
            </div></body></tt>
        """.trimIndent()
        val http = FakeHttp { url ->
            when {
                url.startsWith("https://lrc.red/search.json") -> LyricsHttpResponse(200, search)
                url.startsWith("https://lrc.red/s/JPP301900716.ttml") -> LyricsHttpResponse(200, ttml)
                else -> LyricsHttpResponse(404, null)
            }
        }

        val (lookup, entry) = resolve(http)

        assertTrue(lookup is LyricsLookup.Found)
        assertEquals(LyricsProvider.LRC_RED, entry.adopted)
        assertEquals("採用: LRC.RED（同期 2行）", entry.summary)
        assertEquals(LyricsTraceStatus.ADOPTED, entry.traces.first { it.provider == LyricsProvider.LRC_RED }.status)

        val detail = row(entry, LyricsProvider.LRC_RED)
        assertTrue(detail, detail.contains("検索 HTTP 200 (候補 2件)"))
        assertTrue(detail, detail.contains("採用: JPP301900716"))
        assertTrue(detail, detail.contains("TTML HTTP 200 (2行, 単語5)"))

        // 採用した後ろの提供元は「試していない理由」を出す。
        assertEquals("スキップ（前の提供元で採用）", row(entry, LyricsProvider.NETEASE))
        assertEquals("スキップ（前の提供元で採用）", row(entry, LyricsProvider.LRCLIB))
    }

    @Test
    fun `lrc_red no matching candidate records the first hit title`() {
        val http = FakeHttp {
            LyricsHttpResponse(
                200,
                """{"hits":[{"isrc":"X1","title":"全然ちがう曲","artist":"だれか","duration":200.0}]}"""
            )
        }

        val (lookup, entry) = resolve(http)

        assertEquals(LyricsLookup.NotFound, lookup)
        assertEquals(LyricsTraceStatus.NOT_FOUND, entry.traces.first { it.provider == LyricsProvider.LRC_RED }.status)
        assertNull(entry.adopted)
        val detail = row(entry, LyricsProvider.LRC_RED)
        assertTrue(detail, detail.contains("検索 HTTP 200 (候補 1件)"))
        assertTrue(detail, detail.contains("一致候補なし (先頭: 全然ちがう曲)"))
        assertEquals("未取得（どの提供元にも曲なし）", entry.summary)
    }

    @Test
    fun `http_403 is recorded with its status code`() {
        val http = FakeHttp { LyricsHttpResponse(403, "forbidden") }

        val (lookup, entry) = resolve(http)

        assertEquals(LyricsLookup.Unavailable, lookup)
        assertEquals(LyricsTraceStatus.UNAVAILABLE, entry.traces.first { it.provider == LyricsProvider.LRC_RED }.status)
        assertEquals("検索 HTTP 403", row(entry, LyricsProvider.LRC_RED))
        assertEquals("未取得（通信できず・次に再生したら再試行）", entry.summary)
    }

    @Test
    fun `a network error records the exception name`() {
        val http = FakeHttp { "SocketTimeoutException" }

        val (_, entry) = resolve(http)

        assertTrue(row(entry, LyricsProvider.LRC_RED).contains("検索 通信エラー: SocketTimeoutException"))
    }

    // ------------------------------------------------------------ NetEase

    @Test
    fun `netease is adopted when lrc_red has no match and lrclib is marked skipped`() {
        val neteaseSearch = """
            {"result":{"songs":[
              {"id":1409311773,"name":"夜明けのテスト曲","duration":261013,"artists":[{"name":"Aozora Band"}]}
            ]}}
        """.trimIndent()
        val neteaseLyric = """
            {"lrc":{"lyric":"[00:01.430]光のしずく"},
             "yrc":{"lyric":"[830,4980](830,380,0)光(1210,330,0)の(1540,200,0)しずく"}}
        """.trimIndent()
        val http = FakeHttp { url ->
            when {
                url.startsWith("https://lrc.red/search.json") ->
                    LyricsHttpResponse(200, """{"hits":[{"isrc":"X1","title":"全然ちがう曲","artist":"だれか","duration":200.0}]}""")

                url.startsWith("https://music.163.com/api/search/get") -> LyricsHttpResponse(200, neteaseSearch)
                url.startsWith("https://music.163.com/api/song/lyric") -> LyricsHttpResponse(200, neteaseLyric)
                else -> LyricsHttpResponse(404, null)
            }
        }

        val (lookup, entry) = resolve(http)

        assertEquals(LyricsProvider.NETEASE, (lookup as LyricsLookup.Found).song.provider)
        assertEquals(LyricsProvider.NETEASE, entry.adopted)
        assertEquals("採用: NetEase Cloud Music（同期 1行）", entry.summary)
        assertTrue(
            row(entry, LyricsProvider.NETEASE),
            row(entry, LyricsProvider.NETEASE).contains("採用: 1409311773 (YRC 1行, 単語あり)")
        )
        // AMLL は先に試されて 404（曲なし）、その後ろの LRCLIB はスキップ
        assertEquals("検索 HTTP 404", row(entry, LyricsProvider.AMLL))
        assertEquals("スキップ（前の提供元で採用）", row(entry, LyricsProvider.LRCLIB))
    }

    @Test
    fun `netease instrumental is recorded as found but not synced`() {
        val neteaseSearch = """{"result":{"songs":[{"id":9,"name":"夜明けのテスト曲","duration":261013,"artists":[]}]}}"""
        val http = FakeHttp { url ->
            when {
                url.startsWith("https://lrc.red/search.json") -> LyricsHttpResponse(200, """{"hits":[]}""")
                url.startsWith("https://music.163.com/api/search/get") -> LyricsHttpResponse(200, neteaseSearch)
                else -> LyricsHttpResponse(200, """{"nolyric":true}""")
            }
        }

        val (_, entry) = resolve(http, LyricsRequest.of("夜明けのテスト曲", "", 261_013L))

        assertNull(entry.adopted)
        assertTrue(row(entry, LyricsProvider.NETEASE).contains("uncollected/nolyric"))
        assertEquals(LyricsTraceStatus.UNSYNCED, entry.traces.first { it.provider == LyricsProvider.NETEASE }.status)
        // 曲は見つかったが同期歌詞は無いので、画面には出ない（インスト曲として記録）。
        assertEquals("表示なし（インスト曲・NetEase Cloud Music）", entry.summary)
    }

    // ------------------------------------------------------------ 設定・キャッシュ・履歴

    @Test
    fun `a provider switched off is shown as off instead of skipped`() {
        val body = """
            {"trackName":"夜明けのテスト曲","artistName":"Aozora Band","duration":261.0,
             "instrumental":false,"plainLyrics":"plain","syncedLyrics":"[00:01.43]光のしずく"}
        """.trimIndent()
        val http = FakeHttp { url ->
            when {
                url.startsWith("https://lrc.red/search.json") -> LyricsHttpResponse(200, """{"hits":[]}""")
                url.startsWith("https://lrclib.net/api/get") -> LyricsHttpResponse(200, body)
                else -> LyricsHttpResponse(404, null)
            }
        }

        val (lookup, entry) = resolve(
            http,
            LyricsRequest.of("夜明けのテスト曲", "Aozora Band", 261_013L, listOf(LyricsProvider.LRC_RED, LyricsProvider.LRCLIB))
        )

        assertEquals(LyricsProvider.LRCLIB, (lookup as LyricsLookup.Found).song.provider)
        assertEquals("スキップ（設定OFF）", row(entry, LyricsProvider.NETEASE))
        assertTrue(row(entry, LyricsProvider.LRC_RED).contains("一致候補なし"))
        assertTrue(row(entry, LyricsProvider.LRCLIB).contains("取得 HTTP 200 (同期 1行)"))
    }

    @Test
    fun `a cache hit says it came from the cache without touching the network`() {
        val song = LyricsSong(
            synced = listOf(LyricLine(0L, "一行目"), LyricLine(4_000L, "二行目")),
            plain = null,
            instrumental = false,
            provider = LyricsProvider.NETEASE
        )

        val entry = LyricsDiagnosticRun(
            title = "夜明けのテスト曲",
            artist = "Aozora Band",
            durationSec = 261,
            providers = LyricsProvider.DEFAULT_ORDER,
            fromCache = true
        ).toEntry(LyricsLookup.Found(song))

        assertTrue(entry.fromCache)
        assertEquals(LyricsProvider.NETEASE, entry.adopted)
        assertEquals("キャッシュ · 採用: NetEase Cloud Music（同期 2行）", entry.summary)
        assertEquals("キャッシュから表示（今回の通信なし）", row(entry, LyricsProvider.NETEASE))
        assertEquals("キャッシュを返したため未実行", row(entry, LyricsProvider.LRC_RED))
        assertEquals("夜明けのテスト曲 — Aozora Band (261秒)", entry.songLine)
        assertTrue(entry.oneLine.contains("キャッシュ"))
    }

    @Test
    fun `diagnostics keep only the newest five entries, newest first`() {
        LyricsDiagnostics.clear()
        repeat(7) { index ->
            LyricsDiagnostics.record(
                LyricsDiagnosticEntry(
                    requestedAtMs = 1_000L * index,
                    title = "曲$index",
                    artist = "",
                    durationSec = 0,
                    summary = "未取得（どの提供元にも曲なし）"
                )
            )
        }

        val entries = LyricsDiagnostics.entries.value
        assertEquals(LyricsDiagnostics.CAPACITY, entries.size)
        assertEquals("曲6", entries.first().title)
        assertEquals("曲2", entries.last().title)

        LyricsDiagnostics.clear()
        assertTrue(LyricsDiagnostics.entries.value.isEmpty())
        assertNull(LyricsDiagnostics.latest)
    }

    @Test
    fun `a blank title records that nothing was searched`() {
        val http = FakeHttp { LyricsHttpResponse(200, "{}") }

        val (lookup, entry) = resolve(http, LyricsRequest.of("", "", 0L))

        assertEquals(LyricsLookup.NotFound, lookup)
        assertEquals("曲名が空のため検索なし", row(entry, LyricsProvider.LRC_RED))
    }

    @Test
    fun `time and song lines are readable in the settings screen`() {
        val entry = LyricsDiagnosticEntry(
            requestedAtMs = 0L,
            title = "夜明けのテスト曲",
            artist = "",
            durationSec = 0,
            summary = "未取得（どの提供元にも曲なし）"
        )

        assertEquals("夜明けのテスト曲", entry.songLine)
        assertTrue(entry.timeLine.matches(Regex("""\d{2}:\d{2}:\d{2}""")))
    }
}
