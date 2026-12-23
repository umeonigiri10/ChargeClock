package com.umeonigiri.chargescreensaver.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.4.5 のメディア帯2段構成の寸法確認。
 * 実機（AQUOS R10・幅 1080px ≒ 393dp）で曲名が「不規則性エント…」と切れていたため、
 * 操作ボタン群を下段へ下げて曲名・歌手名の幅を右端まで広げた。
 */
class MediaBandStyleTest {

    // 実機の画面幅 393dp に fillMaxWidth(0.98f) を掛けた帯の幅
    private val bandWidth = 385.14f

    @Test
    fun `jacket keeps the previous size and gap`() {
        assertEquals(84f, MediaBandStyle.ART_SIZE_DP, 0.0001f)
        assertEquals(14f, MediaBandStyle.ART_GAP_DP, 0.0001f)
    }

    @Test
    fun `controls row is as wide as the three buttons`() {
        // v1.9.8: 前へ32 + 4 + 再生44 + 4 + 次へ32（M3E のトーナルな丸に合わせて広げた）
        assertEquals(116f, MediaBandStyle.CONTROLS_WIDTH_DP, 0.0001f)
        assertEquals(
            MediaBandStyle.SIDE_BUTTON_SIZE_DP + MediaBandStyle.BUTTON_GAP_DP +
                MediaBandStyle.PLAY_BUTTON_SIZE_DP + MediaBandStyle.BUTTON_GAP_DP +
                MediaBandStyle.SIDE_BUTTON_SIZE_DP,
            MediaBandStyle.CONTROLS_WIDTH_DP,
            0.0001f
        )
    }

    @Test
    fun `title width now uses the full width next to the jacket`() {
        assertEquals(
            bandWidth - MediaBandStyle.ART_SIZE_DP - MediaBandStyle.ART_GAP_DP,
            MediaBandStyle.titleWidthDp(bandWidth, showAlbumArt = true),
            0.01f
        )
    }

    @Test
    fun `title width grows by the controls area compared with v144`() {
        val now = MediaBandStyle.titleWidthDp(bandWidth, showAlbumArt = true)
        val before = MediaBandStyle.previousTitleWidthDp(bandWidth, showAlbumArt = true)
        assertEquals(now - before, MediaBandStyle.CONTROLS_WIDTH_DP + MediaBandStyle.CONTROLS_GAP_DP, 0.01f)
        assertTrue(MediaBandStyle.titleWidthRatio(bandWidth, showAlbumArt = true) > 1.5f)
    }

    @Test
    fun `without album art the title starts at the left edge`() {
        assertEquals(bandWidth, MediaBandStyle.titleWidthDp(bandWidth, showAlbumArt = false), 0.01f)
        assertEquals(
            bandWidth - MediaBandStyle.CONTROLS_WIDTH_DP - MediaBandStyle.CONTROLS_GAP_DP,
            MediaBandStyle.previousTitleWidthDp(bandWidth, showAlbumArt = false),
            0.01f
        )
    }

    @Test
    fun `narrow bands never produce a negative title width`() {
        assertEquals(0f, MediaBandStyle.titleWidthDp(60f, showAlbumArt = true), 0.0001f)
        assertEquals(0f, MediaBandStyle.previousTitleWidthDp(60f, showAlbumArt = true), 0.0001f)
        assertEquals(1f, MediaBandStyle.titleWidthRatio(60f, showAlbumArt = true), 0.0001f)
    }

    @Test
    fun `bottom row fits inside the jacket height`() {
        // 下段は再生ボタン（44dp）で高さが決まり、ジャケット（84dp）より低いので
        // 2段にしても帯全体がジャケット以上に間延びしない
        assertEquals(44f, MediaBandStyle.bottomRowHeightDp(), 0.0001f)
        assertTrue(MediaBandStyle.bottomRowHeightDp() <= MediaBandStyle.ART_SIZE_DP)
    }

    // ---------------------------------------------------------------- v1.4.9 / v1.4.10 ビジュアライザー

    // 曲情報に使える幅（実機 393dp 相当の帯 385.14 - ジャケット 98）
    private val contentWidth = 287.14f

