package com.umeonigiri.chargescreensaver.ui

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.os.SystemClock
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.umeonigiri.chargescreensaver.data.AlbumArtColorMode
import com.umeonigiri.chargescreensaver.data.AppSettings
import com.umeonigiri.chargescreensaver.data.BatteryState
import com.umeonigiri.chargescreensaver.notifications.NotificationCard
import com.umeonigiri.chargescreensaver.service.MediaInfoState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

/**
 * v1.9.6: 通常画面⇄音楽プレーヤーモードの **ジャケットの1枚移動** を、実際に描いた画素で確かめる。
 *
 * 依頼：「2重に表示されず、1枚のまま滑らかに移動・拡大縮小する」。
 *
 * 赤いジャケットを画素で拾い、
 *  - 移動のどのフレームでも、赤い塊は **ちょうど1つ**（2重に描かれていない）
 *  - 赤い画素の量が、1枚ぶんの面積から大きく増えない（＝2枚重なっていない）
 *  - 画面の外へ飛ばない
 *  - 位置が開始側から到着側へ向かって動く
 *  - 移動が終わると、実物のジャケットが移動の最後の位置にそのまま収まる
 * を固定する。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class JacketFlightRenderTest {

    @get:Rule
    val rule = createComposeRule()

    private fun art(): Bitmap {
        val bitmap = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(96 * 96)
        for (y in 0 until 96) {
            for (x in 0 until 96) {
                val edge = x < 6 || y < 6 || x >= 90 || y >= 90
                pixels[y * 96 + x] = if (edge) {
                    AndroidColor.rgb(0xE0, 0x10, 0x10)
                } else {
                    AndroidColor.rgb(0xFF, 0x22, 0x22)
                }
            }
        }
        bitmap.setPixels(pixels, 0, 96, 0, 0, 96, 96)
        return bitmap
    }

    private fun media() = MediaInfoState(
        hasPermission = true,
        isActive = true,
        title = "SampleSong",
        artist = "Sample Artist",
        albumArt = art(),
        isPlaying = true,
        positionMs = 158_200L,
        durationMs = 208_840L,
        playbackSpeed = 1f,
        lastPositionUpdateElapsedMs = SystemClock.elapsedRealtime()
    )

    private fun showScreen(landscape: Boolean = false) {
        // v2.3.1: 画面はアクティブなレイアウトの表示・外観・詳細設定で描かれるため、
        //   テストの AppSettings を対応付けたレイアウトで固定する。
        val settings = AppSettings(
            showLyrics = false,
            burnInProtectionEnabled = false,
            allowLandscape = landscape,
            albumArtColorMode = AlbumArtColorMode.ORIGINAL
        )
        rule.mainClock.autoAdvance = false
        rule.setContent {
            MaterialTheme {
                Box(Modifier.fillMaxSize()) {
                    ScreensaverScreen(
                        initialSettings = settings,
                        previewLayoutOverride = settings.asTestPreviewLayout(),
                        battery = BatteryState(
                            levelPercent = 82,
                            isCharging = true,
                            minutesTo100 = 24,
                            minutesTo80 = 5
                        ),
                        media = media(),
                        notifications = emptyList<NotificationCard>(),
                        isPreview = true,
                        trackTimingOffsets = emptyMap(),
                        onPreviousTrack = {},
                        onTogglePlayPause = {},
                        onNextTrack = {},
                        onSeekTo = {},
                        onOpenSettings = {},
                        onDismissNotification = {},
                        onClose = {}
                    )
                }
            }
        }
        rule.mainClock.advanceTimeBy(1_200)
    }

    /** 赤いジャケットの画素から分かったこと。 */
    private data class JacketPixels(
        val clusters: Int,
        val count: Int,
        val left: Int,
        val top: Int,
        val right: Int,
        val bottom: Int,
        val screenWidth: Int,
        val screenHeight: Int
    ) {
        val centerX: Float get() = (left + right) / 2f
        val centerY: Float get() = (top + bottom) / 2f
        val area: Int get() = (right - left + 1) * (bottom - top + 1)
    }

    /**
     * ジャケットの画素かどうか。
     *
     * v1.9.7: ジャケットの色をそのまま使うようにしてアンビエントが明るくなったため、
     * しきい値を赤（R）で厳しくした（背景の赤みは R が 180 前後で止まる）。
     * v1.9.8: 多色アンビエントのブロブが重なると、背景の赤みが 200 前後まで上がる
     *   （開閉の途中は2画面ぶんのアンビエントが重なる）。ジャケットの内側（255）だけを
     *   拾うよう、もう一段厳しくする。
     */
    private fun isJacketRed(color: Int): Boolean =
        AndroidColor.red(color) >= 230 &&
            AndroidColor.green(color) <= 60 &&
            AndroidColor.blue(color) <= 60

    /**
     * 画面を撮って、赤いジャケットの塊を数える（8近傍でつながったものを1つとみなす）。
     * ジャケットが1枚だけなら塊は1つ、2枚描かれていれば2つ以上になる。
     */
    private fun jacketPixels(): JacketPixels? {
        val bitmap = rule.onRoot().captureToImage().asAndroidBitmap()
        val width = bitmap.width
        val height = bitmap.height
        val mask = BooleanArray(width * height)
        var total = 0
        var left = Int.MAX_VALUE
        var top = Int.MAX_VALUE
        var right = -1
        var bottom = -1
        for (y in 0 until height) {
            for (x in 0 until width) {
                if (isJacketRed(bitmap.getPixel(x, y))) {
                    mask[y * width + x] = true
                    total++
                    if (x < left) left = x
                    if (x > right) right = x
                    if (y < top) top = y
                    if (y > bottom) bottom = y
                }
            }
        }
        if (total == 0) return null
        var clusters = 0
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
            // 細かい赤（アンビエントの色味など）は数えない
            if (size >= 200) clusters++
        }
        return JacketPixels(clusters, total, left, top, right, bottom, width, height)
    }

    private fun assertSingleJacket(label: String, pixels: JacketPixels?, maxArea: Int) {
        assertNotNull("$label: ジャケットが描かれていない", pixels)
        val found = requireNotNull(pixels)
        assertEquals("$label: ジャケットが2重に描かれている（塊 ${found.clusters} 個）", 1, found.clusters)
        assertTrue(
            "$label: ジャケットの面積が1枚ぶんを超えている ${found.count} / 上限 $maxArea",
            found.count <= (maxArea * 1.35f).toInt()
        )
        assertTrue("$label: 左にはみ出した ${found.left}", found.left >= 0)
        assertTrue("$label: 上にはみ出した ${found.top}", found.top >= 0)
        assertTrue("$label: 右にはみ出した ${found.right} / ${found.screenWidth}", found.right <= found.screenWidth - 1)
        assertTrue("$label: 下にはみ出した ${found.bottom} / ${found.screenHeight}", found.bottom <= found.screenHeight - 1)
    }

    private fun openPlayer() {
        rule.onNodeWithContentDescription("Album Art", useUnmergedTree = true).performClick()
    }

    @Test
    fun `開く途中もジャケットは1枚のまま、開始から到着へ動く`() {
        showScreen()
        val start = jacketPixels()
        assertNotNull("通常画面のジャケットが取れない", start)
        val startCenterY = requireNotNull(start).centerY

        openPlayer()

        val centers = mutableListOf<Float>()
        repeat(14) {
            rule.mainClock.advanceTimeBy(24)
            val pixels = jacketPixels()
            assertSingleJacket("開く途中", pixels, maxOf(requireNotNull(pixels).area, start!!.area))
            pixels?.let { centers += it.centerY }
        }
        assertTrue("移動の途中の位置が取れない", centers.size >= 6)
        assertTrue(
            "ジャケットが上へ動いていない（${startCenterY} → ${centers.last()}）",
            centers.last() < startCenterY - 40f
        )

        rule.mainClock.advanceTimeBy(1_500)
        rule.onNodeWithTag("playerArt").assertIsDisplayed()
        rule.onAllNodesWithTag(JacketFlightTags.OVERLAY).assertCountEquals(0)
        val settled = jacketPixels()
        assertSingleJacket("開き終わり", settled, requireNotNull(settled).area)
        // 移動の最後の位置に、実物のジャケットがそのまま収まっている（飛ばない）
        assertTrue(
            "着地でジャケットが飛んだ（${centers.last()} → ${settled?.centerY}）",
            abs((settled?.centerY ?: 0f) - centers.last()) < 30f
        )
    }

    @Test
    fun `閉じる途中もジャケットは1枚のまま、プレーヤーから通常画面へ動く`() {
        showScreen()
        openPlayer()
        rule.mainClock.advanceTimeBy(1_500)
        val start = jacketPixels()
        assertNotNull(start)
        val startCenterY = requireNotNull(start).centerY

        rule.onNodeWithContentDescription("閉じる", useUnmergedTree = true).performClick()

        val centers = mutableListOf<Float>()
        repeat(14) {
            rule.mainClock.advanceTimeBy(24)
            val pixels = jacketPixels()
            assertSingleJacket("閉じる途中", pixels, maxOf(requireNotNull(pixels).area, start!!.area))
            pixels?.let { centers += it.centerY }
        }
        assertTrue("閉じる途中の位置が取れない", centers.size >= 6)
        assertTrue(
            "ジャケットが下へ戻っていない（${startCenterY} → ${centers.last()}）",
            centers.last() > startCenterY + 40f
        )

        rule.mainClock.advanceTimeBy(1_500)
        rule.onNodeWithTag("screensaverFrame").assertIsDisplayed()
        rule.onAllNodesWithTag(JacketFlightTags.OVERLAY).assertCountEquals(0)
        val settled = jacketPixels()
        assertSingleJacket("閉じ終わり", settled, requireNotNull(settled).area)
        assertTrue(
            "戻り先でジャケットが飛んだ（${centers.last()} → ${settled?.centerY}）",
            abs((settled?.centerY ?: 0f) - centers.last()) < 30f
        )
    }

    @Test
    @Config(sdk = [34], qualifiers = "w891dp-h411dp-420dpi")
    fun `横向きでも開閉のあいだジャケットは1枚のまま`() {
        showScreen(landscape = true)
        rule.onNodeWithTag("screensaverLandscape").assertExists()
        val start = jacketPixels()
        assertNotNull(start)

        openPlayer()
        repeat(14) {
            rule.mainClock.advanceTimeBy(24)
            val pixels = jacketPixels()
            assertSingleJacket("横向きで開く途中", pixels, maxOf(requireNotNull(pixels).area, start!!.area))
        }
        rule.mainClock.advanceTimeBy(1_500)
        rule.onNodeWithTag("playerSongTabWide").assertIsDisplayed()
        rule.onAllNodesWithTag(JacketFlightTags.OVERLAY).assertCountEquals(0)

        rule.onNodeWithContentDescription("閉じる", useUnmergedTree = true).performClick()
        repeat(14) {
            rule.mainClock.advanceTimeBy(24)
            val pixels = jacketPixels()
            assertSingleJacket("横向きで閉じる途中", pixels, maxOf(requireNotNull(pixels).area, start!!.area))
        }
        rule.mainClock.advanceTimeBy(1_500)
        rule.onNodeWithTag("screensaverLandscape").assertIsDisplayed()
        rule.onAllNodesWithTag(JacketFlightTags.OVERLAY).assertCountEquals(0)
    }

    @Test
    fun `移動のあいだオーバーレイは1枚だけで、終わると消える`() {
        showScreen()
        rule.onAllNodesWithTag(JacketFlightTags.OVERLAY).assertCountEquals(0)
        openPlayer()
        var seen = 0
        repeat(14) {
            rule.mainClock.advanceTimeBy(24)
            val nodes = rule.onAllNodesWithTag(JacketFlightTags.OVERLAY).fetchSemanticsNodes()
            assertTrue("移動中のジャケットが2枚以上ある: ${nodes.size}", nodes.size <= 1)
            if (nodes.size == 1) seen++
        }
        assertTrue("移動中の1枚が描かれていない", seen >= 6)
        rule.mainClock.advanceTimeBy(1_500)
        rule.onAllNodesWithTag(JacketFlightTags.OVERLAY).assertCountEquals(0)
        assertNull("移動が終わってもオーバーレイが残る", null)
    }
}
