package com.umeonigiri.chargescreensaver.ui

import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.umeonigiri.chargescreensaver.lyrics.LyricLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.7.2: 歌詞タブの「1段ずれ」と「一番上から並べる」の計算のテスト。
 *
 * 本人の実機フィードバック：
 *  - 「段の切り替えがガクつく」→ 文字を組み直さず、位置・拡大・濃さだけで動かす
 *  - 「歌詞は真ん中じゃなくて一番上から」「途中から5行くらいしか出ない」
 *  - 「『・・・』は間奏の時だけ」「左寄せにして」
 */
class PlayerLyricShelfTest {

    private val gap = PlayerModeStyle.LYRIC_LINE_GAP_DP
    private val oneLine = PlayerModeStyle.LYRIC_CURRENT_LINE_HEIGHT_SP + gap

    @Test
    fun `1行の高さは文字の高さと行間を足したもの`() {
        assertEquals(
            PlayerModeStyle.LYRIC_CURRENT_LINE_HEIGHT_SP + PlayerModeStyle.LYRIC_LINE_GAP_DP,
            PlayerLyricShelf.rowHeightDp(PlayerModeStyle.LYRIC_CURRENT_LINE_HEIGHT_SP),
            0.001f
        )
        // 2行に折り返す行は、その高さぶんだけ高くなる（重ならない）
        assertEquals(
            oneLine + PlayerModeStyle.LYRIC_CURRENT_LINE_HEIGHT_SP,
            PlayerLyricShelf.rowHeightDp(PlayerModeStyle.LYRIC_CURRENT_LINE_HEIGHT_SP * 2f),
            0.001f
        )
        // 文字が測れなかったときも行間は確保する（行が潰れない）
        assertEquals(gap, PlayerLyricShelf.rowHeightDp(0f), 0.001f)
        assertEquals(gap, PlayerLyricShelf.rowHeightDp(Float.NaN), 0.001f)
    }

    @Test
    fun `間奏の行は歌詞1行より低い（詰めて並べても空きが広がらない）`() {
        val interlude = PlayerLyricShelf.interludeRowHeightDp()
        assertTrue("歌詞1行より低い: $interlude < $oneLine", interlude < oneLine)
        assertTrue(
            "「・・・」の高さは収まる",
            interlude >= PlayerModeStyle.LYRIC_INTERLUDE_ROW_DP
        )
    }

    @Test
    fun `下に並べる行数は歌詞エリアの高さいっぱいを埋める`() {
        val rows = PlayerLyricShelf.rowsBelowCount(400f, oneLine)
        assertTrue("400dp を埋められる: $rows 行", rows * oneLine >= 400f)
        assertTrue("取りすぎない: $rows 行", rows <= PlayerLyricShelf.MAX_ROWS)
        // 高さが分からない・0でも落ちない
        assertEquals(PlayerLyricShelf.MAX_ROWS, PlayerLyricShelf.rowsBelowCount(0f, oneLine))
        assertEquals(PlayerLyricShelf.MAX_ROWS, PlayerLyricShelf.rowsBelowCount(400f, 0f))
    }

    @Test
    fun `表示する範囲は現在行より下を多めに取り、端で止まる`() {
        // 現在行の上は2行だけ残す（動きの途中で上へ抜ける行を消さない）
        assertEquals(2..7, PlayerLyricShelf.visibleRange(20, 4, below = 3))
        // 先頭では上へはみ出さない
        assertEquals(0..3, PlayerLyricShelf.visibleRange(20, 0, below = 3))
        // 末尾では下へはみ出さない
        assertEquals(17..19, PlayerLyricShelf.visibleRange(20, 19, below = 5))
        assertEquals(IntRange.EMPTY, PlayerLyricShelf.visibleRange(0, 0, below = 5))
        // 前奏（-1）では、間奏の枠として -1 も含める
        assertEquals(-1..2, PlayerLyricShelf.visibleRange(20, -1, below = 3))
    }

