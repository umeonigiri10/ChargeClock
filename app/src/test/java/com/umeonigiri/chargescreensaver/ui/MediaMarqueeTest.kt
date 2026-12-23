package com.umeonigiri.chargescreensaver.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.4.5 のマーキー設定（曲名・歌手名が収まらないときに右から左へ流す）の確認。
 * 実機の表示は確認できないので、少なくとも「0.75倍仕様のゆったりした速さ・待ち」
 * 「収まる曲は流れない（basicMarquee の既定挙動）」の前提になる値が崩れていないことを見る。
 */
class MediaMarqueeTest {

    @Test
    fun `velocity is default 30dp per second scaled to 075`() {
        assertEquals(30f, MediaMarquee.BASE_VELOCITY_DP_PER_SECOND, 0.0001f)
        assertEquals(22.5f, MediaMarquee.VELOCITY_DP_PER_SECOND, 0.0001f)
        assertEquals(
            MediaMarquee.BASE_VELOCITY_DP_PER_SECOND * MOTION_SPEED_SCALE,
            MediaMarquee.VELOCITY_DP_PER_SECOND,
            0.0001f
        )
    }

    @Test
    fun `velocity is slower than the library default`() {
        assertTrue(MediaMarquee.velocity.value < MediaMarquee.BASE_VELOCITY_DP_PER_SECOND)
        assertEquals(22.5f, MediaMarquee.velocity.value, 0.0001f)
    }

    @Test
    fun `delays follow the 075 motion spec`() {
        assertEquals(1_600, MediaMarquee.INITIAL_DELAY_MS)
        assertEquals(1_600, MediaMarquee.REPEAT_DELAY_MS)
        assertEquals(1_200.motionMillis(), MediaMarquee.INITIAL_DELAY_MS)
        assertEquals(1_200.motionMillis(), MediaMarquee.REPEAT_DELAY_MS)
    }

    @Test
    fun `delays are longer than the library default of 1200ms`() {
        assertTrue(MediaMarquee.INITIAL_DELAY_MS > 1_200)
        assertTrue(MediaMarquee.REPEAT_DELAY_MS > 1_200)
    }

    @Test
    fun `marquee loops without limit`() {
        assertEquals(Int.MAX_VALUE, MediaMarquee.ITERATIONS)
    }

    @Test
    fun `restart key stays stable for the same track`() {
        val a = MediaMarquee.restartKey("不規則性エントロピー", "彩音")
        val b = MediaMarquee.restartKey("不規則性エントロピー", "彩音")
        assertEquals(a, b)
    }

    @Test
    fun `restart key changes when the title changes`() {
        assertNotEquals(
            MediaMarquee.restartKey("不規則性エントロピー", "彩音"),
            MediaMarquee.restartKey("curtain call", "彩音")
        )
    }

    @Test
    fun `restart key changes when the artist changes`() {
        assertNotEquals(
            MediaMarquee.restartKey("curtain call", "彩音"),
            MediaMarquee.restartKey("curtain call", "ASIAN KUNG-FU GENERATION")
        )
    }

    @Test
    fun `title only and title with artist do not collide`() {
        assertNotEquals(
            MediaMarquee.restartKey("曲名", ""),
            MediaMarquee.restartKey("曲名", "歌手名")
        )
    }
}
