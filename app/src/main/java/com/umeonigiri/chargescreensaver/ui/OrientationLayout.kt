package com.umeonigiri.chargescreensaver.ui

import kotlin.math.min

/**
 * 横向き（ランドスケープ）の判定と、2列レイアウトの寸法（v1.9.0）。
 *
 * 依頼：「設定に横向きを許可するボタンを追加しとこう」＋提示した横向き2列レイアウトの
 * UI イメージへの「そうだね」。
 *
 * 役割は3つ。
 *  1. いま横長かどうかを決める（[isLandscape]）。
 *  2. 横向きを許可していないのに画面が横長のとき、縦長の枠に収める（レターボックス）かを
 *     決める（[needsPortraitFrame]・[portraitFrameWidthDp]）。DreamService（本番）の窓は
 *     端末の回転に従うため、`requestedOrientation` のように確実には固定できない。
 *     そのため「縦のまま」は、縦長の枠に中身を置くことで見た目でも保証する。
 *  3. 2列レイアウトの左右の幅・ジャケットの一辺・時計の文字サイズを決める。
 *
 * Android の型を持たない純粋な計算だけを置き、端末なしでもユニットテストで確かめられる。
 */
internal object OrientationLayout {

    /** 横長とみなす幅と高さの差（dp）。ほぼ正方形のときに2列へ切り替わらないようにする。 */
    const val LANDSCAPE_MIN_DELTA_DP = 8f

    /** 充電画面（通常画面）の左ペインの幅の割合。時計・バッテリー。 */
    const val SCREENSAVER_LEFT_SHARE = 0.42f

    /**
     * プレーヤーモードの左ペイン（ジャケット・歌詞タブの曲情報）の幅の割合。
     *
     * v2.1.20: 依頼「まだ歌詞拡大モードの右の空きが気になる」を受け、0.44 → 0.38 へ
     * スリム化した。曲タブの大ジャケットは高さで決まるので大きさはほぼ変わらず、
     * 右ペイン（曲情報・歌詞）が広がる。曲名・シークバー・5ボタンが収まる範囲。
     */
    const val PLAYER_LEFT_SHARE = 0.38f

    /** 左右のペインのあいだ（dp）。 */
    const val PANE_GAP_DP = 20f

    /** プレーヤーモードの左ペインのジャケットが、ペインの幅・高さに占める割合。 */
    const val PLAYER_ART_RATIO = 0.94f

    /**
     * 通知が無いときに、左ペインのジャケットをめいっぱい大きくするときの割合（v1.9.1）。
     *
     * 依頼：「ジャケット拡大時、通知が来てない時はもっとジャケットを大きくしといて」。
     * 「あくまで左画面をめいっぱいつかって大きくするだけね」とも言われたので、
     * ペインの幅・高さのいっぱいまで伸ばす（右ペインへははみ出さない）。
     */
    const val PLAYER_ART_FILL_RATIO = 1.0f

    /**
     * 横向きの音楽プレーヤーモードの「曲」タブ（ジャケット拡大表示）を右へずらす量（dp・v2.1.19）。
     *
     * v2.1.15〜v2.1.18 はタブごとに横シフトしていたが、タブを切り替えるたびにヘッダーや
     * 左ペインの枠まで横に動いて落ち着かないため、v2.1.19 で横シフト方式そのものを廃止し、
     * 曲タブ・歌詞タブとも 0dp（シフトなし）に戻した。
     */
    const val PLAYER_SONG_WIDE_SHIFT_DP = 0f

    /**
     * 横向きの「歌詞」タブ（歌詞拡大表示）を右へずらす量（dp・v2.1.19）。
     *
     * v2.1.19 で横シフト方式を廃止（0dp 固定）。歌詞タブのバランスは外側をずらすのではなく、
     * 右ペインの歌詞コンテナだけ左に余白を取る（[PlayerModeStyle.PLAYER_LYRICS_WIDE_START_INSET_DP]）
     * ＋横画面の歌詞文字を少し大きくする（[PlayerModeStyle.wideLyricsScalePercent]）ことで
     * 整える。外側のUI（ヘッダー・左ペインの枠や余白）はタブを切り替えても一切動かない。
     */
    const val PLAYER_LYRICS_WIDE_SHIFT_DP = 0f

    /**
     * v2.1.15〜2.1.17 の両タブ共通の右シフト量（dp）。
     * v2.1.18 からタブごとの [PLAYER_SONG_WIDE_SHIFT_DP] / [PLAYER_LYRICS_WIDE_SHIFT_DP] に
     * 分けたので、この定数は後方互換のために残す。
     */
    const val PLAYER_WIDE_SHIFT_DP = 14f

    /**
     * 横向きの「歌詞」タブのシークバーの長さ（左右のペインの幅に対する割合・v1.9.1）。
     *
     * 依頼：「歌詞拡大時の曲の位置操作バーを今の7/8の長さに」。
     */
    const val PLAYER_LYRICS_SEEK_FRACTION = 7f / 8f

