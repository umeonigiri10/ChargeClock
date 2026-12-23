package com.umeonigiri.chargescreensaver.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.2.0: 再生バーのシーク計算。
 * バー上のタップ／ドラッグ位置から再生位置を求め、曲の長さの外へは出さないことを確かめる。
 * v1.2.2: 縦棒の中心が波線の終端と一致し、終盤でも波線が縦棒の右へ突き抜けないことを確かめる。
 */
class PlaybackSeekTest {

    @Test
    fun `progress is a fraction of the duration`() {
        assertEquals(0f, PlaybackSeek.progress(0L, 120_000L), 0.0001f)
        assertEquals(0.25f, PlaybackSeek.progress(30_000L, 120_000L), 0.0001f)
        assertEquals(1f, PlaybackSeek.progress(120_000L, 120_000L), 0.0001f)
    }

    @Test
    fun `progress is clamped when the position runs past the end`() {
        assertEquals(1f, PlaybackSeek.progress(150_000L, 120_000L), 0.0001f)
        assertEquals(0f, PlaybackSeek.progress(-5_000L, 120_000L), 0.0001f)
    }

    @Test
    fun `progress is zero when the duration is unknown`() {
        assertEquals(0f, PlaybackSeek.progress(30_000L, 0L), 0.0001f)
        assertEquals(0f, PlaybackSeek.progress(30_000L, -1L), 0.0001f)
    }

    @Test
    fun `fraction maps the pointer position across the bar`() {
        assertEquals(0f, PlaybackSeek.fractionAt(0f, 300f), 0.0001f)
        assertEquals(0.5f, PlaybackSeek.fractionAt(150f, 300f), 0.0001f)
        assertEquals(1f, PlaybackSeek.fractionAt(300f, 300f), 0.0001f)
    }

    @Test
    fun `fraction is clamped outside the bar`() {
        assertEquals(0f, PlaybackSeek.fractionAt(-40f, 300f), 0.0001f)
        assertEquals(1f, PlaybackSeek.fractionAt(420f, 300f), 0.0001f)
    }

    @Test
    fun `fraction is zero when the bar has no width`() {
        assertEquals(0f, PlaybackSeek.fractionAt(100f, 0f), 0.0001f)
    }

    @Test
    fun `fraction becomes a seek position`() {
        assertEquals(0L, PlaybackSeek.positionMsAt(0f, 200_000L))
        assertEquals(100_000L, PlaybackSeek.positionMsAt(0.5f, 200_000L))
        assertEquals(200_000L, PlaybackSeek.positionMsAt(1f, 200_000L))
    }

    @Test
    fun `position from a fraction stays inside the track`() {
        assertEquals(0L, PlaybackSeek.positionMsAt(-0.2f, 200_000L))
        assertEquals(200_000L, PlaybackSeek.positionMsAt(1.4f, 200_000L))
        assertEquals(0L, PlaybackSeek.positionMsAt(0.5f, 0L))
    }

    @Test
    fun `target seek position is clamped to the track`() {
        assertEquals(0L, PlaybackSeek.targetMs(-1_000L, 200_000L))
        assertEquals(42_000L, PlaybackSeek.targetMs(42_000L, 200_000L))
        assertEquals(200_000L, PlaybackSeek.targetMs(250_000L, 200_000L))
    }

    @Test
    fun `target seek keeps a positive position when the duration is unknown`() {
        assertEquals(42_000L, PlaybackSeek.targetMs(42_000L, 0L))
        assertEquals(0L, PlaybackSeek.targetMs(-1L, 0L))
    }

    @Test
    fun `thumb sits on the progress point`() {
        // 300px のバー、縦棒の半幅 1.75px
        assertEquals(1.75f, PlaybackSeek.thumbCenterX(0f, 300f, 1.75f), 0.0001f)
        assertEquals(150f, PlaybackSeek.thumbCenterX(0.5f, 300f, 1.75f), 0.0001f)
        assertEquals(298.25f, PlaybackSeek.thumbCenterX(1f, 300f, 1.75f), 0.0001f)
    }

    @Test
    fun `thumb center is the wave head late in the song`() {
        // v1.2.2: 波打つバーの進捗の頭は fraction * width（300px × 0.894 = 268.2px）。
        // v1.2.1 は両端を縦棒の半幅ぶん内側へ寄せた範囲で割っていたため約 265.8px にずれていた。
        assertEquals(268.2f, PlaybackSeek.thumbCenterX(0.894f, 300f, 1.75f), 0.01f)
    }

    @Test
    fun `thumb center is the progress point except at the clamped ends`() {
        val width = 300f
        val half = 1.75f
        for (fraction in listOf(0.1f, 0.25f, 0.5f, 0.75f, 0.9f, 0.99f)) {
            assertEquals(
                fraction * width,
                PlaybackSeek.thumbCenterX(fraction, width, half),
                0.0001f
            )
        }
    }

