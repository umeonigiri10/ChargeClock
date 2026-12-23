package com.umeonigiri.chargescreensaver.service

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.9.12: 曲送りをメディアキーで送り直すかの判断。
 *
 * 依頼書 §1「sendSkip() における複数セッション誤操作、約700ms後の再試行」
 * §3.4「再試行時も同一セッションであることを再確認し、回数・間隔に上限を設ける」
 * §3.8「セッション切替直後の遅延スキップが別セッションに作用しない」。
 *
 * 確かめること:
 *  - transportControls へ送った直後だけ、送り直してよい。
 *  - 対象のセッションがもう見えない（別アプリに変わった）ときは送り直さない。
 *  - 送り直しは [SkipRetryPlan.MAX_KEY_RETRIES] 回まで（無限にメディアキーを撒かない）。
 */
class SkipRetryPlanTest {

    @Test
    fun `sends the key once when the same session is still there`() {
        assertTrue(
            SkipRetryPlan.shouldRetryWithKey(
                isSendStage = true,
                keyRetries = 0,
                sameTargetStillActive = true
            )
        )
    }

    @Test
    fun `does not send the key when the session changed`() {
        // 700ms の間に別のアプリが再生を始めた。メディアキーはそのアプリへ届いてしまう。
        assertFalse(
            SkipRetryPlan.shouldRetryWithKey(
                isSendStage = true,
                keyRetries = 0,
                sameTargetStillActive = false
            )
        )
    }

    @Test
    fun `stops retrying after the limit`() {
        assertFalse(
            SkipRetryPlan.shouldRetryWithKey(
                isSendStage = true,
                keyRetries = SkipRetryPlan.MAX_KEY_RETRIES,
                sameTargetStillActive = true
            )
        )
        assertFalse(
            SkipRetryPlan.shouldRetryWithKey(
                isSendStage = false,
                keyRetries = 0,
                sameTargetStillActive = true
            )
        )
        assertTrue("上限は1回（同じ向きのキーを二重に撒かない）", SkipRetryPlan.MAX_KEY_RETRIES == 1)
    }
}
