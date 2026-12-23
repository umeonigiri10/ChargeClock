package com.umeonigiri.chargescreensaver.ui

import androidx.compose.ui.unit.Constraints
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.6.10: 現在行を「全幅で測る」ことと、描画の切れ目の計算を確かめる。
 *
 * 依頼：「歌詞が左に寄ってるから直して」（中央揃えの `Oh boy` が画面の左端に寄っていた）。
 * 原因は `Constraints(maxWidth = 幅)` だけを渡していたこと（`minWidth = 0` で行の箱が
 * 文字列の幅まで縮み、中央揃えが効かなくなる）。ここでは制約そのものを検証し、
 * 実際のテキスト計測は [LyricRowCenteringTest]（Robolectric）で確かめる。
 */
class LyricRowFitTest {

    // ------------------------------------------------------------ measureConstraints

    @Test
    fun `行は幅ちょうどの制約で測る`() {
        val constraints = LyricRowFit.measureConstraints(720)
        assertEquals("最小幅も", 720, constraints.minWidth)
        assertEquals("最大幅も", 720, constraints.maxWidth)
    }

    @Test
    fun `old style の maxWidth だけの制約は最小幅が0になる`() {
        // v1.6.9 までの渡し方。これが行の箱を縮めていた（回帰の記録）。
        val old = Constraints(maxWidth = 720)
        assertEquals(0, old.minWidth)
        assertEquals(720, old.maxWidth)
    }

    @Test
    fun `幅が0以下でも1pxで測る`() {
        assertEquals(1, LyricRowFit.measureConstraints(0).minWidth)
        assertEquals(1, LyricRowFit.measureConstraints(-40).maxWidth)
    }

    // ---------------------------------------------------------------- clipBounds

    @Test
    fun `行頭のまとまりは画布の左端から切る`() {
        val bounds = LyricRowFit.clipBounds(
            runStart = 0,
            runEnd = 3,
            lineStart = 0,
            lineEnd = 10,
            runLeftPx = 313f,
            runRightPx = 380f,
            canvasWidthPx = 720f
        )
        // 行頭の文字の輪郭（アンチエイリアス）が欠けないよう 0 から描く。
        assertEquals(0f, bounds.left, 0.001f)
        assertEquals(380f, bounds.right, 0.001f)
    }

    @Test
    fun `行末のまとまりは画布の右端まで切る`() {
        val bounds = LyricRowFit.clipBounds(
            runStart = 7,
            runEnd = 10,
            lineStart = 0,
            lineEnd = 10,
            runLeftPx = 500f,
            runRightPx = 640f,
            canvasWidthPx = 720f
        )
        assertEquals(500f, bounds.left, 0.001f)
        assertEquals(720f, bounds.right, 0.001f)
    }

    @Test
    fun `行の途中のまとまりは文字の位置で切る`() {
        val bounds = LyricRowFit.clipBounds(
            runStart = 3,
            runEnd = 7,
            lineStart = 0,
            lineEnd = 10,
            runLeftPx = 380f,
            runRightPx = 500f,
            canvasWidthPx = 720f
        )
        assertEquals(380f, bounds.left, 0.001f)
        assertEquals(500f, bounds.right, 0.001f)
        assertFalse(bounds.isEmpty)
    }

    @Test
    fun `行全体が1つのまとまりなら画布いっぱい`() {
        val bounds = LyricRowFit.clipBounds(
            runStart = 0,
            runEnd = 10,
            lineStart = 0,
            lineEnd = 10,
            runLeftPx = 313f,
            runRightPx = 407f,
            canvasWidthPx = 720f
        )
        assertEquals(0f, bounds.left, 0.001f)
        assertEquals(720f, bounds.right, 0.001f)
    }

    @Test
    fun `幅の無いまとまりは空として扱う`() {
        val bounds = LyricRowFit.clipBounds(
            runStart = 4,
            runEnd = 4,
            lineStart = 0,
            lineEnd = 10,
            runLeftPx = 400f,
            runRightPx = 400f,
            canvasWidthPx = 720f
        )
        assertTrue(bounds.isEmpty)
    }

    // ------------------------------------------------- 画布より狭い箱（v1.6.11）

    @Test
    fun `行の箱は画布より左右に余白を残して狭くする`() {
        // 1080px の画布（411dp・420dpi 相当）で、左右 10dp（26px）ずつ狭くする。
        assertEquals(1080 - 26 * 2, LyricRowFit.measureWidthPx(1080, 26f))
    }

    @Test
    fun `狭くしすぎても幅は1px以上になる`() {
        assertEquals(1, LyricRowFit.measureWidthPx(10, 100f))
    }

    @Test
    fun `端の文字は箱の端ではなく画布の端まで描ける（切れない）`() {
        // 行頭のまとまりは画布の左端から、行末のまとまりは画布の右端まで切らない。
        val width = LyricRowFit.measureWidthPx(1080, 26f).toFloat()
        val bounds = LyricRowFit.clipBounds(
            runStart = 0,
            runEnd = 40,
            lineStart = 0,
            lineEnd = 40,
            runLeftPx = 3f,
            runRightPx = width - 3f,
            canvasWidthPx = width
        )
        assertEquals(0f, bounds.left, 0.001f)
        assertEquals(width, bounds.right, 0.001f)
    }
}
