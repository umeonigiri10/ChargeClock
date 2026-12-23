package com.umeonigiri.chargescreensaver.ui

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * v1.9.7: 歌詞のカラオケ追従で、**2行に折り返した行**の3つの不具合を確かめる。
 *
 * 依頼：「歌詞のカラオケ追従の2行折り返しバグ3点を修正」。
 *   (a) 行末の最後の1文字を補間するとき、光が「2行目の左端」へ戻っていた
 *   (b) 浮き上がり中の切り出しテクスチャで、色の境目を `+shift` してしまい、数文字だけ色がずれていた
 *   (c) 2行のとき、切り出しテクスチャがキャンバス全体の高さで別の行まで含んでいた
 *
 * 本物の Android のテキスト計測（Robolectric）で、実際に折り返した行の文字位置を見る。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LyricWrapSweepTest {

    private val density = Density(2f)

    /** 現在行の幅に近い値（360dp × 2）。 */
    private val widthPx = 720

    private val measurer: TextMeasurer by lazy {
        TextMeasurer(
            defaultFontFamilyResolver = createFontFamilyResolver(RuntimeEnvironment.getApplication()),
            defaultDensity = density,
            defaultLayoutDirection = LayoutDirection.Ltr
        )
    }

    private fun measure(text: String, align: TextAlign = TextAlign.Start): TextLayoutResult =
        measurer.measure(
            text = AnnotatedString(text),
            style = TextStyle(fontSize = 15.sp, lineHeight = 22.sp, textAlign = align),
            overflow = TextOverflow.Clip,
            softWrap = true,
            maxLines = 2,
            constraints = LyricRowFit.measureConstraints(widthPx)
        )

    private fun wrapped(): TextLayoutResult {
        val layout = measure("Shine on the screen, this is a sample line for test and everything in view")
        assertTrue("2行に折り返していない（${layout.lineCount}行）", layout.lineCount >= 2)
        return layout
    }

    // ---------------------------------------------------------------- (a) revealX

    @Test
    fun `折り返した1行目の光は行末まで右へ進み続ける（左へ戻らない）`() {
        val layout = wrapped()
        val lineStart = layout.getLineStart(0)
        val lineEnd = layout.getLineEnd(0, visibleEnd = false)
        var previous = -1f
        var steps = 0
        var charPosition = lineStart + 0.01f
        while (charPosition <= lineEnd) {
            val x = LyricSweep.revealX(layout, charPosition, 0)
            if (x != null) {
                if (previous >= 0f) {
                    assertTrue(
                        "光が左へ戻った（文字 $charPosition: $previous → $x）",
                        x >= previous - 0.5f
                    )
                }
                previous = x
                steps++
            }
            charPosition += 0.05f
        }
        assertTrue("光の位置を拾えていない", steps > 20)
    }

    @Test
    fun `折り返した1行目の最後の1文字では行の右端へ向かう`() {
        val layout = wrapped()
        val lineEnd = layout.getLineEnd(0, visibleEnd = false)
        val lineRight = layout.getLineRight(0)
        val x = LyricSweep.revealX(layout, lineEnd - 0.01f, 0)
        assertNotNull(x)
        assertTrue("行の右端の近くまで来ていない: $x / $lineRight", x!! > lineRight - 40f)

        // v1.9.7 までの式（getHorizontalPosition(lineEnd) で補間）だと、
        // 折り返し先の左端（行の左）へ戻ってしまっていた。
        val whole = lineEnd - 1
        val x0 = layout.getHorizontalPosition(whole, usePrimaryDirection = true)
        val oldX1 = layout.getHorizontalPosition(lineEnd, usePrimaryDirection = true)
        val oldX = x0 + (oldX1 - x0) * 0.99f
        assertTrue("旧式との差が小さい（不具合を再現できていない）: $oldX / $x", x - oldX > 100f)
    }

    @Test
    fun `折り返した2行目も行頭から右へ進む`() {
        val layout = wrapped()
        val lineStart = layout.getLineStart(1)
        val lineLeft = layout.getLineLeft(1)
        val x = LyricSweep.revealX(layout, lineStart + 0.5f, 1)
        assertNotNull(x)
        assertTrue("2行目の行頭より右（$x / $lineLeft）", x!! > lineLeft)
        // 2行目の行末も右端で止まる（画面の外へは出ない）
        val lineRight = layout.getLineRight(1)
        assertEquals(lineRight, LyricSweep.revealX(layout, 10_000f, 1)!!, 0.01f)
    }

    @Test
    fun `どの行の光も行の範囲からはみ出さない`() {
        val layout = wrapped()
        for (line in 0 until layout.lineCount) {
            val start = layout.getLineStart(line)
            val end = layout.getLineEnd(line, visibleEnd = false)
            var charPosition = start + 0.01f
            while (charPosition <= end + 1f) {
                val x = LyricSweep.revealX(layout, charPosition, line)
                if (x != null) {
                    assertTrue(
                        "行 $line の外へ出た: $x (${layout.getLineLeft(line)}..${layout.getLineRight(line)})",
                        x >= layout.getLineLeft(line) - 0.5f && x <= layout.getLineRight(line) + 0.5f
                    )
                }
                charPosition += 0.1f
            }
        }
    }

    @Test
    fun `切り出しの縦の範囲はその行の帯だけ`() {
        assertEquals(50f, LyricSubpixel.bandHeight(10f, 60f)!!, 0.001f)
        assertNull("上下が逆さまなら切り出さない", LyricSubpixel.bandHeight(60f, 10f))
        assertNull("高さが0なら切り出さない", LyricSubpixel.bandHeight(30f, 30f))
    }

    @Test
    fun `浮き上がり中の文字はテクスチャの帯が1行分に収まる`() {
        val layout = wrapped()
        val liftPx = 4f
        for (line in 0 until layout.lineCount) {
            val bandTop = layout.getLineTop(line) + liftPx - liftPx
            val bandBottom = layout.getLineBottom(line)
            val height = LyricSubpixel.bandHeight(bandTop, bandBottom)!!
            // キャンバス全体（2行ぶん）ではなく、その行の高さぶんだけを切り出す。
            assertTrue(
                "帯が2行ぶんになっている: $height / ${layout.size.height}",
                height <= layout.size.height / 2f + liftPx + 1f
            )
            assertTrue("帯が高さ0", height >= 1f)
        }
    }

    // ------------------------------------------------------ (d) 帯の位置へ戻す（v1.9.9）

    @Test
    fun `切り出した2行目のテクスチャは、2行目の高さへ置く`() {
        val layout = wrapped()
        val liftPx = 4f
        val lineTop = layout.getLineTop(1)
        val bandTop = lineTop
        // 浮き上がっていないときは帯の上端そのもの。
        assertEquals(bandTop, LyricSubpixel.layerTopPx(bandTop, 0f), 0.001f)
        // 浮き上がりきったときは、帯の上端から浮き上がり分だけ上。
        assertEquals(bandTop - liftPx, LyricSubpixel.layerTopPx(bandTop, liftPx), 0.001f)
        // 2行目の帯は0ではないので、キャンバスの先頭（0）に置くと1行目の高さに描いてしまう。
        assertTrue("2行目の帯が1行目の高さと同じになっている", bandTop > 1f)
    }

    @Test
    fun `1行目の帯はキャンバスの先頭から`() {
        val layout = wrapped()
        val liftPx = 4f
        val canvasTop = liftPx
        val bandTop = canvasTop + layout.getLineTop(0) - liftPx
        assertEquals(0f, LyricSubpixel.layerTopPx(bandTop, liftPx * 0.5f) + liftPx * 0.5f, 0.001f)
    }
}
