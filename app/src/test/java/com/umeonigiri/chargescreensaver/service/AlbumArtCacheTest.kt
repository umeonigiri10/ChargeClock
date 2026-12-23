package com.umeonigiri.chargescreensaver.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.0.12 の回帰テスト。
 * 「曲名が先に届き、アルバムアートが数十〜数百ms後に届く」2段階更新で
 * ジャケットが消えたままにならないことを確認する。
 */
class AlbumArtCacheTest {

    private class Metadata(val key: String, val art: String?)

    @Test
    fun `two stage update - title first then art - shows the new art`() {
        // 曲A（アートあり）→ 曲B 1回目（タイトルだけ・アート null）→ 曲B 2回目（アートあり）
        val events = listOf(
            Metadata("A|Song A", "artA"),
            Metadata("B|Song B", null),
            Metadata("B|Song B", "artB")
        )
        val cache = AlbumArtCache<String>()

        val shown = events.map { event -> cache.art(event.key) { event.art } }

        // v1.0.11 までは最後が null のまま（ジャケットが消える）だった
        assertEquals(listOf("artA", null, "artB"), shown)
    }

    @Test
    fun `null art is never latched - same key retries until the art arrives`() {
        val cache = AlbumArtCache<String>()
        val key = "B|Song B"

        assertNull(cache.art(key) { null })
        assertNull(cache.art(key) { null })
        assertEquals("artB", cache.art(key) { "artB" })
    }

    @Test
    fun `same key with usable art does not decode again`() {
        val cache = AlbumArtCache<String>()
        val source = Any()
        var fetches = 0

        val first = cache.art("A|Song A", source) {
            fetches++
            "artA"
        }
        repeat(4) {
            assertEquals("artA", cache.art("A|Song A", source) { "should not be fetched" })
        }

        assertEquals("artA", first)
        assertEquals(1, fetches)
        assertTrue(cache.hasUsableArt)
        assertEquals("A|Song A", cache.cachedKey)
        assertSame(first, cache.cachedArt)
    }

    @Test
    fun `same key with a different source image is refetched`() {
        val cache = AlbumArtCache<String>()
        val firstSource = Any()
        val secondSource = Any()

        assertEquals("artA", cache.art("A|Song A", firstSource) { "artA" })

        // 曲キーは同じでも画像が差し替わった（古いアートが先に付いて届き、あとで本来のアートになる等）
        assertEquals("artA2", cache.art("A|Song A", secondSource) { "artA2" })
    }

    @Test
    fun `art that became unusable is refetched for the same key`() {
        val invalid = mutableSetOf<String>()
        val cache = AlbumArtCache<String> { it !in invalid }
        val key = "A|Song A"

        assertEquals("artA", cache.art(key) { "artA" })

        // メディアアプリ側で recycle された（＝表示に使えない）状態にする
        invalid += "artA"
        assertFalse(cache.hasUsableArt)

        // 同じキーでも取り直し、後から届いた有効なアートを返す
        assertEquals("artA2", cache.art(key) { "artA2" })
        assertTrue(cache.hasUsableArt)
    }

    @Test
    fun `key change with missing art does not reuse the previous track art`() {
        val cache = AlbumArtCache<String>()

        assertEquals("artA", cache.art("A|Song A") { "artA" })
        assertNull(cache.art("B|Song B") { null })
        assertEquals("artB", cache.art("B|Song B") { "artB" })
    }

    @Test
    fun `null key clears the cache`() {
        val cache = AlbumArtCache<String>()

        assertEquals("artA", cache.art("A|Song A") { "artA" })
        assertNull(cache.art(null) { "unused" })
        assertNull(cache.cachedKey)
        assertNull(cache.cachedArt)
        assertFalse(cache.hasUsableArt)
    }

    @Test
    fun `forget forces the next fetch even when the art is usable`() {
        val cache = AlbumArtCache<String>()
        var fetches = 0

        cache.art("A|Song A") {
            fetches++
            "artA"
        }
        cache.forget()
        cache.art("A|Song A") {
            fetches++
            "artA"
        }

        assertEquals(2, fetches)
    }
}
