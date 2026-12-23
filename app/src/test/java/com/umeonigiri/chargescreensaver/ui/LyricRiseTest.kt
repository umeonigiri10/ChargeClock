package com.umeonigiri.chargescreensaver.ui

import androidx.compose.ui.unit.dp
import com.umeonigiri.chargescreensaver.data.LyricsFontSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.6.9: 歌った文字が「下から上へ」連続して浮き上がる計算。
 *
 * 依頼：「（v1.6.8で）上にずれるのかなんかぎこちないからスムーズに上にずれるようにして」。
 *
 * v1.6.8 は「薄い文字（0dp）」と「白い文字（-1.5dp）」の2枚をフェードで入れ替えていたため、
 * 境目が2段の切り替えに見えていた。v1.6.9 は1本のテキストを文字ごとに切り出し、
 * その文字の進み [LyricRise.riseFraction] に応じて Y 位置を 0f→-liftPx へ動かす。
 *
 * ここでは、その計算が
 *  - 歌った位置より前の文字は動かない（0f）
 *  - 歌った位置から少しずつ上がり、[LyricRise.TRANSITION_CHARS] 文字で上がりきる
 *  - 時間が進むほど戻らない・上下限を超えない
 *  - 色（30dp のフェザー）と浮き上がりが同じ「歌った位置」から来ている
 * を確かめる。実際の画素の見え方は実機での確認が必要。
 */
class LyricRiseTest {

    // ------------------------------------------------------- smoothstep

    @Test
    fun `滑らかにつなぐ両端は0と1で傾きも0`() {
        assertEquals(0f, LyricRise.smoothstep(0f), 0.0001f)
        assertEquals(1f, LyricRise.smoothstep(1f), 0.0001f)
        // 端のすぐ内側では、大きく動かない（＝段差が目立たない）
        assertTrue(LyricRise.smoothstep(0.02f) < 0.01f)
        assertTrue(LyricRise.smoothstep(0.98f) > 0.99f)
        // 範囲外は端で止める
        assertEquals(0f, LyricRise.smoothstep(-3f), 0.0001f)
        assertEquals(1f, LyricRise.smoothstep(9f), 0.0001f)
    }

    @Test
    fun `滑らかにつなぐ途中は増え続け中央で半分`() {
        assertEquals(0.5f, LyricRise.smoothstep(0.5f), 0.0001f)
        var previous = -1f
        var t = 0f
        while (t <= 1f) {
            val value = LyricRise.smoothstep(t)
            assertTrue("t=$t value=$value previous=$previous", value >= previous)
            previous = value
            t += 0.01f
        }
    }

    // --------------------------------------------------- riseFraction

    @Test
    fun `まだ歌っていない文字は動かない`() {
        assertEquals(0f, LyricRise.riseFraction(5, revealedChars = 4.99f), 0.0001f)
        assertEquals(0f, LyricRise.riseFraction(5, revealedChars = 5f), 0.0001f)
        assertEquals(0f, LyricRise.riseFraction(0, revealedChars = 0f), 0.0001f)
    }

    @Test
    fun `歌った文字は少しずつ上がり遷移幅で上がりきる`() {
        val transition = LyricRise.TRANSITION_CHARS
        // 歌い始めは0、半分で0.5、遷移幅ぶんで1
        assertEquals(0f, LyricRise.riseFraction(3, revealedChars = 3f), 0.0001f)
        assertEquals(
            0.5f,
            LyricRise.riseFraction(3, revealedChars = 3f + transition / 2f),
            0.0001f
        )
        assertEquals(1f, LyricRise.riseFraction(3, revealedChars = 3f + transition), 0.0001f)
        assertEquals(1f, LyricRise.riseFraction(3, revealedChars = 40f), 0.0001f)
    }

    @Test
    fun `歌った位置が進むほど浮き上がりは戻らない`() {
        var previous = FloatArray(20) { -1f }
        var revealed = 0f
        while (revealed <= 25f) {
            for (index in 0 until 20) {
                val rise = LyricRise.riseFraction(index, revealed)
                assertTrue(
                    "index=$index revealed=$revealed",
                    rise >= previous[index] - 0.00001f
                )
                assertTrue(rise in 0f..1f)
                previous[index] = rise
            }
            revealed += 0.05f
        }
        for (index in 0 until 20) {
            assertEquals(1f, previous[index], 0.0001f)
        }
    }

    @Test
    fun `文字ひとつが上がりきるまでの幅は2文字より広く3文字より狭い`() {
        // 1文字ちょうどだと「歌い終わった瞬間にパッと上がる」ように見え、
        // 広すぎると色の変わり目から浮き上がりが遅れて見える。
        // v1.8.3: 1.4文字ではテンポの速い曲で忙しかったため、2.4文字へ広げた。
        assertTrue(LyricRise.TRANSITION_CHARS > 2f)
        assertTrue(LyricRise.TRANSITION_CHARS < 3f)
        // 遷移幅を0にすると、歌った文字はすぐ上がりきる（段差なしで止まる）
        assertEquals(1f, LyricRise.riseFraction(2, revealedChars = 2.0001f, transitionChars = 0f), 0.0001f)
        assertEquals(0f, LyricRise.riseFraction(2, revealedChars = 2f, transitionChars = 0f), 0.0001f)
    }