    @Test
    fun `行の上端は積み上げた高さで決まり、途中も一定の速さで動く`() {
        val heights = floatArrayOf(oneLine, oneLine, oneLine, oneLine * 2f)
        val offsets = PlayerLyricShelf.offsetsPx(heights, density = 1f)
        assertEquals(0f, offsets[0], 0.001f)
        assertEquals(oneLine, offsets[1], 0.001f)
        assertEquals(oneLine * 2f, offsets[2], 0.001f)
        assertEquals(oneLine * 3f, offsets[3], 0.001f)
        assertEquals(oneLine * 5f, offsets[4], 0.001f)

        // 現在行がちょうど3行目なら、その上端
        assertEquals(
            oneLine * 2f,
            PlayerLyricShelf.anchorOffsetPx(offsets, firstIndex = 0, slideIndex = 2f),
            0.001f
        )
        // 途中は2つの行のあいだを等速で
        assertEquals(
            oneLine * 1.5f,
            PlayerLyricShelf.anchorOffsetPx(offsets, firstIndex = 0, slideIndex = 1.5f),
            0.301f
        )
        // 2行の歌詞のあいだも、その行の高さぶん動く（重ならない）
        assertEquals(
            oneLine * 2.5f,
            PlayerLyricShelf.anchorOffsetPx(offsets, firstIndex = 0, slideIndex = 2.5f),
            0.301f
        )
        // 先頭・末尾より外は端で止まる
        assertEquals(0f, PlayerLyricShelf.anchorOffsetPx(offsets, 0, -3f), 0.001f)
        assertEquals(oneLine * 3f, PlayerLyricShelf.anchorOffsetPx(offsets, 0, 99f), 0.001f)
    }

    @Test
    fun `列の先頭が範囲の途中でも、現在行の上端が上余白に来る`() {
        val heights = FloatArray(5) { oneLine }
        val offsets = PlayerLyricShelf.offsetsPx(heights, density = 1f)
        // 5行目から並べ始め（firstIndex = 5）、現在行が6行目
        val translation = PlayerLyricShelf.translationPx(
            offsetsPx = offsets,
            firstIndex = 5,
            slideIndex = 6f,
            topPaddingPx = 6f
        )
        assertEquals(6f - oneLine, translation, 0.001f)
        // 行6の上端 = 6f に来る
        assertEquals(6f, offsets[1] + translation, 0.001f)
    }

    @Test
    fun `濃さは現在行1から、前後の行へ滑らかに変わる`() {
        val past = PlayerModeStyle.LYRIC_PAST_ALPHA
        val future = PlayerModeStyle.LYRIC_FUTURE_ALPHA
        assertEquals(1f, PlayerLyricShelf.rowAlpha(0f), 0.001f)
        assertEquals(past, PlayerLyricShelf.rowAlpha(-1f), 0.001f)
        assertEquals(future, PlayerLyricShelf.rowAlpha(1f), 0.001f)
        assertEquals(past, PlayerLyricShelf.rowAlpha(-3f), 0.001f)
        assertEquals(future, PlayerLyricShelf.rowAlpha(4f), 0.001f)
        val midPast = PlayerLyricShelf.rowAlpha(-0.5f)
        assertTrue("歌い終わり側の途中: $midPast", midPast > past && midPast < 1f)
        val midFuture = PlayerLyricShelf.rowAlpha(0.5f)
        assertTrue("これから側の途中: $midFuture", midFuture < 1f && midFuture > future)
        var previous = PlayerLyricShelf.rowAlpha(0f)
        for (step in 1..10) {
            val value = PlayerLyricShelf.rowAlpha(step / 10f)
            assertTrue("距離 ${step / 10f} で薄くなる: $value <= $previous", value <= previous + 0.0001f)
            previous = value
        }
    }

