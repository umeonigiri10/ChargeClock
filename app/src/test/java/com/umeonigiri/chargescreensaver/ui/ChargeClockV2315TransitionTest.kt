package com.umeonigiri.chargescreensaver.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import com.umeonigiri.chargescreensaver.data.JacketLyricsDisplay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v2.3.15: モード切替の滑らか化と、縦画面ジャケット拡大中の複数行歌詞の寸法。
 *
 * 依頼：
 *  - 「ジャケット拡大と歌詞拡大モードを切り替えるときのアニメーション、
 *     なんか最初と最後がカクカクしてる」
 *  - 「あと縦画面でもジャケット拡大中に歌詞拡大モードと同じような歌詞表示にしよう」
 *  - 「ジャケット拡大中の歌詞表示はそれぞれの設定で変更できるようにもして」
 *
 * 確かめること（端末の無い純粋な計算だけ）：
 *  - 切替の曲線 [TabMoveEasing] は出入りがゆっくりで、1フレームあたりの移動量が従来より小さい。
 *  - 横画面の切替時間は従来の 240ms（7フレーム）から 427ms（約13フレーム）へ伸び、
 *    入場のフェードが共有部品の着地と同じ時刻に終わる。
 *  - 共有部品の入れ替えフェード（[PlayerModeStyle.SHARED_HANDOFF_FADE_MS]）は短い。
 *  - 縦画面・複数行歌詞では歌詞エリアの高さを見込んでジャケットが少し小さくなるが、
 *    十分な大きさを保ち、歌詞エリアの高さが確保される。
 */
class ChargeClockV2315TransitionTest {

    // ------------------------------------------------- 切替の曲線

    private fun maxFrameStep(easing: (Float) -> Float, frames: Int): Float {
        var maxStep = 0f
        for (i in 0 until frames) {
            val step = kotlin.math.abs(easing((i + 1) / frames.toFloat()) - easing(i / frames.toFloat()))
            if (step > maxStep) maxStep = step
        }
        return maxStep
    }

    @Test
    fun `切替の曲線は両端が0と1で中間がちょうど半分`() {
        assertEquals(0f, TabMoveEasing.transform(0f), 0.0001f)
        assertEquals(1f, TabMoveEasing.transform(1f), 0.0001f)
        assertEquals(0.5f, TabMoveEasing.transform(0.5f), 0.001f)
        // 対称（行きと戻りで同じ感触）
        assertEquals(
            TabMoveEasing.transform(0.25f),
            1f - TabMoveEasing.transform(0.75f),
            0.01f
        )
    }

    @Test
    fun `切替の曲線は1フレームあたりの移動量が従来のFastOutSlowInより小さい`() {
        // 427ms 相当の12フレームに割ったときの最大ステップ
        val smooth = maxFrameStep({ TabMoveEasing.transform(it) }, 12)
        val fastOutSlowIn = maxFrameStep({ FastOutSlowInEasing.transform(it) }, 12)
        assertTrue("新しい曲線の最大ステップ $smooth は 0.16 未満", smooth < 0.16f)
        assertTrue("従来の曲線の最大ステップ $fastOutSlowIn より小さい", smooth < fastOutSlowIn - 0.05f)

        // 従来の240ms（30fpsで7フレーム）相当でも、戻り方向の待ちをなくして12フレーム使う
        val oldSevenFrames = maxFrameStep({ FastOutSlowInEasing.transform(it) }, 7)
        assertTrue("従来（7フレーム）の最大ステップは0.3超だった", oldSevenFrames > 0.30f)
        assertTrue("新曲線の12フレームは従来の7フレームの半分未満", smooth < oldSevenFrames * 0.5f)
    }

    // ------------------------------------------------- 切替の時間

    @Test
    fun `横画面の切替は入場のフェードが共有部品の着地と同じ時刻に終わる`() {
        // 入場の待ち＋フェード時間 = 共有部品（ジャケット・曲名/歌手名・操作バー）の移動時間
        assertEquals(
            PlayerModeStyle.WIDE_TAB_ART_MOVE_MS,
            PlayerModeStyle.WIDE_TAB_ENTER_DELAY_MS + PlayerModeStyle.WIDE_TAB_ENTER_MS
        )
        // 0.75倍速で 320ms → 427ms（30fpsでおよそ12〜13フレーム）
        assertEquals(320.motionMillis(), PlayerModeStyle.WIDE_TAB_ART_MOVE_MS.motionMillis())
        assertTrue(PlayerModeStyle.WIDE_TAB_ART_MOVE_MS.motionMillis() >= 400)
        // 以前の 180ms（240ms）より大きく、途中のフレームに移動が集中しない
        assertTrue(PlayerModeStyle.WIDE_TAB_ART_MOVE_MS > 180)
    }

    @Test
    fun `出ていく側のペインは移動の途中までに素早く消える`() {
        // 共有部品の移動（427ms）より十分短く消える
        assertTrue(
            PlayerModeStyle.WIDE_TAB_EXIT_MS.motionMillis() <
                PlayerModeStyle.WIDE_TAB_ART_MOVE_MS.motionMillis()
        )
        // 入場と退場が重なりすぎない（二重写りしにくい）
        assertTrue(PlayerModeStyle.WIDE_TAB_EXIT_MS < PlayerModeStyle.WIDE_TAB_ENTER_DELAY_MS + 80)
        // 共有部品の入れ替わり（出ていく側だけ）はさらに素早い
        assertTrue(PlayerModeStyle.SHARED_HANDOFF_FADE_MS < PlayerModeStyle.WIDE_TAB_EXIT_MS)
        assertEquals(80, PlayerModeStyle.SHARED_HANDOFF_FADE_MS.motionMillis())
    }