    @Test
    fun `浮き上がりの最中かどうかを区別する`() {
        // 動いている最中（0より大きく1より小さい）だけ、テクスチャ経由の滑らかな描画にする。
        assertTrue(LyricRise.isTransitioning(0.01f))
        assertTrue(LyricRise.isTransitioning(0.5f))
        assertTrue(LyricRise.isTransitioning(0.99f))
        assertTrue(!LyricRise.isTransitioning(0f))
        assertTrue(!LyricRise.isTransitioning(1f))
        // 実際の文字でも、遷移幅のあいだだけ true になる
        val transition = LyricRise.TRANSITION_CHARS
        assertTrue(!LyricRise.isTransitioning(LyricRise.riseFraction(3, 3f)))
        assertTrue(LyricRise.isTransitioning(LyricRise.riseFraction(3, 3f + transition / 2f)))
        assertTrue(!LyricRise.isTransitioning(LyricRise.riseFraction(3, 3f + transition)))
    }

    // ------------------------------------------------------- offsetPx

    @Test
    fun `上へ動く量は0から浮き上がり量のあいだ`() {
        val lift = 1.5f
        var revealed = 0f
        while (revealed <= 10f) {
            for (index in 0 until 10) {
                val offset = LyricRise.offsetPx(lift, index, revealed)
                assertTrue("index=$index revealed=$revealed", offset <= 0f)
                assertTrue(offset >= -lift - 0.0001f)
            }
            revealed += 0.05f
        }
        // まだ歌っていない文字はそのまま、歌い終わった文字はちょうど浮き上がり量ぶん上
        assertEquals(-lift, LyricRise.offsetPx(lift, 0, 10f), 0.0001f)
        assertEquals(0f, LyricRise.offsetPx(lift, 99, 10f), 0.0001f)
    }

    @Test
    fun `隣り合う文字の段差は浮き上がり量を超えない`() {
        // 文字ごとに描くので、隣の文字とのあいだには必ず少し段差が残る。
        // 段差は「1.5dp の移動そのもの」を超えず、遷移中の文字は前後1〜2文字だけなので、
        // 見えるのは段差ではなく「順に持ち上がる」動きになる。
        val lift = 1.5f
        var revealed = 0f
        while (revealed <= 12f) {
            for (index in 0 until 11) {
                val step = kotlin.math.abs(
                    LyricRise.offsetPx(lift, index, revealed) -
                        LyricRise.offsetPx(lift, index + 1, revealed)
                )
                assertTrue("index=$index revealed=$revealed step=$step", step <= lift + 0.0001f)
            }
            revealed += 0.05f
        }
    }

    @Test
    fun `遷移中の文字は前後3文字まで`() {
        // 遷移幅 2.4 文字ぶん。段差が一度に何文字も並ばず、波のように連なる。
        var revealed = 0f
        while (revealed <= 20f) {
            val states = (0 until 20).map { LyricRise.riseFraction(it, revealed) }
            val transitional = states.count { it > 0f && it < 1f }
            assertTrue("revealed=$revealed transitional=$transitional", transitional in 0..3)
            revealed += 0.05f
        }
    }

    @Test
    fun `文字サイズごとの浮き上がり量はずっと小さいまま`() {
        LyricsFontSize.entries.forEach { size ->
            val liftDp = LyricLift.liftDp(LyricsMetrics.currentFontSizeSp(size))
            assertTrue(liftDp < LyricsMetrics.neighborRowHeight(size).value)
            assertTrue(liftDp.dp < LyricsMetrics.currentRowMinHeight(size))
        }
    }

    // ------------------------------------------------------------- runs

    @Test
    fun `同じ浮き上がりの文字はまとめて描く`() {
        // 20文字の行で、6文字目までを歌い終わっている。
        // 0..4 は上がりきり（1つにまとめる）、6 以降はまだ（1つにまとめる）。
        // 4・5 は遷移中（幅 2.4 文字なので2文字ぶんが個別になる）。
        val runs = LyricRise.runs(charStart = 0, charEnd = 20, revealedChars = 6f)
        assertEquals(4, runs.size)
        assertEquals(0, runs[0].startChar)
        assertEquals(4, runs[0].endChar)
        assertEquals(1f, runs[0].rise, 0.0001f)
        assertEquals(4, runs[1].startChar)
        assertEquals(5, runs[1].endChar)
        assertTrue(runs[1].rise in 0f..1f)
        assertEquals(5, runs[2].startChar)
        assertEquals(6, runs[2].endChar)
        assertTrue(runs[2].rise in 0f..1f)
        assertEquals(6, runs[3].startChar)
        assertEquals(20, runs[3].endChar)
        assertEquals(0f, runs[3].rise, 0.0001f)
    }

