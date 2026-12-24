package com.umeonigiri.chargescreensaver.lyrics

import com.umeonigiri.chargescreensaver.BuildConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 提供元ごとの取得（検索 → 歌詞）を、本物のサイトへ行かずに検証する。
 * 通信は [LyricsHttp] を差し替えて、URL ごとに決めた応答を返す。
 */
class LyricsProviderClientTest {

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

    private val lrcRedSearch = """
        {"hits":[
          {"isrc":"JPU902304046","title":"夜明けのテスト曲 - Demo Version","artist":"Aozora Band","duration":248.523},
          {"isrc":"JPP301900716","title":"夜明けのテスト曲","artist":"Aozora Band","duration":261.013}
        ],"next":null}
    """.trimIndent()

    private val ttml = """
        <tt xmlns="http://www.w3.org/ns/ttml"><body><div>
          <p begin="0.789" end="5.392"><span begin="0.789" end="1.254">光</span><span begin="1.254" end="1.690">の</span><span begin="1.690" end="2.430">しずく</span></p>
          <p begin="8.159" end="14.150"><span begin="8.159" end="8.972">夜風</span><span begin="8.972" end="9.812">が歌う</span></p>
        </div></body></tt>
    """.trimIndent()

    @Test
    fun `lrc_red searches then fetches the ttml of the best hit`() {
        val http = FakeHttp { url ->
            when {
                url.startsWith("https://lrc.red/search.json") -> LyricsHttpResponse(200, lrcRedSearch)
                url.startsWith("https://lrc.red/s/JPP301900716.ttml") -> LyricsHttpResponse(200, ttml)
                else -> null
            }
        }
        val result = LyricsProviderClient(http).fetch(LyricsProvider.LRC_RED, request)

        assertTrue(result is LyricsLookup.Found)
        val song = (result as LyricsLookup.Found).song
        assertEquals(LyricsProvider.LRC_RED, song.provider)
        assertEquals("Lyrics by lrc.red", song.attributionLabel)
        assertTrue(song.attributionRequired)
        assertEquals(2, song.synced.size)
        assertEquals("光のしずく", song.synced[0].text)
        assertEquals(3, song.synced[0].words.size)
        assertEquals("夜明けのテスト曲", song.trackName)

        // 検索語は「曲名 アーティスト」をURLエンコードしたもの
        assertTrue(http.urls[0].contains("q=%E5%A4%9C%E6%98%8E%E3%81%91%E3%81%AE%E3%83%86%E3%82%B9%E3%83%88%E6%9B%B2%20Aozora%20Band"))
        // 「- From THE FIRST TAKE」ではなく、完全一致の ISRC を取りに行く
        assertEquals(2, http.urls.size)
        assertTrue(http.urls[1].endsWith("/s/JPP301900716.ttml"))
    }

    @Test
    fun `lrc_red returns not found without ttml when no hit matches`() {
        val http = FakeHttp { url ->
            LyricsHttpResponse(200, """{"hits":[{"isrc":"X1","title":"全然ちがう曲","artist":"だれか","duration":200.0}]}""")
        }
        val result = LyricsProviderClient(http).fetch(LyricsProvider.LRC_RED, request)
        assertEquals(LyricsLookup.NotFound, result)
        assertEquals(1, http.urls.size)
    }

    @Test
    fun `server errors are unavailable so the next play retries`() {
        val http = FakeHttp { LyricsHttpResponse(500, "boom") }
        assertEquals(
            LyricsLookup.Unavailable,
            LyricsProviderClient(http).fetch(LyricsProvider.LRC_RED, request)
        )
        val offline = FakeHttp { null }
        assertEquals(
            LyricsLookup.Unavailable,
            LyricsProviderClient(offline).fetch(LyricsProvider.AMLL, request)
        )
    }

    @Test
    fun `lrclib keeps the existing direct lookup and tags its provider`() {
        val body = """
            {"trackName":"夜明けのテスト曲","artistName":"Aozora Band","duration":261.0,
             "instrumental":false,"plainLyrics":"plain","syncedLyrics":"[00:01.43]光のしずく"}
        """.trimIndent()
        val http = FakeHttp { LyricsHttpResponse(200, body) }
        val song = (LyricsProviderClient(http).fetch(LyricsProvider.LRCLIB, request) as LyricsLookup.Found).song
        assertEquals(LyricsProvider.LRCLIB, song.provider)
        assertEquals("Lyrics by LRCLIB", song.attributionLabel)
        assertEquals(1, song.synced.size)
        assertTrue(http.urls.single().startsWith("https://lrclib.net/api/get?"))
    }