    @Test
    fun `大きさは現在行1から、1段離れると前後の行の大きさへ`() {
        val near = PlayerLyricShelf.neighborScale()
        assertEquals(
            PlayerModeStyle.LYRIC_NEIGHBOR_FONT_SIZE_SP / PlayerModeStyle.LYRIC_CURRENT_FONT_SIZE_SP,
            near,
            0.001f
        )
        assertEquals(1f, PlayerLyricShelf.rowScale(0f), 0.001f)
        assertEquals(near, PlayerLyricShelf.rowScale(1f), 0.001f)
        assertEquals(near, PlayerLyricShelf.rowScale(-2f), 0.001f)
        val mid = PlayerLyricShelf.rowScale(0.5f)
        assertTrue("途中の大きさ: $mid", mid < 1f && mid > near)
        // 1段離れたら、それ以上は縮まない（行の高さは変えない）
        assertEquals(near, PlayerLyricShelf.rowScale(4f), 0.001f)
    }

    @Test
    fun `今っぽさは現在行で1、1段離れると0`() {
        assertEquals(1f, PlayerLyricShelf.currentness(0f), 0.001f)
        assertEquals(0.5f, PlayerLyricShelf.currentness(-0.5f), 0.001f)
        assertEquals(0f, PlayerLyricShelf.currentness(1f), 0.001f)
        assertEquals(0f, PlayerLyricShelf.currentness(Float.NaN), 0.001f)
    }

    @Test
    fun `歌詞ではなく間奏として扱う行`() {
        assertTrue("空行", PlayerLyricShelf.isInterludeText(""))
        assertTrue("空白だけ", PlayerLyricShelf.isInterludeText("   "))
        assertTrue("音符", PlayerLyricShelf.isInterludeText("♪"))
        assertTrue("3点", PlayerLyricShelf.isInterludeText("・・・"))
        assertTrue("中黒", PlayerLyricShelf.isInterludeText("・・"))
        assertTrue("ピリオド", PlayerLyricShelf.isInterludeText(". . ."))
        assertTrue("省略記号", PlayerLyricShelf.isInterludeText("…"))
        assertFalse("ふつうの歌詞", PlayerLyricShelf.isInterludeText("足音がする"))
        assertFalse("音符から始まる歌詞", PlayerLyricShelf.isInterludeText("♪ラララ"))
        assertFalse("英語の歌詞", PlayerLyricShelf.isInterludeText("You shine, yes, shine"))
    }

    @Test
    fun `間奏の3点は、いまその間奏に入っているときだけ出す`() {
        assertTrue(PlayerLyricShelf.showsAnimatedDots(isCurrent = true, positionIsInterlude = true))
        // 歌詞を歌っているあいだは、前後の間奏の行に何も出さない（v1.7.2）
        assertFalse(PlayerLyricShelf.showsAnimatedDots(isCurrent = false, positionIsInterlude = true))
        assertFalse(PlayerLyricShelf.showsAnimatedDots(isCurrent = true, positionIsInterlude = false))
        assertFalse(PlayerLyricShelf.showsAnimatedDots(isCurrent = false, positionIsInterlude = false))
    }

    @Test
    fun `歌詞の行は、その間奏に入ったところで「・・・」に切り替わる`() {
        // ふだんは文字を出す
        assertTrue(PlayerLyricShelf.showsText(isCurrent = true, positionIsInterlude = false, isText = true))
        assertTrue(PlayerLyricShelf.showsText(isCurrent = false, positionIsInterlude = false, isText = true))
        // いまその行のあとの間奏に入ったら、文字ではなく3点
        assertFalse(PlayerLyricShelf.showsText(isCurrent = true, positionIsInterlude = true, isText = true))
        assertTrue(PlayerLyricShelf.showsText(isCurrent = false, positionIsInterlude = true, isText = true))
        // 文字の無い行は、いつも文字を出さない
        assertFalse(PlayerLyricShelf.showsText(isCurrent = false, positionIsInterlude = false, isText = false))
    }

