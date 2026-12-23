package com.umeonigiri.chargescreensaver.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * v1.3.3: 間奏の「・・・」を、時間に合わせて左から濃くしていく計算。
 *
 * 3つのドットは間奏の進捗を3等分した区間を1つずつ受け持つ。
 * 右のドットが濃くなりきる時刻が、次の歌詞に切り替わる時刻と一致する。
 */
class InterludeDotsTest {

    private val minAlpha = LyricsMetrics.INTERLUDE_DOT_MIN_ALPHA
    private val maxAlpha = LyricsMetrics.INTERLUDE_DOT_MAX_ALPHA

    @Test
    fun `all dots start at the minimum alpha`() {
        for (index in 0 until InterludeDots.COUNT) {
            val fill = InterludeDots.fillOf(index, 0f)
            assertEquals("index=$index", 0f, fill, 0.0001f)
            assertEquals(minAlpha, InterludeDots.alphaOf(index, 0f, minAlpha, maxAlpha), 0.0001f)
        }
    }

    @Test
    fun `the left dot fills first`() {
        val progress = 1f / 6f
        assertEquals(0.5f, InterludeDots.fillOf(0, progress), 0.0001f)
        assertEquals(0f, InterludeDots.fillOf(1, progress), 0.0001f)
        assertEquals(0f, InterludeDots.fillOf(2, progress), 0.0001f)
    }

    @Test
    fun `dots fill one after another from the left`() {
        // 1/3 で左が濃くなりきり、真ん中が動きはじめる
        assertEquals(1f, InterludeDots.fillOf(0, 1f / 3f), 0.0001f)
        assertEquals(0f, InterludeDots.fillOf(1, 1f / 3f), 0.0001f)

        // 1/2 では左が満点、真ん中が半分
        assertEquals(1f, InterludeDots.fillOf(0, 0.5f), 0.0001f)
        assertEquals(0.5f, InterludeDots.fillOf(1, 0.5f), 0.0001f)
        assertEquals(0f, InterludeDots.fillOf(2, 0.5f), 0.0001f)

        // 5/6 では右が半分
        assertEquals(1f, InterludeDots.fillOf(0, 5f / 6f), 0.0001f)
        assertEquals(1f, InterludeDots.fillOf(1, 5f / 6f), 0.0001f)
        assertEquals(0.5f, InterludeDots.fillOf(2, 5f / 6f), 0.0001f)
    }

    @Test
    fun `all three are full exactly when the next lyric arrives`() {
        for (index in 0 until InterludeDots.COUNT) {
            assertEquals(1f, InterludeDots.fillOf(index, 1f), 0.0001f)
            assertEquals(maxAlpha, InterludeDots.alphaOf(index, 1f, minAlpha, maxAlpha), 0.0001f)
        }
    }

    @Test
    fun `alpha moves from the minimum to the maximum with the fill`() {
        val half = InterludeDots.alphaOf(0, 1f / 6f, minAlpha, maxAlpha)
        assertEquals((minAlpha + maxAlpha) / 2f, half, 0.0001f)
        // 0.22 → 1.0 の範囲に収まる
        assertEquals(0.22f, minAlpha, 0.0001f)
        assertEquals(1f, maxAlpha, 0.0001f)
    }

    @Test
    fun `progress outside 0 to 1 is clamped`() {
        assertEquals(0f, InterludeDots.fillOf(0, -2f), 0.0001f)
        assertEquals(1f, InterludeDots.fillOf(2, 4f), 0.0001f)
    }

    @Test
    fun `an index outside the dot count is empty`() {
        assertEquals(0f, InterludeDots.fillOf(-1, 1f), 0.0001f)
        assertEquals(0f, InterludeDots.fillOf(InterludeDots.COUNT, 1f), 0.0001f)
    }

    // ---- 拡大縮小（v1.3.5 → v1.3.7） --------------------------------------

