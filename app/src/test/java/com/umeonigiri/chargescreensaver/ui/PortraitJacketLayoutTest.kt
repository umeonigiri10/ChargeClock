package com.umeonigiri.chargescreensaver.ui

import com.umeonigiri.chargescreensaver.data.JacketLyricsDisplay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v2.3.18 🟡-1: 縦画面のジャケットと複数行歌詞エリアの高さ配分のテスト。
 *
 * 通常の AQUOS R10 級（通知なし・歌詞100%）では v2.3.17 と同じ見え方を保ちつつ、
 * 小画面＋システム文字拡大＋歌詞140%でもジャケット・固定要素・歌詞上限の合計が
 * タブの高さを超えない（通知や操作バーと重ならない）ことを確かめる。
 */
class PortraitJacketLayoutTest {

    private val aquosWidth = 411f - PlayerModeStyle.SIDE_PADDING_DP * 2f

    private fun chrome(singleLine: Boolean, percent: Int, fontScale: Float): Float =
        PlayerModeStyle.portraitChromeBelowArtDp(
            if (singleLine) JacketLyricsDisplay.SINGLE_LINE else JacketLyricsDisplay.MULTI_LINE,
            percent,
            fontScale
        )

    @Test
    fun `AQUOS R10級・通知なし・歌詞100パーセントは従来どおり約363点6dpと歌詞上限112dp`() {
        // 891 - 上余白40 - 下余白12 - ヘッダー塊62 = 777dp（通知なしのタブの高さ）
        val available = 891f - 40f - PlayerModeStyle.CONTENT_BOTTOM_PADDING_DP -
            PlayerModeStyle.PORTRAIT_HEADER_BLOCK_DP
        val layout = PlayerModeStyle.portraitJacketLayout(
            contentWidthDp = aquosWidth,
            availableHeightDp = available,
            lyricsStyle = JacketLyricsDisplay.MULTI_LINE,
            lyricsFontScalePercent = 100,
            systemFontScale = 1f
        )
        assertEquals(363.6f, layout.artSizeDp, 0.5f)
        assertEquals(112f, layout.lyricsMaxHeightDp, 0.01f)
        // 合計がタブの高さに収まる
        val total = layout.artSizeDp + chrome(false, 100, 1f) - 112f + layout.lyricsMaxHeightDp
        assertTrue("合計 $total <= $available", total <= available + 0.01f)
    }

    @Test
    fun `AQUOS R10級・通知ありでも歌詞上限112dpを確保しジャケットが残りを受け取る`() {
        // 通知1件（約110dp＋上余白6dp）があるときのタブの残り
        val available = 891f - 40f - PlayerModeStyle.CONTENT_BOTTOM_PADDING_DP -
            PlayerModeStyle.PORTRAIT_HEADER_BLOCK_DP - 116f
        val layout = PlayerModeStyle.portraitJacketLayout(
            contentWidthDp = aquosWidth,
            availableHeightDp = available,
            lyricsStyle = JacketLyricsDisplay.MULTI_LINE,
            lyricsFontScalePercent = 100,
            systemFontScale = 1f
        )
        assertEquals(112f, layout.lyricsMaxHeightDp, 0.01f)
        // v2.3.17 と同じく 661 - 336 = 325dp
        assertEquals(available - 336f, layout.artSizeDp, 0.01f)
        assertTrue(layout.artSizeDp > 300f)
    }

    @Test
    fun `小画面・文字拡大・歌詞140パーセントでも合計がタブの高さを超えない`() {
        // 600dp 級の小画面＋通知あり＋システム文字拡大 1.3倍＋歌詞 140%
        val available = 370f
        val fontScale = 1.3f
        val percent = 140
        val layout = PlayerModeStyle.portraitJacketLayout(
            contentWidthDp = 360f,
            availableHeightDp = available,
            lyricsStyle = JacketLyricsDisplay.MULTI_LINE,
            lyricsFontScalePercent = percent,
            systemFontScale = fontScale
        )
        val fixedChrome = chrome(false, percent, fontScale) -
            PlayerModeStyle.portraitJacketLyricsHeightDp(percent, fontScale)
        val total = layout.artSizeDp + fixedChrome + layout.lyricsMaxHeightDp
        assertTrue("合計 $total <= $available (art=${layout.artSizeDp}, lyrics=${layout.lyricsMaxHeightDp})",
            total <= available + 0.01f)
        assertTrue("ジャケットは下限48dp以上", layout.artSizeDp >= PlayerModeStyle.ART_MIN_DP - 0.01f)
        assertTrue("歌詞エリアは0より大きく確保", layout.lyricsMaxHeightDp > 0f)
        assertTrue("歌詞上限は希望値以下に縮む", layout.lyricsMaxHeightDp <= 112f * 1.4f * 1.3f + 0.01f)
    }