    @Test
    fun `歌詞が左揃えなら3点も左寄せ`() {
        assertTrue(PlayerLyricShelf.dotsStartAligned(TextAlign.Start))
        assertFalse(PlayerLyricShelf.dotsStartAligned(TextAlign.Center))
    }

    @Test
    fun `左揃えの歌詞は左端を基準に縮める`() {
        // v1.7.3: 中央基準のままだと、縮んだ前後の行だけ左端が右へずれて字下げして見えた
        val start = PlayerLyricShelf.rowTransformOrigin(TextAlign.Start)
        assertEquals(0f, start.pivotFractionX, 0.001f)
        assertEquals(0.5f, start.pivotFractionY, 0.001f)
        assertEquals("行の真ん中で縦に縮む", 0.5f, start.pivotFractionY, 0.001f)

        // 中央揃えのときは今までどおり中央基準
        assertEquals(TransformOrigin.Center, PlayerLyricShelf.rowTransformOrigin(TextAlign.Center))
    }

    // ---------------------------------------------------------------- v1.7.4

    @Test
    fun `歌詞と「・・・」のクロスフェードは0_75倍速で行う`() {
        // 240ms の基準時間が 4/3 倍（約320ms）になる
        assertEquals(320, PlayerLyricShelf.interludeCrossfadeMillis())
        assertTrue(
            "人の目に追える長さ",
            PlayerLyricShelf.interludeCrossfadeMillis() in 200..500
        )
    }

    @Test
    fun `「・・・」は少し縮んだ所から伸びながら現れる`() {
        assertEquals(PlayerLyricShelf.DOTS_HIDDEN_SCALE, PlayerLyricShelf.dotsScale(0f), 0.001f)
        assertEquals(1f, PlayerLyricShelf.dotsScale(1f), 0.001f)
        val mid = PlayerLyricShelf.dotsScale(0.5f)
        assertTrue("途中はそのあいだ: $mid", mid > PlayerLyricShelf.DOTS_HIDDEN_SCALE && mid < 1f)
        // 少しだけ縮む（見た目が飛ばない程度）
        assertTrue(
            "縮みすぎない: ${PlayerLyricShelf.DOTS_HIDDEN_SCALE}",
            PlayerLyricShelf.DOTS_HIDDEN_SCALE >= 0.85f && PlayerLyricShelf.DOTS_HIDDEN_SCALE < 1f
        )
        // 範囲外・NaN でも落ちない
        assertEquals(PlayerLyricShelf.DOTS_HIDDEN_SCALE, PlayerLyricShelf.dotsScale(-1f), 0.001f)
        assertEquals(1f, PlayerLyricShelf.dotsScale(3f), 0.001f)
        assertEquals(1f, PlayerLyricShelf.dotsScale(Float.NaN), 0.001f)
    }

    @Test
    fun `前奏を「・・・」にする曲かを歌詞から決める`() {
        // 最初の歌詞が2秒より先なら、そこまでがイントロの間奏
        assertTrue(PlayerLyricShelf.hasIntroInterlude(linesWith(firstLineMs = 8_000L)))
        assertTrue(PlayerLyricShelf.hasIntroInterlude(linesWith(firstLineMs = 2_000L)))
        assertFalse(PlayerLyricShelf.hasIntroInterlude(linesWith(firstLineMs = 1_999L)))
        assertFalse(PlayerLyricShelf.hasIntroInterlude(linesWith(firstLineMs = 0L)))
        // 先頭の空行は数えず、最初の「歌詞」で決める
        val withBlankFirst = listOf(
            LyricLine(timeMs = 0L, text = ""),
            LyricLine(timeMs = 5_000L, text = "最初の歌詞")
        )
        assertTrue(PlayerLyricShelf.hasIntroInterlude(withBlankFirst))
        // 歌詞が全然無ければ前奏の枠は作らない
        assertFalse(PlayerLyricShelf.hasIntroInterlude(emptyList()))
        assertFalse(PlayerLyricShelf.hasIntroInterlude(listOf(LyricLine(0L, ""))))
    }

