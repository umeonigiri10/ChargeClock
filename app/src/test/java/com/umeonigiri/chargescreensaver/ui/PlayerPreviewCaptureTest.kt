package com.umeonigiri.chargescreensaver.ui

import android.graphics.Bitmap
import android.os.SystemClock
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onRoot
import com.umeonigiri.chargescreensaver.audio.AudioVisualizerMonitor
import com.umeonigiri.chargescreensaver.data.AppSettings
import com.umeonigiri.chargescreensaver.data.BatteryState
import com.umeonigiri.chargescreensaver.lyrics.LrcParser
import com.umeonigiri.chargescreensaver.lyrics.LyricLine
import com.umeonigiri.chargescreensaver.lyrics.LyricsProvider
import com.umeonigiri.chargescreensaver.notifications.NotificationCard
import com.umeonigiri.chargescreensaver.notifications.NotificationIconColorMode
import com.umeonigiri.chargescreensaver.service.MediaInfoState
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * v1.7.2: プレーヤーモードの見た目を PNG に書き出して、実機に出る前に確かめるためのテスト。
 *
 * v1.7.3: 上の余白を広げたレイアウトと、通知スロットに重ねた歌詞タイミング調整も撮る。
 * v1.7.4: 歌詞を下げた位置と、前奏の「・・・」／間奏の「・・・」の見え方。
 * v1.7.5: 2行に折り返すカラオケ歌詞（枠に収まり、2行目も白く塗られる）と、
 *   スクリーンセーバーと同じ縦棒のシークバー・歌詞のすぐ下まで詰めた並び。
 *
 * 画像は `java.io.tmpdir/chargeclock-captures/v177-*.png` に保存する（アサーションはしない）。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PlayerPreviewCaptureTest {

    @get:Rule
    val rule = createComposeRule()

    private val lrc = """
        [00:00.00]テスト用に作った歌詞の行で
        [00:12.00]
        [00:20.00]テストの行が流れ続けてる
        [00:26.00]サンプルの歌詞が流れてく
        [00:32.00]仮の歌詞を並べた行です
        [00:38.00]テスト用の文章をつないでく
        [00:46.00]この行で 仮の歌詞を
        [00:50.00]つなぎあわせて
        [00:54.00]テスト画面が色を取り戻す
        [00:58.00]画面の向こうへ
        [01:04.00]長い行を越えて
        [01:10.00]またテストができるなら
    """.trimIndent()

    private fun media(positionMs: Long, isPlaying: Boolean = false): MediaInfoState {
        val bitmap = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(96 * 96)
        for (y in 0 until 96) {
            for (x in 0 until 96) {
                val t = (x + y) / 190f
                pixels[y * 96 + x] = android.graphics.Color.rgb(
                    (0x2A + 0x60 * t).toInt(),
                    (0x2B + 0x30 * t).toInt(),
                    (0x55 + 0x80 * t).toInt()
                )
            }
        }
        bitmap.setPixels(pixels, 0, 96, 0, 0, 96, 96)
        return MediaInfoState(
            hasPermission = true,
            isActive = true,
            title = "SampleSong",
            artist = "Sample Artist",
            albumArt = bitmap,
            isPlaying = isPlaying,
            positionMs = positionMs,
            durationMs = 208_840L,
            playbackSpeed = 1f,
            lastPositionUpdateElapsedMs = SystemClock.elapsedRealtime()
        )
    }

    private fun capture(
        name: String,
        positionMs: Long,
        tab: PlayerTab,
        cards: Int = 1,
        timingPanel: Boolean = false,
        lrcText: String = lrc,
        lines: List<LyricLine>? = null,
        materialYou: Boolean = false,
        /** 先にこの位置で描いてから [positionMs] へ進める（間奏→歌詞などの「移行の途中」を撮るため）。 */
        fromMs: Long? = null
    ) {
        val position = mutableStateOf(fromMs ?: positionMs)
        rule.mainClock.autoAdvance = false
        rule.setContent {
            // 実機と同じテーマ（既定は Material You、モノクロにも切り替えられる）で描く
            ChargeClockTheme(useMaterialYou = materialYou) {
                Box(Modifier.fillMaxSize()) {
                    PlayerMode(
                        settings = AppSettings(useMaterialYou = materialYou),
                        battery = BatteryState(levelPercent = 82, isCharging = true, minutesTo100 = 24),
                        media = media(position.value),
                        timeText = "22:41",
                        lyrics = PlayerLyricsInfo(
                            lines = lines ?: LrcParser.parse(lrcText),
                            provider = LyricsProvider.LRC_RED,
                            attributionVisible = true,
                            attributionLabel = "Lyrics by lrc.red"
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
                        onTimingChange = if (timingPanel) { _ -> } else null,
                        timingSaved = timingPanel,
                        initialTab = tab,
                        notificationSlot = { slotModifier ->
                            PlayerNotificationArea(
                                cards = if (cards > 0) {
                                    listOf(
                                        NotificationCard(
                                            id = 1,
                                            packageName = "jp.naver.line.android",
                                            appName = "LINE",
                                            sender = "ポルンガ",
                                            body = "明日の理科部って何時からやったっけ？",
                                            showBody = true,
                                            postedAtMs = 1_765_000_000_000L
                                        )
                                    )
                                } else {
                                    emptyList()
                                },
                                heldCount = 0,
                                containerColor = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.10f),
                                badgeColor = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.14f),
                                onBadgeColor = androidx.compose.ui.graphics.Color.White,
                                titleColor = androidx.compose.ui.graphics.Color.White,
                                bodyColor = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.72f),
                                dividerColor = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.25f),
                                iconColorMode = NotificationIconColorMode.ORIGINAL,
                                onDismiss = {},
                                onOpen = {},
                                onHold = {},
                                modifier = slotModifier
                            )
                        }
                    )
                }
            }
        }
        repeat(6) { rule.mainClock.advanceTimeByFrame() }
        if (fromMs != null) {
            // 前の状態（＝間奏の「・・・」）を一度描いてから、次の歌詞へ進める。
            position.value = positionMs
            repeat(8) { rule.mainClock.advanceTimeByFrame() }
        }
        if (timingPanel) {
            // 操作バーのタイミング調整ボタンを押して、通知スロットに重ねたシートを出す。
            rule.onNodeWithContentDescription("この曲の歌詞タイミング").performClick()
            rule.mainClock.advanceTimeBy(800)
            repeat(2) { rule.mainClock.advanceTimeByFrame() }
        }
        val bitmap = rule.onRoot().captureToImage().asAndroidBitmap()
        val file = File(System.getProperty("java.io.tmpdir"), "chargeclock-captures/$name.png")
        file.parentFile?.mkdirs()
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** 前奏（イントロの「・・・」）がある曲（v1.7.4）。 */
    private val introLrc = """
        [00:08.00]テスト用に作った歌詞の行で
        [00:14.00]テストの行が流れ続けてる
        [00:20.00]サンプルの歌詞が流れてく
        [00:26.00]仮の歌詞を並べた行です
        [00:32.00]テスト用の文章をつないでく
    """.trimIndent()

    @Test
    fun songTab() = capture("v177-song", 33_000L, PlayerTab.SONG)

    @Test
    fun lyricsTab() = capture("v177-lyrics", 33_000L, PlayerTab.LYRICS)

    @Test
    fun lyricsIntro() = capture("v177-lyrics-intro", 2_000L, PlayerTab.LYRICS)

    @Test
    fun lyricsInterlude() = capture("v177-lyrics-interlude", 14_000L, PlayerTab.LYRICS)

    @Test
    fun lyricsNoNotification() = capture("v177-lyrics-no-notification", 33_000L, PlayerTab.LYRICS, cards = 0)

    @Test
    fun songNoNotification() = capture("v177-song-no-notification", 33_000L, PlayerTab.SONG, cards = 0)

    @Test
    fun lyricsTimingPanel() = capture("v177-lyrics-timing", 33_000L, PlayerTab.LYRICS, timingPanel = true)

    @Test
    fun lyricsIntroDots() = capture("v177-lyrics-intro-dots", 3_000L, PlayerTab.LYRICS, lrcText = introLrc)

    @Test
    fun songTimingPanel() = capture("v177-song-timing", 33_000L, PlayerTab.SONG, timingPanel = true)

    /** 2行に折り返す長いカラオケ歌詞（枠に収まり、2行目も白く塗られていることを見る）。 */
    private val twoLineTtml = """
<tt xmlns="http://www.w3.org/ns/ttml"><body dur="3:28.840"><div begin="0:00.000" end="3:28.840">
<p begin="0:10.000" end="0:17.000"><span begin="0:10.000" end="0:11.750">テスト用に作った歌詞の行で</span><span begin="0:11.750" end="0:13.500">テストの行が流れ続けてる</span><span begin="0:13.500" end="0:17.000">おわらないテスト</span></p>
<p begin="0:17.000" end="0:24.000"><span begin="0:17.000" end="0:24.000">長い行を越えてまたテストができるなら</span></p>
</div></body></tt>
""".trimIndent()

    /** 2行目のまだ歌っていない状態（実機で「薄いまま」になっていた形）。 */
    @Test
    fun lyricsTwoLinesEarly() = capture(
        "v177-lyrics-2lines-early",
        11_750L,
        PlayerTab.LYRICS,
        lines = com.umeonigiri.chargescreensaver.lyrics.TtmlParser.parse(twoLineTtml)
    )

    @Test
    fun lyricsTwoLines() = capture(
        "v177-lyrics-2lines",
        15_600L,
        PlayerTab.LYRICS,
        lines = com.umeonigiri.chargescreensaver.lyrics.TtmlParser.parse(twoLineTtml)
    )

    @Test
    fun lyricsTwoLinesMaterialYou() = capture(
        "v177-lyrics-2lines-material-you",
        15_600L,
        PlayerTab.LYRICS,
        lines = com.umeonigiri.chargescreensaver.lyrics.TtmlParser.parse(twoLineTtml),
        materialYou = true
    )

    @Test
    fun songMaterialYou() = capture("v177-song-material-you", 33_000L, PlayerTab.SONG, materialYou = true)

    /**
     * v1.7.7: 歌詞が歌詞エリアの下端まで並び、下端が薄くなって消えることを絵で確かめる。
     * 依頼：「なんか歌詞の下の方が切れてる」「下の方は…薄くなって消えていくようにして」。
     */
    private val manyLrc = (0 until 20).joinToString("\n") { index ->
        "[00:%02d.00]%d番目の歌詞がここに並んでいくよ".format(index, index + 1)
    }

    @Test
    fun lyricsBottomFade() = capture("v177-lyrics-bottom-fade", 2_000L, PlayerTab.LYRICS, lrcText = manyLrc)

    @Test
    fun lyricsBottomFadeNoNotification() = capture(
        "v177-lyrics-bottom-fade-no-notification",
        2_000L,
        PlayerTab.LYRICS,
        cards = 0,
        lrcText = manyLrc
    )

    /** 歌詞の行のあとの間奏（「・・・」）に入ったところ（38秒の行 → 46秒の行まで8秒空く）。 */
    @Test
    fun interludeBeforeMove() = capture("v177-interlude-before", 44_000L, PlayerTab.LYRICS)

    /** その間奏が終わって次の歌詞に移った直後（前の行は「・・・」を消して文字を生やさない）。 */
    @Test
    fun interludeAfterMove() = capture(
        "v177-interlude-after",
        46_200L,
        PlayerTab.LYRICS,
        fromMs = 44_000L
    )
}
