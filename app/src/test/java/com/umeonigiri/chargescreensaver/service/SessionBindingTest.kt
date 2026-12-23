package com.umeonigiri.chargescreensaver.service

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * セッションのコントローラーを「使い続けるか、作り直すか」の判定（v1.3.6）。
 *
 * v1.3.3〜v1.3.5 は毎回作り直していたため、シークがいつも「作りたての
 * コントローラー」から送られていた。v1.2.0〜v1.2.1 でシークができていたときと
 * 同じく、同じセッションで生きているなら保持することを固定する。
 */
class SessionBindingTest {

    @Test
    fun `same live session is kept`() {
        assertTrue(
            SessionBinding.shouldKeepCurrent(
                force = false,
                hasChosen = true,
                sameSession = true,
                currentAlive = true
            )
        )
    }

    @Test
    fun `a dead controller is replaced even for the same session`() {
        assertFalse(
            SessionBinding.shouldKeepCurrent(
                force = false,
                hasChosen = true,
                sameSession = true,
                currentAlive = false
            )
        )
    }

    @Test
    fun `a different session is replaced`() {
        assertFalse(
            SessionBinding.shouldKeepCurrent(
                force = false,
                hasChosen = true,
                sameSession = false,
                currentAlive = true
            )
        )
    }

    @Test
    fun `a forced rebind replaces the controller`() {
        assertFalse(
            SessionBinding.shouldKeepCurrent(
                force = true,
                hasChosen = true,
                sameSession = true,
                currentAlive = true
            )
        )
    }

    @Test
    fun `an empty session list keeps a live controller`() {
        assertTrue(
            SessionBinding.shouldKeepCurrent(
                force = false,
                hasChosen = false,
                sameSession = false,
                currentAlive = true
            )
        )
    }

    @Test
    fun `an empty session list cannot keep a dead controller`() {
        assertFalse(
            SessionBinding.shouldKeepCurrent(
                force = false,
                hasChosen = false,
                sameSession = false,
                currentAlive = false
            )
        )
    }
}