    @Test
    fun `user agent carries the app name and this version`() {
        // plan: User-Agent は versionName 連動（v1.6.0）。版を上げるときにこのテストも直さなくて済むよう、
        // 固定文字列ではなく BuildConfig.VERSION_NAME と突き合わせる（v1.6.3）。
        assertTrue(LyricsApi.USER_AGENT.startsWith("ChargeClock/${BuildConfig.VERSION_NAME} "))
        assertTrue(LyricsApi.USER_AGENT.contains("github.com/umeonigiri10/ChargeClock"))
        assertEquals(BuildConfig.LYRICS_CONTACT_EMAIL.trim(), LyricsApi.CONTACT_EMAIL)
        // v2.3.0: 公開用の連絡先メールを既定値にしている。
        if (System.getenv("LYRICS_CONTACT_EMAIL").isNullOrBlank()) {
            assertEquals("umeonigiri334@gmail.com", LyricsApi.CONTACT_EMAIL)
            assertTrue(LyricsApi.USER_AGENT.contains("umeonigiri334@gmail.com"))
        }
        assertEquals(LyricsApi.USER_AGENT_PLAIN, LyricsApi.userAgentWithContact(""))
        assertTrue(LyricsApi.userAgentWithContact("contact@example.invalid").contains("; contact@example.invalid)"))
    }

    @Test
    fun `blank title does not touch the network`() {
        val http = FakeHttp { LyricsHttpResponse(200, "{}") }
        assertEquals(
            LyricsLookup.NotFound,
            LyricsProviderClient(http).fetch(LyricsProvider.LRC_RED, LyricsRequest.of("", "", 0L))
        )
        assertNull(http.urls.firstOrNull())
    }

    // ------------------------------------------------------------ 邦楽のローマ字歌詞（v1.6.5）

    /** 実際の LRCLIB の応答（仮歌のテスト の `/api/get` はローマ字だけを返す）。 */
    private val senbonzakuraRomaji = """
        {"trackName":"仮歌のテスト","artistName":"テスト歌手","duration":245.0,
         "instrumental":false,"plainLyrics":null,
         "syncedLyrics":"[00:31.91] Kore wa tesuto-you no uta desu\n[00:34.80] Kore wa kari no kashi desu"}
    """.trimIndent()

    private val senbonzakuraSearch = """
        [
          {"trackName":"仮歌のテスト","artistName":"テスト歌手","duration":244.0,
           "instrumental":false,"plainLyrics":null,
           "syncedLyrics":"[00:31.91] Kore wa tesuto-you no uta desu"},
          {"trackName":"仮歌のテスト","artistName":"作者テスト/テスト歌手","duration":244.0,
           "instrumental":false,"plainLyrics":null,
           "syncedLyrics":"[00:32.37] テスト用に作った仮歌詞\n[00:35.42] サンプル 仮の歌詞です"}
        ]
    """.trimIndent()

    @Test
    fun `lrclib rejects a romaji direct hit and takes the japanese candidate from search`() {
        val http = FakeHttp { url ->
            when {
                url.startsWith("https://lrclib.net/api/get") -> LyricsHttpResponse(200, senbonzakuraRomaji)
                url.startsWith("https://lrclib.net/api/search") -> LyricsHttpResponse(200, senbonzakuraSearch)
                else -> null
            }
        }

        val attempt = LyricsProviderClient(http).attempt(
            LyricsProvider.LRCLIB,
            LyricsRequest.of("仮歌のテスト", "テスト歌手", 244_000L)
        )
        val song = (attempt.lookup as LyricsLookup.Found).song

        assertEquals("テスト用に作った仮歌詞", song.synced[0].text)
        assertEquals(LyricsTraceStatus.ADOPTED, attempt.status)
        assertTrue(attempt.steps.toString(), attempt.steps.any { it.contains("ローマ字のみのため不採用") })
        assertTrue(attempt.steps.toString(), attempt.steps.any { it.contains("ローマ字のみ 1件を除外") })
        assertTrue(attempt.steps.toString(), attempt.steps.any { it.contains("検索で採用") })
        // 直引き（get）→ 検索（search）の2回だけ
        assertEquals(2, http.urls.size)
    }