    private fun linesWith(firstLineMs: Long): List<LyricLine> = listOf(
        LyricLine(timeMs = firstLineMs, text = "最初の歌詞"),
        LyricLine(timeMs = firstLineMs + 4_000L, text = "次の歌詞")
    )

    @Test
    fun `前奏の枠は1行目に入った直後も残す`() {
        // 前奏の「・・・」を出す曲では、-1 を並べておく
        assertTrue(PlayerLyricShelf.introSlotVisible(currentIndex = -1, hasIntroInterlude = true))
        // 1行目に入った直後も残す（すぐ外すと1行目が32dp飛ぶ）
        assertTrue(PlayerLyricShelf.introSlotVisible(currentIndex = 0, hasIntroInterlude = true))
        // 2行目からは要らない
        assertFalse(PlayerLyricShelf.introSlotVisible(currentIndex = 1, hasIntroInterlude = true))
        // 前奏の「・・・」が無い曲は最初から作らない
        assertFalse(PlayerLyricShelf.introSlotVisible(currentIndex = -1, hasIntroInterlude = false))
    }

    @Test
    fun `前奏の枠の出し入れで並べる範囲が決まる`() {
        // 前奏の枠を出す：1行目が現在行でも -1 から並べる
        assertEquals(-1..6, PlayerLyricShelf.rangeWithIntroSlot(0..6, showIntroSlot = true))
        // 前奏の枠が無い曲：-1 を外して1行目を一番上に
        assertEquals(0..6, PlayerLyricShelf.rangeWithIntroSlot(-1..6, showIntroSlot = false))
        // そのままの範囲は変えない
        assertEquals(-1..6, PlayerLyricShelf.rangeWithIntroSlot(-1..6, showIntroSlot = true))
        assertEquals(3..9, PlayerLyricShelf.rangeWithIntroSlot(3..9, showIntroSlot = true))
        assertEquals(IntRange.EMPTY, PlayerLyricShelf.rangeWithIntroSlot(IntRange.EMPTY, true))
    }

    // ---------------------------------------------------------------- v1.7.5

    @Test
    fun `2行に折り返す行の枠は、実際に描く高さ（浮き上がり分込み）より必ず高い`() {
        // 依頼：「2行になると歌詞の色が薄いまま＆下の歌詞と被る」。
        //   実描画の高さには浮き上がりの余白（上下 liftPx）が入るので、枠はそれを含めて決める。
        val density = 2.625f
        val liftPx = LyricLift.liftDp(PlayerModeStyle.LYRIC_CURRENT_FONT_SIZE_SP).dp.value * density
        val lineHeightPx = PlayerModeStyle.LYRIC_CURRENT_LINE_HEIGHT_SP * density
        val one = PlayerLyricShelf.measuredRowHeightDp(lineHeightPx, liftPx, density)
        val two = PlayerLyricShelf.measuredRowHeightDp(lineHeightPx * 2f, liftPx, density)

        // 枠 = 文字の高さ + 浮き上がり分（上下） + 行間
        val lift = LyricLift.liftDp(PlayerModeStyle.LYRIC_CURRENT_FONT_SIZE_SP) * 2f
        assertEquals(PlayerModeStyle.LYRIC_CURRENT_LINE_HEIGHT_SP + lift + gap, one, 0.01f)
        assertEquals(PlayerModeStyle.LYRIC_CURRENT_LINE_HEIGHT_SP * 2f + lift + gap, two, 0.01f)
        // 実描画（LyricRowFit.drawnHeightPx）より枠が高い＝文字が枠からはみ出さない
        assertTrue(one > LyricRowFit.drawnHeightPx(lineHeightPx, liftPx) / density)
        assertTrue(two > LyricRowFit.drawnHeightPx(lineHeightPx * 2f, liftPx) / density)
        // 2行は1行よりちょうど1行ぶん高い（下の歌詞に被らない）
        assertEquals(PlayerModeStyle.LYRIC_CURRENT_LINE_HEIGHT_SP, two - one, 0.01f)
        // 測れなかったときは行間だけ確保する（行が潰れない）
        assertEquals(gap, PlayerLyricShelf.measuredRowHeightDp(0f, liftPx, density), 0.01f)
    }

