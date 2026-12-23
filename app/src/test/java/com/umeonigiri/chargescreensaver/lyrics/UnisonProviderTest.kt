package com.umeonigiri.chargescreensaver.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 試験追加: Unison（unison.betterlyrics.org）からの歌詞取得。
 *
 * 本物のサイトへは行かず、[LyricsHttp] を差し替えて URL ごとに決めた応答を返す。
 * 応答の形は 2026-12-12 に実際の API で確認したもの
 * （`/lyrics/search` と `/lyrics/{id}`。検索結果に歌詞本文が入っていることが多い）。
 */
class UnisonProviderTest {

    private class FakeHttp(private val handler: (String) -> LyricsHttpResponse?) : LyricsHttp {
        val urls = mutableListOf<String>()

        override fun get(url: String, headers: Map<String, String>): LyricsHttpResponse? {
            urls += url
            return handler(url)
        }
    }

    private val request = LyricsRequest.of("Sample Track", "音羽テスト", 324_000L)

    private fun searchBody(vararg items: String): String =
        """{"success":true,"data":[${items.joinToString(",")}]}"""

    private fun item(id: Long, title: String, artist: String, lyrics: String?, format: String = "ttml"): String =
        """{"id":$id,"videoId":"abc123","song":"$title","artist":"$artist","album":"$title",
           "isrc":"JPPC01900000","lyrics":${if (lyrics == null) "null" else quote(lyrics)},
           "format":"$format","syncType":"richsync","language":"ja"}"""

    private fun lyricsBody(id: Long, lyrics: String, format: String = "ttml"): String =
        """{"success":true,"data":{"id":$id,"song":"Sample Track","artist":"音羽テスト",
           "lyrics":${quote(lyrics)},"format":"$format","syncType":"richsync"}}"""

    private fun quote(text: String): String =
        "\"" + text.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + "\""

    /** 単語（`<span>`）つきの最小の TTML。 */
    private val wordTtml = """
        <tt xmlns="http://www.w3.org/ns/ttml" xmlns:ttm="http://www.w3.org/ns/ttml#metadata"><body dur="05:24.000">
        <div begin="00:30.000" end="05:24.000">
        <p begin="00:30.000" end="00:35.000" ttm:agent="v1"><span begin="00:30.000" end="00:31.000">君</span><span begin="00:31.000" end="00:32.000">と</span><span begin="00:32.000" end="00:35.000">僕</span></p>
        </div></body></tt>
    """.trimIndent()

    // ------------------------------------------------------------ 検索の読み取り

    @Test
    fun `search reads entries with inline lyrics`() {
        val entries = UnisonResponseParser.parseSearch(
            searchBody(item(1584, "Sample Track", "音羽テスト", wordTtml))
        )
        assertEquals(1, entries.size)
        val entry = entries[0]
        assertEquals("1584", entry.id)
        assertEquals("Sample Track", entry.title)
        assertEquals("音羽テスト", entry.artist)
        assertEquals("ttml", entry.format)
        assertTrue(entry.lyrics!!.startsWith("<tt"))
    }

    @Test
    fun `search without success flag reads nothing`() {
        assertTrue(UnisonResponseParser.parseSearch("""{"success":false,"data":[]}""").isEmpty())
        assertTrue(UnisonResponseParser.parseSearch("not json").isEmpty())
        assertTrue(UnisonResponseParser.parseSearch(null).isEmpty())
    }

    // ------------------------------------------------------------ 採用

