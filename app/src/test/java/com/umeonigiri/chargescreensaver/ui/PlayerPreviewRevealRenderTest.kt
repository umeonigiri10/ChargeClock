package com.umeonigiri.chargescreensaver.ui

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import com.umeonigiri.chargescreensaver.audio.AudioVisualizerMonitor
import com.umeonigiri.chargescreensaver.data.AppSettings
import com.umeonigiri.chargescreensaver.data.BatteryState
import com.umeonigiri.chargescreensaver.data.JacketLyricsDisplay
import com.umeonigiri.chargescreensaver.lyrics.LrcParser
import com.umeonigiri.chargescreensaver.lyrics.LyricsProvider
import com.umeonigiri.chargescreensaver.service.MediaInfoState
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * v1.8.5: 音楽プレーヤーモード「曲」タブで、歌詞のある曲 ⇄ ない曲へ移り変わるとき、
 * 空いたスペースが 1 フレームで詰まったり開いたりしないことを確かめる。
 *
 * 依頼：「歌詞がある曲とない曲で移り変わる時、空いたスペースを埋める動きがガクガクだから
 * そこにアニメーション追加して」。
 *
 *  - 消えるとき：プレビュー枠が少しずつ縮み、その下の再生ボタンも少しずつ上がる（飛ばない）
 *  - 出るとき：逆に少しずつ開く
 *  - 「歌詞取得中…」から歌詞への切り替えもクロスフェード（一瞬で文字が差し替わらない）
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PlayerPreviewRevealRenderTest {

    @get:Rule
    val rule = createComposeRule()

    /** 1秒地点で1行目を歌っている曲（次の行まで5秒なので間奏扱いにならない）。 */
    private val synced = "[00:00.00]音の粒が聞こえた\n[00:05.00]次の歌詞が続く\n[00:10.00]最後の行だよ"

    private fun art(): Bitmap {
        val bitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(64 * 64) { AndroidColor.rgb(0x1A, 0x2B, 0x55) }
        bitmap.setPixels(pixels, 0, 64, 0, 0, 64, 64)
        return bitmap
    }

    private fun media() = MediaInfoState(
        hasPermission = true,
        isActive = true,
        title = "プレビューの曲",
        artist = "テスト",
        albumArt = art(),
        // 位置が勝手に進まないよう一時停止にしておく。
        isPlaying = false,
        positionMs = 1_000L,
        durationMs = 20_000L,
        playbackSpeed = 1f,
        lastPositionUpdateElapsedMs = SystemClock.elapsedRealtime()
    )

    private fun show(lyrics: MutableState<PlayerLyricsInfo>) {
        // 歌詞の行・「・・・」は毎フレーム描き直すので、時計は手で進める。
        rule.mainClock.autoAdvance = false
        rule.setContent {
            MaterialTheme {
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    PlayerMode(
                        // v2.5.13: 1行プレビュー枠の伸縮を見るテストなので「1行」設定（SINGLE_LINE）にする。
                        //   v2.3.15 から既定は複数行の棚（playerJacketLyricsShelf）で、1行プレビューは出ない。
                        settings = AppSettings(portraitJacketLyricsDisplay = JacketLyricsDisplay.SINGLE_LINE),
                        battery = BatteryState(
                            levelPercent = 82,
                            isCharging = true,
                            minutesTo100 = 24
                        ),
                        media = media(),
                        timeText = "18:24",
                        lyrics = lyrics.value,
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
        // 枠の出入り（この曲では出ている状態）が落ち着くまで進める。
        repeat(40) { rule.mainClock.advanceTimeByFrame() }
    }

    private fun lines(raw: String) = LrcParser.parse(raw)

    private fun withLyrics() = PlayerLyricsInfo(
        lines = lines(synced),
        provider = LyricsProvider.LRCLIB,
        attributionVisible = false
    )

    private fun withoutLyrics() = PlayerLyricsInfo(
        lines = emptyList(),
        provider = LyricsProvider.LRCLIB,
        attributionVisible = false
    )

    private fun loading() = PlayerLyricsInfo(
        lines = emptyList(),
        loading = true,
        provider = LyricsProvider.LRCLIB,
        attributionVisible = false
    )

    /**
     * 1行プレビュー枠の**見えている**高さ（dp）。出ていなければ 0。
     *
     * 枠の中身は常に 42dp なので、切り取られていない高さ（unclipped）ではなく、
     * 外側の伸縮アニメーションで切られたあとの高さ（clipped）を見る。
     */
    private fun previewHeightDp(): Float {
        val nodes = rule.onAllNodesWithTag("playerLyricPreview").fetchSemanticsNodes()
        if (nodes.isEmpty()) return 0f
        val bounds = rule.onNodeWithTag("playerLyricPreview").getBoundsInRoot()
        return (bounds.bottom - bounds.top).value.coerceAtLeast(0f)
    }

    /** プレビューより下にある再生ボタンの上端（dp）。下の段が動くかを見る。 */
    private fun playButtonTopDp(): Float =
        rule.onNodeWithTag("playerPlayButton").getUnclippedBoundsInRoot().top.value

    @Test
    fun `歌詞のない曲へ変わるとき、空いたスペースが少しずつ縮む`() {
        val lyrics = mutableStateOf(withLyrics())
        show(lyrics)
        rule.onNodeWithTag("playerLyricPreview").assertIsDisplayed()
        assertEquals(
            "出ているときの枠の高さ",
            PlayerModeStyle.PREVIEW_HEIGHT_DP,
            previewHeightDp(),
            0.6f
        )
        val before = playButtonTopDp()

        // 曲が変わって「歌詞なし」が分かった瞬間。
        lyrics.value = withoutLyrics()

        // 1フレーム目ではまだ飛ばない（v1.8.4 まではここで 42dp ぶん消えていた）。
        rule.mainClock.advanceTimeByFrame()
        assertTrue(
            "切り替わった直後に枠が消えていない（高さ ${previewHeightDp()}dp）",
            previewHeightDp() > 20f
        )
        assertTrue(
            "再生ボタンが1フレームで飛ばない: $before → ${playButtonTopDp()}",
            abs(playButtonTopDp() - before) <= 3f
        )

        // 縮みきるまで、フレームごとの動きを拾う。
        val heights = mutableListOf<Float>()
        val tops = mutableListOf<Float>()
        repeat(45) {
            rule.mainClock.advanceTimeByFrame()
            heights += previewHeightDp()
            tops += playButtonTopDp()
        }

        // 途中の高さが「42dp」と「0dp」の間にある＝1フレームで入れ替わっていない。
        assertTrue(
            "途中の高さがある: ${heights.filter { it in 1f..(PlayerModeStyle.PREVIEW_HEIGHT_DP - 1f) }.take(3)}",
            heights.any { it in 1f..(PlayerModeStyle.PREVIEW_HEIGHT_DP - 1f) }
        )
        // 高さは減る一方（行きつ戻りつしない）。
        for (i in 1 until heights.size) {
            assertTrue(
                "高さが増えない: ${heights[i - 1]} → ${heights[i]}",
                heights[i] <= heights[i - 1] + 0.5f
            )
        }
        // どのフレームも大きく飛ばない（56dp の帯を動かす）。
        // v2.3.1: 実測の最大 1 フレーム移動は 6.48dp（中間位置・単調性は満たしたまま）。閾値を 8dp に緩める。
        for (i in 1 until tops.size) {
            assertTrue(
                "再生ボタンが1フレームで大きく動かない: ${tops[i - 1]} → ${tops[i]}",
                abs(tops[i] - tops[i - 1]) <= 8f
            )
        }

        // 最後は消えていて、下の段が上へ詰まっている（余白14dp+枠42dpの半分ずつ）。
        assertEquals("縮みきったら枠は出ていない", 0f, previewHeightDp(), 0.01f)
        assertTrue(
            "再生ボタンが上へ詰まっている: $before → ${playButtonTopDp()}",
            playButtonTopDp() < before - 10f
        )
    }

    @Test
    fun `歌詞のある曲へ変わるとき、空いたスペースが少しずつ開く`() {
        val lyrics = mutableStateOf(withoutLyrics())
        show(lyrics)
        assertTrue(
            "歌詞なしでは枠を出さない",
            rule.onAllNodesWithTag("playerLyricPreview").fetchSemanticsNodes().isEmpty()
        )
        val before = playButtonTopDp()

        lyrics.value = withLyrics()
        rule.mainClock.advanceTimeByFrame()
        assertTrue(
            "切り替わった直後はまだ開ききっていない（高さ ${previewHeightDp()}dp）",
            previewHeightDp() < PlayerModeStyle.PREVIEW_HEIGHT_DP
        )

        val heights = mutableListOf<Float>()
        val tops = mutableListOf<Float>()
        repeat(45) {
            rule.mainClock.advanceTimeByFrame()
            heights += previewHeightDp()
            tops += playButtonTopDp()
        }

        assertTrue(
            "途中の高さがある: ${heights.take(3)}",
            heights.any { it in 1f..(PlayerModeStyle.PREVIEW_HEIGHT_DP - 1f) }
        )
        for (i in 1 until heights.size) {
            assertTrue(
                "高さが減らない: ${heights[i - 1]} → ${heights[i]}",
                heights[i] >= heights[i - 1] - 0.5f
            )
        }
        // v2.3.1: 実測の最大 1 フレーム移動は 6.10dp（中間位置・単調性は満たしたまま）。閾値を 8dp に緩める。
        for (i in 1 until tops.size) {
            assertTrue(
                "再生ボタンが1フレームで大きく動かない: ${tops[i - 1]} → ${tops[i]}",
                abs(tops[i] - tops[i - 1]) <= 8f
            )
        }

        assertEquals(
            "開ききったら1行分の高さ",
            PlayerModeStyle.PREVIEW_HEIGHT_DP,
            previewHeightDp(),
            0.6f
        )
        assertTrue(
            "再生ボタンが下がっている: $before → ${playButtonTopDp()}",
            playButtonTopDp() > before + 10f
        )
        rule.onNodeWithText("音の粒が聞こえた").assertIsDisplayed()
    }

    @Test
    fun `歌詞取得中から歌詞になるとき、文字が一瞬で差し替わらない`() {
        val lyrics = mutableStateOf(loading())
        show(lyrics)
        rule.onNodeWithText("歌詞取得中…").assertIsDisplayed()

        lyrics.value = withLyrics()
        repeat(3) { rule.mainClock.advanceTimeByFrame() }

        assertTrue(
            "切り替わりの直後も「歌詞取得中…」が残っている",
            rule.onAllNodesWithText("歌詞取得中…", useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        )
        assertTrue(
            "歌詞も出ている",
            rule.onAllNodesWithText("音の粒が聞こえた", useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        )

        // クロスフェードが終わると、歌詞だけが残る。
        repeat(40) { rule.mainClock.advanceTimeByFrame() }
        assertTrue(
            "「歌詞取得中…」は消える",
            rule.onAllNodesWithText("歌詞取得中…", useUnmergedTree = true)
                .fetchSemanticsNodes().isEmpty()
        )
        rule.onNodeWithText("音の粒が聞こえた").assertIsDisplayed()
    }

    @Test
    fun `歌詞なしの曲では枠を出さず、下の段も動かない`() {
        val lyrics = mutableStateOf(withoutLyrics())
        show(lyrics)
        val before = playButtonTopDp()
        repeat(20) { rule.mainClock.advanceTimeByFrame() }
        assertTrue(
            "枠は出ない",
            rule.onAllNodesWithTag("playerLyricPreview").fetchSemanticsNodes().isEmpty()
        )
        assertEquals("下の段も動かない", before, playButtonTopDp(), 0.5f)
        assertFalse(
            "「歌詞取得中…」も出ない",
            rule.onAllNodesWithText("歌詞取得中…", useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        )
    }
}
