package com.umeonigiri.chargescreensaver.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.2.3: 再生操作の行き先（transportControls か、メディアキーか）。
 *
 * セッションが受け付ける操作は transportControls へ、受け付けない操作は
 * メディアキーへ回す。どこにも出せないときだけ null になり、画面の嘘の更新を防ぐ。
 */
class MediaControlPlannerTest {

    private val full = MediaCapabilities(
        play = true,
        pause = true,
        toggle = true,
        next = true,
        previous = true,
        seek = true
    )

    @Test
    fun `play goes to the controller when play is supported`() {
        assertEquals(
            ControlRoute.Transport,
            MediaControlPlanner.plan(MediaCommand.PLAY, full, isPlaying = false)
        )
    }

    @Test
    fun `play falls back to a media key when nothing is supported`() {
        assertEquals(
            ControlRoute.Key(MediaKey.PLAY),
            MediaControlPlanner.plan(MediaCommand.PLAY, MediaCapabilities(), isPlaying = false)
        )
    }

    @Test
    fun `play uses the controller when only the toggle is supported`() {
        assertEquals(
            ControlRoute.Transport,
            MediaControlPlanner.plan(
                MediaCommand.PLAY,
                MediaCapabilities(toggle = true),
                isPlaying = false
            )
        )
    }

    @Test
    fun `pause goes to the controller when pause is supported`() {
        assertEquals(
            ControlRoute.Transport,
            MediaControlPlanner.plan(MediaCommand.PAUSE, full, isPlaying = true)
        )
    }

    @Test
    fun `pause falls back to a media key when nothing is supported`() {
        assertEquals(
            ControlRoute.Key(MediaKey.PAUSE),
            MediaControlPlanner.plan(MediaCommand.PAUSE, MediaCapabilities(), isPlaying = true)
        )
    }

    @Test
    fun `toggle goes to the controller when the toggle or both directions are supported`() {
        assertEquals(
            ControlRoute.Transport,
            MediaControlPlanner.plan(MediaCommand.TOGGLE, MediaCapabilities(toggle = true), true)
        )
        assertEquals(
            ControlRoute.Transport,
            MediaControlPlanner.plan(
                MediaCommand.TOGGLE,
                MediaCapabilities(play = true, pause = true),
                isPlaying = true
            )
        )
    }

    @Test
    fun `toggle falls back to the key of the opposite direction`() {
        // 再生だけを受け付けるセッションで再生中 → 止めたいので PAUSE キー
        assertEquals(
            ControlRoute.Key(MediaKey.PAUSE),
            MediaControlPlanner.plan(
                MediaCommand.TOGGLE,
                MediaCapabilities(play = true),
                isPlaying = true
            )
        )
        // 一時停止だけを受け付けるセッションで停止中 → 再生したいので PLAY キー
        assertEquals(
            ControlRoute.Key(MediaKey.PLAY),
            MediaControlPlanner.plan(
                MediaCommand.TOGGLE,
                MediaCapabilities(pause = true),
                isPlaying = false
            )
        )
    }

    @Test
    fun `next and previous go to the controller when supported`() {
        assertEquals(
            ControlRoute.Transport,
            MediaControlPlanner.plan(MediaCommand.NEXT, full, isPlaying = true)
        )
        assertEquals(
            ControlRoute.Transport,
            MediaControlPlanner.plan(MediaCommand.PREVIOUS, full, isPlaying = true)
        )
    }

    @Test
    fun `next and previous fall back to media keys`() {
        assertEquals(
            ControlRoute.Key(MediaKey.NEXT),
            MediaControlPlanner.plan(MediaCommand.NEXT, MediaCapabilities(), isPlaying = true)
        )
        assertEquals(
            ControlRoute.Key(MediaKey.PREVIOUS),
            MediaControlPlanner.plan(MediaCommand.PREVIOUS, MediaCapabilities(), isPlaying = true)
        )
    }

