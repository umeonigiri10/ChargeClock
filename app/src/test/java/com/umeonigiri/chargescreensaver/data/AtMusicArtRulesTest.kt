package com.umeonigiri.chargescreensaver.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.8.3: 「at Music」の曲リストに出すジャケットのサムネイルの決まりごと。
 *
 * 依頼：「あとAt Music機能にアルバムのジャケットは追加できないのかな／さすがに著作権？」
 *       「設定に追加しといて」。
 *
 * ここでは Android に触らない部分（ファイル名・小さくする範囲・古いものの消し方・
 * 試しすぎない間隔）を確かめる。実際の JPEG の書き出しは端末でしか確かめられない。
 */
class AtMusicArtRulesTest {

    // ------------------------------------------------------------- ファイル名

    @Test
    fun `ファイル名は曲ごとに決まったハッシュになる`() {
        val key = AtMusicTracker.songKey("SampleSong", "Sample Artist")
        val name = AtMusicArtRules.fileName(key)
        // 同じ曲はいつも同じ名前（保存済みかどうかを名前で見られる）。
        assertEquals(name, AtMusicArtRules.fileName(key))
        // 20文字の16進＋.jpg。曲名をそのまま使わないので、使えない文字も入らない。
        assertTrue("name=$name", Regex("^[0-9a-f]{20}\\.jpg$").matches(name))
    }

    @Test
    fun `別の曲は別のファイル名になる`() {
        val a = AtMusicArtRules.fileName(AtMusicTracker.songKey("曲A", "歌手"))
        val b = AtMusicArtRules.fileName(AtMusicTracker.songKey("曲B", "歌手"))
        val c = AtMusicArtRules.fileName(AtMusicTracker.songKey("曲A", "別の歌手"))
        assertNotEquals(a, b)
        assertNotEquals(a, c)
    }

    @Test
    fun `ファイル名に使えない文字が入らない`() {
        // 曲名に / や : が入っていても、ファイル名としては安全な形になる。
        val key = AtMusicTracker.songKey("AC/DC: Live", "../etc/passwd")
        val name = AtMusicArtRules.fileName(key)
        assertFalse("name=$name", name.contains('/'))
        assertFalse("name=$name", name.contains(':'))
        assertFalse("name=$name", name.contains(".."))
        assertTrue("name=$name", name.endsWith(".jpg"))
    }

    @Test
    fun `集計の曲キーと同じものを使う`() {
        // 集計（AtMusicTracker）とジャケットで同じキーを使わないと、曲が一致しない。
        assertEquals(
            AtMusicTracker.songKey("SampleSong", "Sample Artist"),
            AtMusicArtCache.keyFor("SampleSong", "Sample Artist")
        )
    }

    // --------------------------------------------------------- 試す間隔

    @Test
    fun `はじめての曲はいきなり試す`() {
        assertTrue(AtMusicArtRules.shouldAttempt(nowMs = 1_000L, lastAttemptMs = null))
    }

    @Test
    fun `ついさっき試した曲はすぐには試さない`() {
        // ジャケットがまだ届いていない曲を、毎秒（1秒ティック）試さないため。
        val cooldown = AtMusicArtRules.RETRY_COOLDOWN_MS
        assertFalse(AtMusicArtRules.shouldAttempt(nowMs = 1_000L, lastAttemptMs = 1_000L))
        assertFalse(AtMusicArtRules.shouldAttempt(nowMs = 1_000L + cooldown - 1, lastAttemptMs = 1_000L))
        assertTrue(AtMusicArtRules.shouldAttempt(nowMs = 1_000L + cooldown, lastAttemptMs = 1_000L))
        assertTrue(AtMusicArtRules.shouldAttempt(nowMs = 1_000L + cooldown * 5, lastAttemptMs = 1_000L))
    }

    @Test
    fun `間隔を0にすれば毎回試す`() {
        assertTrue(AtMusicArtRules.shouldAttempt(nowMs = 5L, lastAttemptMs = 5L, cooldownMs = 0L))
    }

