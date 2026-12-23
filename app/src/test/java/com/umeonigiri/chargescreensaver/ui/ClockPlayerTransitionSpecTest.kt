package com.umeonigiri.chargescreensaver.ui

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 通常画面⇄プレーヤーモードの開閉の決まりごと。
 *
 * v1.9.5 までは「出ていく側を先に消すフェード＋画面全体を少し拡大／縮小」だった。
 * v1.9.6 では、ジャケットだけを **最前面の1枚** が自前で運ぶ（[JacketFlight]）ので、
 * 画面側はフェードだけにして、ジャケットの位置（boundsInWindow）が動かないようにした。
 * ここではその意図（出ていく側がほぼ消えてから入ってくる側が出る／ジャケットの移動時間）を
 * 数値で固定する。
 */
class ClockPlayerTransitionSpecTest {

    @Test
    fun `出ていく側は入ってくる側が本格的に出る前に消える`() {
        // 入ってくる側は ENTER_DELAY_MS だけ待ってから現れる。出ていく側は EXIT_MS で消える。
        // 重なりが大きいと、大きさの違う時計・曲名・シークバーが2重に写って見える。
        val overlapMs = ClockPlayerTransitionSpec.EXIT_MS - ClockPlayerTransitionSpec.ENTER_DELAY_MS
        assertTrue(
            "出ていく側と入ってくる側の重なりが大きすぎる: ${overlapMs}ms",
            overlapMs <= 100
        )
        assertTrue(
            "入ってくる側の待ちが無いと2重に見える",
            ClockPlayerTransitionSpec.ENTER_DELAY_MS >= 60
        )
    }

    @Test
    fun `ジャケットの移動は依頼の320から380msに収める`() {
        // 依頼：「320ms〜380ms 程度」の滑らかなイージング。
        assertTrue(
            "移動が短すぎる: ${JacketFlightSpec.FLY_MS}ms",
            JacketFlightSpec.FLY_MS >= 320
        )
        assertTrue(
            "移動が長すぎる: ${JacketFlightSpec.FLY_MS}ms",
            JacketFlightSpec.FLY_MS <= 380
        )
    }

    @Test
    fun `ジャケットの移動は開閉のフェードより長くて、着地してから落ち着く`() {
        val fadeMs = ClockPlayerTransitionSpec.ENTER_DELAY_MS + ClockPlayerTransitionSpec.ENTER_MS
        assertTrue(
            "ジャケットが周りのフェードより先に着地してしまう: ${JacketFlightSpec.FLY_MS}ms / ${fadeMs}ms",
            JacketFlightSpec.FLY_MS >= fadeMs
        )
    }

    @Test
    fun `開閉の時間は0_75倍速でも1秒に収まる`() {
        val totalMs = (ClockPlayerTransitionSpec.ENTER_DELAY_MS + ClockPlayerTransitionSpec.ENTER_MS)
            .motionMillis()
        assertTrue("開閉が長すぎる: ${totalMs}ms", totalMs <= 1_000)
        assertTrue(
            "ジャケットの移動が長すぎる: ${JacketFlightSpec.FLY_MS.motionMillis()}ms",
            JacketFlightSpec.FLY_MS.motionMillis() <= 1_000
        )
    }
}