    @Test
    fun `the first dot is at the middle size when the pulse phase is zero`() {
        // sin(0) = 0。位相のずれがないドットは、起点では下限と上限の中間。
        val mid = (InterludeDots.SCALE_MIN + InterludeDots.SCALE_MAX) / 2f
        assertEquals(mid, InterludeDots.scaleOf(0, 0f), 0.0001f)
        assertEquals(mid, InterludeDots.scaleOf(0, 0.5f), 0.0001f)
        assertEquals(mid, InterludeDots.scaleOf(0, 1f), 0.0001f)
    }

    @Test
    fun `the scale stays between the small and the large size`() {
        var phase = 0f
        while (phase <= 1f) {
            for (index in 0 until InterludeDots.COUNT) {
                val scale = InterludeDots.scaleOf(index, phase)
                assertEquals("index=$index phase=$phase", true, scale >= InterludeDots.SCALE_MIN - 0.0001f)
                assertEquals("index=$index phase=$phase", true, scale <= InterludeDots.SCALE_MAX + 0.0001f)
            }
            phase += 0.02f
        }
        // 小さくふくらんで縮む範囲（0.85〜1.25 程度）
        assertEquals(true, InterludeDots.SCALE_MIN in 0.7f..0.9f)
        assertEquals(true, InterludeDots.SCALE_MAX in 1.15f..1.3f)
    }

    @Test
    fun `the pulse reaches both ends of the range`() {
        // 位相 0.25 で sin が最大、0.75 で最小。
        assertEquals(InterludeDots.SCALE_MAX, InterludeDots.scaleOf(0, 0.25f), 0.0001f)
        assertEquals(InterludeDots.SCALE_MIN, InterludeDots.scaleOf(0, 0.75f), 0.0001f)
    }

    @Test
    fun `all three dots scale together`() {
        // v1.3.7: 本人の「3つ同時に拡大縮小するようにしてほしい」で位相差をなくした。
        // どの時点でも、左・中央・右の大きさはまったく同じになる。
        var phase = 0f
        while (phase <= 1f) {
            val left = InterludeDots.scaleOf(0, phase)
            for (index in 1 until InterludeDots.COUNT) {
                assertEquals("index=$index phase=$phase", left, InterludeDots.scaleOf(index, phase), 0.0001f)
            }
            phase += 0.02f
        }
    }

    @Test
    fun `the phase step is zero so no dot lags behind`() {
        assertEquals(0f, InterludeDots.SCALE_PHASE_STEP, 0f)
        // v1.3.5 の 0.16f のようなずれが戻っていないこと。
        assertEquals(false, InterludeDots.SCALE_PHASE_STEP > 0f)
    }

    @Test
    fun `all three dots reach the largest and the smallest size at the same time`() {
        for (phase in listOf(0.25f, 0.5f, 0.75f)) {
            val expected = InterludeDots.scaleOf(0, phase)
            for (index in 1 until InterludeDots.COUNT) {
                assertEquals("index=$index phase=$phase", expected, InterludeDots.scaleOf(index, phase), 0.0001f)
            }
        }
        assertEquals(InterludeDots.SCALE_MAX, InterludeDots.scaleOf(1, 0.25f), 0.0001f)
        assertEquals(InterludeDots.SCALE_MIN, InterludeDots.scaleOf(2, 0.75f), 0.0001f)
    }

    @Test
    fun `the fill still grows from the left even though the size moves together`() {
        // 大きさはそろっても、濃さ（時間連動の進捗）は左から順のまま。
        val progress = 0.5f
        assertEquals(1f, InterludeDots.fillOf(0, progress), 0.0001f)
        assertEquals(0.5f, InterludeDots.fillOf(1, progress), 0.0001f)
        assertEquals(0f, InterludeDots.fillOf(2, progress), 0.0001f)
    }

    @Test
    fun `a dot outside the count keeps its own size`() {
        assertEquals(1f, InterludeDots.scaleOf(-1, 0.3f), 0.0001f)
        assertEquals(1f, InterludeDots.scaleOf(InterludeDots.COUNT, 0.3f), 0.0001f)
    }

    @Test
    fun `a reversed range does not break the scale`() {
        val scale = InterludeDots.scaleOf(0, 0.25f, minScale = 1.2f, maxScale = 0.8f)
        assertEquals(true, scale in 0.8f..1.2f)
    }
}
