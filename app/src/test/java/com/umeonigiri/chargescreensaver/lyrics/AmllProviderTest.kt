package com.umeonigiri.chargescreensaver.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.6.4: AMLL TTML DB（api.amll.dev）からの歌詞取得。
 *
 * 本物のサイトへは行かず、[LyricsHttp] を差し替えて URL ごとに決めた応答を返す。
 * 応答の形は 2026-12-09 に実際の API で確認したもの（`/v1/lyrics/search` と `/v1/lyrics/get`）。
 */
class AmllProviderTest {

    private class FakeHttp(private val handler: (String) -> LyricsHttpResponse?) : LyricsHttp {
        val urls = mutableListOf<String>()
        val headers = mutableListOf<Map<String, String>>()

        override fun get(url: String, headers: Map<String, String>): LyricsHttpResponse? {
            urls += url
            this.headers += headers
            return handler(url)
        }
    }

    private val request = LyricsRequest.of("夜明けのテスト曲", "Aozora Band", 261_013L)

    private fun searchBody(vararg items: String): String =
        """{"status":200,"data":{"items":[${items.joinToString(",")}],
           "pagination":{"page":1,"pageSize":50,"total":${items.size},"totalPages":1,"hasMore":false}}}"""

    private fun item(id: Long, title: String, artist: String): String =
        """{"id":$id,"musicNames":["$title"],"artistNames":["$artist"],"albumNames":["$title"],
           "ncmMusicIds":[],"qqMusicIds":[],"appleMusicIds":[],"spotifyIds":[],"isrcs":[]}"""

    private fun lyricsBody(ttml: String): String =
        """{"status":200,"data":{"id":5525974925775713,"lyrics":${quote(ttml)},"format":"ttml"}}"""

    private fun quote(text: String): String =
        "\"" + text.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + "\""

    /** AMLL の TTML は `<p>` の中に訳詞（x-translation）とよみ（x-roman）を並べて返す。 */
    private val amllTtml = """
        <tt xmlns="http://www.w3.org/ns/ttml" xmlns:ttm="http://www.w3.org/ns/ttml#metadata"><head><metadata>
        <amll:meta key="musicName" value="夜明けのテスト曲"/></metadata></head><body dur="04:04.068">
        <div begin="00:01.737" end="04:04.068">
        <p begin="00:01.737" end="00:06.722" ttm:agent="v1"><span begin="00:01.737" end="00:02.175">光</span><span begin="00:02.175" end="00:02.592">の</span><span begin="00:02.592" end="00:06.722">しずく</span><span ttm:role="x-translation" xml:lang="zh-CN">就像光点一般</span><span ttm:role="x-roman">hi ka ri no shi zu ku</span></p>
        <p begin="00:09.142" end="00:15.002" ttm:agent="v1"><span begin="00:09.142" end="00:09.961">夜風</span><span begin="00:09.961" end="00:15.002">が歌う</span><span ttm:role="x-translation" xml:lang="zh-CN">安静的夜晚</span></p>
        </div></body></tt>
    """.trimIndent()

    // ------------------------------------------------------------ 検索

    @Test
    fun `search reads ids and the closest names and has no duration`() {
        val body = searchBody(
            item(5525974925775713, "夜明けのテスト曲", "Aozora Band"),
            item(5764992801803216, "夜明けのテスト曲 (Instrumental)", "Aozora Band")
        )
        val candidates = AmllResponseParser.parseSearch(body, "夜明けのテスト曲", "Aozora Band")

        assertEquals(2, candidates.size)
        assertEquals("5525974925775713", candidates[0].id)
        assertEquals("夜明けのテスト曲", candidates[0].title)
        assertEquals("Aozora Band", candidates[0].artist)
        // 検索結果に曲の長さは無いので 0（長さでの足切りはしない）
        assertEquals(0, candidates[0].durationSec)
    }

    @Test
    fun `search keeps several alternative names and artists`() {
        val body = """{"status":200,"data":{"items":[
            {"id":42,"musicNames":["夜明けのテスト曲","Yoake no Test Song"],"artistNames":["Aozora Band","Sample Writer"]}]}}"""
        val candidate = AmllResponseParser.parseSearch(body, "Yoake no Test Song", "Sample Writer").single()
        assertEquals("42", candidate.id)
        assertEquals("Yoake no Test Song", candidate.title)
        assertEquals("Aozora Band, Sample Writer", candidate.artist)
    }

    @Test
    fun `search tolerates an empty or broken body`() {
        assertTrue(AmllResponseParser.parseSearch(null).isEmpty())
        assertTrue(AmllResponseParser.parseSearch("").isEmpty())
        assertTrue(AmllResponseParser.parseSearch("not json").isEmpty())
        assertTrue(AmllResponseParser.parseSearch("""{"status":200,"data":{}}""").isEmpty())
    }