    @Test
    fun `縦画面の共有部品の移動時間は従来どおり`() {
        // v2.3.9 のまま（タブ本体のスライドと揃える）。曲線だけ TabMoveEasing にそろえた。
        assertEquals(320.motionMillis(), PlayerModeStyle.TAB_BOUNDS_MOVE_MS.motionMillis())
    }

    // ------------------------------------------------- 縦画面・複数行歌詞の寸法

    @Test
    fun `複数行の歌詞表示にすると1行プレビューの分が歌詞エリアの高さに置き換わる`() {
        val single = PlayerModeStyle.portraitChromeBelowArtDp(JacketLyricsDisplay.SINGLE_LINE)
        val multi = PlayerModeStyle.portraitChromeBelowArtDp(JacketLyricsDisplay.MULTI_LINE)
        assertEquals(PlayerModeStyle.PORTRAIT_CHROME_BELOW_ART_DP, single, 0.001f)
        val expectedDiff = PlayerModeStyle.PORTRAIT_JACKET_LYRICS_TOP_GAP_DP +
            PlayerModeStyle.PORTRAIT_JACKET_LYRICS_HEIGHT_DP -
            (PlayerModeStyle.INFO_TO_PREVIEW_GAP_DP + PlayerModeStyle.PREVIEW_HEIGHT_DP)
        assertEquals(expectedDiff, multi - single, 0.001f)
        assertTrue("複数行の方が下に使う高さが大きい", multi > single)
    }

    @Test
    fun `AQUOS R10 の縦画面で複数行でもジャケットは大きく歌詞エリアも確保できる`() {
        // AQUOS R10（411×891dp）の縦画面・通知ありを想定
        val width = 411f - PlayerModeStyle.SIDE_PADDING_DP * 2f
        val tabHeight = 891f - 40f - PlayerModeStyle.CONTENT_BOTTOM_PADDING_DP -
            PlayerModeStyle.PORTRAIT_HEADER_BLOCK_DP
        val singleArt = PlayerModeStyle.portraitArtSizeDp(
            contentWidthDp = width,
            tabHeightDp = tabHeight,
            lyricsStyle = JacketLyricsDisplay.SINGLE_LINE
        )
        val multiArt = PlayerModeStyle.portraitArtSizeDp(
            contentWidthDp = width,
            tabHeightDp = tabHeight,
            lyricsStyle = JacketLyricsDisplay.MULTI_LINE
        )
        assertEquals(348.7f, singleArt, 1f)
        // v2.3.17: 依頼「ジャケットをもっと大きくし、歌詞のエリアは小さくして」。
        //   複数行でも1行表示と同等以上（幅の98%＝約363.6dp・左右約24dp余白）まで拡大する。
        assertTrue("複数行は1行表示と同等以上の大きさ（$multiArt >= $singleArt）", multiArt >= singleArt)
        assertEquals(363.6f, multiArt, 1f)
        assertTrue("複数行でもジャケットは十分大きい（$multiArt dp）", multiArt >= 350f)

        // 実際のタブの高さ（通知1件ぶんを引いた高さ）で絞った後も、歌詞エリアの高さが残る
        val available = tabHeight - PlayerModeStyle.NOTIFICATION_AREA_HEIGHT_DP -
            PlayerModeStyle.NOTIFICATION_TOP_GAP_DP
        val fitted = PlayerModeStyle.fittedPortraitArtSizeDp(
            wantedDp = multiArt,
            availableHeightDp = available,
            lyricsStyle = JacketLyricsDisplay.MULTI_LINE
        )
        val leftover = available - fitted - (
            PlayerModeStyle.portraitChromeBelowArtDp(JacketLyricsDisplay.MULTI_LINE) -
                PlayerModeStyle.PORTRAIT_JACKET_LYRICS_HEIGHT_DP
            )
        assertTrue(
            "歌詞エリアに $leftover dp 残る（目標 ${PlayerModeStyle.PORTRAIT_JACKET_LYRICS_HEIGHT_DP} dp 以上）",
            leftover >= PlayerModeStyle.PORTRAIT_JACKET_LYRICS_HEIGHT_DP
        )
    }

    @Test
    fun `小さな画面でも複数行のときにジャケットは最小サイズを下回らない`() {
        val tiny = PlayerModeStyle.fittedPortraitArtSizeDp(
            wantedDp = 300f,
            availableHeightDp = 420f,
            lyricsStyle = JacketLyricsDisplay.MULTI_LINE
        )
        // v2.3.18: 下限を 96 → 48dp へ下げたため、420 - 336 = 84dp まで素直に絞れる。
        assertEquals(84f, tiny, 0.001f)
        assertTrue("最小サイズを下回らない", tiny >= PlayerModeStyle.ART_MIN_DP)
        // 従来の1行表示の式（後方互換）では、同じ高さでも 420 - 272 = 148dp まで絞れる
        val legacy = PlayerModeStyle.fittedPortraitArtSizeDp(
            wantedDp = 300f,
            availableHeightDp = 420f,
            lyricsStyle = JacketLyricsDisplay.SINGLE_LINE
        )
        assertEquals(148f, legacy, 0.001f)

        // 1行表示の既定引数なしは従来の式のまま（回帰）
        val single = PlayerModeStyle.portraitArtSizeDp(contentWidthDp = 371f, tabHeightDp = 781f)
        val singleExplicit = PlayerModeStyle.portraitArtSizeDp(
            contentWidthDp = 371f,
            tabHeightDp = 781f,
            lyricsStyle = JacketLyricsDisplay.SINGLE_LINE
        )
        assertEquals(singleExplicit, single, 0.001f)
    }
}
