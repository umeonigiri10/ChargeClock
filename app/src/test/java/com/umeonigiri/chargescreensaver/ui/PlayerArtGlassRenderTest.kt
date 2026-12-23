package com.umeonigiri.chargescreensaver.ui

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import com.umeonigiri.chargescreensaver.audio.AudioVisualizerMonitor
import com.umeonigiri.chargescreensaver.data.AppSettings
import com.umeonigiri.chargescreensaver.data.BatteryState
import com.umeonigiri.chargescreensaver.service.MediaInfoState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * v1.9.3: ジャケットを横にスライドすると「すりガラス風」に曇る。
 *
 * 依頼：「ジャケット横スライド時の『すりガラス風』曇り表現」。
 * 指を動かしているあいだは白い霞みの層が出て、離して中央へ戻れば消えることを、
 * 実際に描いた画面で確かめる。あわせて、通常画面のスコープを渡す新しい経路
 * （[PlayerMode] の `screenShared`）でもプレーヤーが普通に組めることも見る。
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PlayerArtGlassRenderTest {

    @get:Rule
    val rule = createComposeRule()

    private fun art(): Bitmap {
        val bitmap = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(96 * 96)
        for (y in 0 until 96) {
            for (x in 0 until 96) {
                val t = (x + y) / 190f
                pixels[y * 96 + x] = AndroidColor.rgb(
                    (0x1A + 0x40 * t).toInt(),
                    (0x2B + 0x50 * t).toInt(),
                    (0x55 + 0x80 * t).toInt()
                )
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

    private fun showPlayer() {
        val monitor = AudioVisualizerMonitor(RuntimeEnvironment.getApplication())
        // 再生中はシークバーが波打ち続ける（無限アニメーション）ので、時計は手で進める。
        rule.mainClock.autoAdvance = false
        rule.setContent {
            MaterialTheme {
                SharedTransitionLayout(modifier = Modifier.fillMaxSize()) {
                    val root = this
                    AnimatedVisibility(visible = true, modifier = Modifier.fillMaxSize()) {
                        val visibility = this
                        Box(Modifier.fillMaxSize()) {
                            PlayerMode(
                                settings = AppSettings(),
                                battery = BatteryState(
                                    levelPercent = 82,
                                    isCharging = true,
                                    minutesTo100 = 24
                                ),
                                media = media(),
                                timeText = "18:24",
                                lyrics = PlayerLyricsInfo(),
                                timingOffsetMs = 200,
                                positionTickMs = SystemClock.elapsedRealtime(),
                                baseAlpha = 1f,
                                artFilter = null,
                                visualizer = monitor,
                                onClose = {},
                                onPreviousTrack = {},
                                onTogglePlayPause = {},
                                onNextTrack = {},
                                onSeekTo = {},
                                onAttributionClick = {},
                                screenShared = ClockPlayerTransition(root, visibility),
                                notificationSlot = { slotModifier ->
                                    Box(slotModifier)
                                }
                            )
                        }
                    }
                }
            }
        }
        rule.mainClock.advanceTimeBy(600)
    }

    @Test
    fun `触っていないあいだは曇っていない`() {
        showPlayer()
        rule.onNodeWithTag("playerArt").assertIsDisplayed()
        rule.onNodeWithTag("playerArtGlass").assertDoesNotExist()
    }

    @Test
    fun `横に動かすと白く霞み、離すと晴れる`() {
        showPlayer()
        // しきい値（56dp ≒ 147px）の半分ほど、指を置いて動かす（まだ離さない）
        rule.onNodeWithTag("playerArt").performTouchInput {
            down(center)
            moveBy(Offset(-90f, 0f))
        }
        rule.mainClock.advanceTimeBy(64)
        rule.onNodeWithTag("playerArtGlass").assertExists()

        // 指を離して中央へ戻れば、スッと晴れる
        rule.onNodeWithTag("playerArt").performTouchInput { up() }
        rule.mainClock.advanceTimeBy(1_500)
        rule.onNodeWithTag("playerArtGlass").assertDoesNotExist()
        rule.onNodeWithTag("playerArt").assertIsDisplayed()
    }
}
