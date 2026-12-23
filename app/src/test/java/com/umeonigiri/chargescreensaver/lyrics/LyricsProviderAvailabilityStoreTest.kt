package com.umeonigiri.chargescreensaver.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * v2.2.7: 歌詞提供元の確認状態キャッシュ（LyricProviderAvailabilityStore）。
 *
 *  - AVAILABLE は30日、NOT_FOUND は3日で期限切れになる。
 *  - UNKNOWN / CHECKING は保存されない（ディスクにも書き出されない）。
 *  - 保存した結果は次のインスタンス（アプリ再起動相当）でも読み戻せる。
 */
class LyricsProviderAvailabilityStoreTest {

    private val dayMs = 24L * 60 * 60 * 1000
    private val song = "夜明けのテスト曲|aozora band|261"

    private fun newDir(): File = Files.createTempDirectory("availability-test").toFile()

    @Test
    fun `available lasts thirty days and not found lasts three days`() {
        val dir = newDir()
        var now = 1_000_000L
        val store = LyricProviderAvailabilityStore(dir) { now }

        store.put(song, LyricsProvider.LRCLIB, LyricProviderAvailability.AVAILABLE)
        store.put(song, LyricsProvider.AMLL, LyricProviderAvailability.NOT_FOUND)

        now += 3 * dayMs - 1
        assertEquals(LyricProviderAvailability.AVAILABLE, store.get(song, LyricsProvider.LRCLIB))
        assertEquals(LyricProviderAvailability.NOT_FOUND, store.get(song, LyricsProvider.AMLL))

        now += 1
        assertNull(store.get(song, LyricsProvider.AMLL))
        assertEquals(LyricProviderAvailability.AVAILABLE, store.get(song, LyricsProvider.LRCLIB))

        now += 27 * dayMs - 1
        assertEquals(LyricProviderAvailability.AVAILABLE, store.get(song, LyricsProvider.LRCLIB))
        now += 1
        assertNull(store.get(song, LyricsProvider.LRCLIB))
    }

    @Test
    fun `unknown and checking are never stored`() {
        val dir = newDir()
        var now = 5_000L
        val store = LyricProviderAvailabilityStore(dir) { now }

        store.put(song, LyricsProvider.BETTER_LYRICS, LyricProviderAvailability.UNKNOWN)
        store.put(song, LyricsProvider.LRCLIB, LyricProviderAvailability.CHECKING)

        assertNull(store.get(song, LyricsProvider.BETTER_LYRICS))
        assertNull(store.get(song, LyricsProvider.LRCLIB))

        // ディスクにも書き出されていない（読み戻しても null）。
        val reloaded = LyricProviderAvailabilityStore(dir) { now }
        assertNull(reloaded.get(song, LyricsProvider.BETTER_LYRICS))
        assertNull(reloaded.get(song, LyricsProvider.LRCLIB))
        val file = File(dir, "provider_availability.json")
        assertTrue(!file.exists() || !file.readText().contains("UNKNOWN"))
    }

    @Test
    fun `confirmed results survive reload and providers and songs stay separate`() {
        val dir = newDir()
        var now = 10_000L
        val store = LyricProviderAvailabilityStore(dir) { now }
        store.put(song, LyricsProvider.BETTER_LYRICS, LyricProviderAvailability.AVAILABLE)
        store.put(song, LyricsProvider.QQ_MUSIC, LyricProviderAvailability.NOT_FOUND)
        store.put("別の曲|歌手|200", LyricsProvider.BETTER_LYRICS, LyricProviderAvailability.NOT_FOUND)

        val reloaded = LyricProviderAvailabilityStore(dir) { now }
        assertEquals(
            LyricProviderAvailability.AVAILABLE,
            reloaded.get(song, LyricsProvider.BETTER_LYRICS)
        )
        assertEquals(
            LyricProviderAvailability.NOT_FOUND,
            reloaded.get(song, LyricsProvider.QQ_MUSIC)
        )
        assertEquals(
            LyricProviderAvailability.NOT_FOUND,
            reloaded.get("別の曲|歌手|200", LyricsProvider.BETTER_LYRICS)
        )
        assertNull(reloaded.get(song, LyricsProvider.KUGOU))
        assertNull(reloaded.get("別の曲|歌手|200", LyricsProvider.QQ_MUSIC))
    }
}
