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
 * v1.9.10: 通常画面⇄プレーヤーの移動で、曲名・歌手名が **着地で飛ばない** ことを画素で確かめる。
 *
 * 依頼：「移行の最終盤〜完了時に曲名・歌手名の位置やサイズがガクッと飛んでいる」。
 *
 * v1.9.9 は、移動中の文字を素の `TextStyle` で組んでいたため行の高さが実物と違い、
 * 歌手名が到着時に約6px下へ飛んでいた。また歌手名だけ太字（Bold）で描かれていた。
 *
 * ここでは、実物（通常画面の曲名・歌手名／プレーヤーの曲名・歌手名）を別の場所に描いて
 * **同じ画像の中で** 比べる。
 *  - t=0 の1組が、通常画面の実物とぴたりと重なる（位置・大きさ）
 *  - t=1 の1組が、プレーヤーの実物とぴたりと重なる
 *  - 途中のどの t でも、曲名・歌手名の頭の位置が「始まりと到着をまっすぐ結んだ線」から
 *    大きく外れない（＝段差が無い）
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class JacketFlightInfoContinuityRenderTest {

    @get:Rule
    val rule = createComposeRule()

    private val title = "ray"
    private val artist = "BUMP OF CHICKEN"

    /** 移動の出どころ（通常画面）と到着先（プレーヤー）の塊の矩形（px）。 */
    private val clockInfo = Rect(40f, 80f, 400f, 211f)
    private val playerInfo = Rect(40f, 1_200f, 400f, 1_354f)

    /** 実物を描く場所（比べるため、移動する1組とは別の所に置く）。 */
    private val clockRealAt = IntOffset(600, 80)
    private val playerRealAt = IntOffset(600, 1_200)
    private val realWidthPx = 360

    private fun flight(): JacketFlightState {
        val flight = JacketFlightState()
        flight.record(JacketSiteRole.CLOCK, JacketSite(Rect(60f, 600f, 280f, 820f), 0.12f), FlightPart.ART)
        flight.record(JacketSiteRole.PLAYER, JacketSite(Rect(60f, 700f, 400f, 1_040f), 0.06f), FlightPart.ART)
        flight.record(JacketSiteRole.CLOCK, JacketSite(clockInfo, 0f), FlightPart.INFO)
        flight.record(JacketSiteRole.PLAYER, JacketSite(playerInfo, 0f), FlightPart.INFO)
        flight.begin(JacketSiteRole.CLOCK, JacketSiteRole.PLAYER, setOf(FlightPart.ART, FlightPart.INFO))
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

    /** 通常画面の実物と同じ組式（v1.9.10 で移動中の文字もこれに合わせた）。 */
    @Composable
    private fun ClockInfoLikeReal() {
        // 記録する矩形は padding の内側（＝文字の箱）なので、ここでは padding を付けない。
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

    /** 文字1行ぶんの矩形と、その中のインクの画素数（太さの目安）。 */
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

    @Test
    fun `着地と出発で文字が飛ばず、途中もまっすぐ動く`() {
        val flight = flight()
        rule.setContent {
            MaterialTheme {
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    // 移動する1組（最前面）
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
                    // 実物（比べる用）
                    Box(
                        Modifier
                            .offset { clockRealAt }
                            .width(realWidthPx.dp / 2.625f)
                    ) { ClockInfoLikeReal() }
                    Box(
                        Modifier
                            .offset { playerRealAt }
                            .width(realWidthPx.dp / 2.625f)
                    ) { PlayerInfoLikeReal() }
                }
            }
        }

        // 実物の2つの文字の位置（それぞれの塊の左上からの相対）
        var realClock: List<InkLine> = emptyList()
        var realPlayer: List<InkLine> = emptyList()
        var overlayAtStart: List<InkLine> = emptyList()
        var overlayAtEnd: List<InkLine> = emptyList()
        val overlayTops = ArrayList<Pair<Float, Float>>()

        fun capture() {
            rule.waitForIdle()
            val bitmap: Bitmap = rule.onRoot().captureToImage().asAndroidBitmap()
            realClock = bitmap.lineBoxes(590, 1_070, 60, 300)
            realPlayer = bitmap.lineBoxes(590, 1_070, 1_180, 1_460)
            val moving = bitmap.lineBoxes(10, 480, 60, 1_460)
            if (moving.size >= 2) overlayTops += moving[0].box.top to moving[1].box.top
            when (overlayTops.size) {
                1 -> overlayAtStart = moving
                else -> overlayAtEnd = moving
            }
        }

        // t=0（出発）と t=1（到着）
        capture()
        runBlocking { flight.progress.snapTo(1f) }
        capture()
        // 途中（0.05 刻み）
        val mids = ArrayList<Pair<Float, Pair<Float, Float>>>()
        var t = 0.05f
        while (t < 1f) {
            runBlocking { flight.progress.snapTo(t) }
            rule.waitForIdle()
            val bitmap: Bitmap = rule.onRoot().captureToImage().asAndroidBitmap()
            val moving = bitmap.lineBoxes(10, 480, 60, 1_460)
            if (moving.size >= 2) mids += t to (moving[0].box.top to moving[1].box.top)
            t += 0.05f
        }

        assertEquals("通常画面の実物が2行に分かれていない", 2, realClock.size)
        assertEquals("プレーヤーの実物が2行に分かれていない", 2, realPlayer.size)
        assertEquals("出発の1組が2行に分かれていない", 2, overlayAtStart.size)
        assertEquals("到着の1組が2行に分かれていない", 2, overlayAtEnd.size)

        // 1) 出発（t=0）で、通常画面の実物と重なる。
        for (i in 0..1) {
            assertNear(
                "出発の${if (i == 0) "曲名" else "歌手名"}が通常画面の実物と違う",
                Rect(
                    realClock[i].box.left - clockRealAt.x + clockInfo.left,
                    realClock[i].box.top - clockRealAt.y + clockInfo.top,
                    realClock[i].box.right - clockRealAt.x + clockInfo.left,
                    realClock[i].box.bottom - clockRealAt.y + clockInfo.top
                ),
                overlayAtStart[i].box
            )
        }
        // 2) 到着（t=1）で、プレーヤーの実物と重なる。
        for (i in 0..1) {
            assertNear(
                "到着の${if (i == 0) "曲名" else "歌手名"}がプレーヤーの実物と違う（＝着地で飛ぶ）",
                Rect(
                    realPlayer[i].box.left - playerRealAt.x + playerInfo.left,
                    realPlayer[i].box.top - playerRealAt.y + playerInfo.top,
                    realPlayer[i].box.right - playerRealAt.x + playerInfo.left,
                    realPlayer[i].box.bottom - playerRealAt.y + playerInfo.top
                ),
                overlayAtEnd[i].box
            )
        }
        // 2b) 太さも実物とそろっている（v1.9.9 は歌手名だけ移動中に太字だった）。
        for (i in 0..1) {
            val expectedInk = realPlayer[i].inkPixels.toFloat()
            val actualInk = overlayAtEnd[i].inkPixels.toFloat()
            assertTrue(
                "到着の${if (i == 0) "曲名" else "歌手名"}の太さが実物と違う: $actualInk / 実物 $expectedInk",
                abs(actualInk - expectedInk) <= expectedInk * 0.05f
            )
        }
        for (i in 0..1) {
            val expectedInk = realClock[i].inkPixels.toFloat()
            val actualInk = overlayAtStart[i].inkPixels.toFloat()
            assertTrue(
                "出発の${if (i == 0) "曲名" else "歌手名"}の太さが実物と違う: $actualInk / 実物 $expectedInk",
                abs(actualInk - expectedInk) <= expectedInk * 0.05f
            )
        }

        // 3) 途中も、始まりと到着をまっすぐ結んだ線から大きく外れない（段差が無い）。
        val startTitle = overlayTops.first().first
        val startArtist = overlayTops.first().second
        val endTitle = overlayTops.last().first
        val endArtist = overlayTops.last().second
        mids.forEach { (tt, tops) ->
            val expectedTitle = startTitle + (endTitle - startTitle) * tt
            val expectedArtist = startArtist + (endArtist - startArtist) * tt
            assertTrue(
                "t=$tt で曲名の頭が飛んでいる: ${tops.first} (期待 $expectedTitle)",
                abs(tops.first - expectedTitle) <= 6f
            )
            assertTrue(
                "t=$tt で歌手名の頭が飛んでいる: ${tops.second} (期待 $expectedArtist)",
                abs(tops.second - expectedArtist) <= 6f
            )
        }
    }
}
