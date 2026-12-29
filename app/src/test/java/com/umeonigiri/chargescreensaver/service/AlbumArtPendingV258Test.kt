package com.umeonigiri.chargescreensaver.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v2.5.8: 曲切替時のアンビエント暗転・旧色フラッシュ対策の純粋ロジックのテスト。
 *
 *  - [AlbumArtPendingPolicy]: 曲が変わってからジャケットが無いと確定するまでの猶予。
 *  - [AlbumArtRequestTracker]: 同じ曲を画像スタンプ無しで読み直しても進行中のデコードを
 *    打ち消さない／古い曲の結果は後から上書きしない。
 */
class AlbumArtPendingV258Test {

    // ------------------------------------------------------------ AlbumArtPendingPolicy

    @Test
    fun `ジャケットが届いて確定したら待機中ではない`() {
        assertFalse(
            AlbumArtPendingPolicy.isPending(
                hasArt = true,
                hasArtKey = true,
                mediaActive = true,
                inFlight = false,
                retryWaiting = false,
                withinGrace = false
            )
        )
    }

    @Test
    fun `取得中なら待機中`() {
        assertTrue(
            AlbumArtPendingPolicy.isPending(
                hasArt = false,
                hasArtKey = true,
                mediaActive = true,
                inFlight = true,
                retryWaiting = false,
                withinGrace = false
            )
        )
    }

    @Test
    fun `曲が変わってから猶予のあいだは待機中`() {
        // 曲名だけ先に届いた直後（取り込みもリトライもまだ始まっていない一瞬）
        assertTrue(
            AlbumArtPendingPolicy.isPending(
                hasArt = false,
                hasArtKey = true,
                mediaActive = true,
                inFlight = false,
                retryWaiting = false,
                withinGrace = true
            )
        )
    }

    @Test
    fun `リトライ待ちなら待機中`() {
        assertTrue(
            AlbumArtPendingPolicy.isPending(
                hasArt = false,
                hasArtKey = true,
                mediaActive = true,
                inFlight = false,
                retryWaiting = true,
                withinGrace = false
            )
        )
    }

    @Test
    fun `猶予を過ぎて取得中でもリトライ待ちでもなければジャケット無しの曲として確定`() {
        assertFalse(
            AlbumArtPendingPolicy.isPending(
                hasArt = false,
                hasArtKey = true,
                mediaActive = true,
                inFlight = false,
                retryWaiting = false,
                withinGrace = false
            )
        )
    }

    @Test
    fun `再生していないときや曲キーが無いときは待機中にしない`() {
        assertFalse(
            AlbumArtPendingPolicy.isPending(
                hasArt = false,
                hasArtKey = true,
                mediaActive = false,
                inFlight = true,
                retryWaiting = true,
                withinGrace = true
            )
        )
        assertFalse(
            AlbumArtPendingPolicy.isPending(
                hasArt = false,
                hasArtKey = false,
                mediaActive = true,
                inFlight = true,
                retryWaiting = true,
                withinGrace = true
            )
        )
    }

    // ------------------------------------------------------------ AlbumArtRequestTracker

    @Test
    fun `古い曲のデコード結果は新しい曲のあとから上書きしない`() {
        val tracker = AlbumArtRequestTracker()
        val requestA = tracker.update(key = "A", stamp = "sA", hasCachedArt = false)
        assertNotNull(requestA)
        // 曲が B に変わる
        val requestB = tracker.update(key = "B", stamp = "sB", hasCachedArt = false)
        assertNotNull(requestB)
        assertFalse(tracker.isCurrent(requestA!!))
        assertTrue(tracker.isCurrent(requestB!!))

        // 遅れて届いた A の結果は捨てられ、B の取得状態は壊れない
        tracker.complete(requestA, success = true)
        assertTrue(tracker.isCurrent(requestB))
        assertTrue(tracker.isInFlight("B", "sB"))
        assertTrue(tracker.isInFlightForKey("B"))
    }

    @Test
    fun `同じ曲を画像スタンプ無しで読み直しても進行中のデコードを打ち消さない`() {
        val tracker = AlbumArtRequestTracker()
        val requestB = tracker.update(key = "B", stamp = "sB", hasCachedArt = false)
        assertNotNull(requestB)

        // 定期的な poll / playbackState 更新が、画像スタンプが読めないメタデータで
        // 同じ曲 B を読み直す（以前はここで世代が進み取得が破棄されていた）
        assertNull(tracker.update(key = "B", stamp = null, hasCachedArt = false))

        assertTrue(tracker.isCurrent(requestB!!))
        assertTrue(tracker.isInFlightForKey("B"))
        // スタンプが null の読み直しでも曲キー B の取得中と分かる
        assertTrue(tracker.isInFlightForKey("B"))
        assertFalse(tracker.isInFlight("B", null))

        // デコードが完了すればそのまま最新の結果として受け入れられる
        tracker.complete(requestB, success = true)
        assertTrue(tracker.isCurrent(requestB))
        assertFalse(tracker.isInFlightForKey("B"))
    }

    @Test
    fun `画像スタンプ無しの読み直しのあとに画像付きのメタデータが届いたら取得を始める`() {
        val tracker = AlbumArtRequestTracker()
        // 1段階目: 曲名だけ（スタンプなし）
        assertNull(tracker.update(key = "B", stamp = null, hasCachedArt = false))
        // 2段階目: 画像付き
        val request = tracker.update(key = "B", stamp = "sB", hasCachedArt = false)
        assertNotNull(request)
        assertTrue(tracker.isCurrent(request!!))
        assertEquals("B", tracker.currentKey)
        assertEquals("sB", tracker.currentStamp)
    }

    @Test
    fun `別の曲の画像スタンプ無し読み直しは世代を進めて古い結果を無効にする`() {
        val tracker = AlbumArtRequestTracker()
        val requestA = tracker.update(key = "A", stamp = "sA", hasCachedArt = false)
        assertNotNull(requestA)
        // 別の曲 C に変わった（まだ画像なし）
        assertNull(tracker.update(key = "C", stamp = null, hasCachedArt = false))
        assertFalse(tracker.isCurrent(requestA!!))
        assertEquals("C", tracker.currentKey)
        assertNull(tracker.currentStamp)
    }
}
