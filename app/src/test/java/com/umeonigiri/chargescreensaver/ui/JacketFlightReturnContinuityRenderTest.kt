package com.umeonigiri.chargescreensaver.ui

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

/**
 * v1.9.11: **プレーヤー → 通常画面（戻る向き）** でも、曲名・歌手名の大きさと位置が
 * 飛ばないことを画素で確かめる。
 *
 * 依頼：「音楽プレーヤーから通常画面に戻る時、文字の大きさが急に変わってるからそこを修整」
 * （v1.9.10 の実機動画）。
 *
 * v1.9.10 までは、移動中の見た目を「通常画面 → プレーヤー」の向きで固定していた。
 * そのため戻る向きでは曲名の大きさが逆に補間され、
 *   - 出発（プレーヤーの位置）で 16sp（通常画面の大きさ）
 *   - 到着（通常画面の位置）で 26sp（プレーヤーの大きさ）
 * で描かれ、最後に実物（16sp）へ戻す瞬間に 1.6倍 → 1倍 と急に縮んでいた。
 *
 * ここでは戻る向きの移動を組み、実物（プレーヤーの曲名・歌手名／通常画面の曲名・歌手名）を
 * 別の場所に描いて **同じ画像の中で** 比べる。
 *  - t=0 の1組が、プレーヤーの実物とぴたりと重なる
 *  - t=1 の1組が、通常画面の実物とぴたりと重なる（＝着地で大きさが変わらない）
 *  - t=0.25 / 0.5 / 0.75 で、文字の大きさ（インクの高さ・幅）が始まりと到着を
 *    まっすぐ結んだ値から外れない（＝途中で急に変わらない）
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class JacketFlightReturnContinuityRenderTest {

    @get:Rule
    val rule = createComposeRule()

    private val title = "ray"
    private val artist = "BUMP OF CHICKEN"

    /** 移動の出どころ（プレーヤー）と到着先（通常画面）の塊の矩形（px）。 */
    private val playerInfo = Rect(40f, 1_200f, 400f, 1_354f)
    private val clockInfo = Rect(40f, 80f, 400f, 211f)

    /** 実物を描く場所（比べるため、移動する1組とは別の所に置く）。 */
    private val playerRealAt = IntOffset(600, 1_200)
    private val clockRealAt = IntOffset(600, 80)
    private val realWidthPx = 360

    /** 戻る向き（プレーヤー → 通常画面）の移動を組む。 */
    private fun flight(): JacketFlightState {
        val flight = JacketFlightState()
        flight.record(JacketSiteRole.CLOCK, JacketSite(Rect(60f, 600f, 280f, 820f), 0.12f), FlightPart.ART)
        flight.record(JacketSiteRole.PLAYER, JacketSite(Rect(60f, 700f, 400f, 1_040f), 0.06f), FlightPart.ART)
        flight.record(JacketSiteRole.CLOCK, JacketSite(clockInfo, 0f), FlightPart.INFO)
        flight.record(JacketSiteRole.PLAYER, JacketSite(playerInfo, 0f), FlightPart.INFO)
        flight.begin(JacketSiteRole.PLAYER, JacketSiteRole.CLOCK, setOf(FlightPart.ART, FlightPart.INFO))
        runBlocking { flight.progress.snapTo(0f) }
        return flight
    }

    private val style = FlightOverlayStyle(
        clockTitle = Color.White,
        clockArtist = Color.White,
        clockIcon = Color.White,
        clockPlayContainer = Color(0xFF22CC44),
        clockPlayIcon = Color.Black
    )

    /** 通常画面の実物と同じ組式。 */
    @Composable
    private fun ClockInfoLikeReal() {
        Column(Modifier.fillMaxWidth()) {
            Text(
                text = title,
                color = Color.White,
                fontSize = MediaBandStyle.TITLE_FONT_SIZE_SP.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(MediaBandStyle.TITLE_ARTIST_GAP_DP.dp))
            Text(
                text = artist,
                color = Color.White,
                fontSize = MediaBandStyle.ARTIST_FONT_SIZE_SP.sp,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    /** プレーヤーの実物と同じ組式（PlayerSongInfo）。 */
    @Composable
    private fun PlayerInfoLikeReal() {
        Column(Modifier.fillMaxWidth()) {
            Text(
                text = title,
                color = Color.White,
                fontSize = PlayerModeStyle.TITLE_FONT_SIZE_SP.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                style = TextStyle(letterSpacing = (-0.4).sp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(PlayerModeStyle.TITLE_ARTIST_GAP_DP.dp))
            Text(
                text = artist,
                color = Color.White,
                fontSize = PlayerModeStyle.ARTIST_FONT_SIZE_SP.sp,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    private fun Bitmap.lum(x: Int, y: Int): Int {
        val pixel = getPixel(x, y)
        return (((pixel shr 16) and 0xFF) * 3 + ((pixel shr 8) and 0xFF) * 6 + (pixel and 0xFF)) / 10
    }

    private data class InkLine(val box: Rect, val inkPixels: Int)

    /** [x0]..[x1] の中の文字を上下の隙間で2つ（曲名・歌手名）に分け、その矩形とインク量を返す。 */
    private fun Bitmap.lineBoxes(x0: Int, x1: Int, y0: Int, y1: Int, threshold: Int = 40): List<InkLine> {
        val rows = (y0..y1).filter { y -> (x0..x1).any { x -> lum(x, y) > threshold } }
        if (rows.isEmpty()) return emptyList()
        val groups = ArrayList<IntArray>()
        var s = rows.first()
        var p = rows.first()
        for (y in rows.drop(1)) {
            if (y - p > 5) {
                groups += intArrayOf(s, p)
                s = y
            }
            p = y
        }
        groups += intArrayOf(s, p)
        return groups.map { (top, bottom) ->
            val xs = (x0..x1).filter { x -> (top..bottom).any { y -> lum(x, y) > threshold } }
            var ink = 0
            for (y in top..bottom) for (x in xs.first()..xs.last()) if (lum(x, y) > threshold) ink++
            InkLine(
                box = Rect(xs.first().toFloat(), top.toFloat(), (xs.last() + 1).toFloat(), (bottom + 1).toFloat()),
                inkPixels = ink
            )
        }
    }

    private fun assertNear(message: String, expected: Rect, actual: Rect, tolerance: Float = 2f) {
        assertEquals("$message left", expected.left, actual.left, tolerance)
        assertEquals("$message top", expected.top, actual.top, tolerance)
        assertEquals("$message right", expected.right, actual.right, tolerance)
        assertEquals("$message bottom", expected.bottom, actual.bottom, tolerance)
    }

    /** 実物を、録画した塊の矩形の中へ移したときの位置。 */
    private fun mapped(box: Rect, realAt: IntOffset, site: Rect): Rect = Rect(
        box.left - realAt.x + site.left,
        box.top - realAt.y + site.top,
        box.right - realAt.x + site.left,
        box.bottom - realAt.y + site.top
    )

    @Test
    fun `戻る向きでも出発と到着で文字の大きさが変わらず、途中もなめらか`() {
        val flight = flight()
        rule.setContent {
            MaterialTheme {
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    JacketFlightOverlay(
                        flight = flight,
                        image = null,
                        colorFilter = null,
                        title = title,
                        artist = artist,
                        isPlaying = false,
                        style = style,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(Modifier.offset { clockRealAt }.width(realWidthPx.dp / 2.625f)) {
                        ClockInfoLikeReal()
                    }
                    Box(Modifier.offset { playerRealAt }.width(realWidthPx.dp / 2.625f)) {
                        PlayerInfoLikeReal()
                    }
                }
            }
        }

        rule.waitForIdle()
        val bitmap: Bitmap = rule.onRoot().captureToImage().asAndroidBitmap()
        val realClock = bitmap.lineBoxes(590, 1_070, 60, 300)
        val realPlayer = bitmap.lineBoxes(590, 1_070, 1_180, 1_460)

        fun overlayAt(t: Float): List<InkLine> {
            runBlocking { flight.progress.snapTo(t) }
            rule.waitForIdle()
            val shot: Bitmap = rule.onRoot().captureToImage().asAndroidBitmap()
            return shot.lineBoxes(10, 480, 60, 1_460)
        }

        val atStart = overlayAt(0f)
        val atQuarter = overlayAt(0.25f)
        val atHalf = overlayAt(0.5f)
        val atThreeQuarters = overlayAt(0.75f)
        val atEnd = overlayAt(1f)

        assertEquals("プレーヤーの実物が2行に分かれていない", 2, realPlayer.size)
        assertEquals("通常画面の実物が2行に分かれていない", 2, realClock.size)
        listOf(atStart, atQuarter, atHalf, atThreeQuarters, atEnd).forEachIndexed { index, lines ->
            assertEquals("t=$index の1組が2行に分かれていない", 2, lines.size)
        }

        // 1) 出発（t=0）はプレーヤーの実物と重なる（戻る向きの出どころ）。
        for (i in 0..1) {
            val name = if (i == 0) "曲名" else "歌手名"
            assertNear(
                "出発の$name がプレーヤーの実物と違う（＝出発で大きさが飛ぶ）",
                mapped(realPlayer[i].box, playerRealAt, playerInfo),
                atStart[i].box
            )
        }
        // 2) 到着（t=1）は通常画面の実物と重なる（ここが 26sp のままだと着地で縮む）。
        for (i in 0..1) {
            val name = if (i == 0) "曲名" else "歌手名"
            assertNear(
                "到着の$name が通常画面の実物と違う（＝着地で大きさが急に変わる）",
                mapped(realClock[i].box, clockRealAt, clockInfo),
                atEnd[i].box
            )
        }

        // 3) 途中の大きさ（インクの高さ・幅）が、始まりと到着をまっすぐ結んだ値のまま。
        val steps = listOf(0f to atStart, 0.25f to atQuarter, 0.5f to atHalf, 0.75f to atThreeQuarters, 1f to atEnd)
        for (i in 0..1) {
            val name = if (i == 0) "曲名" else "歌手名"
            val startBox = atStart[i].box
            val endBox = atEnd[i].box
            for ((t, lines) in steps) {
                val box = lines[i].box
                val expectedHeight = startBox.height + (endBox.height - startBox.height) * t
                val expectedWidth = startBox.width + (endBox.width - startBox.width) * t
                assertTrue(
                    "t=$t で$name の高さが飛んでいる: ${box.height}（期待 $expectedHeight）",
                    abs(box.height - expectedHeight) <= 4f
                )
                assertTrue(
                    "t=$t で$name の幅が飛んでいる: ${box.width}（期待 $expectedWidth）",
                    abs(box.width - expectedWidth) <= 6f
                )
            }
        }

        // 4) 到着の大きさは、プレーヤーの大きさではなく通常画面の大きさ
        //    （v1.9.10 は戻る向きの着地が 26sp で、実物の 1.6倍だった）。
        val endTitleHeight = atEnd[0].box.height
        val realClockTitleHeight = realClock[0].box.height
        val realPlayerTitleHeight = realPlayer[0].box.height
        assertTrue(
            "到着の曲名が通常画面の大きさになっていない: $endTitleHeight" +
                "（通常画面 $realClockTitleHeight／プレーヤー $realPlayerTitleHeight）",
            abs(endTitleHeight - realClockTitleHeight) < abs(endTitleHeight - realPlayerTitleHeight)
        )
    }
}
