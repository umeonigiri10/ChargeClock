package com.umeonigiri.chargescreensaver.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.9.0: 横向きの判定と2列レイアウトの寸法（[OrientationLayout]）。
 *
 * 依頼：「設定に横向きを許可するボタンを追加しとこう」。
 *
 *  - 横長かどうかの判定（ほぼ正方形では縦のまま）
 *  - 横向きを許可していないときに縦長の枠へ収めるか・その幅
 *  - 左右のペインの幅の配分（あいだの余白を引いた残りを分ける）
 *  - 横向きのジャケットの一辺が、ペインからはみ出さない
 *  - 低い画面では時計・バッテリーの文字を一段小さくする
 *  - 通知の表示領域が下限・上限に収まる
 */
class OrientationLayoutTest {

    @Test
    fun `横長の画面は横向きとみなす`() {
        assertTrue(OrientationLayout.isLandscape(891f, 411f))
        assertTrue(OrientationLayout.isLandscape(2408f, 1080f))
    }

    @Test
    fun `縦長の画面は横向きではない`() {
        assertFalse(OrientationLayout.isLandscape(411f, 891f))
        assertFalse(OrientationLayout.isLandscape(1080f, 2340f))
    }

    @Test
    fun `ほぼ正方形は縦のまま（2列にしない）`() {
        // 幅と高さの差が LANDSCAPE_MIN_DELTA_DP 未満なら横長としない
        assertFalse(OrientationLayout.isLandscape(400f, 395f))
        assertTrue(OrientationLayout.isLandscape(400f, 395f - 8f))
    }

    @Test
    fun `大きさが無いときは縦のまま`() {
        assertFalse(OrientationLayout.isLandscape(0f, 0f))
        assertFalse(OrientationLayout.isLandscape(Float.NaN, 400f))
        assertFalse(OrientationLayout.isLandscape(400f, -10f))
    }

    @Test
    fun `2列にするのは横向きを許可しているときだけ`() {
        assertTrue(OrientationLayout.usesTwoPane(891f, 411f, allowLandscape = true))
        assertFalse(OrientationLayout.usesTwoPane(891f, 411f, allowLandscape = false))
        // 縦長なら許可していても2列にしない
        assertFalse(OrientationLayout.usesTwoPane(411f, 891f, allowLandscape = true))
    }

    @Test
    fun `縦長の枠は横向きを許可していない横長の画面でだけ必要`() {
        assertTrue(OrientationLayout.needsPortraitFrame(891f, 411f, allowLandscape = false))
        assertFalse(OrientationLayout.needsPortraitFrame(891f, 411f, allowLandscape = true))
        assertFalse(OrientationLayout.needsPortraitFrame(411f, 891f, allowLandscape = false))
    }

    @Test
    fun `縦長の枠は基準の縦長を高さに合わせて縮めた大きさ`() {
        // 高さ411dp → 891dp の基準を 411/891 に縮める（幅は 411 × その倍率）
        val scale = 411f / OrientationLayout.NOMINAL_PORTRAIT_HEIGHT_DP
        assertEquals(
            OrientationLayout.NOMINAL_PORTRAIT_WIDTH_DP * scale,
            OrientationLayout.portraitFrameWidthDp(891f, 411f),
            0.01f
        )
        assertEquals(scale, OrientationLayout.portraitFrameScale(891f, 411f), 0.001f)
        // 幅が狭い画面では、幅に合わせた倍率になり、画面からはみ出さない
        val narrow = OrientationLayout.portraitFrameWidthDp(180f, 411f)
        assertTrue("幅180dpの画面に収まる", narrow <= 180f)
        assertEquals(180f, narrow, 0.01f)
        // 高さが分からないときは幅に合わせる
        assertEquals(120f, OrientationLayout.portraitFrameWidthDp(120f, 0f), 0.01f)
    }

