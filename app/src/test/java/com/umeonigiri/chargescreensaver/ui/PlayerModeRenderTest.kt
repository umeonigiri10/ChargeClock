package com.umeonigiri.chargescreensaver.ui

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.os.SystemClock
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.dp
import com.umeonigiri.chargescreensaver.audio.AudioVisualizerMonitor
import com.umeonigiri.chargescreensaver.data.AppSettings
import com.umeonigiri.chargescreensaver.data.BatteryState
import com.umeonigiri.chargescreensaver.data.JacketLyricsDisplay
import com.umeonigiri.chargescreensaver.lyrics.LyricsProvider
import com.umeonigiri.chargescreensaver.lyrics.TtmlParser
import com.umeonigiri.chargescreensaver.notifications.NotificationCard
import com.umeonigiri.chargescreensaver.notifications.NotificationIconColorMode
import com.umeonigiri.chargescreensaver.service.MediaInfoState
import java.io.File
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
 * v1.7.0: 音楽プレーヤーモードを **実際に描いた画素と要素の位置** で確かめる。
 *
 *  - ヘッダー1行（閉じる＋時刻／充電）が1行で出る
 *  - ジャケットが正方形で、中身の幅に収まる
 *  - アンビエント背景が黒一色ではない（ジャケットの色が上にきらめきいる）
 *  - [歌詞] を押すと歌詞タブに切り替わり、現在行が並ぶ。行をタップするとその位置へシーク
 *  - 通知は見出しの「通知 · 1 / 2件」が出て、スロットの高さがカード1枚ぶんに収まる
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PlayerModeRenderTest {

    @get:Rule
    val rule = createComposeRule()

    private val ttml = """
<tt xmlns="http://www.w3.org/ns/ttml" xmlns:lrc="http://lrc.red/lyric-ttml-internal">
<body dur="3:28.840"><div begin="0:00.000" end="3:28.840">
<p begin="0:56.535" end="1:05.000"><span begin="0:56.535" end="0:57.500">テストで</span><span begin="0:57.500" end="1:05.000">仮の歌詞の行です</span></p>
<p begin="2:10.000" end="2:16.000"><span begin="2:10.000" end="2:16.000">テストの行が流れ続けてる</span></p>
<p begin="2:16.000" end="2:22.000"><span begin="2:16.000" end="2:22.000">サンプルの歌詞が流れてく</span></p>
<p begin="2:22.000" end="2:28.000"><span begin="2:22.000" end="2:28.000">仮の歌詞を並べた行です</span></p>
<p begin="2:28.000" end="2:32.647"><span begin="2:28.000" end="2:32.647">テスト用の文章をつないでく</span></p>
<p begin="2:32.647" end="2:41.425"><span begin="2:32.647" end="2:33.835">You</span> <span begin="2:33.835" end="2:34.747">shine,</span> <span begin="2:34.747" end="2:36.000">yes,</span> <span begin="2:36.000" end="2:41.425">shine</span></p>
<p begin="2:41.542" end="2:43.380"><span begin="2:41.542" end="2:43.380">この行で 仮(かり)の歌詞を</span></p>
<p begin="2:43.380" end="2:46.000"><span begin="2:43.380" end="2:46.000">つなぎあわせて</span></p>
<p begin="2:46.000" end="2:50.000"><span begin="2:46.000" end="2:50.000">テスト画面が色を取り戻す</span></p>
<p begin="2:50.000" end="2:54.000"><span begin="2:50.000" end="2:54.000">画面の向こうへ</span></p>
</div></body></tt>
""".trimIndent()

    private lateinit var seeked: MutableList<Long>

    private fun art(): Bitmap {
        // 青系のジャケット（アンビエントが青く染まる）
        val bitmap = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(96 * 96)
        for (y in 0 until 96) {
            for (x in 0 until 96) {
                val t = (x + y) / 190f
                val r = (0x1A + 0x40 * t).toInt()
                val g = (0x2B + 0x50 * t).toInt()
                val b = (0x55 + 0x80 * t).toInt()
                pixels[y * 96 + x] = AndroidColor.rgb(r, g, b)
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

    private fun card(id: Long, sender: String, body: String) = NotificationCard(
        id = id,
        packageName = "jp.naver.line.android",
        appName = "LINE",
        sender = sender,
        body = body,
        showBody = true,
        postedAtMs = 1_765_000_000_000L
    )

    private fun showPlayer(
        media: MediaInfoState = media(),
        lines: List<com.umeonigiri.chargescreensaver.lyrics.LyricLine> = TtmlParser.parse(ttml),
        cards: List<NotificationCard> = listOf(
            card(1, "ポルンガ", "明日の理科部って何時からやったっけ？"),
            card(2, "心愛", "プリントしてくれてありがとう")
        ),
        cardsState: MutableState<List<NotificationCard>>? = null,
        heldCount: Int = 0,
        /** v1.9.8: 通知（または保留中）があるか。無いときは通知エリアを詰めてジャケットを広げる。 */
        hasNotifications: Boolean = cards.isNotEmpty() || heldCount > 0,
        initialTab: PlayerTab = PlayerTab.SONG,
        autoAdvance: Boolean = false,
        timingEnabled: Boolean = false,
        /** 背景（空いている部分）のタップで呼ばれる（v1.7.7）。 */
        onBackgroundTap: () -> Unit = {},
        /** v1.8.4: ジャケットのスワイプで前後の曲へ送られたかを見る。 */
        onNext: () -> Unit = {},
        onPrevious: () -> Unit = {},
        /** v2.5.13: テストごとに変えたい設定（既定は AppSettings()）。 */
        settings: AppSettings = AppSettings()
    ) {
        seeked = mutableListOf()
        val monitor = AudioVisualizerMonitor(RuntimeEnvironment.getApplication())
        rule.mainClock.autoAdvance = autoAdvance
        rule.setContent {
            MaterialTheme {
                Box(Modifier.fillMaxSize()) {
                    PlayerMode(
                        settings = settings,
                        battery = BatteryState(
                            levelPercent = 82,
                            isCharging = true,
                            minutesTo100 = 24
                        ),
                        media = media,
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
                        onBackgroundTap = onBackgroundTap,
                        onPreviousTrack = onPrevious,
                        onTogglePlayPause = {},
                        onNextTrack = onNext,
                        onSeekTo = { seeked += it },
                        onAttributionClick = {},
                        onTimingChange = if (timingEnabled) { _ -> } else null,
                        onTimingReset = if (timingEnabled) { {} } else null,
                        timingSaved = timingEnabled,
                        hasNotifications = hasNotifications,
                        initialTab = initialTab,
                        notificationSlot = { slotModifier ->
                            PlayerNotificationArea(
                                cards = cardsState?.value ?: cards,
                                heldCount = heldCount,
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
        if (!autoAdvance) repeat(6) { rule.mainClock.advanceTimeByFrame() }
    }

    private fun screenshot(name: String): Bitmap {
        val bitmap = rule.onRoot().captureToImage().asAndroidBitmap()
        val file = File(System.getProperty("java.io.tmpdir"), "chargeclock-captures/$name.png")
        file.parentFile?.mkdirs()
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return bitmap
    }

    @Test
    fun `中身は画面の上端から十分下がっている`() {
        // v1.7.3: 実機でヘッダーがステータスバー／インカメラの際まで詰まっていた
        showPlayer()
        val header = rule.onNodeWithTag("playerHeader").getUnclippedBoundsInRoot()
        assertTrue(
            "ヘッダーの上端 ${header.top} は 40dp 以上下",
            header.top.value >= PlayerModeStyle.CONTENT_TOP_PADDING_MIN_DP - 0.5f
        )
    }

    @Test
    fun `タイミング調整は操作バーの上に重なって開き、歌詞と操作ボタンを押し上げない`() {
        showPlayer(initialTab = PlayerTab.LYRICS, timingEnabled = true)

        fun playCenterY(): Float {
            val b = rule.onNodeWithTag("playerPlayButton").getUnclippedBoundsInRoot()
            return ((b.top + b.bottom) / 2f).value
        }

        fun lyricCenterY(): Float {
            val b = rule.onNodeWithText("テスト画面が色を取り戻す").getUnclippedBoundsInRoot()
            return ((b.top + b.bottom) / 2f).value
        }

        assertEquals(
            "最初はシートを出していない",
            0,
            rule.onAllNodesWithTag("playerTimingPanelSurface").fetchSemanticsNodes().size
        )
        val playBefore = playCenterY()
        val lyricBefore = lyricCenterY()
        val notifications = rule.onNodeWithTag("playerNotifications").getUnclippedBoundsInRoot()
        val root = rule.onRoot().getUnclippedBoundsInRoot()

        // 操作バーのタイミング調整ボタンを押す
        rule.onNodeWithContentDescription("この曲の歌詞タイミング").performClick()
        rule.mainClock.advanceTimeBy(800)
        repeat(2) { rule.mainClock.advanceTimeByFrame() }

        val panel = rule.onNodeWithTag("playerTimingPanelSurface").getUnclippedBoundsInRoot()
        // 歌詞・再生コントロールは押し上げられない（高さが変わらない）
        assertEquals("再生ボタンの位置", playBefore, playCenterY(), 0.5f)
        assertEquals("歌詞の位置", lyricBefore, lyricCenterY(), 0.5f)
        // v2.3.1: v2.1.15 でタイミング調整カードは通知スロットの中ではなく、操作バーの
        //   レイヤーの上（下端付近）に重ねて開くようになった。
        //   通知スロットより上に重なり、通知スロット自体は覆わず、画面の下端には収まる。
        assertTrue(
            "シートの上端 ${panel.top} は通知エリア ${notifications.top} より上に重なる",
            panel.top.value < notifications.top.value
        )
        assertTrue(
            "シートの下端 ${panel.bottom} は通知エリア ${notifications.top} の上に収まる",
            panel.bottom.value <= notifications.top.value + 1f
        )
        assertTrue(
            "シートの下端 ${panel.bottom} は画面の下端 ${root.bottom} の上",
            panel.bottom.value <= root.bottom.value + 1f
        )
        // 操作バー（再生ボタンの高さ）に重なる位置にある
        val playTop = rule.onNodeWithTag("playerPlayButton").getUnclippedBoundsInRoot().top.value
        val playBottom = rule.onNodeWithTag("playerPlayButton").getUnclippedBoundsInRoot().bottom.value
        assertTrue(
            "シート ${panel.top}..${panel.bottom} は再生ボタン $playTop..$playBottom の高さに重なる",
            panel.top.value < playBottom && panel.bottom.value > playTop
        )

        // × で閉じられる
        rule.onNodeWithTag("playerTimingClose").performClick()
        rule.mainClock.advanceTimeBy(800)
        repeat(2) { rule.mainClock.advanceTimeByFrame() }
        assertEquals(
            "× で閉じた",
            0,
            rule.onAllNodesWithTag("playerTimingPanelSurface").fetchSemanticsNodes().size
        )
    }

    @Test
    fun `操作バーの左右のボタンはM3のトーナルなボタン`() {
        showPlayer()
        // v1.7.3: 素のアイコンではなく、M3 1.5.0 のトーナルなアイコンボタン（丸）になった
        val prev = rule.onNodeWithContentDescription("前の曲").getUnclippedBoundsInRoot()
        val next = rule.onNodeWithContentDescription("次の曲").getUnclippedBoundsInRoot()
        val close = rule.onNodeWithTag("playerHeader").getUnclippedBoundsInRoot()
        assertEquals(
            "前の曲は 52dp の丸",
            PlayerModeStyle.SKIP_BUTTON_DP,
            (prev.bottom - prev.top).value,
            0.6f
        )
        assertEquals(
            "前後で同じ大きさ",
            (prev.bottom - prev.top).value,
            (next.bottom - next.top).value,
            0.01f
        )
        // ヘッダー（閉じる）より下に、ちゃんと並んでいる
        assertTrue("操作バーはヘッダーの下", prev.top.value > close.top.value)
    }

    @Test
    fun `ジャケットを左へスワイプすると次の曲へ送る`() {
        // 依頼：「アルバム左右スワイプのアニメーションを滑らかに」。
        //   しきい値（56dp）を超えて左へ振ると、ジャケットを送り出してから次の曲へ。
        var next = 0
        var previous = 0
        showPlayer(onNext = { next++ }, onPrevious = { previous++ })

        rule.onNodeWithTag("playerArt").performTouchInput { swipeLeft() }
        rule.mainClock.advanceTimeBy(1_200)
        assertEquals("次の曲へ送る", 1, next)
        assertEquals("前の曲へは行かない", 0, previous)
    }

    @Test
    fun `ジャケットを右へスワイプすると前の曲へ戻る`() {
        var next = 0
        var previous = 0
        showPlayer(onNext = { next++ }, onPrevious = { previous++ })

        rule.onNodeWithTag("playerArt").performTouchInput { swipeRight() }
        rule.mainClock.advanceTimeBy(1_200)
        assertEquals("前の曲へ戻る", 1, previous)
        assertEquals("次の曲へは行かない", 0, next)
    }

    @Test
    fun `ジャケットを少しだけ動かして離すと曲は変わらない`() {
        // v1.8.3 までは手を離すと即 0f へ戻っていた。v1.8.4 はバネで戻すだけ。
        var next = 0
        var previous = 0
        showPlayer(onNext = { next++ }, onPrevious = { previous++ })

        rule.onNodeWithTag("playerArt").performTouchInput {
            down(center)
            moveBy(Offset(-28f, 0f)) // しきい値（約147px）よりずっと小さい
            up()
        }
        rule.mainClock.advanceTimeBy(1_200)
        assertEquals("曲は変わらない", 0, next)
        assertEquals("前の曲へも行かない", 0, previous)
        // ジャケットは元の場所に戻っている（タグの位置が変わらない）
        rule.onNodeWithTag("playerArt").assertIsDisplayed()
    }

    @Test
    fun `the header shows the clock and one battery line`() {
        showPlayer()
        rule.onNodeWithText("18:24").assertIsDisplayed()
        rule.onNodeWithText("82% · 満充電まで 24分").assertIsDisplayed()
        rule.onNodeWithTag("playerHeader").assertIsDisplayed()
        // v2.1.19: [曲|歌詞] 切り替えピルは削除
        rule.onAllNodesWithTag("playerTabs").assertCountEquals(0)
        screenshot("player-mode-song")
    }

    @Test
    fun `曲タブからは歌詞ボックスのタップと左スワイプで歌詞タブへ切り替えられる`() {
        // v2.1.19: [曲|歌詞] ピルを削除し、タブ切替は歌詞ボックスのタップ・ジャケットタップ・
        //   左右スワイプに。
        // v2.3.15: 既定のジャケット拡大中の歌詞は複数行（行タップはシーク）になったので、
        //   1行歌詞ボックスのタップで切り替わるのは「1行」設定のとき。ここで確かめる。
        showPlayer(settings = AppSettings(portraitJacketLyricsDisplay = JacketLyricsDisplay.SINGLE_LINE))
        rule.onNodeWithTag("playerLyricPreview").performClick()
        rule.mainClock.advanceTimeBy(800)
        repeat(2) { rule.mainClock.advanceTimeByFrame() }
        rule.onNodeWithTag("playerLyricsView").assertIsDisplayed()
        rule.onAllNodesWithTag("playerTabs").assertCountEquals(0)
        rule.onAllNodesWithTag("playerTabIndicator").assertCountEquals(0)

        // 歌詞タブからミニジャケットのタップで曲タブへ戻る
        rule.onNodeWithTag("playerMiniArt").performClick()
        rule.mainClock.advanceTimeBy(800)
        repeat(2) { rule.mainClock.advanceTimeByFrame() }
        rule.onNodeWithTag("playerSongTab").assertIsDisplayed()

        // 曲タブを左へスワイプしても歌詞タブへ
        rule.onNodeWithTag("playerLyricPreview").performTouchInput { swipeLeft() }
        rule.mainClock.advanceTimeBy(800)
        repeat(2) { rule.mainClock.advanceTimeByFrame() }
        rule.onNodeWithTag("playerLyricsView").assertIsDisplayed()

        // 歌詞タブを右へスワイプすると曲タブへ戻る
        rule.onNodeWithTag("playerLyricsView").performTouchInput { swipeRight() }
        rule.mainClock.advanceTimeBy(800)
        repeat(2) { rule.mainClock.advanceTimeByFrame() }
        rule.onNodeWithTag("playerSongTab").assertIsDisplayed()
    }

    @Test
    fun `the artwork is a square that fits the width`() {
        showPlayer()
        val bounds = rule.onNodeWithTag("playerArt").getUnclippedBoundsInRoot()
        val width = bounds.right - bounds.left
        val height = bounds.bottom - bounds.top
        assertEquals(width.value, height.value, 0.5f)
        assertTrue("中身の幅（411-40dp）に収まる: $width", width <= 371.dp)
        assertTrue("十分に大きい: $width", width >= 200.dp)
    }

    @Test
    fun `the ambient background is not pure black`() {
        showPlayer()
        val bitmap = screenshot("player-mode-ambient")
        // 上端（ヘッダーの背景）は、ジャケットの青が溶けた色になっている
        var maxChannel = 0
        for (x in 0 until bitmap.width step 7) {
            val pixel = bitmap.getPixel(x, 4)
            maxChannel = maxOf(
                maxChannel,
                AndroidColor.red(pixel),
                AndroidColor.green(pixel),
                AndroidColor.blue(pixel)
            )
        }
        assertTrue("上端が黒一色でない: $maxChannel", maxChannel > 8)
        // AMOLED なので、下半分はほぼ黒のまま（文字のコントラストを保つ）
        val bottom = bitmap.getPixel(bitmap.width / 2, bitmap.height - 4)
        assertTrue("下端は暗い: $bottom", AndroidColor.red(bottom) < 40 && AndroidColor.blue(bottom) < 60)
    }

    @Test
    fun `the lyrics tab shows the current line with the others faded`() {
        showPlayer(initialTab = PlayerTab.LYRICS)
        val viewBounds = rule.onNodeWithTag("playerLyricsView").getUnclippedBoundsInRoot()
        assertTrue(
            "歌詞ビューに高さがある: $viewBounds",
            (viewBounds.bottom - viewBounds.top) > 100.dp
        )
        // 現在行（2:32.647〜）の下の行が薄い色で並んでいる
        val lineBounds = rule.onNodeWithText("テスト画面が色を取り戻す").getUnclippedBoundsInRoot()
        assertTrue(
            "行に高さがある: $lineBounds / ビュー $viewBounds",
            (lineBounds.bottom - lineBounds.top) > 0.dp
        )
        rule.onNodeWithText("この行で 仮(かり)の歌詞を").assertIsDisplayed()
        val bitmap = screenshot("player-mode-lyrics")

        // 一時停止中でも、現在行は「歌った所まで白い」まま（薄暗くならない）
        val current = rule.onNodeWithTag("playerLyricCurrent").getUnclippedBoundsInRoot()
        val scale = 420f / 160f
        var brightest = 0
        var y = (current.top.value * scale).toInt()
        while (y < (current.bottom.value * scale).toInt() && y < bitmap.height) {
            var x = (current.left.value * scale).toInt()
            while (x < (current.right.value * scale).toInt() && x < bitmap.width) {
                val pixel = bitmap.getPixel(x, y)
                brightest = maxOf(brightest, AndroidColor.red(pixel))
                x += 2
            }
            y += 2
        }
        assertTrue("現在行が白く残る: $brightest", brightest > 200)
    }

    @Test
    fun `tapping a line below the current one seeks`() {
        // 一時停止中の曲なら、自動で時計を進めても止まらない（カラオケのフレームループが無い）
        showPlayer(
            media = media(isPlaying = false),
            autoAdvance = true,
            settings = AppSettings(portraitJacketLyricsDisplay = JacketLyricsDisplay.SINGLE_LINE)
        )
        // v2.1.19: ピル削除に伴い、歌詞タブへは1行歌詞ボックスのタップで入る（1行設定のとき）。
        rule.onNodeWithTag("playerLyricPreview").performClick()
        rule.waitForIdle()
        assertTrue(seeked.isEmpty())
        // 現在行より下の行をタップすると、その位置へシークする
        rule.onNodeWithText("つなぎあわせて").performClick()
        rule.waitForIdle()
        // v2.3.1: v1.9.17 でシーク先が timingOffsetMs と整合する位置（行の時刻 − オフセット）に
        //   なった。行の時刻 163,380ms − timingOffsetMs 200ms = 163,180ms。
        assertEquals(listOf(163_180L), seeked)
    }

    @Test
    fun `the bottom space is reserved even with no notifications`() {
        val state = mutableStateOf(
            listOf(card(1, "ポルンガ", "明日の理科部って何時からやったっけ？"))
        )
        showPlayer(cardsState = state)

        fun playButtonCenterY(): Float {
            val b = rule.onNodeWithTag("playerPlayButton").getUnclippedBoundsInRoot()
            return ((b.top + b.bottom) / 2f).value
        }

        // 通知1件のときと、0件のときで、再生ボタンの高さが変わらない
        val withOne = playButtonCenterY()
        state.value = emptyList()
        repeat(4) { rule.mainClock.advanceTimeByFrame() }
        val withNone = playButtonCenterY()
        assertEquals("操作ボタンが上下に動かない", withOne, withNone, 0.5f)

        // 0件でも、通知カード1枚ぶんの高さが空いている
        val empty = rule.onNodeWithTag("playerNotificationEmptySpace").getUnclippedBoundsInRoot()
        assertEquals(
            "見出し＋カード1枚ぶんのスペース",
            PlayerModeStyle.notificationAreaHeightDp(measuredCardDp = 0f, count = 0),
            (empty.bottom - empty.top).value,
            1f
        )
        assertTrue(
            "1枚ぶん確保している: ${(empty.bottom - empty.top)}",
            (empty.bottom - empty.top).value >= PlayerModeStyle.NOTIFICATION_SLOT_FALLBACK_DP
        )
    }

    @Test
    fun `held-only notifications still reserve the same space`() {
        showPlayer(cards = emptyList(), heldCount = 1)
        val empty = rule.onNodeWithTag("playerNotificationEmptySpace").getUnclippedBoundsInRoot()
        assertEquals(
            "保留中だけでもカード1枚ぶんの高さ",
            PlayerModeStyle.notificationAreaHeightDp(measuredCardDp = 0f, count = 0),
            (empty.bottom - empty.top).value,
            1f
        )
        rule.onNodeWithText("保留中 1件・しばらくすると戻ります").assertIsDisplayed()
    }

    @Test
    fun `the notification slot fits exactly one card`() {
        showPlayer()
        rule.onNodeWithText("通知 · 1 / 2件").assertIsDisplayed()
        rule.onNodeWithText("↓ スライドで他の通知").assertIsDisplayed()
        val slot = rule.onNodeWithTag("playerNotificationSlot").getUnclippedBoundsInRoot()
        val slotHeight = slot.bottom - slot.top
        // カード1枚（約116dp）＋わずかな余白に収まる。2枚ぶんではない。
        assertTrue("1枚ぶんに収まる: $slotHeight", slotHeight <= 130.dp)
        assertTrue("カード1枚は見える: $slotHeight", slotHeight >= 60.dp)
    }

    // ------------------------------------------------ v1.9.8 / v1.9.13: ジャケットの大きさ

    @Test
    fun `通知が無いときは通知エリアを詰めて、縦画面のジャケットを最大化する`() {
        showPlayer(cards = emptyList())

        // 通知スロットの高さは0（下に空けていた高さをジャケットに回す）
        val slot = rule.onNodeWithTag("playerWideNotificationSlot").getUnclippedBoundsInRoot()
        assertEquals("通知エリアを空けない", 0f, (slot.bottom - slot.top).value, 1f)

        // v1.9.13: ジャケットの一辺は、通知1件ぶんの場所も見込んだ「最大」で決まる。
        val art = rule.onNodeWithTag("playerArt").getUnclippedBoundsInRoot()
        val artSize = (art.bottom - art.top).value
        assertEquals("正方形のまま", artSize, (art.right - art.left).value, 1f)
        assertTrue("ジャケットが最大化されている: $artSize", artSize >= 300f)
    }

    @Test
    fun `通知の有無でジャケットと操作バーの位置が変わらない`() {
        showPlayer()

        val art = rule.onNodeWithTag("playerArt").getUnclippedBoundsInRoot()
        val artSize = (art.bottom - art.top).value
        assertTrue("通知があるときも最大化: $artSize", artSize >= 300f)

        // 通知エリアは見出し＋カード1枚ぶんを確保している
        val slot = rule.onNodeWithTag("playerWideNotificationSlot").getUnclippedBoundsInRoot()
        assertTrue(
            "通知スロットが確保されている: ${(slot.bottom - slot.top).value}",
            (slot.bottom - slot.top).value >= PlayerModeStyle.NOTIFICATION_SLOT_FALLBACK_DP - 1f
        )
        // v1.9.13: 操作バー（再生ボタン）は通知カードの上に収まる（重ならない）。
        val play = rule.onNodeWithTag("playerPlayButton").getUnclippedBoundsInRoot()
        assertTrue(
            "操作バーが通知に重ならない: 操作 ${play.bottom.value} / 通知 ${slot.top.value}",
            play.bottom.value <= slot.top.value + 1f
        )
        rule.onNodeWithText("通知 · 1 / 2件").assertIsDisplayed()
    }

    // ---------------------------------------------------------------- v1.7.7

    /** ジャケットの帯（[bounds] の縦のまんなか）での、左端の x と明るさの合計。 */
    private fun artRowMetrics(bitmap: Bitmap, bounds: androidx.compose.ui.unit.DpRect): Triple<Int, Long, Int> {
        val px = 420f / 160f
        val y = (((bounds.top + bounds.bottom) / 2f).value * px).toInt().coerceIn(0, bitmap.height - 1)
        var left = -1
        var sum = 0L
        var bright = 0
        for (x in 0 until bitmap.width) {
            val value = AndroidColor.red(bitmap.getPixel(x, y))
            sum += value.toLong()
            if (value >= 60) {
                if (left < 0) left = x
                bright++
            }
        }
        return Triple(left, sum, bright)
    }

    /** ジャケットの枠 [bounds] の内側（25%内側）の、青成分の平均。 */
    private fun artInteriorMeanBlue(bitmap: Bitmap, bounds: androidx.compose.ui.unit.DpRect): Double {
        val px = 420f / 160f
        val left = (bounds.left.value * px).toInt().coerceAtLeast(0)
        val right = (bounds.right.value * px).toInt().coerceAtMost(bitmap.width - 1)
        val top = (bounds.top.value * px).toInt().coerceAtLeast(0)
        val bottom = (bounds.bottom.value * px).toInt().coerceAtMost(bitmap.height - 1)
        val dx = ((right - left) / 4).coerceAtLeast(0)
        val dy = ((bottom - top) / 4).coerceAtLeast(0)
        var sum = 0L
        var count = 0
        for (y in (top + dy) until (bottom - dy)) {
            for (x in (left + dx) until (right - dx)) {
                sum += AndroidColor.blue(bitmap.getPixel(x, y)).toLong()
                count++
            }
        }
        return if (count == 0) 0.0 else sum.toDouble() / count
    }

    @Test
    fun `歌詞タブのミニジャケットをタップすると、滑らかな動きで曲タブ（ジャケット拡大）へ戻る`() {
        // 依頼：「あと歌詞表示拡大中にアルバムのジャケットタップしたらジャケット拡大にして
        //   (滑らかなアニメーションで)」。
        showPlayer(initialTab = PlayerTab.LYRICS)
        assertEquals(
            "歌詞タブでは大きなジャケットは出ていない",
            0,
            rule.onAllNodesWithTag("playerArt").fetchSemanticsNodes().size
        )

        rule.onNodeWithTag("playerMiniArt").performClick()
        rule.mainClock.advanceTimeByFrame()
        // 切り替えの途中：ミニヘッダーと大きなジャケットが同時にある（即座に入れ替わらない）
        assertTrue(
            "ミニヘッダーはまだ残っている（クロスフェードの途中）",
            rule.onAllNodesWithTag("playerMiniArt").fetchSemanticsNodes().isNotEmpty()
        )
        assertTrue(
            "曲タブのジャケットも出始めている",
            rule.onAllNodesWithTag("playerArt").fetchSemanticsNodes().isNotEmpty()
        )
        val first = rule.onRoot().captureToImage().asAndroidBitmap()

        // しばらく進める（まだ動きの途中）
        repeat(11) { rule.mainClock.advanceTimeByFrame() }
        val middle = rule.onRoot().captureToImage().asAndroidBitmap()

        // 動ききるまで進める
        rule.mainClock.advanceTimeBy(1_400)
        repeat(2) { rule.mainClock.advanceTimeByFrame() }
        rule.onNodeWithText("SampleSong").assertIsDisplayed()
        rule.onNodeWithTag("playerArt").assertIsDisplayed()
        assertEquals(
            "歌詞タブのミニヘッダーは消えている",
            0,
            rule.onAllNodesWithTag("playerMiniArt").fetchSemanticsNodes().size
        )
        val settled = rule.onRoot().captureToImage().asAndroidBitmap()

        val bounds = rule.onNodeWithTag("playerArt").getUnclippedBoundsInRoot()
        val means = listOf(first, middle, settled).map { artInteriorMeanBlue(it, bounds) }
        println("DEBUG mini art tap meanBlue=$means")

        // ジャケットが、少しずつ濃く出てくる（パッと切り替わらない）
        assertTrue(
            "切り替えの途中はまだ薄い: $means",
            means[0] < means[1] && means[1] < means[2]
        )
        assertTrue(
            "最後はジャケットがしっかり見える: $means",
            // v1.9.2: 背景のアンビエントを少し明るくしたため、動き始めの1フレーム目も
            //   以前より青く見える。倍率ではなく「ちゃんと濃くなっているか」で確かめる。
            means[2] > means[0] * 1.3
        )

        // しばらく止めておくと、きちんと曲タブのまま（戻りすぎていない）
        rule.mainClock.advanceTimeBy(1_500)
        repeat(2) { rule.mainClock.advanceTimeByFrame() }
        rule.onNodeWithTag("playerArt").assertIsDisplayed()
    }

    @Test
    fun `空いている部分をタップすると背景のタップとして受け取る`() {
        // 依頼：「音楽プレーモードでも空いてる部分タップしたらロック画面がつくようにして」。
        //   v1.7.6 までは背景の clickable が空で、タップを吸い取るだけだった。
        var taps = 0
        showPlayer(initialTab = PlayerTab.LYRICS, onBackgroundTap = { taps++ })

        // 画面の一番上の余白（どこにもボタンが無い所）
        rule.onRoot().performTouchInput {
            click(Offset(center.x, 30f))
        }
        rule.mainClock.advanceTimeByFrame()
        assertEquals("背景のタップが呼ばれる", 1, taps)

        // ボタンの上では呼ばれない（操作はそのまま届く）
        rule.onNodeWithTag("playerPlayButton").performClick()
        rule.mainClock.advanceTimeByFrame()
        assertEquals("ボタンのタップでは呼ばれない", 1, taps)

        // 曲タブでも同じ（空いている所でロック画面へ）
        rule.onRoot().performTouchInput {
            click(Offset(center.x, 30f))
        }
        rule.mainClock.advanceTimeByFrame()
        assertEquals("もう一度タップしても呼ばれる", 2, taps)
    }

    // ---------------------------------------------------------------- v1.9.1

    /** 画面の中で「ジャケット（青い絵）」として見えている面積（2pxおきに数える）。 */
    private fun jacketPixels(bitmap: Bitmap): Int {
        var count = 0
        var y = 0
        while (y < bitmap.height) {
            var x = 0
            while (x < bitmap.width) {
                val pixel = bitmap.getPixel(x, y)
                // ジャケットは青が強く赤が弱い。背景のアンビエントは黒にきらめき青が 110 程度までしか出ない。
                if (AndroidColor.blue(pixel) >= 150 && AndroidColor.red(pixel) <= 110) count++
                x += 2
            }
            y += 2
        }
        return count
    }

    @Test
    fun `曲から歌詞へ切り替えるときジャケットが縮みながらミニジャケットへ移る`() {
        // v1.9.1: 依頼「ジャケット拡大モードから歌詞拡大モードに移る時、またはその逆それぞれで
        //   構成パーツが滑らかに場所移動するようにして欲しい」。
        //   パッと消えて入れ替わるのではなく、大きなジャケットが何フレームもかけて
        //   ミニジャケットの大きさへ縮んでいく（Shared Element Transition）ことを、
        //   実際に描かれたジャケットの面積で確かめる。
        showPlayer(
            initialTab = PlayerTab.SONG,
            settings = AppSettings(portraitJacketLyricsDisplay = JacketLyricsDisplay.SINGLE_LINE)
        )
        val big = jacketPixels(rule.onRoot().captureToImage().asAndroidBitmap())
        assertTrue("曲タブでは大きなジャケットが描かれている: $big", big > 5_000)

        // v2.1.19: ピル削除に伴い、歌詞タブへは1行歌詞ボックスのタップで入る（1行設定のとき）。
        rule.onNodeWithTag("playerLyricPreview").performClick()
        val mids = mutableListOf<Int>()
        repeat(4) {
            rule.mainClock.advanceTimeByFrame()
            mids += jacketPixels(rule.onRoot().captureToImage().asAndroidBitmap())
        }
        rule.mainClock.advanceTimeBy(1_500)
        repeat(2) { rule.mainClock.advanceTimeByFrame() }
        val small = jacketPixels(rule.onRoot().captureToImage().asAndroidBitmap())

        assertTrue(
            "動きの途中は、元より小さくミニジャケットより大きい: big=$big mids=$mids small=$small",
            // v2.5.13: 切り替わりの最初の2フレームは、共有要素の旧ジャケットと新ジャケットが
            //   一瞬重なって描かれ、画素数が元よりわずかに（実測 +0.6%）上回ることがある。
            //   2% の許容を入れたうえで、中間の大きさがあること・最後はミニジャケット並みに
            //   なることを確かめる。
            mids.all { it < big * 1.02f } && mids.any { it > small + 400 }
        )
        assertTrue("最後はミニジャケットくらい: $small / $big", small < big / 3)
    }

    @Test
    fun `歌詞から曲へ戻るときジャケットがミニから大きなジャケットへ伸びる`() {
        showPlayer(initialTab = PlayerTab.LYRICS)
        val small = jacketPixels(rule.onRoot().captureToImage().asAndroidBitmap())

        rule.onNodeWithTag("playerMiniArt").performClick()
        val mids = mutableListOf<Int>()
        repeat(4) {
            rule.mainClock.advanceTimeByFrame()
            mids += jacketPixels(rule.onRoot().captureToImage().asAndroidBitmap())
        }
        rule.mainClock.advanceTimeBy(1_500)
        repeat(2) { rule.mainClock.advanceTimeByFrame() }
        val big = jacketPixels(rule.onRoot().captureToImage().asAndroidBitmap())

        assertTrue("最後は大きなジャケット: $big", big > 5_000)
        assertTrue(
            "動きの途中は、ミニより大きく元より小さい: small=$small mids=$mids big=$big",
            mids.all { it < big } && mids.any { it > small + 400 }
        )
    }
}