    @Test
    fun `lrclib gives up when every candidate is romaji only`() {
        val romajiSearch = """
            [
              {"trackName":"仮歌のテスト","artistName":"テスト歌手","duration":244.0,
               "instrumental":false,"plainLyrics":null,
               "syncedLyrics":"[00:31.91] Kore wa tesuto-you no uta desu"},
              {"trackName":"仮歌のテスト","artistName":"テスト歌手","duration":289.0,
               "instrumental":false,"plainLyrics":"Kore wa kari no kashi desu","syncedLyrics":null}
            ]
        """.trimIndent()
        val http = FakeHttp { url ->
            when {
                url.startsWith("https://lrclib.net/api/get") -> LyricsHttpResponse(404, null)
                url.startsWith("https://lrclib.net/api/search") -> LyricsHttpResponse(200, romajiSearch)
                else -> null
            }
        }

        val attempt = LyricsProviderClient(http).attempt(
            LyricsProvider.LRCLIB,
            LyricsRequest.of("仮歌のテスト", "テスト歌手", 244_000L)
        )

        assertEquals(LyricsLookup.NotFound, attempt.lookup)
        assertTrue(attempt.steps.toString(), attempt.steps.any { it.contains("ローマ字のみ 2件を除外") })
        assertTrue(attempt.steps.toString(), attempt.steps.any { it.contains("一致候補なし（日本語の歌詞なし）") })
    }

    @Test
    fun `lrclib keeps english and korean lyrics for foreign songs`() {
        val english = """
            {"trackName":"Test Song","artistName":"Test Artist","duration":267.0,
             "instrumental":false,"plainLyrics":null,
             "syncedLyrics":"[00:33.44] Shine on the screen\n[00:36.18] This is a sample line for test"}
        """.trimIndent()
        val englishHttp = FakeHttp { LyricsHttpResponse(200, english) }
        val englishSong = (LyricsProviderClient(englishHttp).fetch(
            LyricsProvider.LRCLIB,
            LyricsRequest.of("Test Song", "Test Artist", 267_000L)
        ) as LyricsLookup.Found).song
        assertEquals("Shine on the screen", englishSong.synced[0].text)
        // 洋楽はそのまま通す（検索へ回さない）
        assertEquals(1, englishHttp.urls.size)

        val korean = """
            {"trackName":"테스트곡","artistName":"테스트가수","duration":275.0,
             "instrumental":false,"plainLyrics":null,
             "syncedLyrics":"[00:18.20] 테스트 문장"}
        """.trimIndent()
        val koreanSong = (LyricsProviderClient(FakeHttp { LyricsHttpResponse(200, korean) }).fetch(
            LyricsProvider.LRCLIB,
            LyricsRequest.of("테스트곡", "테스트가수", 275_000L)
        ) as LyricsLookup.Found).song
        assertEquals("테스트 문장", koreanSong.synced[0].text)
    }

    @Test
    fun `lrclib prefers japanese lyrics for an english title by a japanese artist`() {
        // 曲名は英語、アーティストは日本語の例。
        val romaji = """
            {"trackName":"Sample Track","artistName":"音羽テスト","duration":337.0,
             "instrumental":false,"plainLyrics":null,
             "syncedLyrics":"[00:42.06] Kore wa tesuto no uta desu\n[00:45.23] Sore ga seikai desu"}
        """.trimIndent()
        val search = """
            [
              {"trackName":"Sample Track","artistName":"音羽テスト","duration":337.0,
               "instrumental":false,"plainLyrics":null,
               "syncedLyrics":"[00:42.06] Kore wa tesuto no uta desu"},
              {"trackName":"Sample Track","artistName":"音羽テスト","duration":336.0,
               "instrumental":false,"plainLyrics":null,
               "syncedLyrics":"[00:42.06] これはテストの歌です"}
            ]
        """.trimIndent()
        val http = FakeHttp { url ->
            when {
                url.startsWith("https://lrclib.net/api/get") -> LyricsHttpResponse(200, romaji)
                url.startsWith("https://lrclib.net/api/search") -> LyricsHttpResponse(200, search)
                else -> null
            }
        }

        val song = (LyricsProviderClient(http).fetch(
            LyricsProvider.LRCLIB,
            LyricsRequest.of("Sample Track", "音羽テスト", 336_000L)
        ) as LyricsLookup.Found).song
        assertEquals("これはテストの歌です", song.synced[0].text)
    }