    @Test
    fun `縮小率は1を超えない（縦長の画面では等倍）`() {
        assertEquals(1f, OrientationLayout.portraitFrameScale(411f, 891f), 0.001f)
        assertEquals(1f, OrientationLayout.portraitFrameScale(430f, 900f), 0.001f)
        // 小さい画面でも潰れすぎないよう下限がある
        assertTrue(OrientationLayout.portraitFrameScale(40f, 40f) >= 0.05f)
    }

    @Test
    fun `左右のペインはあいだの余白を引いた残りを分ける`() {
        val (left, right) = OrientationLayout.screensaverPaneWidths(891f, gapDp = 20f)
        assertEquals(891f - 20f, left + right, 0.01f)
        assertEquals((891f - 20f) * OrientationLayout.SCREENSAVER_LEFT_SHARE, left, 0.01f)
        assertTrue("左より右が広い（音楽と通知のほうが広い）", right > left)
    }

    @Test
    fun `プレーヤーのペインはジャケット側が少し狭い`() {
        val (left, right) = OrientationLayout.playerPaneWidths(893f)
        assertEquals(893f - OrientationLayout.PANE_GAP_DP, left + right, 0.01f)
        assertEquals((893f - OrientationLayout.PANE_GAP_DP) * OrientationLayout.PLAYER_LEFT_SHARE, left, 0.01f)
    }

    @Test
    fun `横向きのジャケットはペインの幅と高さに収まる`() {
        // 実機（AQUOS R10 横向き）くらいの左ペイン：幅 380dp・高さ 240dp
        val size = OrientationLayout.playerArtSizeDp(paneWidthDp = 380f, paneHeightDp = 240f)
        assertTrue("幅に収まる", size <= 380f)
        assertTrue("高さに収まる", size <= 240f)
        assertEquals(240f * OrientationLayout.PLAYER_ART_RATIO, size, 0.01f)
    }

    @Test
    fun `横向きのジャケットは大きくしすぎない`() {
        // タブレットのように広くても上限（326dp）を超えない
        val size = OrientationLayout.playerArtSizeDp(paneWidthDp = 800f, paneHeightDp = 700f)
        assertEquals(PlayerModeStyle.ART_MAX_DP, size, 0.01f)
    }

    @Test
    fun `狭いペインではジャケットを最小まで縮めてはみ出さない`() {
        val size = OrientationLayout.playerArtSizeDp(paneWidthDp = 70f, paneHeightDp = 60f)
        assertTrue(size <= 70f)
        assertTrue(size > 0f)
    }

    @Test
    fun `低い画面では時計とバッテリーを一段小さくする`() {
        assertEquals(
            OrientationLayout.LANDSCAPE_CLOCK_COMPACT_SP,
            OrientationLayout.clockFontSizeSp(320f),
            0.01f
        )
        assertEquals(
            OrientationLayout.LANDSCAPE_CLOCK_SP,
            OrientationLayout.clockFontSizeSp(380f),
            0.01f
        )
        assertEquals(
            OrientationLayout.LANDSCAPE_BATTERY_COMPACT_SP,
            OrientationLayout.batteryFontSizeSp(320f),
            0.01f
        )
        assertEquals(
            OrientationLayout.LANDSCAPE_BATTERY_SP,
            OrientationLayout.batteryFontSizeSp(380f),
            0.01f
        )
    }

    @Test
    fun `通知の表示領域は下限と上限に収まる`() {
        assertEquals(
            OrientationLayout.LANDSCAPE_NOTIFICATION_MIN_DP,
            OrientationLayout.notificationViewportDp(100f),
            0.01f
        )
        assertEquals(
            OrientationLayout.LANDSCAPE_NOTIFICATION_MAX_DP,
            OrientationLayout.notificationViewportDp(900f),
            0.01f
        )
        val middle = OrientationLayout.notificationViewportDp(300f)
        assertTrue(middle > OrientationLayout.LANDSCAPE_NOTIFICATION_MIN_DP)
        assertTrue(middle < OrientationLayout.LANDSCAPE_NOTIFICATION_MAX_DP)
    }