    /** 横向きの時計の文字サイズ（sp）。 */
    const val LANDSCAPE_CLOCK_SP = 62f

    /** 横向きのバッテリー残量の文字サイズ（sp）。 */
    const val LANDSCAPE_BATTERY_SP = 64f

    /** 横向きで時計・バッテリーを一段小さくする画面の高さ（dp）。 */
    const val COMPACT_HEIGHT_DP = 340f

    /** コンパクトな画面での時計の文字サイズ（sp）。 */
    const val LANDSCAPE_CLOCK_COMPACT_SP = 52f

    /** コンパクトな画面でのバッテリー残量の文字サイズ（sp）。 */
    const val LANDSCAPE_BATTERY_COMPACT_SP = 54f

    /** 横向きの通知の表示領域の下限・上限（dp）。 */
    const val LANDSCAPE_NOTIFICATION_MIN_DP = 96f
    const val LANDSCAPE_NOTIFICATION_MAX_DP = 150f

    /** 横向きの通知の表示領域が、右ペインの高さに占める割合。 */
    const val LANDSCAPE_NOTIFICATION_SHARE = 0.36f

    private fun positive(value: Float): Float =
        if (value.isFinite() && value > 0f) value else 0f

    /**
     * 画面が横長か。
     *
     * 幅が高さより [LANDSCAPE_MIN_DELTA_DP] 以上広いときだけ true。
     * インセットや丸い角のぶん、ほぼ正方形になる端末でも安全側（縦のまま）に倒す。
     */
    fun isLandscape(widthDp: Float, heightDp: Float): Boolean {
        val width = positive(widthDp)
        val height = positive(heightDp)
        if (width <= 0f || height <= 0f) return false
        return width - height >= LANDSCAPE_MIN_DELTA_DP
    }

    /** 2列レイアウトにするか。横向きを許可していて、画面が横長のときだけ。 */
    fun usesTwoPane(widthDp: Float, heightDp: Float, allowLandscape: Boolean): Boolean =
        allowLandscape && isLandscape(widthDp, heightDp)

    /**
     * 縦長の枠に収めるか。
     *
     * 横向きを許可していないのに画面が横長（本番の DreamService が端末の回転に従った場合など）のとき。
     */
    fun needsPortraitFrame(widthDp: Float, heightDp: Float, allowLandscape: Boolean): Boolean =
        !allowLandscape && isLandscape(widthDp, heightDp)

    /**
     * 縦向きの画面を置くときの「基準の大きさ」（dp）。
     *
     * 縦向きのレイアウトは文字の大きさが固定（時計 86sp・残量 94sp）なので、そのまま
     * 横長の枠へ入れると折り返して欠けてしまう。基準の縦長の大きさで組んでから
     * まとめて縮めることで、縦向きの見た目をそのまま小さく見せる。
     * 値は AQUOS R10（411×891dp）を基準にしている。
     */
    const val NOMINAL_PORTRAIT_WIDTH_DP = 411f
    const val NOMINAL_PORTRAIT_HEIGHT_DP = 891f

    /**
     * 縦長の枠に収めるときの縮小率。
     *
     * 基準の縦長（[NOMINAL_PORTRAIT_WIDTH_DP] × [NOMINAL_PORTRAIT_HEIGHT_DP]）を、
     * 画面の高さ・幅の両方に収まる倍率（1 を超えない）。
     */
    fun portraitFrameScale(maxWidthDp: Float, maxHeightDp: Float): Float {
        val width = positive(maxWidthDp)
        val height = positive(maxHeightDp)
        val byHeight = if (height > 0f) height / NOMINAL_PORTRAIT_HEIGHT_DP else 1f
        val byWidth = if (width > 0f) width / NOMINAL_PORTRAIT_WIDTH_DP else 1f
        return min(byHeight, byWidth).coerceIn(0.05f, 1f)
    }

    /**
     * 縦長の枠の幅（dp）。基準の幅を [portraitFrameScale] で縮めたもの。
     * 画面の幅を超えない。
     */
    fun portraitFrameWidthDp(maxWidthDp: Float, maxHeightDp: Float): Float {
        val width = positive(maxWidthDp)
        val wanted = NOMINAL_PORTRAIT_WIDTH_DP * portraitFrameScale(maxWidthDp, maxHeightDp)
        return if (width > 0f) min(wanted, width) else wanted
    }

    /**
     * 左右のペインの幅（dp）。[leftShare] は左ペインの割合、あいだに [gapDp] を空ける。
     */
    fun paneWidths(totalWidthDp: Float, gapDp: Float, leftShare: Float): Pair<Float, Float> {
        val total = positive(totalWidthDp)
        val gap = positive(gapDp).coerceAtMost(total * 0.4f)
        val usable = (total - gap).coerceAtLeast(0f)
        val share = leftShare.coerceIn(0.2f, 0.8f)
        val left = usable * share
        return left to (usable - left)
    }

