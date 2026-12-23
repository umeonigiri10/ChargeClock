package com.umeonigiri.chargescreensaver.service

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 再生／一時停止ボタンの向きの決め方（v1.3.4）。
 *
 * 実機では「押しても反応しない」の一因が、画面の ▶／⏸ が古いまま残り、
 * 実際には再生中なのに「再生」を送ってしまうことだった。押した瞬間に読めた
 * 実際の状態を最優先し、読めないときだけ通知のボタン・画面の値へと落とす。
 */
class PlayPauseDecisionTest {

    @Test
    fun `the fresh session state wins over the screen`() {
        // 画面は「停止中」だが、実際は再生中 → 一時停止したい
        assertEquals(
            false,
            PlayPauseDecision.wantPlaying(
                sessionPlaying = true,
                notificationPauseButton = false,
                fallbackPlaying = false
            )
        )
        // 画面は「再生中」だが、実際は停止中 → 再生したい
        assertEquals(
            true,
            PlayPauseDecision.wantPlaying(
                sessionPlaying = false,
                notificationPauseButton = true,
                fallbackPlaying = true
            )
        )
    }

    @Test
    fun `the notification button is used when the session cannot be read`() {
        assertEquals(
            false,
            PlayPauseDecision.wantPlaying(
                sessionPlaying = null,
                notificationPauseButton = true,
                fallbackPlaying = false
            )
        )
        assertEquals(
            true,
            PlayPauseDecision.wantPlaying(
                sessionPlaying = null,
                notificationPauseButton = false,
                fallbackPlaying = true
            )
        )
    }

    @Test
    fun `the screen value is the last resort`() {
        assertEquals(
            false,
            PlayPauseDecision.wantPlaying(
                sessionPlaying = null,
                notificationPauseButton = null,
                fallbackPlaying = true
            )
        )
        assertEquals(
            true,
            PlayPauseDecision.wantPlaying(
                sessionPlaying = null,
                notificationPauseButton = null,
                fallbackPlaying = false
            )
        )
    }
}
