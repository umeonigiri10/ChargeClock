package com.umeonigiri.chargescreensaver.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.9.9: 通常画面⇄プレーヤーモードの移動で、曲名・歌手名の **大きさを毎フレーム組み直さない**
 * ことを確かめる（[PlayerInfoMotion.plan]）。
 *
 * 依頼：「通常画面と音楽プレーヤーモードの移行で文字の大きさが異なって、
 * そのせいでアニメーションがガクガクしてる」。
 */
class PlayerInfoMotionTest {

    private val titleStart = MediaBandStyle.TITLE_FONT_SIZE_SP      // 通常画面
    private val titleEnd = PlayerModeStyle.TITLE_FONT_SIZE_SP       // プレーヤー
    private val artistStart = MediaBandStyle.ARTIST_FONT_SIZE_SP
    private val artistEnd = PlayerModeStyle.ARTIST_FONT_SIZE_SP

    @Test
    fun `始まりと到着では倍率が1（そのままの大きさ）`() {
        val start = PlayerInfoMotion.plan(titleStart, titleEnd, 0f)
        assertEquals(1f, start.scale, 1e-4f)
        assertTrue(start.useStart)

        val end = PlayerInfoMotion.plan(titleStart, titleEnd, 1f)
        assertEquals(1f, end.scale, 1e-4f)
        assertFalse(end.useStart)
    }

    @Test
    fun `どの時点でも、倍率を掛けた大きさは補間した大きさと一致する`() {
        listOf(0f, 0.1f, 0.25f, 0.5f, 0.75f, 0.9f, 1f).forEach { t ->
            val expected = titleStart + (titleEnd - titleStart) * t
            val plan = PlayerInfoMotion.plan(titleStart, titleEnd, t)
            val actual = plan.effectiveSp(titleStart, titleEnd)
            assertEquals("t=$t で大きさが飛んだ", expected, actual, 1e-3f)
        }
    }

    @Test
    fun `組み方の切り替えは1回だけ（毎フレーム組み直さない）`() {
        var switches = 0
        var previous = PlayerInfoMotion.plan(titleStart, titleEnd, 0f).useStart
        var t = 0f
        while (t <= 1f) {
            val useStart = PlayerInfoMotion.plan(titleStart, titleEnd, t).useStart
            if (useStart != previous) switches++
            previous = useStart
            t += 0.01f
        }
        assertEquals(1, switches)
    }

    @Test
    fun `歌手名も同じように大きさがつながる`() {
        listOf(0f, 0.3f, 0.5f, 0.7f, 1f).forEach { t ->
            val expected = artistStart + (artistEnd - artistStart) * t
            val plan = PlayerInfoMotion.plan(artistStart, artistEnd, t)
            assertEquals(expected, plan.effectiveSp(artistStart, artistEnd), 1e-3f)
        }
    }

    @Test
    fun `組み方が切り替わっても文字の幅は補間した値のまま`() {
        // 依頼：「中間切り替え時にガクッと飛ぶ」。曲名は 58px→92px に育つが、
        //   組み方が変わる t=0.5 の前後でも描いた幅が補間値と一致することを確かめる。
        val startW = 58f
        val endW = 92f
        listOf(0f, 0.25f, 0.49f, 0.5f, 0.51f, 0.75f, 1f).forEach { t ->
            val plan = PlayerInfoMotion.plan(titleStart, titleEnd, t)
            val baseW = if (plan.useStart) startW else endW
            val correction = PlayerInfoMotion.widthCorrection(baseW, startW, endW, plan.scale, t)
            val drawnW = baseW * plan.scale * correction
            val expected = startW + (endW - startW) * t
            assertEquals("t=$t で幅が飛んだ", expected, drawnW, 0.01f)
        }
    }

    @Test
    fun `幅の補正は始まりと到着では掛からない`() {
        assertEquals(1f, PlayerInfoMotion.widthCorrection(58f, 58f, 92f, 1f, 0f), 1e-4f)
        assertEquals(1f, PlayerInfoMotion.widthCorrection(92f, 58f, 92f, 1f, 1f), 1e-4f)
        // 幅が 0（文字が空）でも壊れない
        assertEquals(1f, PlayerInfoMotion.widthCorrection(0f, 0f, 0f, 1f, 0.5f), 1e-4f)
    }

