package com.umeonigiri.chargescreensaver.ui

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.os.SystemClock
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import com.umeonigiri.chargescreensaver.audio.AudioVisualizerMonitor
import com.umeonigiri.chargescreensaver.data.AppSettings
import com.umeonigiri.chargescreensaver.data.BatteryState
import com.umeonigiri.chargescreensaver.data.JacketLyricsDisplay
import com.umeonigiri.chargescreensaver.lyrics.LyricLine
import com.umeonigiri.chargescreensaver.lyrics.LyricsProvider
import com.umeonigiri.chargescreensaver.notifications.NotificationCard
import com.umeonigiri.chargescreensaver.notifications.NotificationIconColorMode
import com.umeonigiri.chargescreensaver.service.MediaInfoState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * v1.9.0: 横向きの音楽プレーヤーモード（2列レイアウト）。
 *
 *  - 曲タブ：左に大きなジャケット（スワイプで曲送り）、右にタブ切替・曲名・1行歌詞・操作
 *  - 歌詞タブ：左にミニジャケットと曲名・操作、右に歌詞の一覧
 *  - 左右のペインが並び、画面からはみ出さない
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w891dp-h411dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PlayerLandscapeRenderTest {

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

    private fun media(isPlaying: Boolean = true) = MediaInfoState(
        hasPermission = true,
        isActive = true,
        title = "SampleSong",
        artist = "Sample Artist",
        albumArt = art(),
        isPlaying = isPlaying,
        positionMs = 158_200L,
        durationMs = 208_840L,
        playbackSpeed = 1f,
        lastPositionUpdateElapsedMs = SystemClock.elapsedRealtime()
    )

    private val lines = listOf(
        LyricLine(150_000L, "テスト画面が色を取り戻す"),
        LyricLine(170_000L, "画面の向こうへ"),
        LyricLine(190_000L, "サンプルの歌詞が流れてく")
    )

    private fun card(id: Long, sender: String, body: String) = NotificationCard(
        id = id,
        packageName = "jp.naver.line.android",
        appName = "LINE",
        sender = sender,
        body = body,
        showBody = true,
        postedAtMs = 1_765_000_000_000L
    )

    private var nextCount = 0
    private var previousCount = 0

    private fun showLandscape(
        initialTab: PlayerTab = PlayerTab.SONG,
        cards: List<NotificationCard> = listOf(
            card(1, "ポルンガ", "明日の理科部って何時からやったっけ？")
        ),
        /** v2.5.13: 曲タブの歌詞を1行プレビュー（SINGLE_LINE）で出すか（既定は複数行）。 */
        singleLineLyrics: Boolean = false
    ) {
        // v1.9.1: 通知があるとき／無いときで左ペインのジャケットの大きさが変わる。
        nextCount = 0
        previousCount = 0
        val monitor = AudioVisualizerMonitor(RuntimeEnvironment.getApplication())
        // アニメーションが続く画面なので、自動で進めずにフレームを手で進める
        rule.mainClock.autoAdvance = false
        rule.setContent {
            MaterialTheme {
                Box(Modifier.fillMaxSize()) {
                    PlayerMode(
                        settings = AppSettings(
                            allowLandscape = true,
                            landscapeJacketLyricsDisplay = if (singleLineLyrics) {
                                JacketLyricsDisplay.SINGLE_LINE
                            } else {
                                JacketLyricsDisplay.DEFAULT
                            }
                        ),
                        battery = BatteryState(levelPercent = 82, isCharging = true, minutesTo100 = 24),
                        media = media(),
                        timeText = "18:24",
                        lyrics = PlayerLyricsInfo(
                            lines = lines,
                            provider = LyricsProvider.LRC_RED,
                            attributionVisible = true,
                            attributionLabel = "Lyrics by lrc.red"
                        ),
                        timingOffsetMs = 200,
                        positionTickMs = SystemClock.elapsedRealtime(),
                        baseAlpha = 1f,
                        artFilter = null,
                        visualizer = monitor,
                        onClose = {},
                        onBackgroundTap = {},
                        onPreviousTrack = { previousCount++ },
                        onTogglePlayPause = {},
                        onNextTrack = { nextCount++ },
                        onSeekTo = {},
                        onAttributionClick = {},
                        initialTab = initialTab,
                        // v1.9.1: 通知の有無で、左ペインのジャケットをめいっぱいにするかが変わる
                        hasNotifications = cards.isNotEmpty(),
                        notificationSlot = { slotModifier ->
                            PlayerNotificationArea(
                                cards = cards,
                                heldCount = 0,
                                containerColor = Color.White.copy(alpha = 0.10f),
                                badgeColor = Color.White.copy(alpha = 0.14f),
                                onBadgeColor = Color.White,
                                titleColor = Color.White,
                                bodyColor = Color.White.copy(alpha = 0.72f),
                                dividerColor = Color.White.copy(alpha = 0.25f),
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
        // 通知スロットの高さ・右へのずらし・ジャケットの大きさのアニメーションを終わらせる。
        rule.mainClock.advanceTimeBy(1_000)
        repeat(2) { rule.mainClock.advanceTimeByFrame() }
    }

    @Test
    fun `曲タブは左にジャケット、右にタブ切替と曲情報が並ぶ`() {
        showLandscape()

        rule.onNodeWithTag("playerLandscapeLeft").assertIsDisplayed()
        rule.onNodeWithTag("playerLandscapeRight").assertIsDisplayed()
        rule.onNodeWithTag("playerSongTabWide").assertIsDisplayed()

        val left = rule.onNodeWithTag("playerLandscapeLeft").getUnclippedBoundsInRoot()
        val right = rule.onNodeWithTag("playerLandscapeRight").getUnclippedBoundsInRoot()
        assertTrue("左ペインは右ペインより左", left.left.value < right.left.value)
        assertTrue("左ペインの右端 ${left.right} は右ペインの左端 ${right.left} より左", left.right.value <= right.left.value + 1f)

        // ジャケットは左ペインの中にある
        val art = rule.onNodeWithTag("playerArt").getUnclippedBoundsInRoot()
        assertTrue("ジャケットは左ペインの中", art.left.value >= left.left.value - 1f)
        assertTrue("ジャケットは右ペインへはみ出さない", art.right.value <= right.left.value + 1f)

        // 右ペインに曲名・歌手名
        rule.onNodeWithText("SampleSong").assertIsDisplayed()
        rule.onNodeWithText("Sample Artist").assertIsDisplayed()
    }

    @Test
    fun `どちらのペインも画面の下端からはみ出さない`() {
        showLandscape()
        val root = rule.onRoot().getUnclippedBoundsInRoot()
        val left = rule.onNodeWithTag("playerLandscapeLeft").getUnclippedBoundsInRoot()
        val right = rule.onNodeWithTag("playerLandscapeRight").getUnclippedBoundsInRoot()
        assertEquals("左右のペインは上の位置が揃う", left.top.value, right.top.value, 1f)
        assertTrue("左ペインの下端 ${left.bottom} が画面内", left.bottom.value <= root.bottom.value + 1f)
        assertTrue("右ペインの下端 ${right.bottom} が画面内", right.bottom.value <= root.bottom.value + 1f)
    }

    @Test
    fun `横向きでもジャケットのスワイプで曲を送れる`() {
        showLandscape()
        rule.onNodeWithTag("playerArt").performTouchInput { swipeLeft() }
        rule.mainClock.advanceTimeBy(1_200)
        assertEquals("次の曲へ送る", 1, nextCount)
        assertEquals("前の曲へは行かない", 0, previousCount)
    }

    @Test
    fun `歌詞タブは左にミニジャケット、右に歌詞の一覧`() {
        showLandscape(initialTab = PlayerTab.LYRICS)

        val left = rule.onNodeWithTag("playerLandscapeLeft").getUnclippedBoundsInRoot()
        val view = rule.onNodeWithTag("playerLyricsView").getUnclippedBoundsInRoot()

        rule.onNodeWithTag("playerMiniArt").assertIsDisplayed()
        assertTrue("歌詞の一覧は左ペインより右", view.left.value >= left.right.value - 1f)
        assertTrue(
            "歌詞が読める（現在行が並んでいる）",
            rule.onAllNodesWithTag("playerLyricCurrent").fetchSemanticsNodes().isNotEmpty()
        )
    }

    @Test
    fun `横向きでもスワイプと歌詞ボックスで歌詞タブへ切り替えられる`() {
        // v2.1.19: [曲|歌詞] ピルを削除。右ペイン（曲タブ）の左スワイプで歌詞タブへ。
        // v2.3.15: 既定の曲タブの歌詞は複数行（行タップはシーク）になったので、
        //   1行歌詞ボックスのタップで切り替わるのは「1行」設定のとき。
        showLandscape(singleLineLyrics = true)
        rule.onNodeWithTag("playerSongTabWide").performTouchInput { swipeLeft() }
        rule.mainClock.advanceTimeBy(800)
        repeat(2) { rule.mainClock.advanceTimeByFrame() }
        rule.onNodeWithTag("playerLyricsView").assertIsDisplayed()
        rule.onAllNodesWithTag("playerTabs").assertCountEquals(0)
        // 左ペインのミニジャケットをタップすると曲タブへ戻る
        rule.onNodeWithTag("playerMiniArt").performClick()
        rule.mainClock.advanceTimeBy(800)
        repeat(2) { rule.mainClock.advanceTimeByFrame() }
        rule.onNodeWithTag("playerSongTabWide").assertIsDisplayed()
        // 曲タブの1行歌詞ボックスをタップしても歌詞タブへ
        rule.onNodeWithTag("playerLyricPreview").performClick()
        rule.mainClock.advanceTimeBy(800)
        repeat(2) { rule.mainClock.advanceTimeByFrame() }
        rule.onNodeWithTag("playerLyricsView").assertIsDisplayed()
        // 歌詞を右へスワイプすると曲タブへ戻る
        rule.onNodeWithTag("playerLyricsView").performTouchInput { swipeRight() }
        rule.mainClock.advanceTimeBy(800)
        repeat(2) { rule.mainClock.advanceTimeByFrame() }
        rule.onNodeWithTag("playerSongTabWide").assertIsDisplayed()
    }

    @Test
    fun `横向きの歌詞タブで通知がないときは大きなジャケットのタップで曲タブへ戻る`() {
        // v2.1.19: 通知が無い横画面の歌詞タブは大きなジャケット表示。そのタップでも曲タブへ。
        showLandscape(initialTab = PlayerTab.LYRICS, cards = emptyList())
        rule.onNodeWithTag("playerArt").performClick()
        rule.mainClock.advanceTimeBy(800)
        repeat(2) { rule.mainClock.advanceTimeByFrame() }
        rule.onNodeWithTag("playerSongTabWide").assertIsDisplayed()
    }

    @Test
    fun `横向きでも再生コントロールが押せる`() {
        showLandscape()
        rule.onNodeWithContentDescription("前の曲").performClick()
        assertEquals(1, previousCount)
    }

    // ---------------------------------------------------------------- v1.9.1

    @Test
    fun `通知が無いときは左ペインいっぱいにジャケットを大きくする`() {
        // 依頼：「ジャケット拡大時、通知が来てない時はもっとジャケットを大きくしといて」
        //   「あくまで左画面をめいっぱいつかって大きくするだけね」。
        showLandscape(cards = emptyList())

        val left = rule.onNodeWithTag("playerLandscapeLeft").getUnclippedBoundsInRoot()
        val right = rule.onNodeWithTag("playerLandscapeRight").getUnclippedBoundsInRoot()
        val art = rule.onNodeWithTag("playerArt").getUnclippedBoundsInRoot()
        val paneHeight = (left.bottom - left.top).value
        val artSize = (art.bottom - art.top).value

        assertTrue(
            "左ペインの高さに近い大きさ: art=$artSize / pane=$paneHeight",
            artSize >= paneHeight * 0.8f
        )
        assertTrue("左ペインの中", art.left.value >= left.left.value - 1f && art.right.value <= left.right.value + 1f)
        assertTrue("右ペインへはみ出さない", art.right.value <= right.left.value + 1f)
        assertEquals("正方形のまま", artSize, (art.right - art.left).value, 1f)
    }

    @Test
    fun `通知が来たらジャケットは縮んで、その上に収まる`() {
        // 依頼：「通知がきたら上に小さくなりながら移動、アニメーションは滑らかに」。
        showLandscape()

        val left = rule.onNodeWithTag("playerLandscapeLeft").getUnclippedBoundsInRoot()
        val art = rule.onNodeWithTag("playerArt").getUnclippedBoundsInRoot()
        val slot = rule.onNodeWithTag("playerWideNotificationSlot").getUnclippedBoundsInRoot()
        val paneHeight = (left.bottom - left.top).value
        val artSize = (art.bottom - art.top).value
        val slotHeight = (slot.bottom - slot.top).value

        assertTrue("通知があるときは小さい: art=$artSize / pane=$paneHeight", artSize <= paneHeight * 0.6f)
        assertTrue("通知の高さを確保している: $slotHeight", slotHeight >= 100f)
        assertTrue(
            "ジャケットは通知の上（重ならない）: art=${art.bottom} slot=${slot.top}",
            art.bottom.value <= slot.top.value + 1f
        )
    }

    @Test
    fun `ビジュアライザーは曲名の行の右端に右揃えで出る`() {
        // v1.9 時代は1行歌詞の下の真ん中だったが、v2.1.6〜7 で横画面のビジュアライザーは
        //   右端の縦カラム（上＝ビジュアライザー、下＝歌詞提供元クレジット）へ右揃えで移動し、
        //   曲名・歌手名と同じ行に並ぶ。
        // v2.5.13: 曲タブの歌詞は v2.3.15 から複数行の棚（playerJacketLyricsShelf）が既定。
        showLandscape()

        val right = rule.onNodeWithTag("playerLandscapeRight").getUnclippedBoundsInRoot()
        val shelf = rule.onNodeWithTag("playerJacketLyricsShelf").getUnclippedBoundsInRoot()
        val visualizer = rule.onNodeWithTag("playerVisualizerWide").getUnclippedBoundsInRoot()

        assertEquals(
            "右ペインの右端に右揃え",
            right.right.value,
            visualizer.right.value,
            2f
        )
        assertTrue(
            "右ペインの中にある: left=${visualizer.left} paneLeft=${right.left}",
            visualizer.left.value >= right.left.value - 1f
        )
        assertTrue(
            "歌詞エリアの上（曲名の行）にある: visualizer=${visualizer.bottom} shelf=${shelf.top}",
            visualizer.bottom.value <= shelf.top.value + 1f
        )
    }

    @Test
    fun `歌詞タブのシークバーはペインの8分の7`() {
        // 依頼：「歌詞拡大時の曲の位置操作バーを今の7/8の長さに」。
        showLandscape(initialTab = PlayerTab.LYRICS)

        val left = rule.onNodeWithTag("playerLandscapeLeft").getUnclippedBoundsInRoot()
        val seek = rule.onNodeWithTag("playerSeekRow").getUnclippedBoundsInRoot()
        val paneWidth = (left.right - left.left).value
        val seekWidth = (seek.right - seek.left).value

        assertEquals("ペイン幅の7/8", paneWidth * 7f / 8f, seekWidth, 3f)
        assertEquals(
            "ペインの中央に置く",
            (left.left + left.right).value / 2f,
            (seek.left + seek.right).value / 2f,
            2f
        )
    }

    @Test
    fun `曲タブと歌詞タブで外側のUIは横にずれない`() {
        // v2.1.19: 横シフト方式を廃止。タブを切り替えてもヘッダー・左ペイン・右ペインの枠は
        //   一切横に動かない（0dp 固定）。歌詞タブのバランスは右ペインの歌詞コンテナの
        //   左余白で整える。
        showLandscape()
        val songLeftPane = rule.onNodeWithTag("playerLandscapeLeft").getUnclippedBoundsInRoot()
        val songRightPane = rule.onNodeWithTag("playerLandscapeRight").getUnclippedBoundsInRoot()

        rule.onNodeWithTag("playerSongTabWide").performTouchInput { swipeLeft() }
        rule.mainClock.advanceTimeBy(1_200)
        repeat(2) { rule.mainClock.advanceTimeByFrame() }
        val lyricsLeftPane = rule.onNodeWithTag("playerLandscapeLeft").getUnclippedBoundsInRoot()
        val lyricsRightPane = rule.onNodeWithTag("playerLandscapeRight").getUnclippedBoundsInRoot()

        assertEquals("左ペインは横に動かない", songLeftPane.left.value, lyricsLeftPane.left.value, 0.5f)
        assertEquals("右ペインは横に動かない", songRightPane.left.value, lyricsRightPane.left.value, 0.5f)
        assertEquals(
            "左ペインのシフト量は 0dp",
            0f,
            OrientationLayout.PLAYER_LYRICS_WIDE_SHIFT_DP - OrientationLayout.PLAYER_SONG_WIDE_SHIFT_DP,
            0.001f
        )

        // 歌詞コンテナは左ペインと重ならず、画面の右端からもはみ出さない
        val view = rule.onNodeWithTag("playerLyricsView").getUnclippedBoundsInRoot()
        val root = rule.onRoot().getUnclippedBoundsInRoot()
        assertTrue(
            "歌詞エリアは左ペインより右: left=${view.left} leftPaneRight=${lyricsLeftPane.right}",
            view.left.value >= lyricsLeftPane.right.value - 1f
        )
        assertTrue(
            "歌詞エリアは画面内: right=${view.right} rootRight=${root.right}",
            view.right.value <= root.right.value + 1f
        )
        // 右ペインの左端から、歌詞コンテナの左余白（24dp以上）だけ内側に歌詞が始まる
        assertTrue(
            "歌詞エリアは右ペインの左端から余白を取る: viewLeft=${view.left} paneLeft=${lyricsRightPane.left}",
            view.left.value >= lyricsRightPane.left.value +
                PlayerModeStyle.PLAYER_LYRICS_WIDE_START_INSET_DP - 1f
        )
    }
}
