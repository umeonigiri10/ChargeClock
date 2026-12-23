package com.umeonigiri.chargescreensaver.ui

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * v1.6.10: 本物の Android のテキスト計測で、歌詞の行が「全幅の箱」に組まれ、
 * 中央揃えが画面の中央に効くことを確かめる。
 *
 * 依頼：「歌詞が左に寄ってるから直して」（中央揃え設定なのに `Oh boy` が画面の左端に寄り、
 * 左端の `O` が少し切れていた）。v1.6.9 までは `Constraints(maxWidth = 幅)` だけで測っていたため
 * 行の箱が文字列の幅（数十〜百数十px）まで縮み、`TextAlign.Center` はその狭い箱の中で中央に
 * 寄るだけだった。描画側は箱を画布の `x = 0` に置くので、中央揃えの行が毎回左端に出ていた。
 *
 * ここでは純関数だけでなく、**実際の `TextMeasurer`**（Robolectric の本物の Android テキスト）で
 * 測った行の左端 `getLineLeft(0)` を見る。中央揃えなら 0 より右、左揃えなら 0。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LyricRowCenteringTest {

    private val density = Density(2f)

    /** 画面幅 360dp × density 2 = 720px（パネルを左右 10dp 広げたあとの現在行の幅に近い値）。 */
    private val widthPx = 720

    private val measurer: TextMeasurer by lazy {
        TextMeasurer(
            defaultFontFamilyResolver = createFontFamilyResolver(RuntimeEnvironment.getApplication()),
            defaultDensity = density,
            defaultLayoutDirection = LayoutDirection.Ltr
        )
    }

    private fun style(align: TextAlign) = TextStyle(
        fontSize = 15.sp,
        lineHeight = 22.sp,
        textAlign = align
    )

    private fun measure(text: String, align: TextAlign): TextLayoutResult =
        measurer.measure(
            text = AnnotatedString(text),
            style = style(align),
            overflow = TextOverflow.Clip,
            softWrap = true,
            maxLines = 2,
            constraints = LyricRowFit.measureConstraints(widthPx)
        )

    // --------------------------------------------------- 中央揃え（今回の不具合）

    @Test
    fun `中央揃えの短い行は全幅で組まれ画面の中央に置かれる`() {
        val layout = measure("Oh boy", TextAlign.Center)
        assertEquals("行の箱は全幅", widthPx, layout.size.width)
        val left = layout.getLineLeft(0)
        val rightGap = widthPx - layout.getLineRight(0)
        assertTrue("行の左端は0より右（$left）", left > 0f)
        assertEquals("左右の余白が同じ＝画面の中央", left, rightGap, 1f)
    }

    @Test
    fun `幅をmaxWidthだけで測ると箱が縮んで中央揃えが効かない（v1_6_9までの不具合）`() {
        val old = measurer.measure(
            text = AnnotatedString("Oh boy"),
            style = style(TextAlign.Center),
            overflow = TextOverflow.Clip,
            softWrap = true,
            maxLines = 2,
            constraints = Constraints(maxWidth = widthPx)
        )
        assertTrue("箱が文字列の幅まで縮む（${old.size.width}px）", old.size.width < widthPx)
        // 縮んだ箱の中では中央揃えの行の左端が 0 ＝ 描画側の x=0 がそのまま行の左端になる。
        assertEquals(0f, old.getLineLeft(0), 0.01f)
    }

    @Test
    fun `左揃えは全幅で組んでも行の左端が0のまま`() {
        val layout = measure("Oh boy", TextAlign.Start)
        assertEquals(widthPx, layout.size.width)
        assertEquals(0f, layout.getLineLeft(0), 0.01f)
    }

    @Test
    fun `長い行は全幅に折り返して中央に置かれる`() {
        val text = "Shine on the screen, this is a sample line for test and everything in view"
        val layout = measure(text, TextAlign.Center)
        assertEquals(widthPx, layout.size.width)
        assertTrue("折り返す", layout.lineCount > 1)
        assertTrue("2行目も0より右から始まる", layout.getLineLeft(1) > 0f)
    }

    // --------------------------------------------- カラオケの光が文字の位置から進む

    @Test
    fun `歌い始めの光は行の左端（画面の左端ではない）から進む`() {
        val layout = measure("Oh boy", TextAlign.Center)
        // 2文字目あたり：中央寄せの本文の中、行の左端より右。
        val x = LyricSweep.revealX(layout, charPosition = 1.5f, lineIndex = 0)
        assertNotNull(x)
        assertTrue("行の左端より右（$x）", x!! > layout.getLineLeft(0))
        assertTrue("行の右端より左", x < layout.getLineRight(0))
    }

    @Test
    fun `歌い終わった光は行の右端で止まる`() {
        val layout = measure("Oh boy", TextAlign.Center)
        val x = LyricSweep.revealX(layout, charPosition = 6f, lineIndex = 0)
        assertEquals(layout.getLineRight(0), x!!, 0.01f)
    }
}