    @Test
    fun `どちらの組み方も掛けた大きさは補間した大きさと一致する`() {
        listOf(0f, 0.1f, 0.25f, 0.49f, 0.5f, 0.51f, 0.75f, 1f).forEach { t ->
            val current = titleStart + (titleEnd - titleStart) * t
            val scales = PlayerInfoMotion.scales(titleStart, titleEnd, t)
            assertEquals("t=$t の始まり側", current, titleStart * scales.start, 1e-3f)
            assertEquals("t=$t の到着側", current, titleEnd * scales.end, 1e-3f)
            val artistScales = PlayerInfoMotion.scales(artistStart, artistEnd, t)
            val artistCurrent = artistStart + (artistEnd - artistStart) * t
            assertEquals("t=$t の歌手名（始まり側）", artistCurrent, artistStart * artistScales.start, 1e-3f)
            assertEquals("t=$t の歌手名（到着側）", artistCurrent, artistEnd * artistScales.end, 1e-3f)
        }
    }

    @Test
    fun `範囲外の進みでも壊れない`() {
        assertEquals(1f, PlayerInfoMotion.plan(titleStart, titleEnd, -3f).scale, 1e-4f)
        assertEquals(1f, PlayerInfoMotion.plan(titleStart, titleEnd, Float.NaN).scale, 1e-4f)
        assertEquals(1f, PlayerInfoMotion.plan(titleStart, titleEnd, 4f).scale, 1e-4f)
    }

    // ---------------------------------------------------------------- v1.9.11

    @Test
    fun `向きで始まりと到着の見た目が入れ替わる`() {
        // 開く向き（通常画面 → プレーヤー）
        val open = PlayerInfoMotion.sides(sourceIsClock = true, clock = titleStart, player = titleEnd)
        assertEquals(titleStart, open.start, 1e-4f)
        assertEquals(titleEnd, open.end, 1e-4f)

        // 戻る向き（プレーヤー → 通常画面）
        val back = PlayerInfoMotion.sides(sourceIsClock = false, clock = titleStart, player = titleEnd)
        assertEquals(titleEnd, back.start, 1e-4f)
        assertEquals(titleStart, back.end, 1e-4f)
    }

    @Test
    fun `戻る向きでも出発と到着の大きさが実物と一致する`() {
        // 依頼：「音楽プレーヤーから通常画面に戻る時、文字の大きさが急に変わってる」。
        //   v1.9.10 は戻る向きでも「通常画面 → プレーヤー」の向きで補間していたため、
        //   出発が 16sp・到着が 26sp になっていた。
        val back = PlayerInfoMotion.sides(sourceIsClock = false, clock = titleStart, player = titleEnd)
        val atStart = PlayerInfoMotion.plan(back.start, back.end, 0f)
        assertEquals("戻る向きの出発がプレーヤーの大きさでない", titleEnd, atStart.effectiveSp(back.start, back.end), 1e-3f)
        val atEnd = PlayerInfoMotion.plan(back.start, back.end, 1f)
        assertEquals("戻る向きの到着が通常画面の大きさでない", titleStart, atEnd.effectiveSp(back.start, back.end), 1e-3f)

        val backArtist = PlayerInfoMotion.sides(sourceIsClock = false, clock = artistStart, player = artistEnd)
        assertEquals(artistEnd, PlayerInfoMotion.plan(backArtist.start, backArtist.end, 0f).effectiveSp(backArtist.start, backArtist.end), 1e-3f)
        assertEquals(artistStart, PlayerInfoMotion.plan(backArtist.start, backArtist.end, 1f).effectiveSp(backArtist.start, backArtist.end), 1e-3f)
    }

    @Test
    fun `戻る向きの途中も大きさと幅が補間値のまま`() {
        val startSp = titleEnd   // プレーヤー
        val endSp = titleStart   // 通常画面
        val startW = 92f
        val endW = 58f
        listOf(0f, 0.25f, 0.49f, 0.5f, 0.51f, 0.75f, 1f).forEach { t ->
            val plan = PlayerInfoMotion.plan(startSp, endSp, t)
            val expectedSp = startSp + (endSp - startSp) * t
            assertEquals("t=$t で大きさが飛んだ", expectedSp, plan.effectiveSp(startSp, endSp), 1e-3f)
            val baseW = if (plan.useStart) startW else endW
            val correction = PlayerInfoMotion.widthCorrection(baseW, startW, endW, plan.scale, t)
            assertEquals("t=$t で幅が飛んだ", startW + (endW - startW) * t, baseW * plan.scale * correction, 0.01f)
        }
    }
}
