package com.umeonigiri.chargescreensaver.ui

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * v1.9.7: 曲名・歌手名と操作バーの3ボタンの「1組の移動」を、実際に描いた画素で確かめる。
 *
 * 依頼：「曲名・歌手名・操作バーの1枚移動。2重表示なしで文字がくっきり移動する」。
 *
 * 通常画面側・プレーヤー側の実物は、移動中 `isHidden` のあいだ alpha 0 になる約束なので、
 * それを再現した2つの実物＋最前面の1組を並べて、
 *  - 曲名の白い文字が **1か所にだけ** 描かれる（2か所に分かれていない）
 *  - 再生ボタンの丸が **1つだけ** 描かれる
 * を固定する。`isHidden` を効かせない場合に2か所へ分かれることも確かめ、
 * 「2重描画を見逃さないテスト」であることを担保する。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class JacketFlightPartsRenderTest {

    @get:Rule
    val rule = createComposeRule()

    private fun art(): Bitmap {
        val bitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(64 * 64)
        for (y in 0 until 64) {
            for (x in 0 until 64) {
                pixels[y * 64 + x] = AndroidColor.rgb(0xFF, 0x22, 0x22)
            }
        }
        bitmap.setPixels(pixels, 0, 64, 0, 0, 64, 64)
        return bitmap
    }

    private val clockInfo = Rect(300f, 1_820f, 1_020f, 1_880f)
    private val playerInfo = Rect(80f, 1_420f, 1_020f, 1_560f)
    private val clockPlay = Rect(700f, 1_900f, 820f, 2_020f)
    private val playerPlay = Rect(420f, 800f, 620f, 1_000f)

    private fun flight(parts: Set<FlightPart>): JacketFlightState {
        val flight = JacketFlightState()
        flight.record(JacketSiteRole.CLOCK, JacketSite(Rect(60f, 1_600f, 280f, 1_820f), 0.12f), FlightPart.ART)
        flight.record(JacketSiteRole.PLAYER, JacketSite(Rect(120f, 400f, 960f, 1_240f), 0.06f), FlightPart.ART)
        if (FlightPart.INFO in parts) {
            flight.record(JacketSiteRole.CLOCK, JacketSite(clockInfo, 0f), FlightPart.INFO)
            flight.record(JacketSiteRole.PLAYER, JacketSite(playerInfo, 0f), FlightPart.INFO)
        }
        if (FlightPart.PLAY in parts) {
            flight.record(JacketSiteRole.CLOCK, JacketSite(clockPlay, 0f), FlightPart.PLAY)
            flight.record(JacketSiteRole.PLAYER, JacketSite(playerPlay, 0f), FlightPart.PLAY)
        }
        flight.begin(JacketSiteRole.CLOCK, JacketSiteRole.PLAYER, parts)
        // 移動の途中（半分）を描く。
        runBlocking { flight.progress.snapTo(0.5f) }
        return flight
    }

    private val style = FlightOverlayStyle(
        clockTitle = Color.White,
        clockArtist = Color.White.copy(alpha = 0.7f),
        clockIcon = Color.White,
        clockPlayContainer = Color(0xFF22CC44),
        clockPlayIcon = Color.Black
    )

    private fun show(flight: JacketFlightState, hideReal: Boolean = true) {
        rule.setContent {
            MaterialTheme {
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    // 通常画面側の実物
                    Text(
                        text = "SampleSong",
                        color = Color.White,
                        modifier = Modifier
                            .offset { IntOffset(clockInfo.left.toInt(), clockInfo.top.toInt()) }
                            .alpha(if (hideReal && flight.isHidden(FlightPart.INFO)) 0f else 1f)
                    )
                    // プレーヤー側の実物
                    Text(
                        text = "SampleSong",
                        color = Color.White,
                        modifier = Modifier
                            .offset { IntOffset(playerInfo.left.toInt(), playerInfo.top.toInt()) }
                            .alpha(if (hideReal && flight.isHidden(FlightPart.INFO)) 0f else 1f)
                    )
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(clockPlay.left.toInt(), clockPlay.top.toInt()) }
                            .size(48.dp)
                            .alpha(if (hideReal && flight.isHidden(FlightPart.PLAY)) 0f else 1f)
                            .background(Color(0xFF22CC44), CircleShape)
                    )
                    JacketFlightOverlay(
                        flight = flight,
                        image = art().asImageBitmap(),
                        colorFilter = null,
                        title = "SampleSong",
                        artist = "",
                        isPlaying = true,
                        style = style,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
        rule.waitForIdle()
    }

    /** 明るい（白い）文字の画素がある「行」の並びをまとめた、縦の帯の数。 */
    private fun whiteBands(bitmap: Bitmap, fromY: Int = 0): List<IntRange> {
        val rows = ArrayList<Int>()
        for (y in fromY until bitmap.height) {
            var count = 0
            for (x in 0 until bitmap.width) {
                val color = bitmap.getPixel(x, y)
                if (AndroidColor.red(color) >= 200 &&
                    AndroidColor.green(color) >= 200 &&
                    AndroidColor.blue(color) >= 200
                ) {
                    count++
                }
            }
            if (count >= 3) rows += y
        }
        return groupRows(rows, gap = 6)
    }

    private fun groupRows(rows: List<Int>, gap: Int): List<IntRange> {
        if (rows.isEmpty()) return emptyList()
        val groups = ArrayList<IntRange>()
        var start = rows.first()
        var previous = rows.first()
        for (y in rows.drop(1)) {
            if (y - previous > gap) {
                groups += start..previous
                start = y
            }
            previous = y
        }
        groups += start..previous
        return groups
    }

    /** 緑（再生ボタンの丸）の画素の塊の数。 */
    private fun greenBlobs(bitmap: Bitmap): Int {
        val width = bitmap.width
        val height = bitmap.height
        val mask = BooleanArray(width * height)
        for (y in 0 until height) {
            for (x in 0 until width) {
                val color = bitmap.getPixel(x, y)
                if (AndroidColor.green(color) >= 140 &&
                    AndroidColor.red(color) <= 140 &&
                    AndroidColor.blue(color) <= 140
                ) {
                    mask[y * width + x] = true
                }
            }
        }
        var blobs = 0
        val visited = BooleanArray(width * height)
        val queue = IntArray(width * height)
        for (index in mask.indices) {
            if (!mask[index] || visited[index]) continue
            var head = 0
            var tail = 0
            queue[tail++] = index
            visited[index] = true
            var size = 0
            while (head < tail) {
                val current = queue[head++]
                size++
                val cx = current % width
                val cy = current / width
                for (dy in -1..1) {
                    for (dx in -1..1) {
                        val nx = cx + dx
                        val ny = cy + dy
                        if (nx < 0 || ny < 0 || nx >= width || ny >= height) continue
                        val next = ny * width + nx
                        if (mask[next] && !visited[next]) {
                            visited[next] = true
                            queue[tail++] = next
                        }
                    }
                }
            }
            if (size >= 120) blobs++
        }
        return blobs
    }

    @Test
    fun `移動中、曲名は1か所にだけ描かれる`() {
        val flight = flight(setOf(FlightPart.ART, FlightPart.INFO, FlightPart.PLAY))
        assertTrue("移動が始まっていない", flight.flying)
        show(flight)
        val bitmap = rule.onRoot().captureToImage().asAndroidBitmap()
        val bands = whiteBands(bitmap)
        assertEquals("曲名が2か所以上に描かれている（帯 $bands）", 1, bands.size)
    }

    @Test
    fun `移動中、再生ボタンの丸は1つだけ`() {
        val flight = flight(setOf(FlightPart.ART, FlightPart.INFO, FlightPart.PLAY))
        show(flight)
        val bitmap = rule.onRoot().captureToImage().asAndroidBitmap()
        assertEquals("再生ボタンが2つ以上描かれている", 1, greenBlobs(bitmap))
    }

    @Test
    fun `実物を隠さないと曲名は3か所に分かれる（テストが2重描画を見逃さないこと）`() {
        val flight = flight(setOf(FlightPart.ART, FlightPart.INFO, FlightPart.PLAY))
        show(flight, hideReal = false)
        val bitmap = rule.onRoot().captureToImage().asAndroidBitmap()
        val bands = whiteBands(bitmap)
        assertEquals("2重描画を検出できていない（帯 $bands）", 3, bands.size)
    }
}