    @Test
    fun `まだ何も歌っていない行は1回で描く`() {
        val runs = LyricRise.runs(charStart = 0, charEnd = 12, revealedChars = 0f)
        assertEquals(1, runs.size)
        assertEquals(0f, runs[0].rise, 0.0001f)
        assertEquals(0, runs[0].startChar)
        assertEquals(12, runs[0].endChar)
    }

    @Test
    fun `歌い終わった行も1回で描く`() {
        val runs = LyricRise.runs(charStart = 0, charEnd = 12, revealedChars = 99f)
        assertEquals(1, runs.size)
        assertEquals(1f, runs[0].rise, 0.0001f)
    }

    @Test
    fun `遷移中の文字だけが個別になり範囲は行全体を覆う`() {
        val transition = LyricRise.TRANSITION_CHARS
        val runs = LyricRise.runs(charStart = 3, charEnd = 30, revealedChars = 10f + transition / 2f)
        // 端から端まで切れ目なく覆っている（文字の取りこぼし・重なりがない）
        assertEquals(3, runs.first().startChar)
        assertEquals(30, runs.last().endChar)
        runs.zipWithNext().forEach { (a, b) -> assertEquals(a.endChar, b.startChar) }
        // 遷移中（0 < rise < 1）は2文字ぶん程度に収まる
        val transitional = runs.count { it.rise > 0f && it.rise < 1f }
        assertTrue("transitional=$transitional", transitional in 1..3)
    }

    @Test
    fun `空の行では何も描かない`() {
        assertTrue(LyricRise.runs(5, 5, 3f).isEmpty())
        assertTrue(LyricRise.runs(8, 4, 3f).isEmpty())
    }

    // ------------------------------------------- テクスチャ切り出し（v1.8.3）

    @Test
    fun `動いているまとまりは切り出したテクスチャの大きさで描く`() {
        // 文字の範囲をそのままテクスチャにする（端数は切り上げ。小数の座標は置くときに補間される）。
        val size = LyricSubpixel.layerSize(leftPx = 120.4f, rightPx = 152.9f, heightPx = 61.2f)
        assertEquals(33, size?.width)
        assertEquals(62, size?.height)
        // 幅か高さが無いときは描かない（ゼロサイズのテクスチャを作らない）
        assertNull(LyricSubpixel.layerSize(10f, 10f, 60f))
        assertNull(LyricSubpixel.layerSize(40f, 10f, 60f))
        assertNull(LyricSubpixel.layerSize(10f, 40f, 0f))
    }

    @Test
    fun `同時に動かせるまとまりの数には上限がある`() {
        // v1.9.32: 通常 rise もバネ物理になって同時に動く文字が増えるため 10 まで確保する。
        assertTrue(LyricSubpixel.MAX_LAYERS >= 3)
        assertTrue(LyricSubpixel.MAX_LAYERS <= 10)
    }

    // ----------------------------------------- 色と浮き上がりの連動

    @Test
    fun `色の境目と浮き上がりの始まりは同じ歌った位置から来る`() {
        // 色は LyricSweep.revealedChars の位置に 30dp のフェザーで塗り、
        // 浮き上がりも同じ revealedChars から計算する。そのため
        // 「色が変わり始めた文字」と「上がり始めた文字」が一致し、ずれて見えない。
        val revealed = 7.5f
        // 遷移幅 2.4 文字なので、7.5 の位置では 5〜7 文字目が遷移中、4 文字目までは上がりきる。
        assertEquals(1f, LyricRise.riseFraction(4, revealed), 0.0001f) // 歌い終わり→上がりきる
        assertTrue(LyricRise.riseFraction(7, revealed) > 0f) // いま歌っている→上がりかけ
        assertEquals(0f, LyricRise.riseFraction(8, revealed), 0.0001f) // まだ→そのまま
    }

    @Test
    fun `フェザーは従来どおり30dpで行の幅を超えない`() {
        assertEquals(30f, LyricSweep.FEATHER_DP, 0.0001f)
        // 歌った位置が行の頭・行の外のときは単色（境目なし）
        val sung = lyricSweepBrush(
            x = 0f,
            featherPx = 0f,
            sungColor = androidx.compose.ui.graphics.Color.White,
            dimColor = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.32f)
        )
        assertTrue("フェザーが無ければ単色", sung is androidx.compose.ui.graphics.SolidColor)
        val dim = lyricSweepBrush(
            x = null,
            featherPx = 30f,
            sungColor = androidx.compose.ui.graphics.Color.White,
            dimColor = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.32f)
        )
        assertTrue("まだ来ていない行は薄い色だけ", dim is androidx.compose.ui.graphics.SolidColor)
        val gradient = lyricSweepBrush(
            x = 120f,
            featherPx = 30f,
            sungColor = androidx.compose.ui.graphics.Color.White,
            dimColor = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.32f)
        )
        assertTrue("途中は白→薄い色のグラデーション", gradient is androidx.compose.ui.graphics.Brush)
    }
}
