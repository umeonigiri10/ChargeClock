package com.umeonigiri.chargescreensaver.ui

import android.os.SystemClock
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import com.umeonigiri.chargescreensaver.data.AppSettings
import com.umeonigiri.chargescreensaver.data.BatteryState
import com.umeonigiri.chargescreensaver.service.MediaInfoState
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * v1.9.0: 横長の画面で、設定「横向きを許可する」が画面全体の構成を切り替えること。
 *
 *  - ON：左右2列（[ScreensaverLandscape]）
 *  - OFF：縦長の枠に収めて、これまでどおりの縦1列
 *
 * 歌詞は取得しない設定（OFF）にして、通信を起こさずに描く。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w891dp-h411dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreensaverOrientationRenderTest {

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

    private fun showScreen(allowLandscape: Boolean) {
        // v2.3.1: 画面はアクティブなレイアウトの外観で描かれるため、テストの設定を重ねたレイアウトを渡す。
        val settings = AppSettings(
            allowLandscape = allowLandscape,
            showLyrics = false,
            burnInProtectionEnabled = false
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
        repeat(4) { rule.mainClock.advanceTimeByFrame() }
    }

    private fun save(name: String) {
        val bitmap = rule.onRoot().captureToImage().asAndroidBitmap()
        val file = File(System.getProperty("java.io.tmpdir") ?: ".", "chargeclock-test/layout-$name.png")
        file.parentFile?.mkdirs()
        file.outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun `横向きを許可すると2列になる`() {
        showScreen(allowLandscape = true)
        rule.onNodeWithTag("screensaverLandscape").assertExists()
        rule.onNodeWithTag("screensaverLandscapeLeft").assertExists()
        rule.onNodeWithTag("screensaverLandscapeRight").assertExists()
        assertEquals(
            "縦長の枠は作らない",
            0,
            rule.onAllNodesWithTag("screensaverPortraitFrame").fetchSemanticsNodes().size
        )
        save("allow")
    }

    @Test
    fun `横向きを許可しないと縦長の枠に収める`() {
        showScreen(allowLandscape = false)
        assertEquals(
            "2列にはしない",
            0,
            rule.onAllNodesWithTag("screensaverLandscape").fetchSemanticsNodes().size
        )
        val frame = rule.onNodeWithTag("screensaverPortraitFrame").getUnclippedBoundsInRoot()
        val root = rule.onRoot().getUnclippedBoundsInRoot()
        val frameWidth = frame.right.value - frame.left.value
        val frameHeight = frame.bottom.value - frame.top.value
        val rootWidth = root.right.value - root.left.value
        val rootHeight = root.bottom.value - root.top.value
        assertTrue("枠の幅 $frameWidth は画面の幅 $rootWidth より狭い", frameWidth < rootWidth)
        assertTrue("枠の高さ $frameHeight は画面いっぱい", frameHeight >= rootHeight - 1f)
        // 画面の中央に置く（左右の余白が同じ）
        val leftGap = frame.left.value - root.left.value
        val rightGap = root.right.value - frame.right.value
        assertEquals("左右の余白が同じ", leftGap, rightGap, 1f)
        save("lock")
    }
}