    @Test
    fun `行を組む幅は画布より左右の余白ぶん狭い（実描画と同じ折り返し）`() {
        // 411dp の画面で、歌詞エリアは 371dp。実描画は左右 6dp ずつ狭く組む。
        assertEquals(359, LyricRowFit.measureWidthPx(371, 6f))
        // 極端に狭い画布でも 1px は確保する（幅0で落ちない）
        assertEquals(1, LyricRowFit.measureWidthPx(4, 6f))
        // 浮き上がりの余白は上下に2倍（上に動く分と、下の余白）
        assertEquals(100f, LyricRowFit.drawnHeightPx(90f, 5f), 0.001f)
        assertEquals(0f, LyricRowFit.drawnHeightPx(0f, 5f), 0.001f)
    }

    @Test
    fun `高さを測るときの文字のスタイルは実描画と同じ`() {
        // テーマの文字設定（字間・フォント）を引き継ぎ、現在行は太字（600）にする。
        val base = TextStyle(letterSpacing = 0.5.sp, fontFamily = FontFamily.Monospace)
        val current = LyricRowFit.rowTextStyle(
            base = base,
            fontSize = 21.sp,
            lineHeight = 29.sp,
            bold = true,
            textAlign = TextAlign.Start
        )
        assertEquals(21f, current.fontSize.value, 0.001f)
        assertEquals(29f, current.lineHeight.value, 0.001f)
        assertEquals(FontWeight.SemiBold, current.fontWeight)
        assertEquals(TextAlign.Start, current.textAlign)
        assertEquals(0.5f, current.letterSpacing.value, 0.001f)
        assertEquals(FontFamily.Monospace, current.fontFamily)
        // 太字でない行（前後の行）は Normal
        val neighbor = LyricRowFit.rowTextStyle(base, 15.sp, 22.sp, bold = false, textAlign = TextAlign.Center)
        assertEquals(FontWeight.Normal, neighbor.fontWeight)
        assertEquals(TextAlign.Center, neighbor.textAlign)
    }

    @Test
    fun `歌詞の下端は薄くなって消える（下端のフェード）`() {
        // v1.7.7: 依頼「なんか歌詞の下の方が切れてる」「下の方はフェードアウト？って言ったらいいのかな
        //   薄くなって消えていくようにして」。
        //   v1.7.5 の 8dp では、歌詞エリアの高さで行が打ち切られて文字の途中で硬く切れていた。
        //   行がエリアの下端まで並ぶようになったので、下端は上端（28dp）より少し広いフェードで消す。
        assertTrue(
            "下端は薄くなって消える: ${PlayerModeStyle.LYRIC_BOTTOM_FADE_DP} dp",
            PlayerModeStyle.LYRIC_BOTTOM_FADE_DP >= PlayerModeStyle.LYRIC_FADE_DP
        )
        assertTrue(
            "フェードで歌詞が消えすぎない: ${PlayerModeStyle.LYRIC_BOTTOM_FADE_DP} dp",
            PlayerModeStyle.LYRIC_BOTTOM_FADE_DP <= 40f
        )
        // 操作バーとのあいだは詰めたまま（フェードのぶんだけシークバーから離れて見えない）
        assertEquals(
            "シークバーとのあいだは 2dp のまま",
            2f,
            PlayerModeStyle.LYRIC_TO_TRANSPORT_GAP_DP,
            0.01f
        )
        // 上端は現在行の位置の基準なので変えない
        assertEquals(
            PlayerModeStyle.LYRIC_FADE_DP + 6f,
            PlayerModeStyle.LYRIC_TOP_PADDING_DP,
            0.01f
        )
    }