    @Test
    fun `visualizer sits between the seek bar and the buttons`() {
        // v1.4.10: 標準サイズは 26dp / 6本（v1.4.9 は 44dp / 12本でシークバーを圧迫していた）
        assertEquals(26f, MediaBandStyle.visualizerWidthDp(contentWidth), 0.0001f)
        assertEquals(6, MediaBandStyle.visualizerBarCount(contentWidth))
        assertEquals(26f, MediaBandStyle.VISUALIZER_WIDTH_DP, 0.0001f)
        assertEquals(34f, MediaBandStyle.visualizerBlockWidthDp(contentWidth), 0.0001f)
    }

    @Test
    fun `the visualizer is shorter than in v149`() {
        // 実機フィードバック「もうちょい短くていい」の回帰確認
        assertTrue(MediaBandStyle.VISUALIZER_WIDTH_DP <= 28f)
        assertTrue(MediaBandStyle.VISUALIZER_BAR_COUNT <= 6)
        assertTrue(
            MediaBandStyle.VISUALIZER_COMPACT_WIDTH_DP < MediaBandStyle.VISUALIZER_WIDTH_DP &&
                MediaBandStyle.VISUALIZER_NARROW_WIDTH_DP < MediaBandStyle.VISUALIZER_COMPACT_WIDTH_DP
        )
        assertTrue(MediaBandStyle.VISUALIZER_GAP_DP <= 4f)
    }

    @Test
    fun `seek bar and buttons still fit next to the visualizer`() {
        val withVisualizer = MediaBandStyle.seekRowWidthDp(contentWidth, showVisualizer = true)
        val without = MediaBandStyle.seekRowWidthDp(contentWidth, showVisualizer = false)
        // 下段の幅は「シークバー行 + ビジュアライザー + すき間 + ボタン群」でちょうど帯の幅
        assertEquals(
            contentWidth,
            withVisualizer + MediaBandStyle.visualizerBlockWidthDp(contentWidth) +
                MediaBandStyle.CONTROLS_GAP_DP + MediaBandStyle.CONTROLS_WIDTH_DP,
            0.01f
        )
        assertEquals(
            contentWidth,
            without + MediaBandStyle.CONTROLS_GAP_DP + MediaBandStyle.CONTROLS_WIDTH_DP,
            0.01f
        )
        // v1.4.10: 26dp に詰めたことで、実機相当の帯ではシークバー本体が 70dp 以上残る
        assertTrue(MediaBandStyle.seekBarWidthDp(contentWidth, showVisualizer = true) >= 70f)
        // 前の版（44dp）よりシークバーが広がっていること：ビジュアライザーのために削られるのは 34dp だけ
        val loss = without - withVisualizer
        assertTrue(loss in 30f..40f)
    }

    @Test
    fun `narrow screens shrink the visualizer instead of the seek bar`() {
        // 幅 360dp の端末（帯 360 * 0.98 = 352.8 - ジャケット 98 = 254.8）
        val small = 254.8f
        assertEquals(26f, MediaBandStyle.visualizerWidthDp(small), 0.0001f)

        // さらに狭い画面ではバーの本数を減らす
        val narrow = 220f
        assertEquals(MediaBandStyle.VISUALIZER_COMPACT_WIDTH_DP, MediaBandStyle.visualizerWidthDp(narrow), 0.0001f)
        assertEquals(MediaBandStyle.VISUALIZER_COMPACT_BAR_COUNT, MediaBandStyle.visualizerBarCount(narrow))
        val veryNarrow = 150f
        assertEquals(MediaBandStyle.VISUALIZER_NARROW_WIDTH_DP, MediaBandStyle.visualizerWidthDp(veryNarrow), 0.0001f)
        assertEquals(MediaBandStyle.VISUALIZER_NARROW_BAR_COUNT, MediaBandStyle.visualizerBarCount(veryNarrow))
        assertTrue(MediaBandStyle.seekBarWidthDp(veryNarrow, showVisualizer = true) >= 0f)
    }

    @Test
    fun `visualizer height matches the bottom row`() {
        assertTrue(MediaBandStyle.VISUALIZER_HEIGHT_DP <= MediaBandStyle.bottomRowHeightDp())
        assertTrue(MediaBandStyle.VISUALIZER_HEIGHT_DP >= 16f)
    }

    // ---------------------------------------------------------------- v1.5.3 縦を戻す

