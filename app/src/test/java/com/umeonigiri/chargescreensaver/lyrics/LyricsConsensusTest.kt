package com.umeonigiri.chargescreensaver.lyrics

import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Test

class LyricsConsensusTest {

    private fun song(text: String): LyricsSong = LyricsSong(
        synced = text.lineSequence()
            .filter { it.isNotBlank() }
            .mapIndexed { index, line -> LyricLine(index * 5_000L, line) }
            .toList(),
        plain = null,
        instrumental = false,
        trackName = "Example Track",
        artistName = "Example Artist"
    )

    @Test
    fun `same lyrics have high similarity`() {
        val text = """
            静かな夜に星がひとつずつ灯る
            遠くの街の明かりを眺めている
            風が窓辺を通り過ぎていく
            明日の景色を思い浮かべている
            小さな願いを胸にしまって歩く
            新しい朝がゆっくり近づいてくる
        """.trimIndent()

        val similarity = LyricsConsensus.similarity(song(text), song(text))
        assertTrue(similarity >= LyricsConsensus.CORROBORATE_THRESHOLD)
        assertEquals(100, LyricsConsensus.percent(similarity))
    }

    @Test
    fun `short common phrase alone does not corroborate`() {
        val a = song("""
            同じ短いフレーズ
            こちらには別の展開が続いていく
            青い景色を越えて遠くまで歩く
            静かな場所で新しい道を探している
            昨日とは違う風が頬をそっと通り過ぎる
            小さな灯りを目印にして先へ進んでいく
        """.trimIndent())
        val b = song("""
            同じ短いフレーズ
            こちらとは違う物語が始まっていく
            雨上がりの空を見上げて深呼吸する
            いつか見た景色を思い出している
            遠くの駅から新しい列車が走り出す
            窓の向こうに広がる街並みを眺めている
        """.trimIndent())

        assertTrue(!LyricsConsensus.corroborates(a, b))
    }

    @Test
    fun `short lyrics are not enough for consensus`() {
        val a = song("短い歌詞だけ")
        val b = song("短い歌詞だけ")
        assertEquals(0f, LyricsConsensus.similarity(a, b), 0.0001f)
        assertTrue(!LyricsConsensus.corroborates(a, b))
    }

    @Test
    fun `empty lyrics do not match`() {
        assertEquals(0f, LyricsConsensus.similarity(song(""), song("")), 0.0001f)
    }
}
