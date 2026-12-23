package com.umeonigiri.chargescreensaver.ui

import com.umeonigiri.chargescreensaver.service.MediaInfoState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.8.2: プレーヤーモードのシークバーの進捗。
 *
 * 「1秒ごとに飛ぶ」ではなく、描画のたびに（時計で）位置を進めることを確かめる。
 * 依頼：「ジャケット拡大画面での操作バーの動きが滑らかではないから他の操作バーと
 * 同じようにして」。
 */
class PlayerSeekSmoothingTest {

    private fun media(
        positionMs: Long,
        updatedAtElapsedMs: Long,
        durationMs: Long = 200_000L,
        isPlaying: Boolean = true,
        speed: Float = 1f
    ) = MediaInfoState(
        hasPermission = true,
        isActive = true,
        title = "曲",
        artist = "歌手",
        isPlaying = isPlaying,
        playingStrict = isPlaying,
        positionMs = positionMs,
        durationMs = durationMs,
        playbackSpeed = speed,
        lastPositionUpdateElapsedMs = updatedAtElapsedMs
    )

    @Test
    fun `再生中はフレームごとに進捗が進む`() {
        val state = media(positionMs = 10_000L, updatedAtElapsedMs = 5_000L)
        val base = PlayerSeekSmoothing.liveFraction(state, durationMs = 200_000L, nowElapsedMs = 5_000L)
        val next = PlayerSeekSmoothing.liveFraction(state, durationMs = 200_000L, nowElapsedMs = 5_016L)

        assertEquals(0.05f, base, 0.0001f)
        // 16ms で 16ms ぶん進む（1秒更新のあいだも滑らかに動く）
        assertTrue(next > base)
        assertEquals(base + 16f / 200_000f, next, 0.0001f)
    }

    @Test
    fun `再生位置が古いままでも時計の経過で進む`() {
        val state = media(positionMs = 0L, updatedAtElapsedMs = 1_000L)
        val afterTenSeconds = PlayerSeekSmoothing.liveFraction(
            state,
            durationMs = 100_000L,
            nowElapsedMs = 11_000L
        )
        assertEquals(0.10f, afterTenSeconds, 0.0001f)
    }

    @Test
    fun `曲の長さを超えない`() {
        val state = media(positionMs = 99_000L, updatedAtElapsedMs = 1_000L, durationMs = 100_000L)
        val fraction = PlayerSeekSmoothing.liveFraction(state, 100_000L, nowElapsedMs = 60_000L)
        assertEquals(1f, fraction, 0f)
    }

    @Test
    fun `一時停止中は1秒更新の位置のまま止める`() {
        val paused = PlayerSeekSmoothing.restingFraction(
            currentMs = 42_000L,
            durationMs = 200_000L,
            scrubFraction = null
        )
        assertEquals(0.21f, paused, 0.0001f)
    }

    @Test
    fun `ドラッグ中は指の位置をそのまま使う`() {
        val dragged = PlayerSeekSmoothing.restingFraction(
            currentMs = 42_000L,
            durationMs = 200_000L,
            scrubFraction = 0.75f
        )
        assertEquals(0.75f, dragged, 0f)
        // 0..1 の外は丸める
        assertEquals(1f, PlayerSeekSmoothing.restingFraction(0L, 100L, 1.4f), 0f)
        assertEquals(0f, PlayerSeekSmoothing.restingFraction(0L, 100L, -0.4f), 0f)
    }

    @Test
    fun `曲の長さが分からないときは0`() {
        val state = media(positionMs = 5_000L, updatedAtElapsedMs = 1_000L, durationMs = 0L)
        assertEquals(0f, PlayerSeekSmoothing.liveFraction(state, 0L, 9_000L), 0f)
    }
}