    @Test
    fun `the visualizer grew taller in v1_5_3`() {
        // 実機の「もう少し縦は大きくしていいかも」を受けて、18dp → 26dp へ
        assertEquals(26f, MediaBandStyle.VISUALIZER_HEIGHT_DP, 0.0001f)
        assertTrue(MediaBandStyle.VISUALIZER_HEIGHT_DP > 18f)
        // 下段（44dp）の中で上下に余白が残り、シークバー行（32dp）も超えない
        assertTrue(MediaBandStyle.VISUALIZER_HEIGHT_DP < MediaBandStyle.bottomRowHeightDp())
        assertTrue(MediaBandStyle.VISUALIZER_HEIGHT_DP < MediaBandStyle.SEEK_ROW_HEIGHT_DP)
    }

    @Test
    fun `the silent visualizer shows round dots instead of a thin line`() {
        // 標準サイズ（26dp・6本・すき間 1.6dp）では 3dp の粒が並ぶ
        val barWidth = MediaBandStyle.visualizerBarWidthDp(contentWidth)
        assertEquals(3f, barWidth, 0.01f)
        // 無音時の高さ＝バーの幅なので、縦横が同じ真円になる
        assertEquals(barWidth, MediaBandStyle.visualizerDotDiameterDp(contentWidth), 0.0001f)
        // 伸びしろはドットの約8.7倍（音が出ると上下中央から伸びる）
        assertEquals(8.67f, MediaBandStyle.VISUALIZER_HEIGHT_DP / barWidth, 0.05f)
    }

    @Test
    fun `every size keeps a round dot`() {
        listOf(287.14f, 254.8f, 220f, 150f).forEach { width ->
            val bar = MediaBandStyle.visualizerBarWidthDp(width)
            assertTrue("bar width must be positive: $width → $bar", bar > 0f)
            // バーはビジュアライザーの幅に収まる
            assertTrue(bar <= MediaBandStyle.visualizerWidthDp(width))
            assertTrue(MediaBandStyle.VISUALIZER_HEIGHT_DP > bar * 3f)
        }
    }

    // ---------------------------------------------- v1.6.8 提供元クレジットの位置

    @Test
    fun `credit on the artist row leaves the title the full width`() {
        // 依頼「Lyrics by 〜は右上配置の場合歌手名と同じ高さに配置し、曲名のスペースを長くとって」
        // クレジットを2行目（歌手名の行）へ下げたので、曲名の行は帯の幅いっぱいを使える。
        assertEquals(
            MediaBandStyle.titleWidthDp(bandWidth, showAlbumArt = true),
            MediaBandStyle.titleWidthWithInlineCreditDp(bandWidth, showAlbumArt = true),
            0.0001f
        )
        // v1.6.7 までは曲名と同じ行に並べていたため、その分だけ狭かった（回帰確認）。
        val creditWidth = 78f // 「Lyrics by LRCLIB」を 9.5sp で組んだときの目安
        val before = MediaBandStyle.titleWidthWithCreditOnTitleRowDp(
            bandWidth,
            showAlbumArt = true,
            attributionWidthDp = creditWidth
        )
        assertEquals(
            creditWidth,
            MediaBandStyle.titleWidthWithInlineCreditDp(bandWidth, showAlbumArt = true) - before,
            0.01f
        )
    }

    @Test
    fun `credit keeps a small gap from the artist name`() {
        // 歌手名の文字とくっついて見えないよう、6dp 空ける（曲名と歌手名の 2dp より広い）。
        assertEquals(6f, MediaBandStyle.ARTIST_ATTRIBUTION_GAP_DP, 0.0001f)
        assertTrue(MediaBandStyle.ARTIST_ATTRIBUTION_GAP_DP > MediaBandStyle.TITLE_ARTIST_GAP_DP)
        // 歌手名に使える幅は、曲名の幅からクレジットとすき間を引いた分だけ残る
        val creditWidth = 78f
        val artistWidth = MediaBandStyle.titleWidthWithInlineCreditDp(bandWidth, showAlbumArt = true) -
            creditWidth - MediaBandStyle.ARTIST_ATTRIBUTION_GAP_DP
        assertTrue("歌手名の幅が残る", artistWidth >= 100f)
    }
}
