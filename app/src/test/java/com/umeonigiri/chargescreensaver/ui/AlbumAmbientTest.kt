package com.umeonigiri.chargescreensaver.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.8.0: メイン画面のジャケット色アンビエントを出す条件のテスト。
 *
 * 設定ON・再生中・ジャケットありの3つがそろったときだけ出す
 * （曲が止まっている・ジャケットが無いときは黒い画面のまま）。
 */
class AlbumAmbientTest {

    @Test
    fun `設定ONで再生中かつジャケットがあるときだけ出す`() {
        assertTrue(
            AlbumAmbient.shouldShow(
                showMainAmbient = true,
                mediaActive = true,
                hasAlbumArt = true
            )
        )
    }

    @Test
    fun `設定OFFなら出さない`() {
        assertFalse(
            AlbumAmbient.shouldShow(
                showMainAmbient = false,
                mediaActive = true,
                hasAlbumArt = true
            )
        )
    }

    @Test
    fun `再生していないときは出さない`() {
        assertFalse(
            AlbumAmbient.shouldShow(
                showMainAmbient = true,
                mediaActive = false,
                hasAlbumArt = true
            )
        )
    }

    @Test
    fun `ジャケットが無いときは出さない`() {
        assertFalse(
            AlbumAmbient.shouldShow(
                showMainAmbient = true,
                mediaActive = true,
                hasAlbumArt = false
            )
        )
    }

    // ------------------------------------------------------ v1.8.1: 音連動

    @Test
    fun `音連動は再生中でアンビエントが出ているときだけ`() {
        assertTrue(
            AlbumAmbient.shouldPulse(
                audioReactive = true,
                mediaPlaying = true,
                visible = true
            )
        )
    }

    @Test
    fun `音連動の設定がOFFなら動かない`() {
        assertFalse(
            AlbumAmbient.shouldPulse(
                audioReactive = false,
                mediaPlaying = true,
                visible = true
            )
        )
    }

    @Test
    fun `一時停止中は動かない（静止したアンビエントのまま）`() {
        assertFalse(
            AlbumAmbient.shouldPulse(
                audioReactive = true,
                mediaPlaying = false,
                visible = true
            )
        )
    }

    @Test
    fun `アンビエントを出していないときは動かす意味がない`() {
        assertFalse(
            AlbumAmbient.shouldPulse(
                audioReactive = true,
                mediaPlaying = true,
                visible = false
            )
        )
    }

    // -------------------------------------------- v1.9.2: ジャケットの色に合わせて広げる

    @Test
    fun `色を以前より広く濃く敷く`() {
        assertTrue(
            "グラデーションを画面の7割以上へ",
            PlayerModeStyle.AMBIENT_HEIGHT_FRACTION >= 0.70f
        )
        assertTrue(
            "主色を以前（0.52）より濃く",
            PlayerModeStyle.AMBIENT_PRIMARY_ALPHA >= 0.55f
        )
        assertTrue(
            "アクセントも以前（0.34）より濃く",
            PlayerModeStyle.AMBIENT_ACCENT_ALPHA >= 0.38f
        )
    }

    // -------------------------------------------- v1.9.8: 複数色のブロブ

    private fun tint(
        primary: Int,
        accent: Int,
        third: Int? = null,
        fourth: Int? = null
    ) = AlbumArtPalette.Tint(
        primaryArgb = primary,
        accentArgb = accent,
        thirdArgb = third,
        fourthArgb = fourth
    )

    @Test
    fun `多色のジャケットは上・左下・右下の別々の位置に色を置く`() {
        val four = tint(
            primary = 0xFFB02020.toInt(),
            accent = 0xFF2050B0.toInt(),
            third = 0xFF20A040.toInt(),
            fourth = 0xFFE0B020.toInt()
        )
        val colors = AlbumAmbientColor.colors(four)
        assertEquals(4, colors.size)
        assertEquals(listOf(0xFFB02020, 0xFF2050B0, 0xFF20A040, 0xFFE0B020).map { it.toInt() }, colors)

        val blobs = AlbumAmbientColor.blobs()
        assertEquals("上・左下・右下の3か所", 3, blobs.size)
        // それぞれ違う色（2色目・3色目・4色目）を置く
        assertEquals(listOf(3, 2, 1), blobs.map { it.colorIndex })
        // 位置が重ならない
        assertTrue(blobs.map { it.centerXFraction }.distinct().size == 3)
        // 上は画面の上のほう、残りは下のほう
        assertTrue(blobs.first().centerYFraction < 0.3f)
        assertTrue(blobs.drop(1).all { it.centerYFraction > 0.6f })
        // 左下と右下
        assertTrue(blobs[1].centerXFraction < 0.3f)
        assertTrue(blobs[2].centerXFraction > 0.7f)
    }

    @Test
    fun `2色のジャケットでもブロブはその2色で埋まる`() {
        val two = tint(primary = 0xFFB02020.toInt(), accent = 0xFF2050B0.toInt())
        val colors = AlbumAmbientColor.colors(two)
        assertEquals(4, colors.size)
        // 3色目・4色目が無いときは、近い色（アクセント・主色）で埋める
        assertEquals(two.accentArgb, colors[2])
        assertEquals(two.primaryArgb, colors[3])
        // ブロブの色はすべて、ジャケットから取った2色のどちらか
        val used = AlbumAmbientColor.blobs().map { colors[it.colorIndex] }.distinct().sorted()
        assertEquals(listOf(two.primaryArgb, two.accentArgb).sorted(), used)
    }

    @Test
    fun `ブロブはアンビエントの濃さの範囲内で、うっすら重なる`() {
        assertTrue(PlayerModeStyle.AMBIENT_BLOB_ALPHA > 0f)
        assertTrue("ブロブが濃すぎる", PlayerModeStyle.AMBIENT_BLOB_ALPHA <= 0.35f)
        assertTrue(
            "ブロブは縦グラデーションの主色より控えめ",
            PlayerModeStyle.AMBIENT_BLOB_ALPHA <= PlayerModeStyle.AMBIENT_PRIMARY_ALPHA
        )
        assertTrue(AlbumAmbientColor.blobs().all { it.radiusFraction > 0.4f })
    }
}
