package com.umeonigiri.chargescreensaver.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v2.3.18 🔴-2: アルバムアートの非同期取得を守る純粋ロジックのテスト。
 *
 * - 曲が切り替わった後に古いバックグラウンド結果が届いても、新しい曲を上書きしない
 * - 同じ曲・同じ画像の取得を重ねない
 * - 取得に失敗した曲は、明示的な再試行か曲・画像の変化までは即座に取り直さない
 */
class AlbumArtAsyncTest {

    @Test
    fun `新しい曲のアート取得は1回だけ要求される`() {
        val tracker = AlbumArtRequestTracker()
        val first = tracker.update("songA", "uri:a", hasCachedArt = false)
        assertNotNull(first)
        // 取得中に同じ曲の更新が来ても重複して要求しない
        assertNull(tracker.update("songA", "uri:a", hasCachedArt = false))
        assertTrue(tracker.isInFlight("songA", "uri:a"))
        assertEquals("songA", tracker.currentKey)
    }

    @Test
    fun `キャッシュ済みのアートは再取得しない`() {
        val tracker = AlbumArtRequestTracker()
        assertNull(tracker.update("songA", "uri:a", hasCachedArt = true))
        assertFalse(tracker.isInFlight("songA", "uri:a"))
    }

    @Test
    fun `曲が変わったら古い取得結果は最新ではないと判定される`() {
        val tracker = AlbumArtRequestTracker()
        val oldRequest = tracker.update("songA", "uri:a", hasCachedArt = false)!!
        val newRequest = tracker.update("songB", "uri:b", hasCachedArt = false)!!
        assertFalse("古い結果は破棄する", tracker.isCurrent(oldRequest))
        assertTrue("新しい結果は採用する", tracker.isCurrent(newRequest))
        // 古い結果の完了通知は新しい取得状態を壊さない
        tracker.complete(oldRequest, success = true)
        assertTrue(tracker.isInFlight("songB", "uri:b"))
    }

    @Test
    fun `同じ曲で画像だけ差し替わったら新しい画像を取り直す`() {
        val tracker = AlbumArtRequestTracker()
        val first = tracker.update("songA", "uri:a1", hasCachedArt = true)
        assertNull(first)
        val swapped = tracker.update("songA", "uri:a2", hasCachedArt = false)
        assertNotNull(swapped)
        assertEquals("uri:a2", tracker.currentStamp)
    }

    @Test
    fun `取得に失敗したら再試行を明示するまで何度も取り直さない`() {
        val tracker = AlbumArtRequestTracker()
        val request = tracker.update("songA", "uri:a", hasCachedArt = false)!!
        tracker.complete(request, success = false)
        // 同じ曲の更新・ポーリングでは再要求しない（無限ループ防止）
        assertNull(tracker.update("songA", "uri:a", hasCachedArt = false))
        // 再試行バースト・メタデータ再通知ではやり直せる
        val retry = tracker.update("songA", "uri:a", hasCachedArt = false, allowRetry = true)
        assertNotNull(retry)
        assertTrue(tracker.isCurrent(retry!!))
        tracker.complete(retry, success = true)
        assertFalse(tracker.isInFlight("songA", "uri:a"))
    }

    @Test
    fun `権限喪失などで無効化したら進行中の結果をすべて捨てる`() {
        val tracker = AlbumArtRequestTracker()
        val request = tracker.update("songA", "uri:a", hasCachedArt = false)!!
        tracker.invalidate()
        assertFalse(tracker.isCurrent(request))
        assertFalse(tracker.isInFlight("songA", "uri:a"))
        assertNull(tracker.currentKey)
    }

    // ---------------------------------------------------- AlbumArtCache の非同期用API

    @Test
    fun `peekとstoreでバックグラウンド取得した結果を保存して使い回せる`() {
        val cache = AlbumArtCache<String>()
        val stamp = "uri:https://example.com/art.jpg"
        assertNull(cache.peek("songA", stamp))
        cache.store("songA", stamp, "artA")
        assertEquals("artA", cache.peek("songA", stamp))
        assertEquals("artA", cache.peekKey("songA"))
        // 別インスタンスの同じ文字列でも一致する（String は値比較）
        assertEquals("artA", cache.peek("songA", String(stamp.toCharArray())))
        // 別曲には前の曲のアートを返さない
        assertNull(cache.peek("songB", stamp))
        assertNull(cache.peekKey("songB"))
    }

    @Test
    fun `peekKeyは同じ曲で画像が差し替わって取得中のあいだ前のアートを返す`() {
        val cache = AlbumArtCache<String>()
        cache.store("songA", "uri:a1", "artA1")
        assertNull(cache.peek("songA", "uri:a2"))
        assertEquals("artA1", cache.peekKey("songA"))
    }

    @Test
    fun `storeはnullや無効なアートを保存しない`() {
        val cache = AlbumArtCache<String>()
        cache.store("songA", "uri:a", "artA")
        cache.store("songA", "uri:a", null)
        assertEquals("artA", cache.peek("songA", "uri:a"))
        val rejecting = AlbumArtCache<String> { it != "bad" }
        rejecting.store("songA", "uri:a", "bad")
        assertNull(rejecting.peek("songA", "uri:a"))
    }
}
