package com.umeonigiri.chargescreensaver.ui

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.os.SystemClock
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import com.umeonigiri.chargescreensaver.audio.AudioVisualizerMonitor
import com.umeonigiri.chargescreensaver.data.AppSettings
import com.umeonigiri.chargescreensaver.data.BatteryState
import com.umeonigiri.chargescreensaver.data.JacketLyricsDisplay
import com.umeonigiri.chargescreensaver.lyrics.LyricsProvider
import com.umeonigiri.chargescreensaver.lyrics.TtmlParser
import com.umeonigiri.chargescreensaver.service.MediaInfoState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * v1.8.1: 音楽プレーヤーモード「曲」タブ（ジャケット拡大画面）の1行歌詞が、
 * 行の切り替わりで滑らかに（フェード＋縦スライドで）入れ替わることを確かめる。
 *
 * 依頼：「音楽プレーヤーモード中のジャケット拡大画面でも1行の歌詞は滑らかなアニメーションで動くようにして」。
 *
 *  - 行が変わった直後は、前の行と次の行が重なって入れ替わっている（＝パッと消えていない）
 *  - アニメーションが終わると、新しい行だけが残る
 *  - 歌詞 ⇄「・・・」（間奏）の入れ替えも壊れていない
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-420dpi")
class PlayerLyricPreviewRenderTest {

    @get:Rule
    val rule = createComposeRule()

    /** 1秒・3秒・5秒に始まる3行（行の切り替わりを作りやすい短い歌詞）。 */
    private val ttml = """
<tt xmlns="http://www.w3.org/ns/ttml">
<body dur="0:10.000"><div begin="0:00.000" end="0:10.000">
<p begin="0:01.000" end="0:03.000"><span begin="0:01.000" end="0:03.000">最初の行だよ</span></p>
<p begin="0:03.000" end="0:05.000"><span begin="0:03.000" end="0:05.000">次の行になるよ</span></p>
<p begin="0:05.000" end="0:08.000"><span begin="0:05.000" end="0:08.000">また次の行だよ</span></p>
</div></body></tt>
""".trimIndent()

    private fun art(): Bitmap {
        val bitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(64 * 64) { AndroidColor.rgb(0x1A, 0x2B, 0x55) }
        bitmap.setPixels(pixels, 0, 64, 0, 0, 64, 64)
        return bitmap
    }

    private fun media(positionMs: Long) = MediaInfoState(
        hasPermission = true,
        isActive = true,
        title = "プレビューの曲",
        artist = "テスト",
        albumArt = art(),
        // 位置を固定したいので再生中にはしない（currentPositionMs = positionMs）
        isPlaying = false,
        positionMs = positionMs,
        durationMs = 10_000L,
        playbackSpeed = 1f,
        lastPositionUpdateElapsedMs = SystemClock.elapsedRealtime()
    )

    @Test
    fun `行が変わると前の行と次の行が重なって入れ替わる`() {
        var position by mutableLongStateOf(1_500L)
        rule.mainClock.autoAdvance = false
        rule.setContent {
            MaterialTheme {
                Box(Modifier.fillMaxSize()) {
                    PlayerMode(
                        // v2.5.13: 1行歌詞プレビューは v2.3.15 から「1行」設定（SINGLE_LINE）のときに出る。
                        settings = AppSettings(portraitJacketLyricsDisplay = JacketLyricsDisplay.SINGLE_LINE),
                        battery = BatteryState(levelPercent = 82, isCharging = true, minutesTo100 = 24),
                        media = media(position),
                        timeText = "18:24",
                        lyrics = PlayerLyricsInfo(
                            lines = TtmlParser.parse(ttml),
                            provider = LyricsProvider.LRC_RED,
                            attributionVisible = false
                        ),
                        timingOffsetMs = 0,
                        positionTickMs = SystemClock.elapsedRealtime(),
                        baseAlpha = 1f,
                        artFilter = null,
                        visualizer = AudioVisualizerMonitor(RuntimeEnvironment.getApplication()),
                        onClose = {},
                        onPreviousTrack = {},
                        onTogglePlayPause = {},
                        onNextTrack = {},
                        onSeekTo = {},
                        onAttributionClick = {},
                        notificationSlot = {}
                    )
                }
            }
        }
        rule.mainClock.advanceTimeBy(600)
        rule.onNodeWithTag("playerLyricPreview").assertIsDisplayed()
        rule.onNodeWithText("最初の行だよ").assertIsDisplayed()

        // 次の行へ（3.5秒）。アニメーションの途中では2行が重なっている。
        position = 3_500L
        rule.mainClock.advanceTimeBy(80)
        rule.onNodeWithText("次の行になるよ").assertExists()
        rule.onNodeWithText("最初の行だよ").assertExists()

        // 終わると新しい行だけが残る（古い行は消える）。
        rule.mainClock.advanceTimeBy(800)
        rule.onNodeWithText("次の行になるよ").assertIsDisplayed()
        rule.onNodeWithText("最初の行だよ").assertDoesNotExist()
    }

    @Test
    fun `前に戻してシークしたときも入れ替わる`() {
        var position by mutableLongStateOf(5_500L)
        rule.mainClock.autoAdvance = false
        rule.setContent {
            MaterialTheme {
                Box(Modifier.fillMaxSize()) {
                    PlayerMode(
                        // v2.5.13: 1行歌詞プレビューは「1行」設定（SINGLE_LINE）のときに出る。
                        settings = AppSettings(portraitJacketLyricsDisplay = JacketLyricsDisplay.SINGLE_LINE),
                        battery = BatteryState(levelPercent = 82, isCharging = true, minutesTo100 = 24),
                        media = media(position),
                        timeText = "18:24",
                        lyrics = PlayerLyricsInfo(
                            lines = TtmlParser.parse(ttml),
                            provider = LyricsProvider.LRC_RED,
                            attributionVisible = false
                        ),
                        timingOffsetMs = 0,
                        positionTickMs = SystemClock.elapsedRealtime(),
                        baseAlpha = 1f,
                        artFilter = null,
                        visualizer = AudioVisualizerMonitor(RuntimeEnvironment.getApplication()),
                        onClose = {},
                        onPreviousTrack = {},
                        onTogglePlayPause = {},
                        onNextTrack = {},
                        onSeekTo = {},
                        onAttributionClick = {},
                        notificationSlot = {}
                    )
                }
            }
        }
        rule.mainClock.advanceTimeBy(600)
        rule.onNodeWithText("また次の行だよ").assertIsDisplayed()

        // 1行目へ戻す
        position = 1_500L
        rule.mainClock.advanceTimeBy(80)
        rule.onNodeWithText("最初の行だよ").assertExists()
        rule.mainClock.advanceTimeBy(800)
        rule.onNodeWithText("最初の行だよ").assertIsDisplayed()
        rule.onNodeWithText("また次の行だよ").assertDoesNotExist()
    }
}
