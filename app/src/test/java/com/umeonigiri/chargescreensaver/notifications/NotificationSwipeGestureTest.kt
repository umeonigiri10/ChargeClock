package com.umeonigiri.chargescreensaver.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationSwipeGestureTest {

    private val density = 2.5f

    @Test
    fun `threshold grows with the card width`() {
        // density 2.5 では下限 160px・上限 375px の間で、幅の 32% になる
        val narrow = NotificationSwipeGesture.thresholdPx(600f, density)
        val wide = NotificationSwipeGesture.thresholdPx(900f, density)
        assertEquals(600f * NotificationSwipeGesture.THRESHOLD_FRACTION, narrow, 0.01f)
        assertEquals(900f * NotificationSwipeGesture.THRESHOLD_FRACTION, wide, 0.01f)
    }

    @Test
    fun `threshold is never smaller than the minimum`() {
        val threshold = NotificationSwipeGesture.thresholdPx(10f, density)
        assertEquals(NotificationSwipeGesture.MIN_THRESHOLD_DP * density, threshold, 0.01f)
    }

    @Test
    fun `threshold is never larger than the maximum`() {
        val threshold = NotificationSwipeGesture.thresholdPx(50_000f, density)
        assertEquals(NotificationSwipeGesture.MAX_THRESHOLD_DP * density, threshold, 0.01f)
    }

    @Test
    fun `missing width falls back to the minimum in pixels`() {
        // v1.4.1: dp の値ではなく、density を掛けた px を返す
        assertEquals(
            NotificationSwipeGesture.MIN_THRESHOLD_DP * density,
            NotificationSwipeGesture.thresholdPx(0f, density),
            0.01f
        )
        assertEquals(
            NotificationSwipeGesture.MIN_THRESHOLD_DP * 3f,
            NotificationSwipeGesture.thresholdPx(0f, 3f),
            0.01f
        )
    }

    @Test
    fun `missing density falls back to the raw minimum`() {
        assertEquals(
            NotificationSwipeGesture.MIN_THRESHOLD_DP,
            NotificationSwipeGesture.thresholdPx(600f, 0f),
            0.01f
        )
    }

    @Test
    fun `swiping left past the threshold deletes`() {
        assertEquals(
            NotificationSwipeAction.DELETE,
            NotificationSwipeGesture.actionFor(-300f, 200f)
        )
    }

    @Test
    fun `swiping right past the threshold holds`() {
        assertEquals(
            NotificationSwipeAction.HOLD,
            NotificationSwipeGesture.actionFor(300f, 200f)
        )
    }

    @Test
    fun `a short swipe is not committed`() {
        assertNull(NotificationSwipeGesture.actionFor(120f, 200f))
        assertNull(NotificationSwipeGesture.actionFor(-120f, 200f))
        assertNull(NotificationSwipeGesture.actionFor(0f, 200f))
    }

    @Test
    fun `exactly at the threshold counts`() {
        assertEquals(
            NotificationSwipeAction.HOLD,
            NotificationSwipeGesture.actionFor(200f, 200f)
        )
        assertEquals(
            NotificationSwipeAction.DELETE,
            NotificationSwipeGesture.actionFor(-200f, 200f)
        )
    }

    @Test
    fun `progress is clamped between zero and one`() {
        assertEquals(0f, NotificationSwipeGesture.progress(0f, 200f), 0.001f)
        assertEquals(0.5f, NotificationSwipeGesture.progress(-100f, 200f), 0.001f)
        assertEquals(1f, NotificationSwipeGesture.progress(500f, 200f), 0.001f)
    }

    @Test
    fun `direction tells the side`() {
        assertEquals(-1, NotificationSwipeGesture.direction(-5f))
        assertEquals(1, NotificationSwipeGesture.direction(5f))
    }

    // ---- v1.4.1: 指を離す前の自動確定 ----

    @Test
    fun `auto commit is about half the card width`() {
        // 幅 1000px・density 2.5 なら 48% の 480px（下限 220px・上限 550px の間）
        assertEquals(
            1000f * NotificationSwipeGesture.AUTO_COMMIT_FRACTION,
            NotificationSwipeGesture.autoCommitThresholdPx(1000f, density),
            0.01f
        )
    }

    @Test
    fun `auto commit stays above the release threshold`() {
        // 小さい画面（幅 300px）では下限クランプで 88dp = 220px になるが、
        // 離したときの閾値（64dp = 160px）より必ず遠い
        val width = 300f
        val auto = NotificationSwipeGesture.autoCommitThresholdPx(width, density)
        val release = NotificationSwipeGesture.thresholdPx(width, density)
        assertTrue("auto=$auto release=$release", auto > release)
    }

    @Test
    fun `auto commit never passes the maximum`() {
        assertEquals(
            NotificationSwipeGesture.MAX_AUTO_COMMIT_DP * density,
            NotificationSwipeGesture.autoCommitThresholdPx(50_000f, density),
            0.01f
        )
    }

    @Test
    fun `auto commit falls back to the minimum in pixels without a width`() {
        assertEquals(
            NotificationSwipeGesture.MIN_AUTO_COMMIT_DP * density,
            NotificationSwipeGesture.autoCommitThresholdPx(0f, density),
            0.01f
        )
    }

    @Test
    fun `reaching the auto commit distance continues left as delete`() {
        val auto = NotificationSwipeGesture.autoCommitThresholdPx(1000f, density)
        assertNull(NotificationSwipeGesture.autoCommitAction(-auto + 1f, auto))
        assertEquals(
            NotificationSwipeAction.DELETE,
            NotificationSwipeGesture.autoCommitAction(-auto, auto)
        )
    }

    @Test
    fun `reaching the auto commit distance continues right as hold`() {
        val auto = NotificationSwipeGesture.autoCommitThresholdPx(1000f, density)
        assertNull(NotificationSwipeGesture.autoCommitAction(auto - 1f, auto))
        assertEquals(
            NotificationSwipeAction.HOLD,
            NotificationSwipeGesture.autoCommitAction(auto, auto)
        )
    }

    @Test
    fun `auto commit is not reached before the release threshold`() {
        // 離したときの閾値（32%）を超えていても、半分弱に届いていなければ
        // 指を離すまでは確定しない
        val width = 1000f
        val release = NotificationSwipeGesture.thresholdPx(width, density)
        val auto = NotificationSwipeGesture.autoCommitThresholdPx(width, density)
        assertEquals(
            NotificationSwipeAction.DELETE,
            NotificationSwipeGesture.actionFor(-release - 1f, release)
        )
        assertNull(NotificationSwipeGesture.autoCommitAction(-release - 1f, auto))
    }

    @Test
    fun `exit distance always runs past the card`() {
        assertEquals(-1_150f, NotificationSwipeGesture.exitDistancePx(1000f, -480f), 0.01f)
        assertEquals(1_150f, NotificationSwipeGesture.exitDistancePx(1000f, 500f), 0.01f)
        // 途中で自動確定した位置からでも、残りの距離が短くならない
        assertTrue(NotificationSwipeGesture.exitDistancePx(1000f, -900f) < -900f)
        assertTrue(NotificationSwipeGesture.exitDistancePx(1000f, 900f) > 900f)
    }

    // ---- v1.4.2: 真ん中で止まらないこと ----

    @Test
    fun `auto committed delete flies fully off the card even before release`() {
        // 48% で指を止めたままでも、その位置からカード幅の外まで滑り抜ける
        val width = 1000f
        val auto = NotificationSwipeGesture.autoCommitThresholdPx(width, density)
        val target = NotificationSwipeGesture.exitTargetPx(
            NotificationSwipeAction.DELETE,
            width,
            -auto
        )
        assertTrue("target=$target auto=$auto", target < -width)
        // 最後まで滑り抜ける先は、確定したときの位置より必ず先（戻らない）
        assertTrue(target < -auto)
    }

    @Test
    fun `auto committed hold flies fully off the card even before release`() {
        val width = 1000f
        val auto = NotificationSwipeGesture.autoCommitThresholdPx(width, density)
        val target = NotificationSwipeGesture.exitTargetPx(
            NotificationSwipeAction.HOLD,
            width,
            auto
        )
        assertTrue("target=$target auto=$auto", target > width)
        assertTrue(target > auto)
    }

    @Test
    fun `exit target keeps its direction even without a measured width`() {
        // 幅がまだ入っていない最初のタッチでも、向きは逆にならない
        assertEquals(
            -1f,
            NotificationSwipeGesture.exitTargetPx(NotificationSwipeAction.DELETE, 0f, 0f),
            0.01f
        )
        assertTrue(
            NotificationSwipeGesture.exitTargetPx(NotificationSwipeAction.HOLD, 0f, 0f) > 0f
        )
    }
}