    @Test
    fun `tap position and thumb center agree under the finger`() {
        val width = 300f
        val half = 1.75f
        for (x in listOf(10f, 75f, 150f, 225f, 267f, 290f)) {
            val fraction = PlaybackSeek.fractionAt(x, width)
            assertEquals(x, PlaybackSeek.thumbCenterX(fraction, width, half), 0.001f)
        }
    }

    @Test
    fun `round wave cap stays hidden under the thumb`() {
        // 波線の丸い先端（進捗の頭 + 線幅の半分 1.25px）が縦棒の右端を超えない。
        val width = 300f
        val half = 1.75f
        val strokeHalf = 1.25f
        for (fraction in listOf(0f, 0.1f, 0.5f, 0.894f, 0.99f, 1f)) {
            val center = PlaybackSeek.thumbCenterX(fraction, width, half)
            // バー側も端では線端のぶん内側でクランプされる
            val waveTip = (fraction * width).coerceAtMost(width - strokeHalf) + strokeHalf
            assertTrue(waveTip <= center + half + 0.0001f)
        }
    }

    @Test
    fun `thumb stays inside the bar at the ends`() {
        assertEquals(1.75f, PlaybackSeek.thumbCenterX(-0.4f, 300f, 1.75f), 0.0001f)
        assertEquals(298.25f, PlaybackSeek.thumbCenterX(1.6f, 300f, 1.75f), 0.0001f)
    }

    @Test
    fun `thumb is centered while the bar is narrower than twice its width`() {
        // 幅4pxで縦棒の半幅2.5pxだと両端に収める余地がないので中央
        assertEquals(2f, PlaybackSeek.thumbCenterX(0f, 4f, 2.5f), 0.0001f)
        assertEquals(2f, PlaybackSeek.thumbCenterX(1f, 4f, 2.5f), 0.0001f)
    }

    @Test
    fun `thumb is at the left edge when the bar has no width`() {
        assertEquals(0f, PlaybackSeek.thumbCenterX(0.5f, 0f, 1.75f), 0.0001f)
    }

    // ---- いまの再生位置（v1.3.5） ---------------------------------------------

    @Test
    fun `a playing track advances from its last update`() {
        // 10秒の位置を 1,000ms 前に記録していて、そこから 2秒経っている
        val position = PlaybackSeek.extrapolatedPositionMs(
            basePositionMs = 10_000L,
            playing = true,
            speed = 1f,
            lastUpdateElapsedMs = 5_000L,
            nowElapsedMs = 7_000L
        )
        assertEquals(12_000L, position)
    }

    @Test
    fun `a paused track stays at its last position`() {
        val position = PlaybackSeek.extrapolatedPositionMs(
            basePositionMs = 10_000L,
            playing = false,
            speed = 1f,
            lastUpdateElapsedMs = 5_000L,
            nowElapsedMs = 60_000L
        )
        assertEquals(10_000L, position)
    }

    @Test
    fun `the speed is applied to the elapsed time`() {
        val position = PlaybackSeek.extrapolatedPositionMs(
            basePositionMs = 0L,
            playing = true,
            speed = 2f,
            lastUpdateElapsedMs = 1_000L,
            nowElapsedMs = 2_000L
        )
        assertEquals(2_000L, position)
    }

    @Test
    fun `a stale or missing update time does not move the position`() {
        assertEquals(
            10_000L,
            PlaybackSeek.extrapolatedPositionMs(10_000L, true, 1f, 0L, 60_000L)
        )
        // 更新時刻が未来（端末の時計のずれ）でもマイナスには進まない
        assertEquals(
            10_000L,
            PlaybackSeek.extrapolatedPositionMs(10_000L, true, 1f, 70_000L, 60_000L)
        )
    }

    @Test
    fun `a negative base position and speed fall back to zero and normal speed`() {
        assertEquals(
            3_000L,
            PlaybackSeek.extrapolatedPositionMs(-5_000L, true, 0f, 1_000L, 4_000L)
        )
    }

    @Test
    fun `seeking to a position is recognised after the track plays on`() {
        // 96秒から 200秒へシークし、1秒後に読んだ位置（曲は進んでいる）
        val target = 200_000L
        val actual = PlaybackSeek.extrapolatedPositionMs(target, true, 1f, 10_000L, 11_000L)
        assertTrue(MediaControlPlanner.seekTookEffectAfter(target, actual, 1_000L, true))
    }

    @Test
    fun `an ignored seek is not recognised`() {
        // シークが無視され、前の位置から再生が進んでいるだけ
        val target = 200_000L
        val actual = PlaybackSeek.extrapolatedPositionMs(96_000L, true, 1f, 10_000L, 11_000L)
        assertTrue(!MediaControlPlanner.seekTookEffectAfter(target, actual, 1_000L, true))
    }
}