    @Test
    fun `seek needs the controller and has no key fallback`() {
        assertEquals(
            ControlRoute.Transport,
            MediaControlPlanner.plan(MediaCommand.SEEK, full, isPlaying = true)
        )
        assertNull(MediaControlPlanner.plan(MediaCommand.SEEK, MediaCapabilities(), isPlaying = true))
        assertNull(MediaControlPlanner.keyRoute(MediaCommand.SEEK))
    }

    @Test
    fun `every other command has a key fallback for a failing controller`() {
        assertEquals(ControlRoute.Key(MediaKey.PLAY), MediaControlPlanner.keyRoute(MediaCommand.PLAY))
        assertEquals(
            ControlRoute.Key(MediaKey.PAUSE),
            MediaControlPlanner.keyRoute(MediaCommand.PAUSE)
        )
        assertEquals(
            ControlRoute.Key(MediaKey.PLAY_PAUSE),
            MediaControlPlanner.keyRoute(MediaCommand.TOGGLE)
        )
        assertEquals(ControlRoute.Key(MediaKey.NEXT), MediaControlPlanner.keyRoute(MediaCommand.NEXT))
        assertEquals(
            ControlRoute.Key(MediaKey.PREVIOUS),
            MediaControlPlanner.keyRoute(MediaCommand.PREVIOUS)
        )
    }

    @Test
    fun `a retry uses the absolute direction, never a toggle`() {
        // 切り替えキーを再送すると「再生 → 即停止」になるので、同じ向きのキーだけを使う
        assertEquals(MediaKey.PLAY, MediaControlPlanner.absoluteKeyFor(MediaCommand.PLAY, false))
        assertEquals(MediaKey.PAUSE, MediaControlPlanner.absoluteKeyFor(MediaCommand.PAUSE, true))
        assertEquals(MediaKey.PAUSE, MediaControlPlanner.absoluteKeyFor(MediaCommand.TOGGLE, true))
        assertEquals(MediaKey.PLAY, MediaControlPlanner.absoluteKeyFor(MediaCommand.TOGGLE, false))
        assertNull(MediaControlPlanner.absoluteKeyFor(MediaCommand.SEEK, true))
    }

    @Test
    fun `every command is verified after sending`() {
        // v1.3.2: 曲送りもシークも、曲名・再生位置の変化で「効いたか」を確かめる。
        assertTrue(MediaControlPlanner.isVerifiable(MediaCommand.PLAY))
        assertTrue(MediaControlPlanner.isVerifiable(MediaCommand.PAUSE))
        assertTrue(MediaControlPlanner.isVerifiable(MediaCommand.TOGGLE))
        assertTrue(MediaControlPlanner.isVerifiable(MediaCommand.NEXT))
        assertTrue(MediaControlPlanner.isVerifiable(MediaCommand.PREVIOUS))
        assertTrue(MediaControlPlanner.isVerifiable(MediaCommand.SEEK))
    }

    @Test
    fun `a session that only declares the toggle is marked toggle only`() {
        assertTrue(MediaCapabilities(toggle = true).toggleOnly)
        assertFalse(MediaCapabilities(toggle = true, play = true).toggleOnly)
        assertFalse(MediaCapabilities(toggle = true, pause = true).toggleOnly)
        assertFalse(MediaCapabilities(play = true, pause = true).toggleOnly)
    }

    @Test
    fun `the play pause key chain tries the headset toggle first and the direction last`() {
        // v1.3.3: 向きを決めたキー（PAUSE / PLAY）は、セッションがその action を
        // 宣言していないと OS に捨てられる。イヤホンのボタンと同じ切り替えキーを先に使う。
        assertEquals(
            listOf(MediaKey.PLAY_PAUSE, MediaKey.PAUSE),
            MediaControlPlanner.playPauseKeyChain(wantPlaying = false)
        )
        assertEquals(
            listOf(MediaKey.PLAY_PAUSE, MediaKey.PLAY),
            MediaControlPlanner.playPauseKeyChain(wantPlaying = true)
        )
    }