    @Test
    fun `lrclib keeps the romaji hit when an english title by a japanese artist has no japanese lyrics`() {
        // 全編英語詞の楽曲などを消さないため、日本語の候補が無ければ直引きの結果を使う。
        val romaji = """
            {"trackName":"Sample Track","artistName":"音羽テスト","duration":337.0,
             "instrumental":false,"plainLyrics":null,
             "syncedLyrics":"[00:42.06] Kore wa tesuto no uta desu"}
        """.trimIndent()
        val search = """
            [
              {"trackName":"Sample Track","artistName":"音羽テスト","duration":337.0,
               "instrumental":false,"plainLyrics":null,
               "syncedLyrics":"[00:42.06] Kore wa tesuto no uta desu"}
            ]
        """.trimIndent()
        val http = FakeHttp { url ->
            when {
                url.startsWith("https://lrclib.net/api/get") -> LyricsHttpResponse(200, romaji)
                url.startsWith("https://lrclib.net/api/search") -> LyricsHttpResponse(200, search)
                else -> null
            }
        }

        val song = (LyricsProviderClient(http).fetch(
            LyricsProvider.LRCLIB,
            LyricsRequest.of("Sample Track", "音羽テスト", 336_000L)
        ) as LyricsLookup.Found).song
        assertEquals("Kore wa tesuto no uta desu", song.synced[0].text)
        assertEquals(2, http.urls.size)
    }

    @Test
    fun `lrclib passes instrumentals of a japanese title`() {
        val body = """
            {"trackName":"仮歌のテスト","artistName":"テスト歌手","duration":244.0,
             "instrumental":true,"plainLyrics":null,"syncedLyrics":null}
        """.trimIndent()
        val http = FakeHttp { LyricsHttpResponse(200, body) }
        val song = (LyricsProviderClient(http).fetch(
            LyricsProvider.LRCLIB,
            LyricsRequest.of("仮歌のテスト", "テスト歌手", 244_000L)
        ) as LyricsLookup.Found).song
        assertTrue(song.instrumental)
        assertTrue(!LyricsLanguageFilter.rejects(song, LyricsLanguageFilter.SongLocale.JAPANESE_TITLE))
    }

    @Test
    fun `a romaji ttml from another provider is rejected for a japanese title`() {
        val searchBody = """
            {"status":200,"data":{"items":[
              {"id":42,"musicNames":["仮歌のテスト"],"artistNames":["テスト歌手"],"albumNames":[],
               "ncmMusicIds":[],"qqMusicIds":[],"appleMusicIds":[],"spotifyIds":[],"isrcs":[]}
            ],"pagination":{"page":1,"pageSize":50,"total":1,"totalPages":1,"hasMore":false}}}
        """.trimIndent()
        val ttml = """
            <tt><body><div><p begin="31.9" end="35.0"><span begin="31.9" end="35.0">Kore wa tesuto-you no uta desu</span></p></div></body></tt>
        """.trimIndent()
        val lyricsJson = "{\"status\":200,\"data\":{\"id\":42,\"format\":\"ttml\",\"lyrics\":\"" +
            ttml.replace("\n", " ").replace("\"", "\\\"") + "\"}}"
        val http = FakeHttp { url ->
            when {
                url.startsWith("https://api.amll.dev/v1/lyrics/search") -> LyricsHttpResponse(200, searchBody)
                url.startsWith("https://api.amll.dev/v1/lyrics/get") -> LyricsHttpResponse(200, lyricsJson)
                else -> null
            }
        }

        val attempt = LyricsProviderClient(http).attempt(
            LyricsProvider.AMLL,
            LyricsRequest.of("仮歌のテスト", "テスト歌手", 244_000L)
        )

        assertEquals(LyricsLookup.NotFound, attempt.lookup)
        assertEquals(LyricsTraceStatus.NOT_FOUND, attempt.status)
        assertTrue(attempt.steps.toString(), attempt.steps.any { it.contains("ローマ字のみのため不採用（邦楽）") })
    }

    // ------------------------------------------------------------ 翻訳混在の歌詞（v2.3.4）