    // ------------------------------------------------------------ v1.9.1

    @Test
    fun `通知が無いときはジャケットをめいっぱい大きくする`() {
        // 依頼：「ジャケット拡大時、通知が来てない時はもっとジャケットを大きくしといて」
        //   「あくまで左画面をめいっぱいつかって大きくするだけね」。
        val normal = OrientationLayout.playerArtSizeDp(
            paneWidthDp = 300f,
            paneHeightDp = 320f,
            ratio = OrientationLayout.PLAYER_ART_RATIO
        )
        val filled = OrientationLayout.playerArtSizeDp(
            paneWidthDp = 300f,
            paneHeightDp = 320f,
            ratio = OrientationLayout.PLAYER_ART_FILL_RATIO
        )
        assertEquals("ペインの幅いっぱい（高さに余裕があるとき）", 300f, filled, 0.01f)
        assertTrue("通知があるときより大きい: $normal -> $filled", filled > normal)
    }

    @Test
    fun `ジャケットはペインからはみ出さない`() {
        val size = OrientationLayout.playerArtSizeDp(
            paneWidthDp = 240f,
            paneHeightDp = 520f,
            ratio = OrientationLayout.PLAYER_ART_FILL_RATIO
        )
        assertTrue("幅を超えない: $size", size <= 240f + 0.01f)
        assertTrue(
            "上限も超えない: $size / ${PlayerModeStyle.ART_MAX_DP}",
            size <= PlayerModeStyle.ART_MAX_DP + 0.01f
        )
    }

    @Test
    fun `横向きの歌詞タブのシークバーはペインの7分の8`() {
        // 依頼：「歌詞拡大時の曲の位置操作バーを今の7/8の長さに」。
        assertEquals(7f / 8f, OrientationLayout.PLAYER_LYRICS_SEEK_FRACTION, 0.0001f)
        assertEquals(
            350f * 7f / 8f,
            OrientationLayout.playerLyricsSeekWidthDp(350f),
            0.01f
        )
        assertEquals(0f, OrientationLayout.playerLyricsSeekWidthDp(0f), 0.01f)
    }

    @Test
    fun `横向きプレーヤーの横シフトは廃止され、曲タブも歌詞タブも 0dp で固定`() {
        // v2.1.19: タブ切替で外側のUI（ヘッダー・左ペインの枠や余白）が動かないよう横シフトを廃止。
        assertEquals(0f, OrientationLayout.PLAYER_SONG_WIDE_SHIFT_DP, 0.001f)
        assertEquals(0f, OrientationLayout.PLAYER_LYRICS_WIDE_SHIFT_DP, 0.001f)
    }

    @Test
    fun `横向き歌詞タブは右ペインの左余白と文字サイズでバランスを取る`() {
        // v2.1.19: 横シフトの代わりに、歌詞コンテナの左余白（24〜36dp）と歌詞文字の少し大きめの倍率で調整。
        assertTrue(
            "左余白は 24〜36dp: ${PlayerModeStyle.PLAYER_LYRICS_WIDE_START_INSET_DP}",
            PlayerModeStyle.PLAYER_LYRICS_WIDE_START_INSET_DP in 24f..36f
        )
        assertEquals(
            "既定の歌詞大きさ 100% では 120% 相当（v2.1.20）",
            120,
            PlayerModeStyle.wideLyricsScalePercent(100)
        )
        assertTrue(
            "ユーザー設定より大きくなる: ${PlayerModeStyle.wideLyricsScalePercent(80)} > 80",
            PlayerModeStyle.wideLyricsScalePercent(80) > 80
        )
        assertTrue(
            "上限 140% を超えない: ${PlayerModeStyle.wideLyricsScalePercent(140)}",
            PlayerModeStyle.wideLyricsScalePercent(140) <= 140
        )
    }
}
