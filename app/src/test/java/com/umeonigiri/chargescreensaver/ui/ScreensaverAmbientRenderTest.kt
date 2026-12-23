package com.umeonigiri.chargescreensaver.ui

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.os.SystemClock
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.umeonigiri.chargescreensaver.data.AppSettings
import com.umeonigiri.chargescreensaver.data.BatteryState
import com.umeonigiri.chargescreensaver.service.MediaInfoState
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * v1.9.2: 通常の充電時計画面に、ジャケット色のアンビエントが **実際に画素として出る** こと。
 *
 * 依頼：「充電時間を強調する画面（通常の充電時計画面）にもジャケット色アンビエントを確実に反映」
 * 「アンビエント反映されてないんだよね」。
 *
 * v1.9.1 までは中身の層が画面いっぱいに黒を敷いていて、背面に描いたアンビエントが
 * 完全に隠れていた（プレーヤーモードは自前の背景を描くので気づかなかった）。
 * ここでは画面の左端（文字の無い余白）の画素を読んで、ON ならジャケットの青が乗り、
 * OFF なら黒のままであることを確かめる。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreensaverAmbientRenderTest {

    @get:Rule
    val rule = createComposeRule()

    /** 青系のジャケット（アンビエントが青く染まる）。 */
    private fun art(): Bitmap {
        val bitmap = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(96 * 96)
        for (y in 0 until 96) {
            for (x in 0 until 96) {
                val t = (x + y) / 190f
                val r = (0x1A + 0x30 * t).toInt()
                val g = (0x2B + 0x40 * t).toInt()
                val b = (0x55 + 0x90 * t).toInt()
                pixels[y * 96 + x] = AndroidColor.rgb(r, g, b)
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

    private fun showScreen(showMainAmbient: Boolean) {
        // v2.3.1: 画面はアクティブなレイアウトの外観で描かれるため、テストの設定を重ねたレイアウトを渡す。
        val settings = AppSettings(
            showLyrics = false,
            burnInProtectionEnabled = false,
            showMainAmbient = showMainAmbient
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
        // アンビエントのフェード（600ms）と色の溶け込み（900ms）を終わらせる
        rule.mainClock.advanceTimeBy(1_200)
    }

    /** 画面の左端（文字やアイコンの無い余白）の画素を読む。 */
    private fun leftEdgePixels(): List<Int> {
        val bitmap = rule.onRoot().captureToImage().asAndroidBitmap()
        File(System.getProperty("java.io.tmpdir") ?: ".", "chargeclock-test/ambient-${bitmap.width}x${bitmap.height}.png").apply {
            parentFile?.mkdirs()
            outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        val x = (bitmap.width * 0.012f).toInt().coerceIn(0, bitmap.width - 1)
        return (1..8).map { step ->
            val y = (bitmap.height * (0.10f + 0.07f * step)).toInt().coerceIn(0, bitmap.height - 1)
            bitmap.getPixel(x, y)
        }
    }

    private fun brightness(argb: Int): Int {
        val r = (argb shr 16) and 0xFF
        val g = (argb shr 8) and 0xFF
        val b = argb and 0xFF
        return maxOf(r, g, b)
    }

    @Test
    fun `アンビエントONなら通常画面の余白にもジャケットの色が乗る`() {
        showScreen(showMainAmbient = true)
        val pixels = leftEdgePixels()
        val brightest = pixels.maxOf { brightness(it) }
        assertTrue("黒一色ではない（最大の明るさ $brightest）", brightest >= 12)
        val blue = pixels.sumOf { it and 0xFF } / pixels.size
        val red = pixels.sumOf { (it shr 16) and 0xFF } / pixels.size
        assertTrue("ジャケットの青が乗る（R $red / B $blue）", blue > red + 8)
    }

    @Test
    fun `アンビエントOFFなら黒のまま`() {
        showScreen(showMainAmbient = false)
        val brightest = leftEdgePixels().maxOf { brightness(it) }
        assertTrue("黒のまま（最大の明るさ $brightest）", brightest <= 4)
    }
}