    private val bilingualSynced = listOf(
        "[00:01.37] テスト用に作った仮歌詞",
        "[00:01.37] Đây là bài hát thử nghiệm",
        "[00:04.04] サンプル 仮の歌詞です",
        "[00:04.04] Nếu xuyên qua, ta sẽ tiến gần hơn",
        "[00:06.68] 光のしずくが落ちてくる",
        "[00:06.68] Nhắm mắt lại và chạm vào",
        "[00:09.42] 遠い空の向こうまで",
        "[00:09.42] Cùng hình dạng, cùng nhiệt độ cơ thể",
        "[00:14.65] 今日も一歩ずつ歩いていく",
        "[00:14.65] Tôi thì không được, còn kẻ kia thì ổn sao?"
    ).joinToString("\\n")

    private val pureSynced = listOf(
        "[00:01.07] テスト用に作った仮歌詞",
        "[00:03.84] サンプル 仮の歌詞です",
        "[00:06.56] 光のしずくが落ちてくる",
        "[00:09.16] 遠い空の向こうまで",
        "[00:14.41] 今日も一歩ずつ歩いていく",
        "[00:16.80] 風がそっと頬をなでる",
        "[00:19.94] 明日はもっと晴れるかな",
        "[00:22.62] 小さな声で歌ってみる"
    ).joinToString("\\n")

    @Test
    fun `lrclib rejects a bilingual get hit and takes the pure japanese candidate from search`() {
        // /api/get がベトナム語訳併記の候補を返しても、/api/search に純日本語の候補があればそちらを選ぶ。
        val getBody = """{"id":100001,"trackName":"仮歌のテスト","artistName":"テスト歌手","duration":227.0,"instrumental":false,"plainLyrics":null,"syncedLyrics":"$bilingualSynced"}"""
        val searchBody = """[
            {"id":100001,"trackName":"仮歌のテスト","artistName":"テスト歌手","duration":227.0,"instrumental":false,"plainLyrics":null,"syncedLyrics":"$bilingualSynced"},
            {"id":100002,"trackName":"仮歌のテスト","artistName":"テスト歌手","duration":227.67,"instrumental":false,"plainLyrics":null,"syncedLyrics":"$pureSynced"}
        ]""".trimIndent()
        val http = FakeHttp { url ->
            when {
                url.startsWith("https://lrclib.net/api/get") -> LyricsHttpResponse(200, getBody)
                url.startsWith("https://lrclib.net/api/search") -> LyricsHttpResponse(200, searchBody)
                else -> null
            }
        }

        val attempt = LyricsProviderClient(http).attempt(
            LyricsProvider.LRCLIB,
            LyricsRequest.of("仮歌のテスト", "テスト歌手", 227_000L)
        )
        val song = (attempt.lookup as LyricsLookup.Found).song

        assertEquals("テスト用に作った仮歌詞", song.synced[0].text)
        assertTrue(song.synced.none { it.text.contains("Đây") })
        assertEquals(LyricsTraceStatus.ADOPTED, attempt.status)
        val steps = attempt.steps.toString()
        assertTrue(steps, attempt.steps.any { it.contains("翻訳混在のため日本語行のみ採用") })
        assertTrue(steps, attempt.steps.any { it.contains("翻訳混在 1件を除外") })
        assertTrue(steps, attempt.steps.any { it.contains("検索で採用") })
    }

    @Test
    fun `lrclib extracts the japanese lines when only a bilingual candidate exists`() {
        val searchBody = """[
            {"id":100001,"trackName":"仮歌のテスト","artistName":"テスト歌手","duration":227.0,"instrumental":false,"plainLyrics":null,"syncedLyrics":"$bilingualSynced"}
        ]""".trimIndent()
        val http = FakeHttp { url ->
            when {
                url.startsWith("https://lrclib.net/api/get") -> LyricsHttpResponse(404, null)
                url.startsWith("https://lrclib.net/api/search") -> LyricsHttpResponse(200, searchBody)
                else -> null
            }
        }

        val attempt = LyricsProviderClient(http).attempt(
            LyricsProvider.LRCLIB,
            LyricsRequest.of("仮歌のテスト", "テスト歌手", 227_000L)
        )
        val song = (attempt.lookup as LyricsLookup.Found).song

        assertEquals(5, song.synced.size)
        assertFalse(song.synced.any { it.text.contains("Đây") })
        assertEquals("テスト用に作った仮歌詞", song.synced[0].text)
        assertTrue(attempt.steps.toString(), attempt.steps.any { it.contains("翻訳混在の外国語行を除外して採用 1件") })
    }
}
