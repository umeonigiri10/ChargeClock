package com.umeonigiri.chargescreensaver.ui

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.DpRect
import com.umeonigiri.chargescreensaver.audio.AudioVisualizerMonitor
import com.umeonigiri.chargescreensaver.data.AppSettings
import com.umeonigiri.chargescreensaver.data.BatteryState
import com.umeonigiri.chargescreensaver.lyrics.LrcParser
import com.umeonigiri.chargescreensaver.lyrics.LyricLine
import com.umeonigiri.chargescreensaver.lyrics.LyricRole
import com.umeonigiri.chargescreensaver.lyrics.LyricsProvider
import com.umeonigiri.chargescreensaver.service.MediaInfoState
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * v1.9.12: 背景ボーカル（コーラス）の表示位置を、実際に描いて確かめる。
 *
 * 依頼書 §2「メイン歌詞の下に、背景ボーカルの歌詞を小さめの文字で表示」。
 * §3.8「TTMLのx-bgが背景ボーカルとして保持される」「roleなしの通常歌詞が従来どおり表示される」。
 *
 *  - メインの歌詞の文字に、背景ボーカルの文字が混ざらない
 *  - 通常画面では、背景ボーカルがメインの歌詞の**下**に小さく出る
 *  - プレーヤーモードの歌詞タブでも、現在行の下に出る
 *
 * カラオケ表示（単語ごとのタイミング）の行は Canvas に描くため文字の要素を持たない。
 * ここでは文字の要素で位置を確かめられるよう、単語のタイミングを持たない行で確かめる
 * （x-bg を読み取る処理そのものは `TtmlParserTest` で確かめている）。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BackgroundLyricRenderTest {

    @get:Rule
    val rule = createComposeRule()

    /** LRC の2行に、1行目だけ背景ボーカルを付けたもの。 */
    private fun lines(): List<LyricLine> {
        val base = LrcParser.parse("[00:10.00]メインの歌詞\n[00:20.00]次の歌詞")
        return listOf(
            base[0].copy(
                endMs = 20_000L,
                background = listOf(
                    LyricLine(
                        timeMs = 13_000L,
                        text = "ハモリの続き",
                        endMs = 15_000L,
                        role = LyricRole.BACKGROUND
                    )
                )
            ),
            base[1]
        )
    }

    private fun mediaAt(positionMs: Long) = MediaInfoState(
        hasPermission = true,
        isActive = true,
        title = "曲名",
        artist = "歌手",
        albumArt = null,
        // 一時停止中にしておくと、再生位置が勝手に進まず同じ絵で比べられる。
        isPlaying = false,
        positionMs = positionMs,
        durationMs = 240_000L,
        playbackSpeed = 1f,
        lastPositionUpdateElapsedMs = SystemClock.elapsedRealtime()
    )

    /**
     * 文字そのものの位置。行はタップできる（`MergeDescendants`）ので、まとめられた
     * 親ではなく**文字の要素**の位置を見る（親は行全体の高さを返してしまう）。
     */
    private fun boundsOf(text: String): DpRect =
        rule.onNodeWithText(text, useUnmergedTree = true).getUnclippedBoundsInRoot()

    @Test
    fun `背景ボーカルはメインの歌詞の下に小さく出る（通常画面）`() {
        rule.setContent {
            MaterialTheme {
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    LyricsPanel(
                        lines = lines(),
                        media = mediaAt(13_500L),
                        expanded = false,
                        onToggle = {},
                        primaryColor = Color.White,
                        dimColor = Color.Gray
                    )
                }
            }
        }
        rule.waitForIdle()

        // メインの歌詞には背景ボーカルの文字が混ざらない（v1.9.11 までは1行に連結していた）。
        rule.onNodeWithText("メインの歌詞", useUnmergedTree = true).assertIsDisplayed()
        rule.onNodeWithText("メインの歌詞ハモリの続き").assertDoesNotExist()
        // 背景ボーカルは独立した行として、メインの歌詞の下に出る。
        rule.onNodeWithText("ハモリの続き", useUnmergedTree = true).assertIsDisplayed()
        val main = boundsOf("メインの歌詞")
        val background = boundsOf("ハモリの続き")
        assertTrue(
            "背景ボーカルはメインの歌詞の下: メイン ${main.bottom.value} / 背景 ${background.top.value}",
            background.top.value >= main.bottom.value - 1f
        )
        assertTrue(
            "背景ボーカルはメインの歌詞より小さい: メイン ${main.bottom.value - main.top.value} / 背景 ${background.bottom.value - background.top.value}",
            (background.bottom.value - background.top.value) < (main.bottom.value - main.top.value)
        )
    }

    @Test
    fun `背景ボーカルはプレーヤーの歌詞タブでも現在行の下に出る`() {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            MaterialTheme {
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    PlayerMode(
                        settings = AppSettings(),
                        battery = BatteryState(levelPercent = 82, isCharging = true, minutesTo100 = 24),
                        media = mediaAt(13_500L),
                        timeText = "19:41",
                        lyrics = PlayerLyricsInfo(
                            lines = lines(),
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
                        initialTab = PlayerTab.LYRICS,
                        notificationSlot = { }
                    )
                }
            }
        }
        repeat(8) { rule.mainClock.advanceTimeByFrame() }

        rule.onNodeWithText("メインの歌詞", useUnmergedTree = true).assertIsDisplayed()
        rule.onNodeWithText("ハモリの続き", useUnmergedTree = true).assertIsDisplayed()
        val main = boundsOf("メインの歌詞")
        val background = boundsOf("ハモリの続き")
        assertTrue(
            "背景ボーカルはメインの歌詞の下: メイン ${main.bottom.value} / 背景 ${background.top.value}",
            background.top.value >= main.bottom.value - 1f
        )
    }
}