    @Test
    fun `actions are decoded field by field`() {
        // PLAY(1) | PAUSE(2) | SEEK(32) だけを宣言しているセッション
        val capabilities = MediaControlPlanner.decodeActions(
            actions = 1L or 2L or 32L,
            playBit = 1L,
            pauseBit = 2L,
            toggleBit = 4L,
            nextBit = 8L,
            previousBit = 16L,
            seekBit = 32L
        )
        assertTrue(capabilities.play)
        assertTrue(capabilities.pause)
        assertFalse(capabilities.toggle)
        assertFalse(capabilities.next)
        assertFalse(capabilities.previous)
        assertTrue(capabilities.seek)
        assertFalse("play も pause もあるので toggleOnly ではない", capabilities.toggleOnly)
    }

    @Test
    fun `a session that only declares the toggle is decoded as toggle only`() {
        val capabilities = MediaControlPlanner.decodeActions(
            actions = 4L,
            playBit = 1L,
            pauseBit = 2L,
            toggleBit = 4L,
            nextBit = 8L,
            previousBit = 16L,
            seekBit = 32L
        )
        assertTrue(capabilities.toggleOnly)
        assertTrue(capabilities.next.not())
    }

    @Test
    fun `undeclared actions decode to everything`() {
        val capabilities = MediaControlPlanner.decodeActions(
            actions = 0L,
            playBit = 1L,
            pauseBit = 2L,
            toggleBit = 4L,
            nextBit = 8L,
            previousBit = 16L,
            seekBit = 32L
        )
        assertEquals(MediaCapabilities.ALL, capabilities)
    }

    @Test
    fun `seek counts as done only when the position reached the target`() {
        // 要求 60秒・実際 60.4秒 → 効いた
        assertTrue(MediaControlPlanner.seekTookEffect(60_000L, 60_400L))
        // 1.5秒以内のずれは許す（アプリ側の丸め）
        assertTrue(MediaControlPlanner.seekTookEffect(60_000L, 61_500L))
        // まだ元の位置のまま → 効いていない
        assertFalse(MediaControlPlanner.seekTookEffect(60_000L, 12_000L))
        assertFalse(MediaControlPlanner.seekTookEffect(60_000L, 63_000L))
    }

    @Test
    fun `a track change is detected by the title or a jump back to the start`() {
        // 曲名が変わった
        assertTrue(
            MediaControlPlanner.trackChangeTookEffect(
                titleBefore = "A",
                titleAfter = "B",
                positionBeforeMs = 120_000L,
                positionAfterMs = 0L
            )
        )
        // 同じ曲名でも、頭に戻っていれば曲送りが効いている
        assertTrue(
            MediaControlPlanner.trackChangeTookEffect(
                titleBefore = "A",
                titleAfter = "A",
                positionBeforeMs = 120_000L,
                positionAfterMs = 0L
            )
        )
        // 何も変わっていない
        assertFalse(
            MediaControlPlanner.trackChangeTookEffect(
                titleBefore = "A",
                titleAfter = "A",
                positionBeforeMs = 120_000L,
                positionAfterMs = 121_000L
            )
        )
        // 曲名が空でも、位置が戻っていれば効いたとみなす
        assertTrue(
            MediaControlPlanner.trackChangeTookEffect(
                titleBefore = "",
                titleAfter = "",
                positionBeforeMs = 90_000L,
                positionAfterMs = 1_000L
            )
        )
    }

    // ---- 再生／一時停止の手順（v1.3.4） -------------------------------------

    /**
     * Apple Music が実機で宣言していた組み合わせ（再生中）。
     * PLAY が無いのに PAUSE と PLAY_PAUSE はある、といういびつな形。
     */
    private val appleMusicPlaying = MediaCapabilities(
        play = false,
        pause = true,
        toggle = true,
        next = true,
        previous = true,
        seek = true
    )

