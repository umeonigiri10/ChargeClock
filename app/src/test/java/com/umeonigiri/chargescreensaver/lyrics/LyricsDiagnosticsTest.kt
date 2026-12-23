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

        // v2.1.6: 1つの提供元が見つけても、他の提供元の歌詞と一致を確かめるまで全提供元を試す
        // （このテストでは他が 404 なので、全提供元の結果が行に出る）。
        assertEquals("検索 HTTP 404", row(entry, LyricsProvider.AMLL))
        assertEquals("取得 HTTP 404", row(entry, LyricsProvider.BETTER_LYRICS))
        assertEquals("検索 HTTP 404", row(entry, LyricsProvider.UNISON))
        assertTrue(row(entry, LyricsProvider.LRCLIB).contains("取得 HTTP 404"))
        assertEquals("取得 HTTP 404", row(entry, LyricsProvider.LRCMUX))
        // 孤立した歌詞でも、曲名・アーティストが一致していれば単独採用のメモが付く。
        assertTrue(detail, detail.contains("単独"))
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
        assertEquals("スキップ（設定OFF）", row(entry, LyricsProvider.AMLL))
        assertTrue(row(entry, LyricsProvider.LRC_RED).contains("一致候補なし"))
        assertTrue(row(entry, LyricsProvider.LRCLIB).contains("取得 HTTP 200 (同期 1行)"))
    }

    @Test
    fun `a cache hit says it came from the cache without touching the network`() {
        val song = LyricsSong(
            synced = listOf(LyricLine(0L, "一行目"), LyricLine(4_000L, "二行目")),
            plain = null,
            instrumental = false,
            provider = LyricsProvider.AMLL
        )

        val entry = LyricsDiagnosticRun(
            title = "夜明けのテスト曲",
            artist = "Aozora Band",
            durationSec = 261,
            providers = LyricsProvider.DEFAULT_ORDER,
            fromCache = true
        ).toEntry(LyricsLookup.Found(song))

        assertTrue(entry.fromCache)
        assertEquals(LyricsProvider.AMLL, entry.adopted)
        assertEquals("キャッシュ · 採用: AMLL（同期 2行）", entry.summary)
        assertEquals("キャッシュから表示（今回の通信なし）", row(entry, LyricsProvider.AMLL))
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