    /** 充電画面（通常画面）の左右のペインの幅（dp）。 */
    fun screensaverPaneWidths(totalWidthDp: Float, gapDp: Float = PANE_GAP_DP): Pair<Float, Float> =
        paneWidths(totalWidthDp, gapDp, SCREENSAVER_LEFT_SHARE)

    /** プレーヤーモードの左右のペインの幅（dp）。 */
    fun playerPaneWidths(totalWidthDp: Float, gapDp: Float = PANE_GAP_DP): Pair<Float, Float> =
        paneWidths(totalWidthDp, gapDp, PLAYER_LEFT_SHARE)

    /**
     * 横向きのプレーヤー左ペインのジャケットの一辺（dp）。
     *
     * ペインの幅・高さの両方に収め、縦向きと同じ上限（[PlayerModeStyle.ART_MAX_DP]）は超えない。
     * 小さすぎるときは [PlayerModeStyle.ART_MIN_DP] まで（はみ出す場合はペインに合わせる）。
     * [ratio] は通知が無いときに [PLAYER_ART_FILL_RATIO]（＝めいっぱい）にするために使う。
     */
    fun playerArtSizeDp(
        paneWidthDp: Float,
        paneHeightDp: Float,
        ratio: Float = PLAYER_ART_RATIO
    ): Float {
        val width = positive(paneWidthDp)
        val height = positive(paneHeightDp)
        if (width <= 0f) return PlayerModeStyle.ART_MIN_DP
        val share = if (ratio.isFinite()) ratio.coerceIn(0.5f, 1f) else PLAYER_ART_RATIO
        val byWidth = width * share
        val byHeight = if (height > 0f) height * share else byWidth
        val wanted = min(byWidth, byHeight)
        return wanted
            .coerceIn(min(PlayerModeStyle.ART_MIN_DP, width), PlayerModeStyle.ART_MAX_DP)
            .coerceAtMost(width)
    }

    /** 横向きの「歌詞」タブのシークバーの幅（dp）。ペインの幅の [PLAYER_LYRICS_SEEK_FRACTION]。 */
    fun playerLyricsSeekWidthDp(paneWidthDp: Float): Float =
        positive(paneWidthDp) * PLAYER_LYRICS_SEEK_FRACTION

    /** 横向きの時計の文字サイズ（sp）。低い画面では一段小さくして、下の内容と重ならないようにする。 */
    fun clockFontSizeSp(heightDp: Float): Float =
        if (positive(heightDp) in 0.01f..COMPACT_HEIGHT_DP) LANDSCAPE_CLOCK_COMPACT_SP
        else LANDSCAPE_CLOCK_SP

    /** 横向きのバッテリー残量の文字サイズ（sp）。 */
    fun batteryFontSizeSp(heightDp: Float): Float =
        if (positive(heightDp) in 0.01f..COMPACT_HEIGHT_DP) LANDSCAPE_BATTERY_COMPACT_SP
        else LANDSCAPE_BATTERY_SP

    /**
     * v2.1.9: 横向きの v1.x 配置（残量と充電情報を分割表示）で左列をコンパクトに収めるときの
     * 時計・残量の文字サイズ（sp）。分割表示は左列に時計・残量・充電情報が縦に積まれて
     * 高さが溢れ、充電情報の下端（電圧・推定時間など）がテロップに被って切れるため、
     * テロップのぶんを除いた高さが足りないときは一段小さくする。
     */
    const val LANDSCAPE_SPLIT_CLOCK_SP = 46f
    const val LANDSCAPE_SPLIT_BATTERY_SP = 46f

    /** 横向きでニューステロップ（下部 30dp）を避けるための予約高さ（dp）。 */
    const val LANDSCAPE_TICKER_RESERVE_DP = 30f

    /**
     * v2.1.9: 横向きの v1.x 配置（分割表示）で、左列の時計・残量・充電情報を
     * 小さめの余白・文字サイズへ切り替えるか。
     * テロップのぶんを除いた左列の使える高さが [COMPACT_HEIGHT_DP] 以下のとき true。
     */
    fun splitLeftCompact(heightDp: Float, tickerVisible: Boolean): Boolean {
        val available = positive(heightDp) - if (tickerVisible) LANDSCAPE_TICKER_RESERVE_DP else 0f
        return available > 0f && available <= COMPACT_HEIGHT_DP
    }

    /**
     * 横向きの通知の表示領域の高さ（dp）。
     * 右ペインの高さの [LANDSCAPE_NOTIFICATION_SHARE] を目安に、下限・上限へ収める。
     */
    fun notificationViewportDp(paneHeightDp: Float): Float {
        val height = positive(paneHeightDp)
        val wanted = if (height <= 0f) {
            LANDSCAPE_NOTIFICATION_MIN_DP
        } else {
            height * LANDSCAPE_NOTIFICATION_SHARE
        }
        return wanted.coerceIn(LANDSCAPE_NOTIFICATION_MIN_DP, LANDSCAPE_NOTIFICATION_MAX_DP)
    }
}
