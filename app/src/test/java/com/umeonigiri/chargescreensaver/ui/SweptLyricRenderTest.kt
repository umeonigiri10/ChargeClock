package com.umeonigiri.chargescreensaver.ui

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.umeonigiri.chargescreensaver.lyrics.TtmlParser
import com.umeonigiri.chargescreensaver.service.MediaInfoState
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * v1.6.11: 歌詞パネルを **実際に描いた画素** で確かめる（Robolectric の本物の描画）。
 *
 * 依頼：「謎に暗いままな時があるからコードを確認して」＋「（長い行の）左右が切れてる」。
 *
 * 再現に使うのは実機と同じ条件（411dp・420dpi）と、実際に問題が出た曲
 * （Sample Artist「SampleSong」の2:32.647〜2:41.425 の行）の TTML。
 *  - [歌った所は白く、まだの所は暗い] : 2:38 の位置なら行の左側が白く描かれる。
 *    暗いまま（alpha 0.32 だけ）になっていたら、白い画素が1つも出ないので分かる。
 *  - [長い行の左右が切れない] : 文字の画素が画布の端に接していないこと（端の文字が欠けない）。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SweptLyricRenderTest {

    @get:Rule
    val rule = createComposeRule()

    /** 実機で問題が出た行（lrc.red の TESTISRC0001.ttml の L19〜L21）。 */
    private val ttml = """
<tt xmlns="http://www.w3.org/ns/ttml" xmlns:lrc="http://lrc.red/lyric-ttml-internal">
<body dur="3:28.840"><div begin="0:56.535" end="1:15.151">
<p begin="2:26.216" end="2:31.475" lrc:key="L19"><span begin="2:26.216" end="2:26.693">ああ</span> <span begin="2:26.693" end="2:31.455">この歌詞(かし)はテストのために作ったよ</span> <span begin="2:31.455" end="2:31.475">おお</span></p>
<p begin="2:32.647" end="2:41.425" lrc:key="L20"><span begin="2:32.647" end="2:32.945">You</span> <span begin="2:32.945" end="2:33.835">shine,</span> <span begin="2:33.835" end="2:34.136">yes,</span> <span begin="2:34.136" end="2:34.747">shine</span> <span begin="2:34.747" end="2:35.835">この行で</span> <span begin="2:35.835" end="2:41.425">仮(かり)の歌詞をつなぎあわせて</span></p>
<p begin="2:41.542" end="2:43.380" lrc:key="L21"><span begin="2:41.542" end="2:41.874">Code</span> <span begin="2:41.874" end="2:42.039">'Sam</span><span begin="2:42.039" end="2:42.736">pleSong'</span> <span begin="2:42.736" end="2:43.380">uh..</span></p>
</div></body></tt>
""".trimIndent()

    /** 画面上の歌詞パネルを、再生位置 [positionMs] で描いて画素を返す。 */
    private fun renderPanel(positionMs: Long = 158_200L): IntArray {
        val lines = TtmlParser.parse(ttml)
        val media = MediaInfoState(
            hasPermission = true,
            isActive = true,
            title = "SampleSong",
            artist = "Sample Artist",
            isPlaying = true,
            positionMs = positionMs,
            durationMs = 208_840L,
            playbackSpeed = 1f,
            lastPositionUpdateElapsedMs = SystemClock.elapsedRealtime()
        )
        // カラオケは毎フレーム描き直すので、自動で進めると止まらない。フレームを手で進める。
        rule.mainClock.autoAdvance = false
        rule.setContent {
            MaterialTheme {
                Box(Modifier.fillMaxWidth().background(Color.Black).padding(horizontal = 24.dp)) {
                    LyricsPanel(
                        lines = lines,
                        media = media,
                        expanded = false,
                        timingOffsetMs = 200,
                        onToggle = {},
                        primaryColor = Color.White,
                        dimColor = Color.White.copy(alpha = 0.42f),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
        repeat(3) { rule.mainClock.advanceTimeByFrame() }
        val bitmap = rule.onRoot().captureToImage().asAndroidBitmap()
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        width = bitmap.width
        height = bitmap.height
        return pixels
    }

    private var width = 0
    private var height = 0

    private fun red(pixels: IntArray, x: Int, y: Int): Int {
        val color = pixels[y * width + x]
        return (color shr 16) and 0xFF
    }

    /** 文字の画素がある範囲（行ごとの X の最小・最大）。暗い文字も含める。 */
    private fun inkBounds(pixels: IntArray) = run {
        var minX = width
        var maxX = -1
        var maxValue = 0
        for (y in 0 until height) {
            for (x in 0 until width) {
                val value = red(pixels, x, y)
                if (value > INK_THRESHOLD) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (value > maxValue) maxValue = value
                }
            }
        }
        Triple(minX, maxX, maxValue)
    }

    @Test
    fun `歌った所は白く、まだの所は暗い（暗いままにならない）`() {
        // 2:35（行の1/3ほど）なら、行の後ろ半分ははっきり未唱になる。
        val pixels = renderPanel(positionMs = 155_000L)
        val (minX, maxX, maxValue) = inkBounds(pixels)
        assertTrue("文字が描かれている", maxX > minX)
        assertTrue("歌った所が白い（最大の明るさ $maxValue）", maxValue >= 200)
        // 歌った所（行の左寄り）は白く、まだ歌っていない行末は暗いまま。
        // 2:35 は行の1/3ほど（43文字中23文字目あたり）までなので、行末は未唱のはず。
        val tailStart = maxX - (maxX - minX) / 8
        var brightLeft = 0
        var brightTail = 0
        for (y in 0 until height) {
            for (x in minX..maxX) {
                val value = red(pixels, x, y)
                if (value >= 200) {
                    if (x < tailStart) brightLeft++ else brightTail++
                }
            }
        }
        assertTrue("行の左側（歌った所）が白い", brightLeft > 100)
        assertTrue("まだ歌っていない行末は白くならない（白い画素 $brightTail）", brightTail == 0)
    }

    @Test
    fun `長い英語と日本語の行が左右で切れない`() {
        val pixels = renderPanel()
        val (minX, maxX, _) = inkBounds(pixels)
        // 420dpi なので 1dp = 2.625px。行の箱の左右の余白の半分以上、画布の端から離れていること。
        val gutterPx = (LyricRowFit.SIDE_GUTTER_DP * 0.5f * 2.625f).toInt()
        assertTrue(
            "左端の文字が画布の端で切れていない（左の余白 ${minX}px / 画布 ${width}px）",
            minX >= gutterPx
        )
        assertTrue(
            "右端の文字が画布の端で切れていない（右の余白 ${width - 1 - maxX}px）",
            width - 1 - maxX >= gutterPx
        )
    }

    private companion object {
        /** 文字が載っているとみなす明るさ（未唱の色 alpha 0.32 は約82）。 */
        const val INK_THRESHOLD = 24
    }
}