    @Test
    fun `極端に低い画面でも合計が利用可能な高さを超えない`() {
        // 固定要素だけで 246.2dp になる小画面（利用可能高さ 300dp）
        val available = 300f
        val layout = PlayerModeStyle.portraitJacketLayout(
            contentWidthDp = 360f,
            availableHeightDp = available,
            lyricsStyle = JacketLyricsDisplay.MULTI_LINE,
            lyricsFontScalePercent = 140,
            systemFontScale = 1.3f
        )
        val fixedChrome = chrome(false, 140, 1.3f) -
            PlayerModeStyle.portraitJacketLyricsHeightDp(140, 1.3f)
        val total = layout.artSizeDp + fixedChrome + layout.lyricsMaxHeightDp
        assertTrue("合計 $total <= $available (art=${layout.artSizeDp}, lyrics=${layout.lyricsMaxHeightDp})",
            total <= available + 0.01f)
        assertTrue("ジャケットは下限48dp", layout.artSizeDp >= PlayerModeStyle.ART_MIN_DP - 0.01f)
        assertTrue("歌詞は残りを確保", layout.lyricsMaxHeightDp > 0f)

        // 固定要素だけで溢れる極端な高さでも負の値にはならない
        val broken = PlayerModeStyle.portraitJacketLayout(
            contentWidthDp = 360f,
            availableHeightDp = 260f,
            lyricsStyle = JacketLyricsDisplay.MULTI_LINE,
            lyricsFontScalePercent = 140,
            systemFontScale = 1.6f
        )
        assertTrue(broken.artSizeDp >= 0f)
        assertTrue(broken.lyricsMaxHeightDp >= 0f)
    }

    @Test
    fun `ジャケットの下限は48dpに下がり従来の96dpクランプはしない`() {
        assertEquals(48f, PlayerModeStyle.ART_MIN_DP, 0.001f)
        val layout = PlayerModeStyle.portraitJacketLayout(
            contentWidthDp = 300f,
            availableHeightDp = 430f,
            lyricsStyle = JacketLyricsDisplay.MULTI_LINE
        )
        // 430 - 固定224 = 206 をジャケットと歌詞(希望112)で分ける → ジャケット 94dp
        assertEquals(94f, layout.artSizeDp, 0.01f)
        assertEquals(112f, layout.lyricsMaxHeightDp, 0.01f)
    }

    @Test
    fun `1行表示とシステム文字サイズ1倍は従来の計算結果を維持する`() {
        assertEquals(
            PlayerModeStyle.PORTRAIT_CHROME_BELOW_ART_DP,
            PlayerModeStyle.portraitChromeBelowArtDp(JacketLyricsDisplay.SINGLE_LINE, 100, 1f),
            0.001f
        )
        val single = PlayerModeStyle.portraitJacketLayout(
            contentWidthDp = aquosWidth,
            availableHeightDp = 700f,
            lyricsStyle = JacketLyricsDisplay.SINGLE_LINE,
            lyricsFontScalePercent = 100,
            systemFontScale = 1f
        )
        assertEquals(aquosWidth * PlayerModeStyle.ART_WIDTH_RATIO_FILLED, single.artSizeDp, 0.01f)
        assertEquals(0f, single.lyricsMaxHeightDp, 0.001f)
    }

    @Test
    fun `システム文字サイズ倍率で固定要素の高さが増える`() {
        val normal = chrome(false, 100, 1f)
        val large = chrome(false, 100, 1.5f)
        // 曲名・歌手名(58dp)と時刻行(16dp)の半分ずつが増える
        assertEquals(normal + (58f + 16f) * 0.5f + 112f * 0.5f, large, 0.01f)
        // 異常値は1倍として扱う
        assertEquals(normal, chrome(false, 100, Float.NaN), 0.001f)
        assertEquals(normal, chrome(false, 100, -2f), 0.001f)
    }
}
