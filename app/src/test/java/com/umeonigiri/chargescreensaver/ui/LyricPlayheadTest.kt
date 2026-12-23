package com.umeonigiri.chargescreensaver.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.9.9: 歌詞のカラオケ色を進める位置（[LyricPlayhead]）を確かめる。
 *
 * 依頼：「歌詞の色付けがバグってる」。実機の動画では、白くなった部分が
 * 一瞬で後ろへ戻ったり、1秒以上止まってから飛んだりしていた。
 */
class LyricPlayheadTest {

    private val lineStart = 10_000L
    private val lineEnd = 20_000L

    private fun at(
        playhead: LyricPlayhead,
        nowMs: Long,
        liveMs: Long,
        fallbackMs: Long,
        playing: Boolean = true
    ): Long = playhead.advance(
        lineStartMs = lineStart,
        lineEndMs = lineEnd,
        liveMs = liveMs,
        fallbackMs = fallbackMs,
        playing = playing,
        nowMs = nowMs
    )

    @Test
    fun `通知の位置が少し前に戻っても色は戻らない`() {
        val playhead = LyricPlayhead()
        // 通知が作り直されるたびに位置が 400ms ほど前に飛ぶ（実機で見たちらつき）。
        val positions = listOf(11_000L, 12_400L, 12_000L, 12_300L, 11_900L, 12_500L)
        var shown = 0L
        positions.forEachIndexed { index, position ->
            val next = at(playhead, nowMs = index * 250L, liveMs = position, fallbackMs = 12_000L)
            assertTrue("色が後ろへ戻った（${shown} → ${next}）", next >= shown)
            shown = next
        }
    }

    @Test
    fun `通知の位置が止まっていても、1秒ごとの位置で毎フレーム進む`() {
        val playhead = LyricPlayhead()
        // ライブ位置は 12_000 のまま固まっている（＝通知が更新されていない）。
        at(playhead, nowMs = 0L, liveMs = 12_000L, fallbackMs = 12_000L)
        val after250 = at(playhead, nowMs = 250L, liveMs = 12_000L, fallbackMs = 12_000L)
        val after500 = at(playhead, nowMs = 500L, liveMs = 12_000L, fallbackMs = 12_000L)
        assertEquals(12_250L, after250)
        assertEquals(12_500L, after500)
    }

    @Test
    fun `ライブ位置の方が進んでいればそちらを使う`() {
        val playhead = LyricPlayhead()
        at(playhead, nowMs = 0L, liveMs = 12_000L, fallbackMs = 12_000L)
        val next = at(playhead, nowMs = 100L, liveMs = 16_000L, fallbackMs = 12_000L)
        assertEquals(16_000L, next)
    }

    @Test
    fun `一時停止中はフレームが進んでも色は進まない`() {
        val playhead = LyricPlayhead()
        at(playhead, nowMs = 0L, liveMs = 12_000L, fallbackMs = 12_000L, playing = false)
        val later = at(playhead, nowMs = 3_000L, liveMs = 12_000L, fallbackMs = 12_000L, playing = false)
        assertEquals(12_000L, later)
    }

    @Test
    fun `シークで大きく戻したら、その位置から描き直す`() {
        val playhead = LyricPlayhead()
        at(playhead, nowMs = 0L, liveMs = 18_000L, fallbackMs = 18_000L)
        // 曲を 5秒ぶん戻した（行の中では 13_000 へ）
        val seeked = at(playhead, nowMs = 200L, liveMs = 13_000L, fallbackMs = 13_000L)
        assertEquals(13_000L, seeked)
    }

    @Test
    fun `行が変わったら前の行の進みを引きずらない`() {
        val playhead = LyricPlayhead()
        at(playhead, nowMs = 0L, liveMs = 19_500L, fallbackMs = 19_500L)
        val nextLine = playhead.advance(
            lineStartMs = 20_000L,
            lineEndMs = 30_000L,
            liveMs = 20_100L,
            fallbackMs = 20_100L,
            playing = true,
            nowMs = 500L
        )
        assertEquals(20_100L, nextLine)
    }

    @Test
    fun `行の終わりを越えない（行は満タンで止まる）`() {
        val playhead = LyricPlayhead()
        at(playhead, nowMs = 0L, liveMs = 19_800L, fallbackMs = 19_800L)
        val next = at(playhead, nowMs = 4_000L, liveMs = 26_000L, fallbackMs = 26_000L)
        assertEquals(lineEnd, next)
    }

    @Test
    fun `行の始まりより前は行の頭で止まる`() {
        val playhead = LyricPlayhead()
        val first = at(playhead, nowMs = 0L, liveMs = 8_000L, fallbackMs = 8_000L)
        assertEquals(lineStart, first)
    }
}
