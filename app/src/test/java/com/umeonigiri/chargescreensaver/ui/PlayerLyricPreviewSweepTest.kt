package com.umeonigiri.chargescreensaver.ui

import com.umeonigiri.chargescreensaver.lyrics.LyricLine
import com.umeonigiri.chargescreensaver.lyrics.WordTiming
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.8.2: 曲タブ（ジャケット拡大画面）の1行歌詞を、1文字ずつ塗るかの判定。
 *
 * 依頼：「ごめんあとジャケット拡大画面の歌詞は対応してるやつだったら他の歌詞表示と
 * 同じように1文字ずつ変化するようにして」。
 */
class PlayerLyricPreviewSweepTest {

    private val words = listOf(
        WordTiming(0L, 200L, "夜"),
        WordTiming(200L, 400L, "に"),
        WordTiming(400L, 800L, "駆ける")
    )

    @Test
    fun `単語のタイミングがある行は1文字ずつ塗る`() {
        assertTrue(
            PlayerLyricPreviewSweep.usesSweep(
                LyricLine(timeMs = 1_000L, text = "夜明けのテスト曲", endMs = 2_000L, words = words)
            )
        )
    }

    @Test
    fun `行単位の歌詞は今までどおり単色`() {
        // LRC だけの歌詞（単語タイミングなし）
        assertFalse(
            PlayerLyricPreviewSweep.usesSweep(
                LyricLine(timeMs = 1_000L, text = "夜明けのテスト曲", endMs = 2_000L)
            )
        )
    }

    @Test
    fun `行が無いときや空行は塗らない`() {
        assertFalse(PlayerLyricPreviewSweep.usesSweep(null))
        assertFalse(
            PlayerLyricPreviewSweep.usesSweep(
                LyricLine(timeMs = 1_000L, text = "   ", endMs = 2_000L, words = words)
            )
        )
    }

    @Test
    fun `長い行でも1行の枠に収める（maxLinesは1のまま）`() {
        // 実際の描画は SweptLyricRow（maxLines = 1）。ここでは判定だけを確かめる。
        val line = LyricLine(
            timeMs = 0L,
            text = "とても長い歌詞が続いてもプレビューは1行のまま崩れないことを確かめる行",
            words = words
        )
        assertTrue(PlayerLyricPreviewSweep.usesSweep(line))
    }
}
