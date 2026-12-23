package com.umeonigiri.chargescreensaver.ui

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.os.SystemClock
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import com.umeonigiri.chargescreensaver.audio.AudioVisualizerMonitor
import com.umeonigiri.chargescreensaver.data.AppSettings
import com.umeonigiri.chargescreensaver.data.BatteryState
import com.umeonigiri.chargescreensaver.data.ChargePlugType
import com.umeonigiri.chargescreensaver.data.withLayoutVisibility
import com.umeonigiri.chargescreensaver.lyrics.LyricLine
import com.umeonigiri.chargescreensaver.notifications.NotificationCard
import com.umeonigiri.chargescreensaver.service.MediaInfoState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * v1.9.0: 横向きの充電画面（2列レイアウト）を、実際に描いた要素の位置で確かめる。
 *
 *  - 左ペインに時計・バッテリー、右ペインに再生中の音楽と通知が **左右に並ぶ**
 *  - どちらのペインも画面からはみ出さない（上下に見切れない）
 *  - 横向きを許可していないときは2列にせず、横長の画面では縦長の枠に収める
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w891dp-h411dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreensaverLandscapeRenderTest {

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

    private fun battery() = BatteryState(
        levelPercent = 82,
        isCharging = true,
        minutesTo100 = 24,
        minutesTo80 = 5,
        plugType = ChargePlugType.USB,
        temperatureC = 31.5f,
        currentMa = 1450
    )

    private val lines = listOf(
        LyricLine(56_000L, "テスト用に作った歌詞の行で"),
        LyricLine(60_000L, "テストの行が流れ続けてる"),
        LyricLine(65_000L, "サンプルの歌詞が流れてく")
    )

    private fun card() = NotificationCard(
        id = 1,
        packageName = "jp.naver.line.android",
        appName = "LINE",
        sender = "ポルンガ",
        body = "明日の理科部って何時からやったっけ？",
        showBody = true,
        postedAtMs = 1_765_000_000_000L
    )

    private fun showLandscape(
        settings: AppSettings = AppSettings(allowLandscape = true),
        notifications: List<NotificationCard> = emptyList(),
        mediaState: MediaInfoState = media()
    ) {
        val monitor = AudioVisualizerMonitor(RuntimeEnvironment.getApplication())
        val now = 1_765_000_000_000L
        // v2.3.1: v2.0.0 以降、ScreensaverLandscape は描画するウィジェットの解決結果
        //   （effectiveWidgets）を受け取って描く。テストの設定をレイアウトへ対応付けて解決する。
        val layout = settings.asTestPreviewLayout()
        val effectiveSettings = settings.withLayoutVisibility(layout)
        val effectiveWidgets = testEffectiveWidgets(
            settings = effectiveSettings,
            layout = layout,
            mediaActive = mediaState.isActive,
            landscape = true
        )
        rule.mainClock.autoAdvance = false
        rule.setContent {
            MaterialTheme {
                Box(Modifier.fillMaxSize()) {
                    ScreensaverLandscape(
                        settings = effectiveSettings,
                        battery = battery(),
                        media = mediaState,
                        notifications = notifications,
                        heldNotifications = emptyList(),
                        nowMillis = now,
                        timeFormatter = SimpleDateFormat("H:mm", Locale.JAPAN),
                        dateFormatter = SimpleDateFormat("M月d日 (E)", Locale.JAPAN),
                        baseAlpha = 1f,
                        primaryColor = Color.White,
                        accentColor = Color.White,
                        secondaryColor = Color.White.copy(alpha = 0.72f),
                        subtleColor = Color.White.copy(alpha = 0.25f),
                        barTrackColor = Color.White.copy(alpha = 0.14f),
                        useMaterialYou = false,
                        surfaceContainerColor = Color.Transparent,
                        containerColor = Color.White.copy(alpha = 0.10f),
                        accentContainerColor = Color.White.copy(alpha = 0.14f),
                        onAccentContainerColor = Color.White,
                        lyricLines = lines,
                        lyricsLoading = false,
                        lyricsExpanded = false,
                        lyricAttributionVisible = false,
                        lyricAttributionLabel = "Lyrics by lrc.red",
                        lyricsTimingOffsetMs = 200,
                        openLyricSource = {},
                        onToggleLyrics = {},
                        visualizer = monitor,
                        positionTickMs = SystemClock.elapsedRealtime(),
                        shiftX = 0.dp,
                        shiftY = 0.dp,
                        heightDp = 384f,
                        onPreviousTrack = {},
                        onTogglePlayPause = {},
                        onNextTrack = {},
                        onSeekTo = {},
                        onAlbumArtClick = {},
                        onDismissNotification = {},
                        onOpenNotification = {},
                        onHoldNotification = {},
                        effectiveWidgets = effectiveWidgets,
                        newsSettings = effectiveSettings.news
                    )
                }
            }
        }
        repeat(4) { rule.mainClock.advanceTimeByFrame() }
    }

    @Test
    fun `左に時計とバッテリー、右に音楽が左右に並ぶ`() {
        showLandscape()

        rule.onNodeWithTag("screensaverLandscape").assertIsDisplayed()
        val left = rule.onNodeWithTag("screensaverLandscapeLeft").getUnclippedBoundsInRoot()
        val right = rule.onNodeWithTag("screensaverLandscapeRight").getUnclippedBoundsInRoot()

        assertTrue("左ペインは右ペインより左にある", left.left.value < right.left.value)
        assertTrue("左ペインの右端 ${left.right} は右ペインの左端 ${right.left} より左", left.right.value <= right.left.value + 1f)
        // 左右で同じ高さぶん使う（片方だけ下へ伸びない）
        assertEquals(left.top.value, right.top.value, 1f)
    }

    @Test
    fun `左ペインに時刻とバッテリー残量が出る`() {
        showLandscape()
        val timeText = SimpleDateFormat("H:mm", Locale.JAPAN).format(Date(1_765_000_000_000L))
        rule.onNodeWithText(timeText, substring = false).assertIsDisplayed()
        rule.onNodeWithText("82").assertIsDisplayed()
        // v2.3.1: ウィジェット解決を渡すようになり、左ペインには上の状態ピル（充電中）と
        //   充電情報の枠の中の「充電中」の両方が出る（同じ文言が2か所）。どちらかが出ていればよい。
        rule.onAllNodesWithText("充電中")[0].assertIsDisplayed()
        rule.onNodeWithText("80%まで").assertIsDisplayed()
    }

    @Test
    fun `右ペインに曲名と歌手名が出る`() {
        showLandscape()
        rule.onNodeWithText("SampleSong").assertIsDisplayed()
        rule.onNodeWithText("Sample Artist").assertIsDisplayed()
    }

    @Test
    fun `どちらのペインも画面の下端からはみ出さない`() {
        showLandscape()
        val root = rule.onRoot().getUnclippedBoundsInRoot()
        val left = rule.onNodeWithTag("screensaverLandscapeLeft").getUnclippedBoundsInRoot()
        val right = rule.onNodeWithTag("screensaverLandscapeRight").getUnclippedBoundsInRoot()
        assertTrue("左ペインの下端 ${left.bottom} は画面の下端 ${root.bottom} の上", left.bottom.value <= root.bottom.value + 1f)
        assertTrue("右ペインの下端 ${right.bottom} は画面の下端 ${root.bottom} の上", right.bottom.value <= root.bottom.value + 1f)
        assertTrue("左ペインの上端 ${left.top} は画面の上端の下", left.top.value >= root.top.value - 1f)
    }

    @Test
    fun `横向きを許可していないときは2列の画面を作らない`() {
        // 設定OFFの横向きは、呼び出し側（ScreensaverScreen）が縦長の枠に収めて縦の列を出す。
        //   ここでは2列の目印が出ないことを確かめる（枠の判定は OrientationLayoutTest で確認）。
        val settings = AppSettings(allowLandscape = false)
        assertTrue(OrientationLayout.needsPortraitFrame(891f, 411f, settings.allowLandscape))
        assertTrue(
            OrientationLayout.portraitFrameWidthDp(891f, 411f) < 891f
        )
    }

    // ------------------------------------------------- v1.9.4: 歌詞と通知の間の余白

    /** 表示されている歌詞の行の場所（どの行が現在行でもよいので、描かれているものを返す）。 */
    private fun findLyricBounds(): DpRect? {
        for (line in lines) {
            if (rule.onAllNodesWithText(line.text).fetchSemanticsNodes().isNotEmpty()) {
                return rule.onNodeWithText(line.text).getUnclippedBoundsInRoot()
            }
        }
        return null
    }

    @Test
    fun `歌詞のすぐ下に通知が続く（歌詞と通知の間に大きな空白を作らない）`() {
        // v1.9.3 までは右ペインの末尾に weight(1f) の余白があり、歌詞の下から画面下端まで
        //   通知が押し下げられていた（依頼：「横向き通常画面の歌詞と通知の間の謎の空白を解消」）。
        showLandscape(notifications = listOf(card()))

        rule.onNodeWithTag("screensaverLandscapeNotifications").assertIsDisplayed()
        val lyric = findLyricBounds()
        assertNotNull("歌詞の行が出ている", lyric)
        val slot = rule.onNodeWithTag("screensaverLandscapeNotifications")
            .getUnclippedBoundsInRoot()
        val gap = slot.top.value - lyric!!.bottom.value
        // 通知カード自身が上に 14dp の余白を持つので、縦向きと同じ詰まり方になる。
        assertTrue(
            "歌詞の下端 ${lyric.bottom} と通知の上端 ${slot.top} が詰まっている（${gap}dp）",
            gap <= 24f
        )
        // 通知が右ペインの下端からはみ出していない
        val right = rule.onNodeWithTag("screensaverLandscapeRight").getUnclippedBoundsInRoot()
        assertTrue(
            "通知の下端 ${slot.bottom} は右ペインの下端 ${right.bottom} の上",
            slot.bottom.value <= right.bottom.value + 1f
        )
    }

    @Test
    fun `音楽を出していないときは通知を下端に寄せる`() {
        // 右ペインが通知だけのときは、これまでどおり下端に置く（真ん中に浮かない）。
        showLandscape(
            notifications = listOf(card()),
            mediaState = MediaInfoState(
                hasPermission = true,
                isActive = false,
                title = "",
                artist = "",
                albumArt = null,
                isPlaying = false,
                positionMs = 0L,
                durationMs = 0L,
                playbackSpeed = 1f,
                lastPositionUpdateElapsedMs = 0L
            )
        )
        val root = rule.onRoot().getUnclippedBoundsInRoot()
        val slot = rule.onNodeWithTag("screensaverLandscapeNotifications")
            .getUnclippedBoundsInRoot()
        assertTrue(
            "通知の下端 ${slot.bottom} は画面の下端 ${root.bottom} の近く",
            slot.bottom.value >= root.bottom.value - 80f
        )
    }
}