    // --------------------------------------------------------- 古いものの削除

    @Test
    fun `上限以内なら何も消さない`() {
        val entries = listOf(
            AtMusicArtRules.ArtEntry("a.jpg", 1L),
            AtMusicArtRules.ArtEntry("b.jpg", 2L)
        )
        assertTrue(AtMusicArtRules.evictionPlan(entries, maxFiles = 2).isEmpty())
        assertTrue(AtMusicArtRules.evictionPlan(entries, maxFiles = 10).isEmpty())
    }

    @Test
    fun `上限を超えたら古いものから消す`() {
        val entries = listOf(
            AtMusicArtRules.ArtEntry("new.jpg", 300L),
            AtMusicArtRules.ArtEntry("old.jpg", 100L),
            AtMusicArtRules.ArtEntry("mid.jpg", 200L),
            AtMusicArtRules.ArtEntry("oldest.jpg", 50L)
        )
        assertEquals(
            listOf("oldest.jpg", "old.jpg"),
            AtMusicArtRules.evictionPlan(entries, maxFiles = 2)
        )
        assertEquals(
            listOf("oldest.jpg", "old.jpg", "mid.jpg"),
            AtMusicArtRules.evictionPlan(entries, maxFiles = 1)
        )
    }

    @Test
    fun `同じ時刻なら名前順で決まった順番に消す`() {
        val entries = listOf(
            AtMusicArtRules.ArtEntry("c.jpg", 100L),
            AtMusicArtRules.ArtEntry("a.jpg", 100L),
            AtMusicArtRules.ArtEntry("b.jpg", 100L)
        )
        assertEquals(listOf("a.jpg", "b.jpg"), AtMusicArtRules.evictionPlan(entries, maxFiles = 1))
    }

    @Test
    fun `上限が0なら全部消し、負なら何もしない`() {
        val entries = listOf(
            AtMusicArtRules.ArtEntry("a.jpg", 1L),
            AtMusicArtRules.ArtEntry("b.jpg", 2L)
        )
        assertEquals(listOf("a.jpg", "b.jpg"), AtMusicArtRules.evictionPlan(entries, maxFiles = 0))
        assertTrue(AtMusicArtRules.evictionPlan(entries, maxFiles = -1).isEmpty())
        assertTrue(AtMusicArtRules.evictionPlan(emptyList(), maxFiles = 0).isEmpty())
    }

    @Test
    fun `上限は200枚`() {
        // 96px の JPEG なら1枚数KB。200枚でも1MB前後に収まる。
        assertEquals(200, AtMusicArtRules.MAX_FILES)
        assertTrue(AtMusicArtRules.THUMB_PX in 64..192)
        assertTrue(AtMusicArtRules.JPEG_QUALITY in 60..90)
    }

    // --------------------------------------------------------- 正方形の切り出し

    @Test
    fun `横長のジャケットは中央を正方形に切り出す`() {
        val crop = AtMusicArtRules.squareCrop(width = 400, height = 300)
        assertEquals(50, crop[0])
        assertEquals(0, crop[1])
        assertEquals(300, crop[2])
    }

    @Test
    fun `縦長のジャケットは中央を正方形に切り出す`() {
        val crop = AtMusicArtRules.squareCrop(width = 300, height = 400)
        assertEquals(0, crop[0])
        assertEquals(50, crop[1])
        assertEquals(300, crop[2])
    }

    @Test
    fun `正方形はそのまま`() {
        val crop = AtMusicArtRules.squareCrop(width = 500, height = 500)
        assertEquals(0, crop[0])
        assertEquals(0, crop[1])
        assertEquals(500, crop[2])
    }

    @Test
    fun `大きさが無いときは切り出さない`() {
        assertEquals(0, AtMusicArtRules.squareCrop(0, 300)[2])
        assertEquals(0, AtMusicArtRules.squareCrop(300, 0)[2])
    }
}
