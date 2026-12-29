package com.umeonigiri.chargescreensaver.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v2.3.8: 横向き・歌詞拡大モードの左ペインの寸法（空白詰め＋ジャケット拡大）の確認。
 *
 * 依頼（2026-12-26 06:45）：
 * 「アーティスト名と操作バーに空白があるからそこうめてジャケットを大きくしてほしい」
 *
 * v2.2.10〜v2.3.7 は、曲名・歌手名の下に使わなくなった提供元クレジット（30dp）の高さを
 * 予約し続けていたため、その 30dp がそのまま空白になり、大ジャケットの一辺も 30dp
 * 小さくなっていた（AQUOS R10 横向き 891×411dp で 105dp）。
 * v2.3.8 でクレジットを右ペインの歌詞の上へ移し、空いた高さをジャケットへ回す。
 */
class ChargeClockV238LayoutTest {

    /** AQUOS R10 の横向き画面（dp）。 */
    private val screenWidthDp = 891f
    private val screenHeightDp = 411f
    private val topPaddingDp = PlayerModeStyle.landscapeContentTopPaddingDp(0f)
    private val bottomPaddingDp = PlayerModeStyle.landscapeContentBottomPaddingDp(0f)

    private fun rowWidthDp(): Float =
        screenWidthDp - PlayerModeStyle.SIDE_PADDING_DP * 2f - OrientationLayout.PANE_GAP_DP

    private fun leftPaneWidthDp(): Float = rowWidthDp() * OrientationLayout.PLAYER_LEFT_SHARE

    private fun paneHeightDp(): Float =
        screenHeightDp - topPaddingDp - bottomPaddingDp

    private fun tabAreaHeightDp(): Float = paneHeightDp() - PlayerModeStyle.HEADER_HEIGHT_DP

    private fun artSizeDp(infoBlockDp: Float): Float = OrientationLayout.playerArtSizeDp(
        paneWidthDp = leftPaneWidthDp(),
        paneHeightDp = (tabAreaHeightDp() -
            PlayerModeStyle.PLAYER_TRANSPORT_HEIGHT_DP - infoBlockDp).coerceAtLeast(0f),
        ratio = OrientationLayout.PLAYER_ART_FILL_RATIO
    )

    @Test
    fun `左ペインの曲情報ブロックはクレジットの高さ予約を含まない`() {
        assertEquals(
            PlayerModeStyle.ART_TO_TITLE_GAP_DP + PlayerModeStyle.SONG_INFO_HEIGHT_DP,
            PlayerModeStyle.WIDE_LYRICS_INFO_BLOCK_DP,
            0.001f
        )
        assertTrue(
            "v2.3.7 までの予約（30dp）ぶん小さい",
            PlayerModeStyle.WIDE_LYRICS_INFO_BLOCK_DP <=
                PlayerModeStyle.SONG_INFO_HEIGHT_DP + PlayerModeStyle.ART_TO_TITLE_GAP_DP +
                PlayerModeStyle.LYRICS_CREDIT_BLOCK_DP - 29f
        )
    }

    @Test
    fun `v2_3_8では空白30dpぶんジャケットが大きくなる`() {
        val oldInfoBlock = PlayerModeStyle.SONG_INFO_HEIGHT_DP +
            PlayerModeStyle.ART_TO_TITLE_GAP_DP +
            PlayerModeStyle.LYRICS_CREDIT_BLOCK_DP
        val oldArt = artSizeDp(oldInfoBlock)
        val newArt = artSizeDp(PlayerModeStyle.WIDE_LYRICS_INFO_BLOCK_DP)

        // 変更前（v2.3.7 当時のスクリーンショットは 105dp 相当。v2.3.16 でヘッダーが
        //   40→44dp に伸びたため、今の同じ計算では 4dp 小さい 101dp になる）。
        //   大切なのは「クレジットの予約（30dp）を外したぶん、ちょうど大きくなる」こと。
        val oldExpected = tabAreaHeightDp() - PlayerModeStyle.PLAYER_TRANSPORT_HEIGHT_DP - oldInfoBlock
        assertEquals(oldExpected, oldArt, 0.01f)
        assertTrue("変更前は 105dp 相当より小さい: $oldArt", oldArt in 100f..106f)
        // 変更後はちょうど 30dp 大きい（101dp → 131dp）。
        assertEquals(oldArt + PlayerModeStyle.LYRICS_CREDIT_BLOCK_DP, newArt, 0.01f)
        assertTrue("変更前より大きい: $oldArt -> $newArt", newArt > oldArt)
    }

    @Test
    fun `拡大したジャケットと曲情報は左ペインの高さに収まる`() {
        val art = artSizeDp(PlayerModeStyle.WIDE_LYRICS_INFO_BLOCK_DP)
        val used = art + PlayerModeStyle.WIDE_LYRICS_INFO_BLOCK_DP +
            PlayerModeStyle.PLAYER_TRANSPORT_HEIGHT_DP
        assertEquals(
            "ヘッダーの下（タブ領域）からはみ出さない",
            tabAreaHeightDp(),
            used,
            0.01f
        )
        // 左ペインの幅も超えない（正方形のまま）
        assertTrue("幅に収まる: art=$art / pane=${leftPaneWidthDp()}", art <= leftPaneWidthDp() + 0.01f)
        assertTrue("右ペインのジャケット上限も超えない", art <= PlayerModeStyle.ART_MAX_DP + 0.01f)
    }

    @Test
    fun `狭い横向き画面でもジャケットは最小より小さくならない`() {
        // 低い画面（320dp 高）でも計算が負にならず、最低限の大きさを確保する
        val paneHeight = 320f - topPaddingDp - bottomPaddingDp
        val tabArea = paneHeight - PlayerModeStyle.HEADER_HEIGHT_DP
        val art = OrientationLayout.playerArtSizeDp(
            paneWidthDp = leftPaneWidthDp(),
            paneHeightDp = (tabArea - PlayerModeStyle.PLAYER_TRANSPORT_HEIGHT_DP -
                PlayerModeStyle.WIDE_LYRICS_INFO_BLOCK_DP).coerceAtLeast(0f),
            ratio = OrientationLayout.PLAYER_ART_FILL_RATIO
        )
        assertTrue("最小まで縮む: $art", art >= PlayerModeStyle.ART_MIN_DP - 0.01f)
        assertTrue("幅は超えない: $art", art <= leftPaneWidthDp() + 0.01f)
    }

    @Test
    fun `歌詞の上のクレジットは歌詞ブロックと同じ幅の枠に収まる`() {
        // 右ペインの幅と歌詞ブロックの幅（86%）。クレジットはこの中に右揃えで収める。
        val rightPaneWidth = rowWidthDp() * (1f - OrientationLayout.PLAYER_LEFT_SHARE)
        val blockWidth = rightPaneWidth *
            PlayerModeStyle.PLAYER_LYRICS_WIDE_BLOCK_WIDTH_FRACTION
        assertTrue("右ペインより狭い", blockWidth < rightPaneWidth)
        assertTrue("十分な幅がある", blockWidth > 300f)
    }
}