    // ------------------------------------------------------------ 取得

    @Test
    fun `adopts the ttml of the best candidate and drops translation and romanization`() {
        val http = FakeHttp { url ->
            when {
                url.startsWith("https://api.amll.dev/v1/lyrics/search") ->
                    LyricsHttpResponse(200, searchBody(item(5525974925775713, "夜明けのテスト曲", "Aozora Band")))

                url.startsWith("https://api.amll.dev/v1/lyrics/get?id=5525974925775713") ->
                    LyricsHttpResponse(200, lyricsBody(amllTtml))

                else -> null
            }
        }

        val result = LyricsProviderClient(http).fetch(LyricsProvider.AMLL, request)
        assertTrue(result is LyricsLookup.Found)
        val song = (result as LyricsLookup.Found).song

        assertEquals(LyricsProvider.AMLL, song.provider)
        assertEquals("Lyrics by AMLL", song.attributionLabel)
        assertTrue(!song.attributionRequired)
        assertEquals(2, song.synced.size)
        // 訳詞・よみは歌詞に混ざらない
        assertEquals("光のしずく", song.synced[0].text)
        assertEquals("夜風が歌う", song.synced[1].text)
        assertEquals(3, song.synced[0].words.size)
        assertTrue(song.synced[0].hasWordTiming)

        // 検索は曲名＋アーティスト、取得は id で
        assertTrue(
            http.urls[0],
            http.urls[0].startsWith("https://api.amll.dev/v1/lyrics/search?musicName=")
        )
        assertTrue(http.urls[0].contains("&artistName=Aozora%20Band"))
        assertEquals("https://api.amll.dev/v1/lyrics/get?id=5525974925775713", http.urls[1])
        assertTrue(http.headers.all { it["Accept"] == "application/json" })
    }

    @Test
    fun `retries without the artist when the artist query finds nothing`() {
        var searches = 0
        val http = FakeHttp { url ->
            when {
                url.startsWith("https://api.amll.dev/v1/lyrics/search") -> {
                    searches++
                    if (url.contains("artistName=")) {
                        LyricsHttpResponse(200, searchBody())
                    } else {
                        LyricsHttpResponse(200, searchBody(item(7, "夜明けのテスト曲", "Aozora Band")))
                    }
                }

                url.contains("/v1/lyrics/get?id=7") -> LyricsHttpResponse(200, lyricsBody(amllTtml))
                else -> null
            }
        }

        val result = LyricsProviderClient(http).fetch(LyricsProvider.AMLL, request)
        assertTrue(result is LyricsLookup.Found)
        assertEquals(2, searches)
    }

    @Test
    fun `tries the next candidate when the best one has no lines`() {
        val candidates = searchBody(
            item(1, "夜明けのテスト曲", "Aozora Band"),
            item(2, "夜明けのテスト曲", "Aozora Band")
        )
        val empty = """{"status":200,"data":{"lyrics":"<tt><body><div></div></body></tt>","format":"ttml"}}"""
        val gets = mutableListOf<String>()
        val http = FakeHttp { url ->
            when {
                url.startsWith("https://api.amll.dev/v1/lyrics/search") -> LyricsHttpResponse(200, candidates)
                url.contains("/v1/lyrics/get") -> {
                    gets += url
                    if (url.endsWith("id=1")) LyricsHttpResponse(200, empty)
                    else LyricsHttpResponse(200, lyricsBody(amllTtml))
                }

                else -> null
            }
        }

        val result = LyricsProviderClient(http).fetch(LyricsProvider.AMLL, request)
        assertEquals(2, gets.size)
        assertEquals(
            "夜明けのテスト曲",
            (result as LyricsLookup.Found).song.trackName
        )
        assertEquals(2, result.song.synced.size)
    }

    @Test
    fun `stops after three candidates`() {
        val candidates = searchBody(
            item(1, "夜明けのテスト曲", "Aozora Band"),
            item(2, "夜明けのテスト曲", "Aozora Band"),
            item(3, "夜明けのテスト曲", "Aozora Band"),
            item(4, "夜明けのテスト曲", "Aozora Band")
        )
        var gets = 0
        val http = FakeHttp { url ->
            when {
                url.startsWith("https://api.amll.dev/v1/lyrics/search") -> LyricsHttpResponse(200, candidates)
                url.contains("/v1/lyrics/get") -> {
                    gets++
                    LyricsHttpResponse(404, null)
                }

                else -> null
            }
        }

        assertEquals(LyricsLookup.NotFound, LyricsProviderClient(http).fetch(LyricsProvider.AMLL, request))
        assertEquals(3, gets)
    }

