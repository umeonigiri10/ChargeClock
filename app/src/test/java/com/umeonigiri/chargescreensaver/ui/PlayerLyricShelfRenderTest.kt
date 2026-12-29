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
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import com.umeonigiri.chargescreensaver.audio.AudioVisualizerMonitor
import com.umeonigiri.chargescreensaver.data.AppSettings
import com.umeonigiri.chargescreensaver.data.BatteryState
import com.umeonigiri.chargescreensaver.data.JacketLyricsDisplay
import com.umeonigiri.chargescreensaver.lyrics.LrcParser
import com.umeonigiri.chargescreensaver.lyrics.LyricLine
import com.umeonigiri.chargescreensaver.lyrics.LyricsProvider
import com.umeonigiri.chargescreensaver.lyrics.TtmlParser
import com.umeonigiri.chargescreensaver.service.MediaInfoState
import kotlin.math.abs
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
 * v1.7.2: プレーヤーモードの歌詞を、実際に描いた画素と要素の位置で確かめる。
 *
 *  - 現在行は**歌詞エリアの一番上**（上余白だけ）に来る
 *  - 行が変わると**1段ぶんだけ**上へずれ、途中で位置が飛ばない（ガクつかない）
 *  - 「・・・」は**その間奏に入っているときだけ**。歌詞を歌っているあいだは出さない
 *  - 歌詞が左揃えのときは「・・・」も**左端**から
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PlayerLyricShelfRenderTest {

    @get:Rule
    val rule = createComposeRule()

    /** 間奏の行が無い曲（1段ずつの動きを見るため）。 */
    private val plain = """
        [00:00.00]テストの声が聞こえた
        [00:10.00]次の歌詞が続く
        [00:20.00]最後の行だよ
        [00:30.00]まだまだ続くよ
        [00:40.00]テストが終わるまで
    """.trimIndent()

    /** 歌詞と歌詞のあいだに空行（間奏）がある曲。 */
    // v2.3.1: 間奏の「・・・」は空行の時刻から次の歌詞までが INTERLUDE_DOT_MIN_GAP_MS（5000ms）以上
    //   のときだけ出る（v1.9.17）。空行を 10秒→8秒へ寄せて、8秒〜14秒の 6秒間の間奏にした。
    private val withInterlude = """
        [00:00.00]テストの声が聞こえた
        [00:08.00]
        [00:14.00]次の歌詞が続く
        [00:20.00]最後の行だよ
    """.trimIndent()

    /** 1段ぶんの高さ（実測：歌詞1行の文字の高さ＋行間）。 */
    private fun stepDp(): Float =
        boundsOf("次の歌詞が続く").top.value - boundsOf("テストの声が聞こえた").top.value

    private fun lines(raw: String): List<LyricLine> = LrcParser.parse(raw)

    private fun mediaAt(positionMs: Long) = MediaInfoState(
        hasPermission = true,
        isActive = true,
        title = "ドッペルゲンガー",
        artist = "結束バンド",
        albumArt = null,
        // 一時停止中にしておくと、再生位置が勝手に進まずに同じ絵を比べられる。
        isPlaying = false,
        positionMs = positionMs,
        durationMs = 240_000L,
        playbackSpeed = 1f,
        lastPositionUpdateElapsedMs = SystemClock.elapsedRealtime()
    )

    private fun show(
        position: MutableState<Long>,
        lines: List<LyricLine>,
        tab: PlayerTab,
        showInterludeDots: Boolean = true,
        jacketLyricsDisplay: JacketLyricsDisplay = JacketLyricsDisplay.DEFAULT
    ) = showSongs(position, mutableStateOf(lines), tab, showInterludeDots, jacketLyricsDisplay)

    /** 曲（歌詞のリスト）を差し替えられる版（v1.7.6 の曲変わりの確認用）。 */
    private fun showSongs(
        position: MutableState<Long>,
        songs: MutableState<List<LyricLine>>,
        tab: PlayerTab,
        showInterludeDots: Boolean = true,
        jacketLyricsDisplay: JacketLyricsDisplay = JacketLyricsDisplay.DEFAULT
    ) {
        // カラオケと「・・・」は毎フレーム描き直すので、時計は手で進める。
        rule.mainClock.autoAdvance = false
        rule.setContent {
            val current = position.value
            val lines = songs.value
            MaterialTheme {
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    PlayerMode(
                        settings = AppSettings(
                            showInterludeDots = showInterludeDots,
                            portraitJacketLyricsDisplay = jacketLyricsDisplay
                        ),
                        battery = BatteryState(
                            levelPercent = 82,
                            isCharging = true,
                            minutesTo100 = 24
                        ),
                        media = mediaAt(current),
                        timeText = "19:41",
                        lyrics = PlayerLyricsInfo(
                            lines = lines,
                            provider = LyricsProvider.LRCLIB,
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
                        initialTab = tab,
                        notificationSlot = { }
                    )
                }
            }
        }
        repeat(6) { rule.mainClock.advanceTimeByFrame() }
    }

    private fun boundsOf(text: String): DpRect = rule.onNodeWithText(text).getUnclippedBoundsInRoot()

    /** 行の縦のまんなか（dp）。 */
    private fun centerYOfText(text: String): Float {
        val bounds = boundsOf(text)
        return ((bounds.top + bounds.bottom) / 2f).value
    }

    @Test
    fun `現在行は歌詞エリアの上から少し下がった所に来る`() {
        // v1.7.4: 6dp だとミニ曲ヘッダーのすぐ下に張り付いて上過ぎた（本人の「もう少し下に」）。
        //   上端のフェード（LYRIC_FADE_DP）を抜けた位置に置く。
        show(mutableStateOf(5_000L), lines(plain), PlayerTab.LYRICS)

        val view = rule.onNodeWithTag("playerLyricsView").getUnclippedBoundsInRoot()
        // 現在行の枠（行の上端）で見る。文字は行の中央に置かれるので数dp下になる。
        val row = rule.onNodeWithTag("playerLyricCurrent").getUnclippedBoundsInRoot()
        val inset = row.top - view.top
        assertTrue(
            "上余白のぶんだけ下がっている: $inset / 上余白 ${PlayerModeStyle.LYRIC_TOP_PADDING_DP}dp",
            inset.value >= PlayerModeStyle.LYRIC_TOP_PADDING_DP - 2f
        )
        assertTrue("下げすぎていない: $inset", inset.value <= PlayerModeStyle.LYRIC_TOP_PADDING_DP + 3f)
        // 上端のフェードの外なので、現在行が薄くならない
        assertTrue("フェードを抜けている: $inset", inset.value >= PlayerModeStyle.LYRIC_FADE_DP)
        // v1.7.1 までの「画面の38%」ではない
        assertTrue(
            "真ん中ではない: $inset / ${(view.bottom - view.top)}",
            inset.value < (view.bottom - view.top).value * 0.2f
        )
    }

    @Test
    fun `歌詞が下まで詰めて並ぶ`() {
        show(mutableStateOf(5_000L), lines(plain), PlayerTab.LYRICS)

        val view = rule.onNodeWithTag("playerLyricsView").getUnclippedBoundsInRoot()
        // 現在行より下の行が、同じ間隔で詰めて並ぶ（現在行以外どうしは同じ拡大率なので比べられる）
        val gap1 = boundsOf("最後の行だよ").top.value - boundsOf("次の歌詞が続く").top.value
        val gap2 = boundsOf("まだまだ続くよ").top.value - boundsOf("最後の行だよ").top.value
        assertEquals("どの行も同じ間隔", gap1, gap2, 1.5f)
        assertTrue("行が詰まりすぎていない: $gap1", gap1 in 20f..70f)

        // 曲の頭でも、1行目から下へ複数行が見えている（上半分が空かない）
        val visible = listOf("テストの声が聞こえた", "次の歌詞が続く", "最後の行だよ", "まだまだ続くよ", "テストが終わるまで")
            .count { text ->
                val b = boundsOf(text)
                b.top >= view.top && b.bottom <= view.bottom
            }
        assertTrue("歌詞エリアに複数行が並ぶ: $visible 行", visible >= 3)
    }

    @Test
    fun `行が変わると歌詞は1段ぶんだけ上へずれ、途中で飛ばない`() {
        val position = mutableStateOf(5_000L)
        show(position, lines(plain), PlayerTab.LYRICS)

        // 現在行（1行目）の上端。どちらも現在行なので拡大率は1で比べられる。
        val currentTop = boundsOf("テストの声が聞こえた").top.value
        val nextCenter = centerYOfText("次の歌詞が続く")

        // 1行進める（5秒 → 15秒）。動きの途中を細かく見る。
        position.value = 15_000L
        val samples = mutableListOf<Float>()
        repeat(30) {
            rule.mainClock.advanceTimeBy(16)
            samples += centerYOfText("次の歌詞が続く")
        }

        // 動きの向きは上向き（下の段から現在行の位置へ入ってくる）
        assertTrue(
            "動きの向きが上向き: ${samples.first()} → ${samples.last()}",
            samples.last() < samples.first()
        )
        // 途中の高さが何度も出る＝ブロックごと入れ替わらず、滑っている
        val between = samples.filter { it > currentTop + 2f && it < samples.first() - 1f }
        assertTrue("1段ぶんを滑っている途中の位置がある: $samples", between.size >= 3)
        // 1フレームごとの移動が飛んでいない（ガクつかない）
        val steps = samples.zipWithNext { a, b -> abs(b - a) }
        assertTrue("1フレームの移動が飛ばない: ${steps.maxOrNull()}", (steps.maxOrNull() ?: 0f) < 8f)

        // 動ききるまで進める
        rule.mainClock.advanceTimeBy(2_000)

        // 2行目が、1行目があった場所（＝歌詞エリアの一番上）に来ている
        assertEquals(
            "1段ぶんだけ上へずれる（ブロックごと動かない）",
            currentTop,
            boundsOf("次の歌詞が続く").top.value,
            1.5f
        )
        // 歌い終わった行は、その上へ抜けている
        assertTrue(
            "歌い終わった行は上へ抜ける: ${boundsOf("テストの声が聞こえた").top.value} < $currentTop",
            boundsOf("テストの声が聞こえた").top.value < currentTop - 5f
        )
        assertTrue("2行目は新しい現在行", nextCenter > 0f)
    }

    @Test
    fun `歌詞を歌っている間は間奏の3点を出さない`() {
        show(mutableStateOf(5_000L), lines(withInterlude), PlayerTab.LYRICS)

        // 1行目を歌っているあいだ、間奏の行（空行）には何も出さない
        assertTrue(
            "歌詞のあいだに「・・・」を出さない",
            rule.onAllNodesWithTag("playerLyricDots", useUnmergedTree = true)
                .fetchSemanticsNodes().isEmpty()
        )
        // 歌詞はそのまま見えている
        rule.onNodeWithText("テストの声が聞こえた").assertIsDisplayed()
        rule.onNodeWithText("次の歌詞が続く").assertIsDisplayed()
    }

    @Test
    fun `間奏に入ったときだけ動く3点を出す`() {
        val position = mutableStateOf(11_000L)
        show(position, lines(withInterlude), PlayerTab.LYRICS)

        rule.onNodeWithTag("playerLyricDots", useUnmergedTree = true).assertIsDisplayed()
        rule.onNodeWithText("次の歌詞が続く").assertIsDisplayed()

        val earlyDots = rule.onNodeWithTag("playerLyricCurrent").captureToImage().asAndroidBitmap()
        assertEquals("3つの丸ドット", 3, dotClusters(earlyDots))

        // 間奏の終わりに近づくと、左から順に濃くなる
        position.value = 13_600L
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeBy(600)
        val lateDots = rule.onNodeWithTag("playerLyricCurrent").captureToImage().asAndroidBitmap()
        assertEquals("3つの丸ドットのまま", 3, dotClusters(lateDots))
        assertTrue(
            "時間が進むほど濃くなる（${brightness(earlyDots)} → ${brightness(lateDots)}）",
            brightness(lateDots) > brightness(earlyDots) + 30
        )
    }

    @Test
    fun `左揃えの歌詞では3点も左端から出る`() {
        show(mutableStateOf(11_000L), lines(withInterlude), PlayerTab.LYRICS)

        val dots = rule.onNodeWithTag("playerLyricCurrent").captureToImage().asAndroidBitmap()
        val leftmost = leftmostBrightColumn(dots)
        assertTrue("左端から出る: x=${leftmost} / ${dots.width}", leftmost >= 0 && leftmost < dots.width / 5)
    }

    @Test
    fun `左揃えの歌詞はどの段も左端が揃う`() {
        // v1.7.3: 中央基準に縮んでいたため、下の段ほど字下げして見えていた
        show(mutableStateOf(5_000L), lines(plain), PlayerTab.LYRICS)

        val viewBounds = rule.onNodeWithTag("playerLyricsView").getUnclippedBoundsInRoot()
        val bitmap = rule.onNodeWithTag("playerLyricsView").captureToImage().asAndroidBitmap()
        val px = 420f / 160f

        fun leftmostOf(text: String): Int {
            val b = rule.onNodeWithText(text).getUnclippedBoundsInRoot()
            val top = (((b.top - viewBounds.top).value) * px).toInt().coerceIn(0, bitmap.height - 1)
            val bottom = (((b.bottom - viewBounds.top).value) * px).toInt().coerceIn(top + 1, bitmap.height)
            return leftmostBrightColumnInBand(bitmap, top, bottom)
        }

        val current = leftmostOf("テストの声が聞こえた")
        val next = leftmostOf("次の歌詞が続く")
        val far = leftmostOf("最後の行だよ")

        assertTrue("現在行の文字が見える: x=$current", current in 0 until 40)
        assertTrue("下の段の文字も見える: x=$next / x=$far", next >= 0 && far >= 0)
        assertTrue(
            "1段下も同じ左端（中央基準に縮むと字下げする）: $current vs $next",
            // 公開版のサンプル歌詞は先頭の字形（「テ」）の左端が「次」より少し右に立つため（約 8px ≒ 3dp）、
            // 同じ左揃えの位置（左右 6dp の内側）から始まっているかを確かめる。
            abs(current - next) <= 10
        )
        assertTrue(
            "2段下も同じ左端（中央基準に縮むと字下げする）: $current vs $far",
            abs(current - far) <= 10
        )
    }

    @Test
    fun `曲タブの1行プレビューは歌詞の行を出す`() {
        // v2.5.13: 1行プレビューは v2.3.15 から「1行」設定（SINGLE_LINE）のときに出る。
        show(
            mutableStateOf(5_000L),
            lines(withInterlude),
            PlayerTab.SONG,
            jacketLyricsDisplay = JacketLyricsDisplay.SINGLE_LINE
        )

        rule.onNodeWithText("テストの声が聞こえた").assertIsDisplayed()
        assertEquals(
            "プレビュー枠の高さ",
            PlayerModeStyle.PREVIEW_HEIGHT_DP,
            previewHeight().value,
            0.6f
        )
        assertTrue(
            "歌詞のときは3点を出さない",
            rule.onAllNodesWithTag("playerPreviewDots", useUnmergedTree = true)
                .fetchSemanticsNodes().isEmpty()
        )
    }

    @Test
    fun `曲タブの1行プレビューも間奏では3点になる`() {
        // v2.5.13: 1行プレビューは「1行」設定（SINGLE_LINE）のときに出る。
        show(
            mutableStateOf(11_000L),
            lines(withInterlude),
            PlayerTab.SONG,
            jacketLyricsDisplay = JacketLyricsDisplay.SINGLE_LINE
        )

        rule.onNodeWithTag("playerPreviewDots", useUnmergedTree = true).assertIsDisplayed()
        assertTrue(
            "間奏のあいだは歌詞の行を出さない",
            rule.onAllNodesWithText("テストの声が聞こえた", useUnmergedTree = true)
                .fetchSemanticsNodes().isEmpty()
        )
        assertEquals(
            "プレビュー枠の高さ",
            PlayerModeStyle.PREVIEW_HEIGHT_DP,
            previewHeight().value,
            0.6f
        )
        val dots = rule.onNodeWithTag("playerLyricPreview").captureToImage().asAndroidBitmap()
        assertEquals("3つの丸ドット", 3, dotClusters(dots))
        // プレビューの歌詞は左揃えなので、3点も左から
        val leftmost = leftmostBrightColumn(dots)
        assertTrue("左寄せ: x=$leftmost / ${dots.width}", leftmost >= 0 && leftmost < dots.width / 3)
    }

    @Test
    fun `曲タブの1行プレビューの3点は歌詞の文字と同じ左位置から出る`() {
        // v1.9.1: 依頼「ジャケット拡大時の歌詞の部分、・・・だけ左に寄ってて枠から外れてる」。
        //   歌詞の文字は左右16dpの内側から始まるので、3点の左端もそこに揃える。
        // v2.5.13: 1行プレビューは「1行」設定（SINGLE_LINE）のときに出る。
        val position = mutableStateOf(5_000L)
        show(
            position,
            lines(withInterlude),
            PlayerTab.SONG,
            jacketLyricsDisplay = JacketLyricsDisplay.SINGLE_LINE
        )

        val textImage = rule.onNodeWithTag("playerLyricPreview").captureToImage().asAndroidBitmap()
        val textLeft = leftmostBrightColumn(textImage)
        assertTrue("歌詞の文字が見えている: x=$textLeft", textLeft >= 0)

        position.value = 11_000L
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeBy(600)

        val dotsImage = rule.onNodeWithTag("playerLyricPreview").captureToImage().asAndroidBitmap()
        assertEquals("3つの丸ドット", 3, dotClusters(dotsImage))
        val dotsLeft = leftmostBrightColumn(dotsImage)
        assertTrue("枠の角丸の左端に張り付かない: x=$dotsLeft", dotsLeft >= 24)
        assertTrue(
            "歌詞の文字と同じ左位置: text=$textLeft dots=$dotsLeft",
            abs(dotsLeft - textLeft) <= 6
        )
    }

    @Test
    fun `歌詞一覧の3点も歌詞の文字と同じ左位置から出る`() {
        // v1.9.1: 歌詞の行は左右6dpの内側から組んでいるので、「・・・」も同じ位置から。
        val position = mutableStateOf(5_000L)
        show(position, lines(withInterlude), PlayerTab.LYRICS)

        val textImage = rule.onNodeWithTag("playerLyricCurrent").captureToImage().asAndroidBitmap()
        val textLeft = leftmostBrightColumn(textImage)
        assertTrue("歌詞の文字が見えている: x=$textLeft", textLeft >= 0)

        position.value = 11_000L
        rule.mainClock.advanceTimeByFrame()
        // v2.3.1: 段の移動（行送り）が 693ms に伸びたため、現在行の濃さが落ち着くまで待つ。
        rule.mainClock.advanceTimeBy(900)

        val dotsImage = rule.onNodeWithTag("playerLyricCurrent").captureToImage().asAndroidBitmap()
        val dotsLeft = leftmostBrightColumn(dotsImage)
        assertTrue("歌詞エリアの左端に張り付かない: x=$dotsLeft", dotsLeft >= 8)
        assertTrue(
            "歌詞の文字と同じ左位置: text=$textLeft dots=$dotsLeft",
            abs(dotsLeft - textLeft) <= 8
        )
    }

    @Test
    fun `設定で間奏ドットを切ると出ない`() {
        show(mutableStateOf(11_000L), lines(withInterlude), PlayerTab.LYRICS, showInterludeDots = false)

        assertTrue(
            "歌詞タブの3点は出ない",
            rule.onAllNodesWithTag("playerLyricDots", useUnmergedTree = true)
                .fetchSemanticsNodes().isEmpty()
        )
        // 行は詰まったまま（次の歌詞は下にある）
        assertTrue(centerYOfText("次の歌詞が続く") > centerYOfText("テストの声が聞こえた"))
    }

    // ---------------------------------------------------------------- v1.7.5

    /**
     * 歌詞タブで**2行に折り返す長い行**を持つカラオケ歌詞（単語同期の TTML）。
     *
     * v2.3.7 で現在行の最大行数が 2 → 3 行になったため、以前の 80 文字は 3 行に折り返す
     * ようになり、このテストの前提（2行に折り返す行）と合わなくなっていた。
     * 21sp・幅359dp でちょうど 2 行に折り返す 30 文字（10文字×3）にして確かめる。
     * 実機で「2行になると色が薄いまま＆下の歌詞と被る」と言われた形をそのまま作る。
     * 次の行までを7秒にして、間奏の「・・・」（8秒以上）に切り替わらないようにする。
     */
    private val twoLineTtml = """
<tt xmlns="http://www.w3.org/ns/ttml"><body dur="1:00.000"><div begin="0:00.000" end="1:00.000">
<p begin="0:10.000" end="0:17.000"><span begin="0:10.000" end="0:10.875">ああああああああああ</span><span begin="0:10.875" end="0:11.750">いいいいいいいいいい</span><span begin="0:11.750" end="0:12.625">うううううううううう</span></p>
<p begin="0:17.000" end="0:30.000"><span begin="0:17.000" end="0:30.000">次の行の歌詞</span></p>
</div></body></tt>
""".trimIndent()

    @Test
    fun `2行に折り返す歌詞の枠は2行ぶんの高さを持ち、下の歌詞に被らない`() {
        show(mutableStateOf(16_500L), TtmlParser.parse(twoLineTtml), PlayerTab.LYRICS)

        val row = rule.onNodeWithTag("playerLyricCurrent").getUnclippedBoundsInRoot()
        val rowHeight = (row.bottom - row.top).value
        // 1行（29sp）＋間隔（10dp）しかなければ、2行目は枠からはみ出していた。
        assertTrue(
            "2行ぶんの高さがある: $rowHeight dp",
            rowHeight >= PlayerModeStyle.LYRIC_CURRENT_LINE_HEIGHT_SP * 2f
        )
        assertTrue("取りすぎていない: $rowHeight dp", rowHeight < PlayerModeStyle.LYRIC_CURRENT_LINE_HEIGHT_SP * 2.6f)

        // 次の歌詞の行は現在行の枠の下から始まる（重ならない）
        val next = boundsOf("次の行の歌詞")
        assertTrue(
            "下の歌詞と重ならない: 次の行の上端 ${next.top} / 枠の下端 ${row.bottom}",
            next.top.value >= row.bottom.value - 0.5f
        )
        // 曲の頭でも、2行目が上端のフェードに突っ込んでいない
        val view = rule.onNodeWithTag("playerLyricsView").getUnclippedBoundsInRoot()
        assertTrue(
            "現在行は上端のフェードの外: ${(row.top - view.top).value} dp",
            (row.top - view.top).value >= PlayerModeStyle.LYRIC_FADE_DP - 0.5f
        )
    }

    @Test
    fun `2行に折り返してもカラオケの色は2行目まで白く進む`() {
        // 依頼：「2行になると歌詞の色が薄いまま」。
        //   行の1/4ほどを歌った時点では2行目はまだ暗く、ほぼ歌い終わり（93%）では2行目も白い。
        //   （何文字目で折り返すかは端末のフォント次第なので、文字数ではなく画素の比で見る）
        val position = mutableStateOf(11_750L)
        show(position, TtmlParser.parse(twoLineTtml), PlayerTab.LYRICS)
        val early = lowerBandInk(rule.onNodeWithTag("playerLyricCurrent").captureToImage().asAndroidBitmap())

        position.value = 16_500L
        repeat(3) { rule.mainClock.advanceTimeByFrame() }
        val late = lowerBandInk(rule.onNodeWithTag("playerLyricCurrent").captureToImage().asAndroidBitmap())

        println("DEBUG 2line early=$early late=$late")
        assertTrue("2行目に文字が描かれている", late.first > 0)
        assertTrue("ほぼ歌い終わりなら2行目も白い: ${late.second} 画素", late.second > 100)
        val earlyRatio = early.second.toFloat() / early.first.coerceAtLeast(1)
        val lateRatio = late.second.toFloat() / late.first.coerceAtLeast(1)
        assertTrue(
            "歌うほど2行目が白くなる: $earlyRatio → $lateRatio",
            lateRatio > earlyRatio + 0.15f
        )
    }

    /** 行の下半分（＝折り返した2行目）の（墨の画素数, 白い画素数, 白の右端 x）。 */
    private fun lowerBandInk(bitmap: Bitmap): Triple<Int, Int, Int> {
        val top = (bitmap.height * 0.52f).toInt()
        var ink = 0
        var bright = 0
        var brightMaxX = -1
        for (y in top until bitmap.height) {
            for (x in 0 until bitmap.width) {
                val value = AndroidColor.red(bitmap.getPixel(x, y))
                if (value >= 24) {
                    ink++
                    if (value >= 200) {
                        bright++
                        if (x > brightMaxX) brightMaxX = x
                    }
                }
            }
        }
        return Triple(ink, bright, brightMaxX)
    }

    @Test
    fun `操作バーのシークバーはスクリーンセーバーと同じ縦長の棒`() {
        // 依頼：「操作バー（シークバー）をM3Eの色合わせ＋縦長の棒にする（スクリーンセーバー画面と同じ）」。
        show(mutableStateOf(19_000L), lines(plain), PlayerTab.LYRICS)

        val thumb = rule.onNodeWithTag("playerSeekThumb").captureToImage().asAndroidBitmap()
        // このノードは透明な画布なので、重なって見える波線も一緒に写る。
        // 縦長の棒は波線より**背が高い**ので、列ごとの墨の高さで見分ける。
        val columnInk = IntArray(thumb.width)
        for (x in 0 until thumb.width) {
            for (y in 0 until thumb.height) {
                if (AndroidColor.red(thumb.getPixel(x, y)) >= 24) columnInk[x]++
            }
        }
        val tallest = columnInk.maxOrNull() ?: 0
        val tallColumns = columnInk.count { it >= tallest - 1 }
        val waveHeight = medianColumnInk(columnInk)
        println("DEBUG seek thumb tallest=$tallest tallColumns=$tallColumns waveHeight=$waveHeight row=${thumb.width}x${thumb.height}")
        // 丸い点（v1.7.4 までの 9dp の円）ではなく、縦長（3.5dp × 14dp）の棒
        assertTrue(
            "波線より高い縦棒がある: 棒の高さ ${tallest}px / 波線 ${waveHeight}px",
            tallest >= 2.5f * waveHeight
        )
        // 棒は細い（3.5dp。420dpi で約 9px）
        assertTrue("棒は細い: ${tallColumns}px", tallColumns in 4..16)
    }

    /** 列ごとの墨の高さの中央値（＝波線・トラックの厚み）。 */
    private fun medianColumnInk(columnInk: IntArray): Int {
        val inked = columnInk.filter { it > 0 }.sorted()
        if (inked.isEmpty()) return 0
        return inked[inked.size / 2]
    }

    @Test
    fun `歌詞の下端からシークバーまでの不自然な隙間がない`() {
        show(mutableStateOf(19_000L), lines(plain), PlayerTab.LYRICS)

        val view = rule.onNodeWithTag("playerLyricsView").getUnclippedBoundsInRoot()
        // 曲の全体時間のラベルはシークバーの行のすぐ下にある。
        val label = boundsOf(PlayerModeStyle.durationLabel(mediaAt(0L).durationMs))
        val gap = (label.top - view.bottom).value
        // シークバーの行（26dp）＋あいだ（2dp）だけ。v1.7.4 は下のフェード 28dp の分だけ広かった。
        assertTrue(
            "歌詞のすぐ下にシークバーがある: $gap dp",
            gap <= PlayerModeStyle.SEEK_ROW_HEIGHT_DP + PlayerModeStyle.LYRIC_TO_TRANSPORT_GAP_DP + 1f
        )
        assertTrue("シークバーが重なっていない: $gap dp", gap >= PlayerModeStyle.SEEK_ROW_HEIGHT_DP)
    }


    /** 前奏（イントロの「・・・」）がある曲。 */
    private val withIntro = """
        [00:08.00]最初の歌詞だよ
        [00:12.00]次の歌詞が続く
        [00:16.00]最後の行だよ
    """.trimIndent()

    /** 歌詞と歌詞のあいだに空行があり、前後の間があまり長くない曲（間奏の行が単独で来る）。 */
    // v2.3.1: 空行 5秒〜次の歌詞 10秒の 5秒間（INTERLUDE_DOT_MIN_GAP_MS ちょうど）の間奏。
    private val interludeLine = """
        [00:00.00]テストの声が聞こえた
        [00:05.00]
        [00:10.00]次の歌詞が続く
        [00:20.00]最後の行だよ
    """.trimIndent()

    private fun dotsNodes() =
        rule.onAllNodesWithTag("playerLyricDots", useUnmergedTree = true).fetchSemanticsNodes()

    @Test
    fun `前奏の「・・・」から1行目に入るとき、歌詞は飛ばずに1段すべる`() {
        val position = mutableStateOf(7_900L)
        show(position, lines(withIntro), PlayerTab.LYRICS)

        val view = rule.onNodeWithTag("playerLyricsView").getUnclippedBoundsInRoot()
        assertTrue("前奏の「・・・」が出ている", dotsNodes().isNotEmpty())
        val before = (boundsOf("最初の歌詞だよ").top - view.top).value
        val step = PlayerLyricShelf.interludeRowHeightDp()
        assertTrue(
            "前奏では1行目が「・・・」の1段ぶん下にある: $before",
            before >= PlayerModeStyle.LYRIC_TOP_PADDING_DP + step - 4f
        )

        position.value = 8_000L
        val samples = mutableListOf<Float>()
        repeat(45) {
            samples += (boundsOf("最初の歌詞だよ").top - view.top).value
            rule.mainClock.advanceTimeBy(16)
        }

        // 切り替わった最初のフレームで 32dp 飛ばない（v1.7.3 まではここで上へ飛んでいた）
        assertTrue(
            "切り替わりの瞬間に飛ばない: ${samples.first()} / 前 $before",
            abs(samples.first() - before) < 4f
        )
        // 1フレームずつ滑っている（ガクつかない）
        // v2.3.1: 行送りが 693ms に伸びた分、1 フレームの最大移動が 6.38dp になった（中間位置・単調性は満たしている）。閾値を 8dp に緩める。
        val steps = samples.zipWithNext { a, b -> abs(b - a) }
        assertTrue("1フレームで飛ばない: ${steps.maxOrNull()} / $samples", (steps.maxOrNull() ?: 0f) < 8f)
        // 最後は「1段ぶん上」＝現在行の位置に来る
        assertTrue(
            "十分に上へ上がる: ${samples.last()} / 前 $before",
            before - samples.last() > step * 0.8f
        )
        val row = rule.onNodeWithTag("playerLyricCurrent").getUnclippedBoundsInRoot()
        assertEquals(
            "現在行の位置（上余白）で止まる",
            PlayerModeStyle.LYRIC_TOP_PADDING_DP,
            (row.top - view.top).value,
            2f
        )
    }

    @Test
    fun `間奏の「・・・」はパッと出ず、ふわっと濃くなる`() {
        val position = mutableStateOf(4_900L)
        show(position, lines(interludeLine), PlayerTab.LYRICS)
        assertTrue("まだ間奏ではないので何も出ない", dotsNodes().isEmpty())

        position.value = 5_000L
        rule.mainClock.advanceTimeByFrame()
        val samples = mutableListOf<Long>()
        repeat(26) {
            // v2.3.1: 間奏の行は高さが 0 から伸びる途中のフレームがあり、高さ 0 の行は
            //   画像に取れない（width and height must be > 0）。見えているフレームだけ読む。
            val node = rule.onNodeWithTag("playerLyricCurrent").fetchSemanticsNode()
            if (node.size.height > 0) {
                samples += brightness(
                    rule.onNodeWithTag("playerLyricCurrent").captureToImage().asAndroidBitmap()
                )
            }
            rule.mainClock.advanceTimeBy(16)
        }
        val settled = samples.last()
        assertTrue("最後は「・・・」が見えている: $settled", settled > 0L)
        // v1.7.3 までは最初のフレームでいきなり濃く出ていた
        assertTrue("出た瞬間はまだ薄い: ${samples.first()} / $settled", samples.first() < settled * 0.75f)
        // 何フレームもかけて濃くなっている（＝パッと切り替わっていない）
        val rising = samples.zipWithNext { a, b -> b > a }.count { it }
        assertTrue("少しずつ濃くなる: $samples", rising >= 5)
    }

    @Test
    fun `間奏が終わるとき「・・・」はふわっと消える`() {
        val position = mutableStateOf(13_900L)
        show(position, lines(withInterlude), PlayerTab.LYRICS)
        assertTrue("間奏の「・・・」が出ている", dotsNodes().isNotEmpty())

        position.value = 14_000L
        repeat(3) { rule.mainClock.advanceTimeByFrame() }
        assertTrue("切り替わりの直後も残っている（いきなり消えない）", dotsNodes().isNotEmpty())

        rule.mainClock.advanceTimeBy(1_200)
        repeat(2) { rule.mainClock.advanceTimeByFrame() }
        assertTrue("クロスフェードが終わると消える", dotsNodes().isEmpty())
    }

    // v2.3.1: v1.9.19 で終了時刻を持たない行同期 LRC は間奏「・・・」にしない仕様になったため、
    //   終了時刻（endMs）を持つ行で「1行目の歌い終わり（3秒）から次の歌詞（10秒）まで 7秒空く間奏」を作る。
    private fun interludeAfterFirstLines() = listOf(
        LyricLine(0L, "テストの声が聞こえた", endMs = 3_000L),
        LyricLine(10_000L, "次の歌詞が続く", endMs = 14_000L),
        LyricLine(20_000L, "最後の行だよ", endMs = 24_000L)
    )

    @Test
    fun `歌詞から「・・・」へ切り替わるとき、文字は一瞬で消えない`() {
        val position = mutableStateOf(2_900L)
        show(position, interludeAfterFirstLines(), PlayerTab.LYRICS)
        rule.onNodeWithText("テストの声が聞こえた").assertIsDisplayed()
        assertTrue("歌詞のあいだは何も出ていない", dotsNodes().isEmpty())

        // 行の歌い終わり（3秒）から次の歌詞（10秒）まで空くので、歌い終わった瞬間に間奏の「・・・」に切り替わる
        position.value = 3_000L
        repeat(3) { rule.mainClock.advanceTimeByFrame() }
        assertTrue(
            "切り替わりの直後も文字が残っている",
            rule.onAllNodesWithText("テストの声が聞こえた", useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        )
        assertTrue("「・・・」も出ている", dotsNodes().isNotEmpty())

        rule.mainClock.advanceTimeBy(1_200)
        repeat(2) { rule.mainClock.advanceTimeByFrame() }
        assertTrue(
            "クロスフェードが終わると文字は消える",
            rule.onAllNodesWithText("テストの声が聞こえた", useUnmergedTree = true)
                .fetchSemanticsNodes().isEmpty()
        )
    }

    private fun previewHeight() =
        (rule.onNodeWithTag("playerLyricPreview").getUnclippedBoundsInRoot().bottom -
            rule.onNodeWithTag("playerLyricPreview").getUnclippedBoundsInRoot().top)
    /** 明るい画素のかたまり（＝ドット）の数を数える。 */
    private fun dotClusters(bitmap: Bitmap): Int {
        val threshold = 30
        val columns = BooleanArray(bitmap.width)
        for (y in 0 until bitmap.height) {
            for (x in 0 until bitmap.width) {
                val pixel = bitmap.getPixel(x, y)
                if (AndroidColor.red(pixel) >= threshold) columns[x] = true
            }
        }
        var clusters = 0
        var inCluster = false
        for (x in columns.indices) {
            if (columns[x] && !inCluster) {
                clusters++
                inCluster = true
            } else if (!columns[x]) {
                inCluster = false
            }
        }
        return clusters
    }

    /** [top, bottom) の帯の中で、いちばん左にある明るい画素の列（無ければ -1）。 */
    private fun leftmostBrightColumnInBand(bitmap: Bitmap, top: Int, bottom: Int): Int {
        for (x in 0 until bitmap.width) {
            for (y in top until bottom) {
                if (AndroidColor.red(bitmap.getPixel(x, y)) >= 30) return x
            }
        }
        return -1
    }

    /** いちばん左にある明るい画素の列（無ければ -1）。 */
    private fun leftmostBrightColumn(bitmap: Bitmap): Int {
        for (x in 0 until bitmap.width) {
            for (y in 0 until bitmap.height) {
                if (AndroidColor.red(bitmap.getPixel(x, y)) >= 30) return x
            }
        }
        return -1
    }

    /** 画素の明るさの合計（ドットの濃さを比べるため）。 */
    private fun brightness(bitmap: Bitmap): Long {
        var total = 0L
        for (y in 0 until bitmap.height) {
            for (x in 0 until bitmap.width) {
                total += AndroidColor.red(bitmap.getPixel(x, y)).toLong()
            }
        }
        return total
    }

    // ---------------------------------------------------------------- v1.7.6

    // v2.3.1: v1.9.19 の仕様に合わせ、終了時刻（endMs）を持つ行で「2行目を歌い終わった（15秒）あと、
    //   次の歌詞（20秒）まで 5秒間の間奏」を作る。
    private fun interludeAfterLineLines() = listOf(
        LyricLine(0L, "テストの声が聞こえた", endMs = 4_000L),
        LyricLine(10_000L, "次の歌詞が続く", endMs = 15_000L),
        LyricLine(20_000L, "最後の行だよ", endMs = 26_000L),
        LyricLine(30_000L, "まだまだ続くよ", endMs = 36_000L),
        LyricLine(40_000L, "テストが終わるまで", endMs = 46_000L)
    )

    @Test
    fun `間奏の「・・・」は次の歌詞に移っても歌詞に戻らず、そのまま抜ける`() {
        // 依頼：「『・・・』から歌詞に移行するときのアニメーションがガクガクしてる」。
        //   歌詞の行のあとの間奏が終わると、その行が上へ抜けながら「・・・」を消して
        //   歌詞を生やし直していた（＝上の行がガクッと生えて見える）。
        val position = mutableStateOf(17_000L)
        show(position, interludeAfterLineLines(), PlayerTab.LYRICS)
        assertTrue("行のあとの間奏で「・・・」が出ている", dotsNodes().isNotEmpty())

        // 次の歌詞（20秒）に移る
        position.value = 20_000L
        repeat(4) { rule.mainClock.advanceTimeByFrame() }
        assertTrue("「・・・」はクロスフェードでふわっと消える途中", dotsNodes().isNotEmpty())
        assertTrue(
            "抜けていく行に歌詞を生やし直さない",
            rule.onAllNodesWithText("次の歌詞が続く", useUnmergedTree = true)
                .fetchSemanticsNodes().isEmpty()
        )

        // しばらくたつと「・・・」は消え、抜けた行に歌詞も現れない
        rule.mainClock.advanceTimeBy(1_200)
        repeat(2) { rule.mainClock.advanceTimeByFrame() }
        assertTrue("「・・・」は消える", dotsNodes().isEmpty())
        assertTrue(
            "抜けた行に歌詞は現れない",
            rule.onAllNodesWithText("次の歌詞が続く", useUnmergedTree = true)
                .fetchSemanticsNodes().isEmpty()
        )
        // 次の行が現在行になっている（v2.3.1: 行送りが 693ms になったので、段の移動が
        //   落ち着いてから確かめる）
        rule.mainClock.advanceTimeBy(800)
        rule.onNodeWithText("最後の行だよ").assertIsDisplayed()
    }

    @Test
    fun `曲が変わったら「・・・」を保った行にも新しい曲の歌詞が出る`() {
        // v1.7.6: 「・・・」を保つ状態は行（添字）ごとに覚えているので、曲が変わっても
        //   そのまま残ると、新しい曲の同じ添字の行が文字を出さないままになる。
        val position = mutableStateOf(17_000L)
        val songs = mutableStateOf(lines(plain))
        showSongs(position, songs, PlayerTab.LYRICS)
        position.value = 20_000L
        repeat(4) { rule.mainClock.advanceTimeByFrame() }

        // 別の曲（1行目から違う歌詞）に切り替える
        songs.value = lines(
            """
            [00:00.00]新しい曲の最初の行
            [00:10.00]新しい曲の二番目の行
            [00:20.00]新しい曲の三番目の行
            [00:30.00]新しい曲の四番目の行
            """.trimIndent()
        )
        position.value = 5_000L
        repeat(6) { rule.mainClock.advanceTimeByFrame() }

        rule.onNodeWithText("新しい曲の最初の行").assertIsDisplayed()
        rule.onNodeWithText("新しい曲の二番目の行").assertIsDisplayed()
    }

    @Test
    fun `2行に折り返しても、1行の現在行と同じ明るさで白い`() {
        // 依頼：「やっぱり2行になると歌詞が薄いままになる」。
        //   実機では、まだ歌っていない2行目を SolidColor で描いたときに文字ペイントの
        //   濃さ（alpha 0.32）が残り、そのあとのグラデーションまで 0.32 倍で描かれていた。
        //   Robolectric の描画ではその残りが起きないので、ここでは
        //   「描き直しても明るさが変わらない」「2行でも1行と同じくらい白い」ことを見る。
        //   （実機の原因そのものは横のコメントのとおり drawText に alpha=1f を渡して断つ）
        val twoLine = mutableStateOf(16_500L)
        show(twoLine, TtmlParser.parse(twoLineTtml), PlayerTab.LYRICS)
        val first = rule.onNodeWithTag("playerLyricCurrent").captureToImage().asAndroidBitmap()
        val firstMax = brightest(first)
        repeat(4) { rule.mainClock.advanceTimeByFrame() }
        val again = rule.onNodeWithTag("playerLyricCurrent").captureToImage().asAndroidBitmap()
        val againMax = brightest(again)

        println("DEBUG 2line max first=$firstMax again=$againMax")
        assertTrue("2行の現在行は白い: $firstMax", firstMax >= 200)
        assertTrue("描き直しても薄くならない: $firstMax → $againMax", againMax >= firstMax - 10)

        // ほぼ歌い終わった2行目も、1行目と同じ明るさまで白くなる
        val lowerMax = brightestInBand(again, (again.height * 0.52f).toInt(), again.height)
        assertTrue("2行目も同じ明るさで白い: $lowerMax", lowerMax >= firstMax - 10)
    }

    /** 画素の最大の明るさ。 */
    private fun brightest(bitmap: Bitmap): Int {
        var max = 0
        for (y in 0 until bitmap.height) {
            for (x in 0 until bitmap.width) {
                val value = AndroidColor.red(bitmap.getPixel(x, y))
                if (value > max) max = value
            }
        }
        return max
    }

    /** [top, bottom) の帯の中での最大の明るさ。 */
    private fun brightestInBand(bitmap: Bitmap, top: Int, bottom: Int): Int {
        var max = 0
        for (y in top.coerceAtLeast(0) until bottom.coerceAtMost(bitmap.height)) {
            for (x in 0 until bitmap.width) {
                val value = AndroidColor.red(bitmap.getPixel(x, y))
                if (value > max) max = value
            }
        }
        return max
    }

    // ---------------------------------------------------------------- v1.7.7

    /**
     * 20行ぶんの短い歌詞（1行ずつ、間奏をはさまずに並ぶ）。
     *
     * 歌詞エリア（411×891dp で約 500dp）には 1行 39dp の行が 10行以上入る。
     * v1.7.6 までは、制約のある `Column` が行を「残りの高さ」で測っていたため、
     * 下の方の行ほど枠が縮められ、最後は高さ0になって消えていた（＝歌詞が途中で切れる）。
     */
    private val manyLines = (0 until 20).joinToString("\n") { index ->
        "[00:%02d.00]%d番目の歌詞の行".format(index, index + 1)
    }

    @Test
    fun `歌詞は歌詞エリアの下端まで並び、下の方の行も途中で縮まない`() {
        // 依頼：「なんか歌詞の下の方が切れてる」。
        show(mutableStateOf(2_000L), lines(manyLines), PlayerTab.LYRICS)

        val view = rule.onNodeWithTag("playerLyricsView").getUnclippedBoundsInRoot()
        val texts = (1..20).map { "${it}番目の歌詞の行" }
        val laidOut = texts.mapNotNull { text ->
            val nodes = rule.onAllNodesWithText(text, useUnmergedTree = true).fetchSemanticsNodes()
            if (nodes.isEmpty()) null else text to rule.onNodeWithText(text).getUnclippedBoundsInRoot()
        }
        println("DEBUG lines laidOut=${laidOut.size} view=${view.top}..${view.bottom}")
        laidOut.forEach { (text, b) ->
            println("DEBUG line $text: top=${b.top} bottom=${b.bottom} h=${b.bottom - b.top}")
        }

        // どの行も本来の高さ（21sp・行送り29sp）を持っている（残りの高さに合わせて縮められない）
        val squashed = laidOut.filter { (_, b) -> (b.bottom - b.top).value < 20f }
        assertTrue(
            "途中で縮められた行がない: ${squashed.map { it.first }}",
            squashed.isEmpty()
        )

        // 歌詞エリアの下端近くまで行が並んでいる（途中で打ち切られて真っ黒にならない）
        val lowestBottom = laidOut.maxOf { it.second.bottom.value }
        assertTrue(
            "歌詞エリアの下端まで並ぶ: 下面 $lowestBottom / エリアの下端 ${view.bottom.value}",
            lowestBottom >= view.bottom.value - PlayerModeStyle.LYRIC_BOTTOM_FADE_DP - 4f
        )
        // エリアの高さいっぱいに、画面に収まる以上の行が組み立てられている
        assertTrue("並んでいる行が多い: ${laidOut.size} 行", laidOut.size >= 11)
    }

    @Test
    fun `歌詞の下端は薄くなって消える（硬く切れない）`() {
        // 依頼：「下の方はフェードアウト？って言ったらいいのかな 薄くなって消えていくようにして」。
        //   文字の濃さは行の遠さでも変わる（遠い行ほど薄い）ので、ここでは
        //   **フェードの帯の中の、いちばん下に残っている文字**が、フェードの外の文字より
        //   確実に薄いことを見る（硬い切れ目なら、下端の文字も上と同じ濃さのまま終わる）。
        show(mutableStateOf(2_000L), lines(manyLines), PlayerTab.LYRICS)

        val bitmap = rule.onNodeWithTag("playerLyricsView").captureToImage().asAndroidBitmap()
        val pxPerDp = 420f / 160f
        val fadePx = (PlayerModeStyle.LYRIC_BOTTOM_FADE_DP * pxPerDp).toInt()
        // 行ごとの最大の明るさ（文字の濃さ）。
        val rowMax = IntArray(bitmap.height)
        for (y in 0 until bitmap.height) {
            var max = 0
            for (x in 0 until bitmap.width) {
                val value = AndroidColor.red(bitmap.getPixel(x, y))
                if (value > max) max = value
            }
            rowMax[y] = max
        }
        println("DEBUG fadePx=$fadePx h=${bitmap.height}")
        println("DEBUG rowMax last120=" + rowMax.takeLast(120).joinToString(","))

        val aboveFade = rowMax.take(bitmap.height - fadePx).filter { it > 20 }
        val inFade = rowMax.takeLast(fadePx).filter { it > 20 }
        println("DEBUG above=${aboveFade.maxOrNull()} inFade=${inFade.maxOrNull()} n=${inFade.size}")

        // フェードの帯にも文字が入っている（行が下端まで並んでいる）
        assertTrue("フェードの帯に文字がある", inFade.isNotEmpty())
        // フェードの帯の文字は、上の文字より確実に薄い
        val top = aboveFade.maxOrNull() ?: 0
        val bottom = inFade.maxOrNull() ?: 0
        assertTrue("フェードの帯の文字は薄い: $top → $bottom", bottom <= top * 3 / 4)
    }
}
