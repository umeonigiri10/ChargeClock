package com.umeonigiri.chargescreensaver.ui

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.os.SystemClock
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import com.umeonigiri.chargescreensaver.data.AppSettings
import com.umeonigiri.chargescreensaver.data.BatteryState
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
 * v1.9.8: 通常画面（充電時計）の操作ボタンが、音楽プレーヤーモードと同じ M3E の見た目に
 * なっていることを、**実際に描いた画素**で確かめる。
 *
 *  - 前へ／次へ：地色のあるトーナルな丸（以前は地色なしのアイコンだけ）
 *  - 再生／一時停止：明るい primary のボタン（以前は 14% の白の円）
 *  - 縦・横どちらの向きでも同じ部品（[MediaSection]）から描かれる
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ClockTransportButtonsRenderTest {

    @get:Rule
    val rule = createComposeRule()

    private fun media() = MediaInfoState(
        hasPermission = true,
        isActive = true,
        title = "SampleSong",
        artist = "Sample Artist",
        isPlaying = true,
        positionMs = 158_200L,
        durationMs = 208_840L,
        playbackSpeed = 1f,
        lastPositionUpdateElapsedMs = SystemClock.elapsedRealtime()
    )

    private fun showScreen(allowLandscape: Boolean = false) {
        // v2.3.1: 画面はアクティブなレイアウトの表示・外観・詳細設定で描かれるため、
        //   テストの AppSettings を対応付けたレイアウトで固定する。
        val settings = AppSettings(
            allowLandscape = allowLandscape,
            showLyrics = false,
            burnInProtectionEnabled = false,
            showMainAmbient = false,
            // 白黒テーマ（再生＝白地に黒、前へ／次へ＝白の薄い面）で確かめる
            useMaterialYou = false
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
                        notifications = emptyList(),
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
        repeat(6) { rule.mainClock.advanceTimeByFrame() }
    }

    private fun screenshot(): Bitmap = rule.onRoot().captureToImage().asAndroidBitmap()

    /** dp の矩形を、描いた画像の画素へ直す（420dpi → 2.625 px/dp）。 */
    private fun px(value: Float): Int = (value * 2.625f).toInt()

    /** ボタンの中心から [dxDp] / [dyDp] ずらした点の明るさ（0..1）。 */
    private fun brightnessAt(bitmap: Bitmap, bounds: Rect, dxDp: Float, dyDp: Float): Float {
        val x = px(bounds.center.x + dxDp).coerceIn(0, bitmap.width - 1)
        val y = px(bounds.center.y + dyDp).coerceIn(0, bitmap.height - 1)
        val color = bitmap.getPixel(x, y)
        return maxOf(
            AndroidColor.red(color),
            AndroidColor.green(color),
            AndroidColor.blue(color)
        ) / 255f
    }

    private fun boundsOf(tag: String): Rect {
        val b = rule.onNodeWithTag(tag).getUnclippedBoundsInRoot()
        return Rect(b.left.value, b.top.value, b.right.value, b.bottom.value)
    }

    private fun previousButtonBounds(): Rect {
        val play = boundsOf("clockPlayButton")
        // 前へボタンは再生ボタンの左（同じ行）
        val size = MediaBandStyle.SIDE_BUTTON_SIZE_DP
        val left = play.left - MediaBandStyle.BUTTON_GAP_DP - size
        return Rect(left, play.center.y - size / 2f, left + size, play.center.y + size / 2f)
    }

    @Test
    fun `通常画面の再生ボタンはプレーヤーと同じ大きさ・明るい M3E のボタン`() {
        showScreen()
        val play = boundsOf("clockPlayButton")
        assertEquals(
            "再生ボタンは44dp",
            MediaBandStyle.PLAY_BUTTON_SIZE_DP.toDouble(),
            (play.right - play.left).toDouble(),
            1.0
        )
        // 記号（黒）を避けて、丸の上のほうを見る
        val brightness = brightnessAt(screenshot(), play, 0f, -14f)
        assertTrue("明るい primary の面になっていない: $brightness", brightness >= 0.8f)
    }

    @Test
    fun `前へボタンは地色のあるトーナルな丸になっている`() {
        showScreen()
        val bitmap = screenshot()
        val prev = previousButtonBounds()
        // 丸の中（記号の外側）に、うっすら白い面がある
        val inside = brightnessAt(bitmap, prev, 0f, -12f)
        assertTrue("地色の丸が見えない（アイコンだけ）: $inside", inside >= 0.04f)
        assertTrue("地色が明るすぎる: $inside", inside <= 0.55f)
        // 再生ボタンよりは控えめ（M3E の階層）
        val play = brightnessAt(bitmap, boundsOf("clockPlayButton"), 0f, -14f)
        assertTrue("前へが再生より目立っている: $inside / $play", inside < play)
        // 丸の外はもっと暗い（地色が丸の中だけに乗っている）
        val outside = brightnessAt(bitmap, prev, 0f, -24f)
        assertTrue("丸の外まで明るい: $outside / $inside", outside < inside)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w891dp-h411dp-420dpi")
    fun `横向きの通常画面でも同じボタンが出る`() {
        // 横向き（891×411dp）でも同じ [MediaSection] から描かれる
        showScreen(allowLandscape = true)
        val play = boundsOf("clockPlayButton")
        assertEquals(
            "横向きでも44dp",
            MediaBandStyle.PLAY_BUTTON_SIZE_DP.toDouble(),
            (play.right - play.left).toDouble(),
            1.0
        )
        val brightness = brightnessAt(screenshot(), play, 0f, -14f)
        assertTrue("横向きでも明るい primary: $brightness", brightness >= 0.8f)
    }
}