    @Test
    fun `adopts inline lyrics without a second request`() {
        val http = FakeHttp({ url ->
            when {
                url.startsWith("https://unison.betterlyrics.org/lyrics/search") ->
                    LyricsHttpResponse(200, searchBody(item(1584, "Sample Track", "音羽テスト", wordTtml)))

                else -> null
            }
        })
        val client = LyricsProviderClient(http)
        val lookup = client.fetch(LyricsProvider.UNISON, request)
        val song = (lookup as LyricsLookup.Found).song
        assertEquals(LyricsProvider.UNISON, song.provider)
        assertTrue(song.hasSynced)
        assertTrue(song.synced.any { it.hasWordTiming })
        assertEquals("Sample Track", song.trackName)
        // 検索結果に本文が入っているので、歌詞を取りに行く2回目の通信は無い。
        assertEquals(1, http.urls.size)
    }

    @Test
    fun `fetches lyrics by id when search entry has no body`() {
        val http = FakeHttp({ url ->
            when {
                url.startsWith("https://unison.betterlyrics.org/lyrics/search") ->
                    LyricsHttpResponse(200, searchBody(item(1584, "Sample Track", "音羽テスト", null)))

                url == "https://unison.betterlyrics.org/lyrics/1584" ->
                    LyricsHttpResponse(200, lyricsBody(1584, wordTtml))

                else -> null
            }
        })
        val client = LyricsProviderClient(http)
        val lookup = client.fetch(LyricsProvider.UNISON, request)
        val song = (lookup as LyricsLookup.Found).song
        assertTrue(song.hasSynced)
        assertEquals(2, http.urls.size)
        assertEquals("https://unison.betterlyrics.org/lyrics/1584", http.urls[1])
    }

    @Test
    fun `no candidates is not found`() {
        val http = FakeHttp({ LyricsHttpResponse(200, """{"success":true,"data":[]}""") })
        val client = LyricsProviderClient(http)
        assertEquals(LyricsLookup.NotFound, client.fetch(LyricsProvider.UNISON, request))
    }

    @Test
    fun `search http error is unavailable`() {
        val http = FakeHttp({ LyricsHttpResponse(500, "") })
        val client = LyricsProviderClient(http)
        assertEquals(LyricsLookup.Unavailable, client.fetch(LyricsProvider.UNISON, request))
    }

    @Test
    fun `communication failure is unavailable`() {
        val http = FakeHttp({ null })
        val client = LyricsProviderClient(http)
        assertEquals(LyricsLookup.Unavailable, client.fetch(LyricsProvider.UNISON, request))
    }

    @Test
    fun `plain lyrics come back as an unsynced song`() {
        val http = FakeHttp({ url ->
            when {
                url.startsWith("https://unison.betterlyrics.org/lyrics/search") ->
                    LyricsHttpResponse(200, searchBody(item(1584, "Sample Track", "音羽テスト", "歌詞の本文", format = "text")))

                else -> null
            }
        })
        val client = LyricsProviderClient(http)
        val attempt = client.attempt(LyricsProvider.UNISON, request)
        val song = (attempt.lookup as LyricsLookup.Found).song
        assertEquals(LyricsTraceStatus.UNSYNCED, attempt.status)
        assertTrue(!song.hasSynced)
        assertEquals("歌詞の本文", song.plain)
    }

    @Test
    fun `diagnostics steps mention the adopted id`() {
        val http = FakeHttp({ url ->
            when {
                url.startsWith("https://unison.betterlyrics.org/lyrics/search") ->
                    LyricsHttpResponse(200, searchBody(item(1584, "Sample Track", "音羽テスト", wordTtml)))

                else -> null
            }
        })
        val client = LyricsProviderClient(http)
        val attempt = client.attempt(LyricsProvider.UNISON, request)
        assertEquals(LyricsTraceStatus.ADOPTED, attempt.status)
        assertTrue(attempt.steps.any { it.contains("1584") })
    }

    @Test
    fun `parseLyrics reads body and format`() {
        val parsed = UnisonResponseParser.parseLyrics(lyricsBody(1584, wordTtml))
        assertEquals("ttml", parsed!!.second)
        assertTrue(parsed.first.startsWith("<tt"))
        assertNull(UnisonResponseParser.parseLyrics("""{"success":true,"data":{"id":1}}"""))
    }
}
