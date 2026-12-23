package com.umeonigiri.chargescreensaver.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * カラオケ風の単語ハイライト（v1.6.0〜v1.6.2）の境界値テスト。
 *
 * - `progressAt`: 歌い始め・歌い終わり・0ms幅の単語で 0f/1f を正しく返す
 * - `wipeStops`: 左→右ワイプの色の停止位置が単調で、0f/1f では単色になる
 * - `liftAt`: 発声中だけ浮き上がり、単語の頭と尻で 0 に戻る
 */
class WordHighlightTest {

    private val word = WordTiming(startMs = 1_000L, endMs = 2_000L, text = "光")

    @Test
    fun `progress is zero before the word starts`() {
        assertEquals(0f, WordHighlight.progressAt(word, 0L), 0.001f)
        assertEquals(0f, WordHighlight.progressAt(word, 999L), 0.001f)
        assertEquals(0f, WordHighlight.progressAt(word, 1_000L), 0.001f)
    }

    @Test
    fun `progress is one once the word has been sung`() {
        assertEquals(1f, WordHighlight.progressAt(word, 2_000L), 0.001f)
        assertEquals(1f, WordHighlight.progressAt(word, 2_001L), 0.001f)
        assertEquals(1f, WordHighlight.progressAt(word, 60_000L), 0.001f)
    }

    @Test
    fun `progress follows the position inside the word`() {
        assertEquals(0.25f, WordHighlight.progressAt(word, 1_250L), 0.001f)
        assertEquals(0.5f, WordHighlight.progressAt(word, 1_500L), 0.001f)
        assertEquals(0.75f, WordHighlight.progressAt(word, 1_750L), 0.001f)
        // 位置が進むほど単調に増える（塗りが戻らない）
        var last = -1f
        for (position in 1_000L..2_000L step 25L) {
            val current = WordHighlight.progressAt(word, position)
            assertTrue("progress at $position went backwards", current >= last)
            last = current
        }
    }

    @Test
    fun `zero length word does not divide by zero`() {
        val instant = WordTiming(startMs = 5_000L, endMs = 5_000L, text = "、")
        assertEquals(0f, WordHighlight.progressAt(instant, 4_999L), 0.001f)
        assertEquals(0f, WordHighlight.progressAt(instant, 5_000L), 0.001f)
        assertEquals(1f, WordHighlight.progressAt(instant, 5_001L), 0.001f)
        assertEquals(0f, WordHighlight.liftAt(instant, 5_000L), 0.001f)
    }

    @Test
    fun `alpha keeps the contrast between sung and unsung words`() {
        assertEquals(WordHighlight.DIM_ALPHA, WordHighlight.alphaAt(word, 1_000L), 0.001f)
        assertEquals(1f, WordHighlight.alphaAt(word, 2_000L), 0.001f)
        // 未唱は 0.32 前後、既唱は 1.0 で、はっきり差がある
        assertEquals(0.32f, WordHighlight.DIM_ALPHA, 0.001f)
        assertEquals(
            WordHighlight.DIM_ALPHA + (1f - WordHighlight.DIM_ALPHA) * 0.5f,
            WordHighlight.alphaAt(word, 1_500L),
            0.001f
        )
    }

    @Test
    fun `wipe stops are solid at both ends`() {
        assertNull(WordHighlight.wipeStops(0f))
        assertNull(WordHighlight.wipeStops(-0.5f))
        assertNull(WordHighlight.wipeStops(1f))
        assertNull(WordHighlight.wipeStops(1.5f))
    }

    @Test
    fun `wipe stops leave a narrow feathered edge around the progress`() {
        val stops = WordHighlight.wipeStops(0.5f, feather = 0.1f)
        assertEquals(4, stops!!.size)
        assertEquals(0f, stops[0], 0.0001f)
        assertEquals(0.45f, stops[1], 0.0001f)
        assertEquals(0.55f, stops[2], 0.0001f)
        assertEquals(1f, stops[3], 0.0001f)
        // v1.6.3: 1文字のトークンは幅の25〜34%（1文字でも柔らかく見える）、長い英単語は12%前後まで狭める
        assertTrue(WordHighlight.featherFor(1) in 0.25f..0.34f)
        assertTrue(WordHighlight.featherFor(2) in 0.25f..0.34f)
        assertTrue(WordHighlight.featherFor(10) in 0.10f..0.14f)
        assertEquals(WordHighlight.WIPE_FEATHER, WordHighlight.featherFor(1), 0.0001f)
        assertEquals(WordHighlight.WIPE_FEATHER_LONG, WordHighlight.featherFor(6), 0.0001f)
    }

    @Test
    fun `wipe stops stay ordered at the very start and end of a word`() {
        for (progress in listOf(0.001f, 0.01f, 0.05f, 0.5f, 0.95f, 0.99f, 0.999f)) {
            val stops = WordHighlight.wipeStops(progress)!!
            // 0 → 1 のあいだで、順番が逆転しない（Skia が要求する単調増加）
            for (i in 1 until stops.size) {
                assertTrue("stops not ordered at $progress: ${stops.toList()}", stops[i] >= stops[i - 1])
            }
            assertEquals(0f, stops.first(), 0.0001f)
            assertEquals(1f, stops.last(), 0.0001f)
            // 境目は必ず進んだ位置の前後にある
            assertTrue(stops[1] <= progress + 0.0001f)
            assertTrue(stops[2] >= progress - 0.0001f)
        }
    }

    @Test
    fun `lift is zero outside the word and peaks while singing`() {
        assertEquals(0f, WordHighlight.liftAt(word, 500L), 0.001f)
        assertEquals(0f, WordHighlight.liftAt(word, 1_000L), 0.001f)
        assertEquals(0f, WordHighlight.liftAt(word, 2_000L), 0.001f)
        assertEquals(0f, WordHighlight.liftAt(word, 3_000L), 0.001f)
        // 単語の真ん中では浮き上がりきる
        assertEquals(1f, WordHighlight.liftAt(word, 1_500L), 0.001f)
        // 頭と尻では 0 から滑らかに上がる（途中は 0 と 1 のあいだ）
        val rising = WordHighlight.liftAt(word, 1_045L)
        assertTrue(rising > 0f && rising < 1f)
        val falling = WordHighlight.liftAt(word, 1_955L)
        assertTrue(falling > 0f && falling < 1f)
    }

    @Test
    fun `lift rises from zero at the start of a short word`() {
        val short = WordTiming(startMs = 0L, endMs = 100L, text = "a")
        assertEquals(0f, WordHighlight.liftAt(short, 0L), 0.001f)
        // 短い単語でも、区間の半分までで浮き上がりきる
        assertEquals(1f, WordHighlight.liftAt(short, 50L), 0.001f)
        val values = (0L..100L step 5L).map { WordHighlight.liftAt(short, it) }
        assertTrue(values.all { it in 0f..1f })
        // 頭から真ん中までは単調に増える
        for (i in 1..10) assertTrue(values[i] >= values[i - 1])
    }
}