    // ---------------------------------------------------------------- v1.7.6

    @Test
    fun `「・・・」を出した行は、次の歌詞に移っても「・・・」のまま抜ける`() {
        // 依頼：「『・・・』から歌詞に移行するときのアニメーションがガクガクしてる」。
        //   歌詞行 N が間奏で「・・・」になり、N+1 が現在行になった瞬間に
        //   N の文字が復活していた（「・・・」が消えて上の行が生えて見える）。
        var holding = false
        // 1) ふつうに歌っている間は持たない
        holding = PlayerLyricShelf.nextDotsHold(holding, isCurrent = true, dotsNow = false)
        assertFalse(holding)
        // 2) その行のあとの間奏に入ったら「・・・」を持ち始める
        holding = PlayerLyricShelf.nextDotsHold(holding, isCurrent = true, dotsNow = true)
        assertTrue(holding)
        // 3) 間奏が終わって次の歌詞が現在行になっても、N は歌詞を生やし直さない
        holding = PlayerLyricShelf.nextDotsHold(holding, isCurrent = false, dotsNow = false)
        assertTrue("抜けていく行の「・・・」を保つ", holding)
        assertTrue(
            "抜けていく行は文字を出さない（歌詞が生えて見えない）",
            !PlayerLyricShelf.showsTextWhileHolding(showsText = true, holding = holding)
        )
    }

    @Test
    fun `シークでその行に戻ったら文字を出し直す`() {
        // 3) の状態（「・・・」のまま抜けている）から再生位置を戻すと、また歌詞の行として扱う。
        val holding = PlayerLyricShelf.nextDotsHold(
            holding = true,
            isCurrent = true,
            dotsNow = false
        )
        assertFalse("現在行に戻って歌詞を歌えるなら解除", holding)
        assertTrue(PlayerLyricShelf.showsTextWhileHolding(showsText = true, holding = holding))
    }

    @Test
    fun `持っていない行は今までどおり`() {
        // まだ「・・・」を出していない行（下の行など）は、抜けていくときに歌詞のまま
        assertTrue(PlayerLyricShelf.showsTextWhileHolding(showsText = true, holding = false))
        // 文字の無い行（空行）は、ずっと文字を出さない
        assertFalse(PlayerLyricShelf.showsTextWhileHolding(showsText = false, holding = false))
    }

    // -------------------------------------------- v1.9.2: 歌詞が自然に上がる

    @Test
    fun `段の移動はバネではなく、ゆっくり減速するtween`() {
        // 依頼：「歌詞をもっと自然に上がるように」。
        // v2.3.1: 行切替の基準時間は v1.9.17 の通常画面の slideIn と揃えて 650ms、
        //   v1.9.18 で 1.25 倍速の 520ms になった。アプリ全体の 0.75 倍速（所要時間 4/3 倍）で
        //   520 × 4/3 = 693ms になる（これが意図した現在の値）。
        assertEquals(693, PlayerLyricShelf.slideMillis())
        assertEquals(50L, PlayerLyricShelf.LINE_TICK_INTERVAL_MS)
    }

    @Test
    fun `間奏の行の高さは文字の大きさの設定に合わせて変わる`() {
        val normal = PlayerLyricShelf.interludeRowHeightDp(gapDp = 10f, interludeRowDp = 22f)
        val larger = PlayerLyricShelf.interludeRowHeightDp(gapDp = 10f, interludeRowDp = 26.4f)
        assertEquals(32f, normal, 0.01f)
        assertEquals(36.4f, larger, 0.01f)
    }
}
