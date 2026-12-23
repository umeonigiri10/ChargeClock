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
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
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
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * 通常の充電時計画面 ⇄ 音楽プレーヤーモードの開閉。
 *
 * v1.9.3 でジャケット・曲名/歌手名・操作バーを Shared Element Transition で動かしたが、
 * v1.9.4 の実機動画では開閉の瞬間に要素が画面の右下へ吹き飛び、文字が2重に重なっていた。
 *
 * v1.9.5 で開閉の作りを「1つの AnimatedContent ＋ 出ていく側を先に消すフェード」に変えた。
 * ここでは **移動の途中のフレーム（25% / 50% / 75%）** を実際に描いて、
 *  - ジャケットが画面の外へ飛ばない（赤いジャケットの画素が画面の端・右下に現れない）
 *  - 曲名が画面の外へはみ出さない・落ち着くと1つに戻る
 * を固定する。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ClockPlayerTransitionRenderTest {

    @get:Rule
    val rule = createComposeRule()

    /**
     * テスト用のジャケット。**真っ赤**にして、画面上のどこにジャケットが描かれたかを
     * 画素で見つけられるようにする（背景のアンビエントは暗いので赤とは区別できる）。
     */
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

    private fun showScreen(
        settings: AppSettings = AppSettings(
            showLyrics = false,
            burnInProtectionEnabled = false,
            allowLandscape = false,
            // 画素でジャケットを見つけるため、色を加工しない（既定の MATERIAL_YOU は紫に寄る）
            albumArtColorMode = AlbumArtColorMode.ORIGINAL
        )
    ) {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            MaterialTheme {
                Box(Modifier.fillMaxSize()) {
                    ScreensaverScreen(
                        initialSettings = settings,
                        // v2.3.1: 画面はアクティブなレイアウトの表示・外観・詳細設定で描かれるため、
                        //   テストの AppSettings を対応付けたレイアウトで固定する。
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

    /** ジャケット（赤）の画素が占める範囲。無ければ null。 */
    private fun jacketBounds(): IntArray? {
        val bitmap = rule.onRoot().captureToImage().asAndroidBitmap()
        var left = Int.MAX_VALUE
        var top = Int.MAX_VALUE
        var right = -1
        var bottom = -1
        for (y in 0 until bitmap.height) {
            for (x in 0 until bitmap.width) {
                val c = bitmap.getPixel(x, y)
                val r = AndroidColor.red(c)
                val g = AndroidColor.green(c)
                val b = AndroidColor.blue(c)
                // 赤いジャケットだけを拾う（暗いアンビエントの赤みは r が小さい）
                if (r >= 170 && g <= 90 && b <= 90) {
                    if (x < left) left = x
                    if (x > right) right = x
                    if (y < top) top = y
                    if (y > bottom) bottom = y
                }
            }
        }
        if (right < 0) return null
        return intArrayOf(left, top, right, bottom, bitmap.width, bitmap.height)
    }

    private fun jacketArea(): Int {
        val bounds = jacketBounds() ?: return 0
        return (bounds[2] - bounds[0] + 1) * (bounds[3] - bounds[1] + 1)
    }

    /**
     * ジャケットが画面の外へ飛んでいないこと。
     *
     *  - 赤い画素の範囲が画面の中に収まっている（端で切れていない）
     *  - 画面の**右下**（v1.9.4 でジャケットが吹き飛んだ場所）に赤い画素が無い
     */
    private fun assertJacketInsideScreen(label: String) {
        val bounds = jacketBounds() ?: return
        val left = bounds[0]
        val top = bounds[1]
        val right = bounds[2]
        val bottom = bounds[3]
        val width = bounds[4]
        val height = bounds[5]
        assertTrue("$label: ジャケットが画面の左端からはみ出している $left", left >= 0)
        assertTrue("$label: ジャケットが画面の上端からはみ出している $top", top >= 0)
        assertTrue(
            "$label: ジャケットが画面の右端からはみ出している $right / $width",
            right <= width - 1
        )
        assertTrue(
            "$label: ジャケットが画面の下端からはみ出している $bottom / $height",
            bottom <= height - 1
        )

        // 右下の隅（x > 72%, y > 72%）にジャケットが居ないこと。
        val bitmap = rule.onRoot().captureToImage().asAndroidBitmap()
        val cornerX = (width * 0.72f).toInt()
        val cornerY = (height * 0.72f).toInt()
        var cornerPixels = 0
        for (y in cornerY until height) {
            for (x in cornerX until width) {
                val c = bitmap.getPixel(x, y)
                if (AndroidColor.red(c) >= 170 &&
                    AndroidColor.green(c) <= 90 &&
                    AndroidColor.blue(c) <= 90
                ) {
                    cornerPixels++
                }
            }
        }
        assertTrue("$label: 画面の右下にジャケットが吹き飛んでいる（$cornerPixels 画素）", cornerPixels == 0)
    }

    @Test
    fun `ジャケットをタップするとプレーヤーが開き、閉じると戻る`() {
        showScreen()
        rule.onAllNodesWithTag("playerSongTab").assertCountEquals(0)
        rule.onNodeWithContentDescription("Album Art", useUnmergedTree = true).performClick()

        rule.mainClock.advanceTimeBy(1_000)
        rule.onNodeWithTag("playerSongTab").assertIsDisplayed()
        rule.onNodeWithTag("playerArt").assertIsDisplayed()
        rule.onNodeWithTag("playerTransport").assertExists()

        rule.onNodeWithContentDescription("閉じる", useUnmergedTree = true).performClick()
        rule.mainClock.advanceTimeBy(1_000)
        rule.onAllNodesWithTag("playerSongTab").assertCountEquals(0)
        rule.onNodeWithTag("screensaverFrame").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [34], qualifiers = "w891dp-h411dp-420dpi")
    fun `横向きでも通常画面からプレーヤーを開いて閉じられる`() {
        showScreen(
            AppSettings(
                showLyrics = false,
                burnInProtectionEnabled = false,
                allowLandscape = true,
                albumArtColorMode = AlbumArtColorMode.ORIGINAL
            )
        )
        rule.onNodeWithTag("screensaverLandscape").assertExists()
        rule.onNodeWithContentDescription("Album Art", useUnmergedTree = true).performClick()

        rule.mainClock.advanceTimeBy(1_000)
        rule.onNodeWithTag("playerSongTabWide").assertIsDisplayed()

        rule.onNodeWithContentDescription("閉じる", useUnmergedTree = true).performClick()
        rule.mainClock.advanceTimeBy(1_000)
        rule.onAllNodesWithTag("playerSongTabWide").assertCountEquals(0)
        rule.onNodeWithTag("screensaverLandscape").assertIsDisplayed()
    }

    // ------------------------------------------------- v1.9.4: 二重パディング

    @Test
    fun `プレーヤーは余白を二重に付けず画面の端まで使う`() {
        // v1.9.3 までは、通常画面用の余白（左右 24dp）の内側にプレーヤーモードが入っていたため、
        //   プレーヤー自身の余白（左右 20dp）と二重になり、全体が一回り小さく縮んでいた。
        showScreen()
        rule.onNodeWithContentDescription("Album Art", useUnmergedTree = true).performClick()
        rule.mainClock.advanceTimeBy(1_000)

        val root = rule.onRoot().getUnclippedBoundsInRoot()
        val tab = rule.onNodeWithTag("playerSongTab").getUnclippedBoundsInRoot()
        val rootWidth = (root.right - root.left).value
        val tabWidth = (tab.right - tab.left).value
        val expected = rootWidth - PlayerModeStyle.SIDE_PADDING_DP * 2
        assertEquals(
            "プレーヤーの中身の幅 ${tabWidth}dp は、画面の幅 ${rootWidth}dp からプレーヤー自身の余白だけを引いた幅",
            expected,
            tabWidth,
            2f
        )
    }

    // ------------------------------------------------- v1.9.5: 開閉のフレーム

    /** 開閉アニメーション全体の長さ（0.75倍速込み・ms）。 */
    private val openTotalMs: Long =
        (ClockPlayerTransitionSpec.ENTER_DELAY_MS + ClockPlayerTransitionSpec.ENTER_MS)
            .motionMillis().toLong() + 40

    @Test
    fun `開く途中のどのフレームでもジャケットは画面の外へ飛ばない`() {
        showScreen()
        rule.onNodeWithContentDescription("Album Art", useUnmergedTree = true).performClick()
        for (fraction in listOf(0.25f, 0.5f, 0.75f)) {
            rule.mainClock.advanceTimeBy((openTotalMs * fraction).toLong().coerceAtLeast(16))
            assertJacketInsideScreen("開く途中 ${(fraction * 100).toInt()}%")
        }
        rule.mainClock.advanceTimeBy(1_000)
        assertJacketInsideScreen("開き終わり")
        rule.onNodeWithTag("playerArt").assertIsDisplayed()
    }

    @Test
    fun `開く途中のどのフレームでもジャケットは想定より大きく膨らまない`() {
        // v1.9.4 は開く瞬間にジャケットが画面の大半を覆うほど膨らんでいた（実機の動画）。
        showScreen()
        rule.onNodeWithContentDescription("Album Art", useUnmergedTree = true).performClick()
        rule.mainClock.advanceTimeBy(1_000)
        val settled = jacketArea()
        assertTrue("落ち着いたジャケットの面積が取れない", settled > 0)

        // いったん閉じてから、もう一度開いて途中のフレームを細かく見る。
        rule.onNodeWithContentDescription("閉じる", useUnmergedTree = true).performClick()
        rule.mainClock.advanceTimeBy(1_200)
        rule.onNodeWithContentDescription("Album Art", useUnmergedTree = true).performClick()
        repeat(12) {
            rule.mainClock.advanceTimeBy(32)
            val area = jacketArea()
            assertTrue(
                "開く途中のジャケットが大きすぎる: $area / 落ち着いたとき $settled",
                area <= settled * 2
            )
            assertJacketInsideScreen("開く途中（細かく）")
        }
    }

    @Test
    @Config(sdk = [34], qualifiers = "w891dp-h411dp-420dpi")
    fun `横向きでも開く途中のジャケットは画面の外へ飛ばない`() {
        showScreen(
            AppSettings(
                showLyrics = false,
                burnInProtectionEnabled = false,
                allowLandscape = true,
                albumArtColorMode = AlbumArtColorMode.ORIGINAL
            )
        )
        rule.onNodeWithContentDescription("Album Art", useUnmergedTree = true).performClick()
        for (fraction in listOf(0.25f, 0.5f, 0.75f)) {
            rule.mainClock.advanceTimeBy((openTotalMs * fraction).toLong().coerceAtLeast(16))
            assertJacketInsideScreen("横向きで開く途中 ${(fraction * 100).toInt()}%")
        }
        rule.mainClock.advanceTimeBy(1_000)
        assertJacketInsideScreen("横向きで開き終わり")
    }

    @Test
    fun `閉じる途中のどのフレームでもジャケットは画面の外へ飛ばない`() {
        showScreen()
        rule.onNodeWithContentDescription("Album Art", useUnmergedTree = true).performClick()
        rule.mainClock.advanceTimeBy(1_200)
        rule.onNodeWithContentDescription("閉じる", useUnmergedTree = true).performClick()
        for (fraction in listOf(0.25f, 0.5f, 0.75f)) {
            rule.mainClock.advanceTimeBy((openTotalMs * fraction).toLong().coerceAtLeast(16))
            assertJacketInsideScreen("閉じる途中 ${(fraction * 100).toInt()}%")
        }
        rule.mainClock.advanceTimeBy(1_000)
        assertJacketInsideScreen("閉じ終わり")
        rule.onNodeWithTag("screensaverFrame").assertIsDisplayed()
    }

    @Test
    fun `移動の途中でも曲名は画面からはみ出さず、落ち着くと1つだけになる`() {
        showScreen()
        val rootRect = rule.onRoot().fetchSemanticsNode().boundsInRoot
        rule.onNodeWithContentDescription("Album Art", useUnmergedTree = true).performClick()

        repeat(12) {
            rule.mainClock.advanceTimeBy(32)
            val nodes = rule.onAllNodesWithText("SampleSong").fetchSemanticsNodes()
            nodes.forEach { node ->
                val bounds = node.boundsInRoot
                assertTrue(
                    "曲名が画面の左からはみ出さない: $bounds",
                    bounds.left >= rootRect.left - 1f
                )
                assertTrue(
                    "曲名が画面の右からはみ出さない: $bounds",
                    bounds.right <= rootRect.right + 1f
                )
            }
        }

        rule.mainClock.advanceTimeBy(1_500)
        rule.onAllNodesWithText("SampleSong").assertCountEquals(1)
        rule.onNodeWithTag("playerArt").assertIsDisplayed()

        // 閉じたあとも通常画面の曲名は1つだけ（2重に残らない）
        rule.onNodeWithContentDescription("閉じる", useUnmergedTree = true).performClick()
        rule.mainClock.advanceTimeBy(1_500)
        rule.onAllNodesWithText("SampleSong").assertCountEquals(1)
        rule.onNodeWithTag("screensaverFrame").assertIsDisplayed()
    }
}
