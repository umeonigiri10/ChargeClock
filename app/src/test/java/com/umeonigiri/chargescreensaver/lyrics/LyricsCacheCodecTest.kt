package com.umeonigiri.chargescreensaver.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsCacheCodecTest {

    private val fetchedAt = 1_700_000_000_000L

    private val song = LyricsSong(
        synced = listOf(
            LyricLine(10_000L, "最初の行"),
            LyricLine(15_500L, "二番目の行 [注釈]")
        ),
        plain = "プレーン歌詞",
        instrumental = false,
        trackName = "曲名",
        artistName = "アーティスト",
        durationSec = 200,
        // v2.2.9: 取得日時はメタデータに保存されるので、往復比較では固定値を入れる。
        metadata = LyricsMetadata.forProvider(LyricsProvider.LRCLIB, fetchedAtMs = fetchedAt)
    )

    @Test
    fun `round trips a found song including timestamps`() {
        val entry = LyricsCacheEntry(1_700_000_000_000L, LyricsLookup.Found(song))
        val decoded = LyricsCacheCodec.decode(LyricsCacheCodec.encode(entry))
        assertEquals(entry, decoded)

        val decodedSong = (decoded!!.lookup as LyricsLookup.Found).song
        assertEquals(10_000L, decodedSong.synced[0].timeMs)
        assertEquals("二番目の行 [注釈]", decodedSong.synced[1].text)
        assertEquals("プレーン歌詞", decodedSong.plain)
        assertEquals("曲名", decodedSong.trackName)
        assertEquals(200, decodedSong.durationSec)
    }

    @Test
    fun `keeps interlude lines through the cache`() {
        // v1.3.2: 間奏（本文が空の行）も落とさずに保存・復元する
        val withInterlude = song.copy(
            synced = listOf(
                LyricLine(10_000L, "A"),
                LyricLine(15_000L, ""),
                LyricLine(20_000L, "B")
            )
        )
        val entry = LyricsCacheEntry(1_700_000_000_000L, LyricsLookup.Found(withInterlude))
        val decoded = LyricsCacheCodec.decode(LyricsCacheCodec.encode(entry))
        val synced = (decoded!!.lookup as LyricsLookup.Found).song.synced
        assertEquals(3, synced.size)
        assertEquals(15_000L, synced[1].timeMs)
        assertTrue(synced[1].isInterlude)
        assertEquals("B", synced[2].text)
    }

    @Test
    fun `rejects caches written before interludes were kept`() {
        // v1 のキャッシュは間奏を捨てているので捨てて取り直す
        assertNull(LyricsCacheCodec.decode("""{"v":1,"at":1,"status":"notfound"}"""))
        // v2 のキャッシュは単語のタイミングと提供元を持っていないので取り直す
        assertNull(LyricsCacheCodec.decode("""{"v":2,"at":1,"status":"notfound"}"""))
    }

    @Test
    fun `keeps word timings and the provider through the cache`() {
        val wordSong = song.copy(
            synced = listOf(
                LyricLine(
                    timeMs = 830L,
                    text = "光のうた",
                    endMs = 5_810L,
                    words = listOf(
                        WordTiming(830L, 1_210L, "光"),
                        WordTiming(1_210L, 1_540L, "な"),
                        WordTiming(1_540L, 2_170L, "らば")
                    )
                )
            ),
            provider = LyricsProvider.LRC_RED,
            metadata = LyricsMetadata.forProvider(LyricsProvider.LRC_RED, fetchedAtMs = fetchedAt)
        )
        val entry = LyricsCacheEntry(1_700_000_000_000L, LyricsLookup.Found(wordSong))
        val decoded = LyricsCacheCodec.decode(LyricsCacheCodec.encode(entry))
        assertEquals(entry, decoded)

        val restored = (decoded!!.lookup as LyricsLookup.Found).song
        assertEquals(LyricsProvider.LRC_RED, restored.provider)
        assertEquals(5_810L, restored.synced[0].endMs)
        assertEquals(3, restored.synced[0].words.size)
        assertEquals("らば", restored.synced[0].words[2].text)
        assertTrue(restored.attributionRequired)
    }

    @Test
    fun `cache key includes the provider order so settings changes refetch`() {
        val a = LyricsRequest.of("夜明けのテスト曲", "Aozora Band", 261_000L)
        val b = LyricsRequest.of(
            "夜明けのテスト曲",
            "Aozora Band",
            261_000L,
            providers = listOf(LyricsProvider.LRCLIB, LyricsProvider.LRC_RED)
        )
        assertEquals("夜明けのテスト曲|aozora band|261", a.key)
        assertEquals(a.key, b.key)
        assertNotEquals(a.cacheKey, b.cacheKey)
        assertTrue(b.cacheKey.endsWith("|LRCLIB,LRC_RED"))
    }

    @Test
    fun `round trips instrumental and not found entries`() {
        val instrumental = LyricsCacheEntry(
            5L,
            LyricsLookup.Found(LyricsSong(emptyList(), null, instrumental = true))
        )
        val decodedInstrumental = LyricsCacheCodec.decode(LyricsCacheCodec.encode(instrumental))
        assertTrue((decodedInstrumental!!.lookup as LyricsLookup.Found).song.instrumental)

        val notFound = LyricsCacheEntry(7L, LyricsLookup.NotFound)
        assertEquals(notFound, LyricsCacheCodec.decode(LyricsCacheCodec.encode(notFound)))
    }

    @Test
    fun `rejects broken or unknown cache data`() {
        assertNull(LyricsCacheCodec.decode(null))
        assertNull(LyricsCacheCodec.decode(""))
        assertNull(LyricsCacheCodec.decode("not json"))
        assertNull(LyricsCacheCodec.decode("""{"v":99,"at":1,"status":"found"}"""))
        assertNull(LyricsCacheCodec.decode("""{"v":1,"status":"found"}"""))
    }

    @Test
    fun `found entries last 30 days and misses only 3 days`() {
        val now = 1_000_000_000_000L
        val day = 24L * 60 * 60 * 1000
        val found = LyricsCacheEntry(now, LyricsLookup.Found(song))
        val missing = LyricsCacheEntry(now, LyricsLookup.NotFound)

        assertTrue(LyricsCacheCodec.isFresh(found, now + 29 * day))
        assertFalse(LyricsCacheCodec.isFresh(found, now + 31 * day))
        assertTrue(LyricsCacheCodec.isFresh(missing, now + 2 * day))
        assertFalse(LyricsCacheCodec.isFresh(missing, now + 4 * day))
        // 時計が戻ったときは使わない
        assertFalse(LyricsCacheCodec.isFresh(found, now - day))
    }

    @Test
    fun `file names are stable hex and differ per key`() {
        val a = LyricsCacheCodec.fileName("夜明けのテスト曲|aozora band|261")
        val b = LyricsCacheCodec.fileName("夜明けのテスト曲|aozora band|261")
        val c = LyricsCacheCodec.fileName("夜明けのテスト曲|aozora band|262")

        assertEquals(a, b)
        assertNotEquals(a, c)
        assertTrue(Regex("""^[0-9a-f]{64}\.json$""").matches(a))
    }

    @Test
    fun `request key ignores case and extra spaces but keeps duration`() {
        val request = LyricsRequest.of("  夜明けのテスト曲  ", " Aozora Band ", 261_400L)
        assertEquals("夜明けのテスト曲|aozora band|261", request.key)
        assertEquals(
            request.key,
            LyricsRequest.of("夜明けのテスト曲", "aozora band", 261_000L).key
        )
        assertNotEquals(
            request.key,
            LyricsRequest.of("夜明けのテスト曲", "aozora band", 262_000L).key
        )
        // 長さが分からない曲は 0 として検索フォールバックに回す
        assertEquals(0, LyricsRequest.of("曲", "人", 0L).durationSec)
    }

    @Test
    fun `builds encoded lrclib urls`() {
        val request = LyricsRequest.of("夜明けのテスト曲 & Blue", "Aozora Band", 261_000L)
        val get = LrclibUrls.getUrl(request)
        assertTrue(get.startsWith("https://lrclib.net/api/get?"))
        assertTrue(get.contains("track_name=%E5%A4%9C%E6%98%8E%E3%81%91%E3%81%AE%E3%83%86%E3%82%B9%E3%83%88%E6%9B%B2%20%26%20Blue"))
        assertTrue(get.contains("duration=261"))
        assertTrue(LrclibUrls.searchUrl(request).startsWith("https://lrclib.net/api/search?"))
        // アプリ名が分かる User-Agent を送る（LRCLIB の推奨）
        assertTrue(LrclibUrls.USER_AGENT.contains("ChargeClock"))
    }

    // ------------------------------------------------ v1.9.12 背景ボーカル

    @Test
    fun `keeps background vocals and their timings through the cache`() {
        // 依頼：「背景ボーカルを識別し、それぞれのタイミングで同期させたい」。
        val withBackground = song.copy(
            synced = listOf(
                LyricLine(
                    timeMs = 47_481L,
                    text = "And, we bring the light right home",
                    endMs = 53_664L,
                    words = listOf(
                        WordTiming(47_481L, 48_000L, "So, "),
                        WordTiming(48_000L, 53_664L, "we bring the light right home")
                    ),
                    background = listOf(
                        LyricLine(
                            timeMs = 50_784L,
                            text = "(We bring the light right home)",
                            endMs = 53_664L,
                            words = listOf(
                                WordTiming(50_784L, 51_000L, "(We "),
                                WordTiming(51_000L, 53_664L, "bring the light right home)")
                            ),
                            role = LyricRole.BACKGROUND
                        )
                    )
                )
            )
        )
        val entry = LyricsCacheEntry(1_700_000_000_000L, LyricsLookup.Found(withBackground))
        val decoded = LyricsCacheCodec.decode(LyricsCacheCodec.encode(entry))
        assertEquals(entry, decoded)

        val line = (decoded!!.lookup as LyricsLookup.Found).song.synced.single()
        assertEquals(1, line.background.size)
        val bg = line.background.single()
        assertEquals(LyricRole.BACKGROUND, bg.role)
        assertEquals("(We bring the light right home)", bg.text)
        assertEquals(50_784L, bg.timeMs)
        assertEquals(53_664L, bg.endMs)
        assertEquals(2, bg.words.size)
        assertEquals(51_000L, bg.words[1].startMs)
    }

    @Test
    fun `rejects v3 and v4 caches after the v5 matching upgrade`() {
        // v2.1.6 の厳格な一致判定への移行に伴い、v3・v4 は再取得する。
        // （v3 は背景ボーカル、v4 は新しい一致確認の前の形式。現在は v5 のみ読む。）
        val v3 = """
            {"v":3,"at":1700000000000,"status":"notfound"}
        """.trimIndent()
        val v4 = """
            {"v":4,"at":1700000000000,"status":"notfound"}
        """.trimIndent()

        assertNull(LyricsCacheCodec.decode(v3))
        assertNull(LyricsCacheCodec.decode(v4))
    }

    @Test
    fun `writes background vocals without changing lines that have none`() {
        // 背景ボーカルの無い曲の保存は、v3 と変わらない形（無駄に大きくなさない）。
        // v2.1.6 で v5、v2.2.9 で v6（meta）、v2.3.0 で v7（ETag）。
        val encoded = LyricsCacheCodec.encode(
            LyricsCacheEntry(1_700_000_000_000L, LyricsLookup.Found(song))
        )
        assertFalse(encoded.contains("\"b\""))
        assertTrue(encoded.contains("\"v\":7"))
        // ETag の無い曲には etag を書かない。
        assertFalse(encoded.contains("\"etag\""))
    }

    // ------------------------------------------------ v2.3.0 ETag（キャッシュ v7）

    @Test
    fun `round trips the Unison etag including a weak etag`() {
        val unisonSong = song.copy(
            provider = LyricsProvider.UNISON,
            metadata = LyricsMetadata.forProvider(LyricsProvider.UNISON, fetchedAtMs = fetchedAt).copy(
                songId = "VIDEO_ID_SAMPLE",
                providerUrl = "https://unison.betterlyrics.org/song/VIDEO_ID_SAMPLE",
                submitter = "サンプル投稿者",
                submitterUrl = "https://unison.betterlyrics.org/curator/KEY_SAMPLE",
                etag = "W/\"abc123\""
            )
        )
        val entry = LyricsCacheEntry(fetchedAt, LyricsLookup.Found(unisonSong))
        val encoded = LyricsCacheCodec.encode(entry)
        assertTrue(encoded.contains("\"etag\":\"W/\\\"abc123\\\"\""))
        val decoded = LyricsCacheCodec.decode(encoded)
        assertEquals(entry, decoded)
        val meta = (decoded!!.lookup as LyricsLookup.Found).song.metadata
        assertEquals("W/\"abc123\"", meta.etag)
    }

    @Test
    fun `reads a v6 cache without etag`() {
        // v2.2.9 の v6 キャッシュ（meta あり・etag なし）はそのまま読める。
        val v6 = """
            {"v":6,"at":1700000000000,"status":"found","song":{"instrumental":false,
             "synced":[{"t":10000,"x":"一行目"}],"plain":"","track":"曲名","artist":"アーティスト",
             "duration":200,"provider":"UNISON","meta":{"songId":"VIDEO_ID_SAMPLE",
             "providerUrl":"https://unison.betterlyrics.org/song/VIDEO_ID_SAMPLE","submitter":"投稿者",
             "submitterUrl":"https://unison.betterlyrics.org/curator/KEY_SAMPLE","fetchedAt":1700000000000,
             "licenseStatus":"ATTRIBUTION_REQUIRED"}}}
        """.trimIndent()
        val decoded = LyricsCacheCodec.decode(v6)
        assertEquals(fetchedAt, decoded?.fetchedAtMs)
        val meta = (decoded!!.lookup as LyricsLookup.Found).song.metadata
        assertEquals("投稿者", meta.submitter)
        assertNull(meta.etag)
        assertTrue(LyricsCacheCodec.isFresh(decoded, fetchedAt + 1_000L))
    }

    @Test
    fun `rejects cached lrcmux results from excluded sources`() {
        // v2.3.0: KuGou 等（削除済み3社相当）の由来で保存されていた lrcmux の旧キャッシュは読み捨てる。
        fun lrcMuxCache(sourceName: String, sourceUrl: String): String {
            val cached = LyricsSong(
                synced = listOf(LyricLine(10_000L, "一行目")),
                plain = null,
                instrumental = false,
                trackName = "曲名",
                artistName = "アーティスト",
                provider = LyricsProvider.LRCMUX,
                metadata = LyricsMetadata.forProvider(LyricsProvider.LRCMUX, fetchedAtMs = fetchedAt).copy(
                    sourceName = sourceName,
                    providerUrl = sourceUrl
                )
            )
            return LyricsCacheCodec.encode(LyricsCacheEntry(fetchedAt, LyricsLookup.Found(cached)))
        }

        assertNull(LyricsCacheCodec.decode(lrcMuxCache("KuGou", "https://kugou.com")))
        assertNull(LyricsCacheCodec.decode(lrcMuxCache("QQ Music", "https://y.qq.com")))
        assertNull(LyricsCacheCodec.decode(lrcMuxCache("NetEase", "https://music.163.com")))
        // Deezer は残す。
        val deezer = LyricsCacheCodec.decode(lrcMuxCache("Deezer", "https://www.deezer.com"))
        assertEquals("Deezer", (deezer!!.lookup as LyricsLookup.Found).song.metadata.sourceName)

        // メモリ上のキャッシュも、除外対象の lrcmux はヒットに使わない。
        val excludedSong = LyricsSong(
            synced = listOf(LyricLine(10_000L, "一行目")),
            plain = null,
            instrumental = false,
            provider = LyricsProvider.LRCMUX,
            metadata = LyricsMetadata.forProvider(LyricsProvider.LRCMUX, fetchedAtMs = fetchedAt).copy(
                sourceName = "KuGou"
            )
        )
        assertFalse(
            LyricsCacheCodec.isFresh(
                LyricsCacheEntry(fetchedAt, LyricsLookup.Found(excludedSong)),
                fetchedAt + 1_000L
            )
        )
    }
}
