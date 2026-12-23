package com.umeonigiri.chargescreensaver.service

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.9.12: at Music の1秒ティッカーを回すかの判断。
 *
 * 依頼書 §1「AtMusicMonitor.kt の監視OFF→ON後に監視が再開しない可能性」。
 *
 * 「OFF にしたとき止まる」だけでなく、「ON に戻したときに、すでに再生中の曲で
 * ティッカーが回り直す」ことを、状態の組み合わせで確かめる。
 */
class AtMusicTickGateTest {

    @Test
    fun `ticking requires enabled, an active song and playing`() {
        assertTrue(AtMusicTickGate.shouldTick(enabled = true, active = true, hasSong = true, playing = true))
        assertFalse(AtMusicTickGate.shouldTick(enabled = false, active = true, hasSong = true, playing = true))
        assertFalse(AtMusicTickGate.shouldTick(enabled = true, active = false, hasSong = true, playing = true))
        assertFalse(AtMusicTickGate.shouldTick(enabled = true, active = true, hasSong = false, playing = true))
        assertFalse(AtMusicTickGate.shouldTick(enabled = true, active = true, hasSong = true, playing = false))
    }

    @Test
    fun `observing still happens while paused`() {
        // 一時停止中でも「止まるまでに再生されていた分」を締めるため、1回は観測する。
        assertTrue(AtMusicTickGate.shouldObserve(enabled = true, active = true, hasSong = true))
        assertFalse(AtMusicTickGate.shouldObserve(enabled = false, active = true, hasSong = true))
        assertFalse(AtMusicTickGate.shouldObserve(enabled = true, active = false, hasSong = true))
        assertFalse(AtMusicTickGate.shouldObserve(enabled = true, active = true, hasSong = false))
    }

    @Test
    fun `turning collection back on resumes ticking for a song already playing`() {
        // OFF → ON に戻した瞬間（曲は再生中・状態は変わっていない）でも回り始める。
        assertTrue(
            AtMusicTickGate.shouldTick(
                enabled = true,
                active = true,
                hasSong = true,
                playing = true
            )
        )
    }
}