    @Test
    fun `pause on a session that declares pause leads with controller plus the absolute key`() {
        val steps = MediaControlPlanner.playPauseSteps(
            wantPlaying = false,
            capabilities = appleMusicPlaying
        )
        // 宣言されていても外部コントローラーの pause() を捨てるアプリがあるので、
        // 向きを決めた PAUSE キーを同じ手で同時に送る（待たない）。
        assertEquals(
            listOf(
                PlayPauseStep.TransportAndKey(MediaKey.PAUSE),
                PlayPauseStep.Key(MediaKey.PLAY_PAUSE),
                PlayPauseStep.Notification
            ),
            steps
        )
    }

    @Test
    fun `play on a session without play still sends the absolute key in the first step`() {
        val steps = MediaControlPlanner.playPauseSteps(
            wantPlaying = true,
            capabilities = appleMusicPlaying
        )
        // PLAY が宣言されておらず、PLAY_PAUSE だけある。コントローラーの play() だけに
        // 任せると Apple Music のように捨てられるので、最初の手に PLAY キーを必ず含める。
        assertEquals(PlayPauseStep.TransportAndKey(MediaKey.PLAY), steps.first())
        assertTrue(steps.contains(PlayPauseStep.Key(MediaKey.PLAY_PAUSE)))
        assertEquals(PlayPauseStep.Notification, steps.last())
    }

    @Test
    fun `a learned package gets the key first even when the controller is declared`() {
        val steps = MediaControlPlanner.playPauseSteps(
            wantPlaying = false,
            capabilities = full,
            preferKeys = true
        )
        assertEquals(PlayPauseStep.Key(MediaKey.PAUSE), steps.first())
        assertEquals(PlayPauseStep.Transport, steps[1])
    }

    @Test
    fun `a session that declares nothing still gets a play and pause route`() {
        val steps = MediaControlPlanner.playPauseSteps(
            wantPlaying = true,
            capabilities = MediaCapabilities()
        )
        assertEquals(PlayPauseStep.Key(MediaKey.PLAY), steps.first())
        assertEquals(PlayPauseStep.Transport, steps[1])
        assertEquals(PlayPauseStep.Key(MediaKey.PLAY_PAUSE), steps[2])
        assertEquals(PlayPauseStep.Notification, steps.last())
    }

    @Test
    fun `every play pause plan ends with the notification button`() {
        for (wantPlaying in listOf(true, false)) {
            for (capabilities in listOf(full, appleMusicPlaying, MediaCapabilities())) {
                val steps = MediaControlPlanner.playPauseSteps(wantPlaying, capabilities)
                assertEquals(PlayPauseStep.Notification, steps.last())
            }
        }
    }

    // ---- シークの判定（v1.3.4） -------------------------------------------

    @Test
    fun `a seek is accepted when the position matches after the elapsed play time`() {
        // 98秒へ動かしてから2秒後に読んだ。再生中なので100秒前後なら効いている。
        assertTrue(
            MediaControlPlanner.seekTookEffectAfter(
                requestedMs = 98_000L,
                actualMs = 100_100L,
                elapsedSinceRequestMs = 2_000L,
                playing = true
            )
        )
    }

    @Test
    fun `a seek that was ignored is recognised even when the music kept playing`() {
        // 96秒から98秒へ動かしたいのに、97秒のまま（止まってはいないが、頭出しされていない）
        assertFalse(
            MediaControlPlanner.seekTookEffectAfter(
                requestedMs = 98_000L,
                actualMs = 97_600L,
                elapsedSinceRequestMs = 2_000L,
                playing = true
            )
        )
    }

    @Test
    fun `a paused seek does not expect the position to advance`() {
        assertTrue(
            MediaControlPlanner.seekTookEffectAfter(
                requestedMs = 30_000L,
                actualMs = 30_400L,
                elapsedSinceRequestMs = 3_000L,
                playing = false
            )
        )
        assertFalse(
            MediaControlPlanner.seekTookEffectAfter(
                requestedMs = 30_000L,
                actualMs = 33_500L,
                elapsedSinceRequestMs = 3_000L,
                playing = false
            )
        )
    }
}