    @Test
    fun `a different song does not touch the lyrics endpoint`() {
        val http = FakeHttp { url ->
            when {
                url.startsWith("https://api.amll.dev/v1/lyrics/search") ->
                    LyricsHttpResponse(200, searchBody(item(9, "全然ちがう曲", "だれか")))

                else -> null
            }
        }
        assertEquals(LyricsLookup.NotFound, LyricsProviderClient(http).fetch(LyricsProvider.AMLL, request))
        assertEquals(1, http.urls.size)
    }

    @Test
    fun `search errors are unavailable so the next play retries`() {
        assertEquals(
            LyricsLookup.Unavailable,
            LyricsProviderClient(FakeHttp { LyricsHttpResponse(503, "down") })
                .fetch(LyricsProvider.AMLL, request)
        )
        assertEquals(
            LyricsLookup.Unavailable,
            LyricsProviderClient(FakeHttp { null }).fetch(LyricsProvider.AMLL, request)
        )
        assertEquals(
            LyricsLookup.NotFound,
            LyricsProviderClient(FakeHttp { LyricsHttpResponse(404, null) })
                .fetch(LyricsProvider.AMLL, request)
        )
    }

    @Test
    fun `lyrics that are not ttml are not used`() {
        assertNull(AmllResponseParser.parseLyrics(null))
        assertNull(AmllResponseParser.parseLyrics("{}"))
        assertNull(AmllResponseParser.parseLyrics("""{"data":{"lyrics":"plain text","format":"ttml"}}"""))
        assertNull(AmllResponseParser.parseLyrics("""{"data":{"lyrics":"<tt/>","format":"lrc"}}"""))
        assertEquals(
            "<tt/>",
            AmllResponseParser.parseLyrics("""{"data":{"lyrics":"<tt/>","format":"ttml"}}""")
        )
    }

    // ------------------------------------------------------------ 診断

    @Test
    fun `diagnostics show the search code the candidate id and the ttml size`() {
        val http = FakeHttp { url ->
            when {
                url.startsWith("https://api.amll.dev/v1/lyrics/search") ->
                    LyricsHttpResponse(
                        200,
                        searchBody(
                            item(5525974925775713, "夜明けのテスト曲", "Aozora Band"),
                            item(5764992801803216, "夜明けのテスト曲 - Demo Version", "Aozora Band")
                        )
                    )

                url.startsWith("https://api.amll.dev/v1/lyrics/get") ->
                    LyricsHttpResponse(200, lyricsBody(amllTtml))

                else -> LyricsHttpResponse(404, null)
            }
        }
        val (lookup, entry) = LyricsDiagnosedLookup.resolve(
            LyricsRequest.of("夜明けのテスト曲", "Aozora Band", 261_013L, listOf(LyricsProvider.AMLL)),
            LyricsProviderClient(http)
        )

        assertEquals(LyricsProvider.AMLL, (lookup as LyricsLookup.Found).song.provider)
        assertEquals(LyricsProvider.AMLL, entry.adopted)
        val detail = entry.rows().first { it.first == LyricsProvider.AMLL }.second
        assertTrue(detail, detail.contains("検索 HTTP 200 (候補 2件)"))
        assertTrue(detail, detail.contains("採用: 5525974925775713"))
        assertTrue(detail, detail.contains("TTML 2行, 単語5"))
    }

    @Test
    fun `diagnostics record why every candidate was skipped`() {
        val candidates = searchBody(
            item(1, "夜明けのテスト曲", "Aozora Band"),
            item(2, "夜明けのテスト曲", "Aozora Band")
        )
        val http = FakeHttp { url ->
            when {
                url.startsWith("https://api.amll.dev/v1/lyrics/search") -> LyricsHttpResponse(200, candidates)
                url.endsWith("id=1") -> LyricsHttpResponse(404, null)
                url.contains("/v1/lyrics/get") ->
                    LyricsHttpResponse(200, """{"data":{"lyrics":"<tt><body><div></div></body></tt>","format":"ttml"}}""")

                else -> null
            }
        }
        val (lookup, entry) = LyricsDiagnosedLookup.resolve(
            LyricsRequest.of("夜明けのテスト曲", "Aozora Band", 261_013L, listOf(LyricsProvider.AMLL)),
            LyricsProviderClient(http)
        )

        assertEquals(LyricsLookup.NotFound, lookup)
        val detail = entry.rows().first { it.first == LyricsProvider.AMLL }.second
        assertTrue(detail, detail.contains("候補1: 1 → HTTP 404"))
        assertTrue(detail, detail.contains("候補2: 2 → TTML 0行（歌詞なし）"))
        assertTrue(detail, detail.contains("候補2件すべて歌詞なし"))
    }
}
