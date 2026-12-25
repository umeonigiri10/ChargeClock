package com.umeonigiri.chargescreensaver.ui

/**
 * 再生中メディア帯（ジャケット・曲名／歌手名・シークバー・操作ボタン）の寸法（v1.4.5）。
 *
 * 実機で曲名が「不規則性エント…」のように切れていたため、v1.4.5 で操作ボタン群を下段へ下げ、
 * 曲名・歌手名の表示幅を右端まで広げた。
 *
 *   上段: [ジャケット] [曲名 / 歌手名（右端までフル幅）]
 *   下段: [経過時間 + シークバー + 全体時間] [前へ・再生/一時停止・次へ]
 *
 * 下段の高さは再生ボタン（44dp）で決まるので、ジャケット（84dp）とほぼ同じ高さに収まり、
 * 下の歌詞パネルや通知カードを圧迫しない。
 */
internal object MediaBandStyle {

    /** ジャケットの一辺（dp）。 */
    const val ART_SIZE_DP = 84f

    /** ジャケットと曲情報のあいだ（dp）。 */
    const val ART_GAP_DP = 14f

    /** 曲名と歌手名のあいだ（dp）。 */
    const val TITLE_ARTIST_GAP_DP = 2f

    /** 曲名の文字サイズ（sp）。v1.9.7 で定数化（開閉の移動で同じ値を使う）。 */
    const val TITLE_FONT_SIZE_SP = 16f

    /** 歌手名の文字サイズ（sp）。v1.9.7 で定数化。 */
    const val ARTIST_FONT_SIZE_SP = 12f

    /**
     * 歌手名と提供元クレジットのあいだ（dp）。v1.6.8
     *
     * クレジットを「歌手名と同じ行の右端」に置くようになり、歌手名の文字に
     * くっついて見えないよう、少しだけ間を空ける。
     */
    const val ARTIST_ATTRIBUTION_GAP_DP = 6f

    /**
     * 歌手名と同じ行の右端に置く提供元クレジットの横幅の上限（行の幅に対する割合）。v2.3.6
     *
     * クレジットは中身の幅だけを占め、行幅のこの割合を超えるときは Ellipsis で切り詰める。
     * 歌手名（weight(1f)）に残り半分以上の幅を残し、長い名前でも潰れないようにする。
     * v2.3.7: 0.45 → 0.58。歌手名が短いときに右側の余白があるのにクレジットが切れることが
     * ないよう、歌手名に残す幅を 42% 以上に緩めた（`Lyrics by 〜` のラベルは短いので
     * 通常の幅では自然幅のまま収まる）。
     */
    const val ARTIST_CREDIT_MAX_FRACTION = 0.58f

    /** 曲名・歌手名とシークバー行のあいだ（dp）。 */
    const val LINES_TO_SEEK_GAP_DP = 8f

    /** 下段でシークバーと操作ボタン群のあいだに空ける幅（dp）。 */
    const val CONTROLS_GAP_DP = 10f

    /**
     * 前へ／次へのボタン（タップ領域）の一辺（dp）。
     *
     * v1.9.8: プレーヤーモードと同じ「トーナルな丸」のボタンになったので、地色の丸が
     * 窮屈に見えないよう 30 → **32** へ広げた（再生ボタン 44 に対する比率も、
     * プレーヤーの 52 / 66 に近づく）。これ以上広げると下段のシークバーが 70dp を切る。
     */
    const val SIDE_BUTTON_SIZE_DP = 32f

    /** 前へ／次への記号の大きさ（dp）。v1.9.8: 丸の中に収まる 17。 */
    const val SIDE_ICON_SIZE_DP = 17f

    /**
     * 前へ／次への記号が、タップ領域の一辺に占める割合（v1.9.7）。
     * 開閉の移動で、プレーヤー側の割合へ向かって補間する。
     */
    const val PREV_ICON_FRACTION = SIDE_ICON_SIZE_DP / SIDE_BUTTON_SIZE_DP

    /** 再生／一時停止ボタンの直径（dp）。 */
    const val PLAY_BUTTON_SIZE_DP = 44f

    /** 再生／一時停止の記号の大きさ（dp）。 */
    const val PLAY_ICON_SIZE_DP = 22f

    /** 再生／一時停止の記号が、ボタンの直径に占める割合（v1.9.7）。 */
    const val PLAY_ICON_FRACTION = PLAY_ICON_SIZE_DP / PLAY_BUTTON_SIZE_DP

    /**
     * 前へ／次へと再生ボタンのあいだ（dp）。
     * v1.9.8: 地色のある丸どうしがくっついて見えないよう 2 → 4。
     */
    const val BUTTON_GAP_DP = 4f

    /** 操作ボタン群の合計幅（dp）。 */
    const val CONTROLS_WIDTH_DP =
        SIDE_BUTTON_SIZE_DP + BUTTON_GAP_DP + PLAY_BUTTON_SIZE_DP +
            BUTTON_GAP_DP + SIDE_BUTTON_SIZE_DP

    /** シークバー行の高さ（触りやすい当たり判定を含む、dp）。 */
    const val SEEK_ROW_HEIGHT_DP = 32f

    // ---------------------------------------------------------------- ビジュアライザー（v1.4.9 / v1.4.10）
    // 下段は [経過時間 + シークバー + 全体時間] [ビジュアライザー] [前へ・再生/一時停止・次へ]
    // の順に並べる。ビジュアライザーはシークバーとボタンのすき間に置き、
    // 狭い画面では幅とバーの本数を落としてシークバーを潰さないようにする。
    //
    // v1.4.10: 実機で「ビジュアライザーは短くていい／シークバーが短くなりすぎる」との
    //   フィードバックを受け、幅を 44dp・12本 → 26dp・6本へ詰めた（標準サイズで
    //   シークバーが約20dp広がる）。バーは太めのほうが遠目でも動きが分かる。

    /** ビジュアライザーの幅（dp）。標準・やや狭い・狭い画面の3段階。 */
    const val VISUALIZER_WIDTH_DP = 26f
    const val VISUALIZER_COMPACT_WIDTH_DP = 22f
    const val VISUALIZER_NARROW_WIDTH_DP = 18f

    /** バーの本数（幅に合わせて 6 → 5 → 4）。 */
    const val VISUALIZER_BAR_COUNT = 6
    const val VISUALIZER_COMPACT_BAR_COUNT = 5
    const val VISUALIZER_NARROW_BAR_COUNT = 4

    /** ビジュアライザーの左右に空ける幅（dp）。 */
    const val VISUALIZER_GAP_DP = 4f

    /** ビジュアライザーの高さ（dp）。下段の高さ（44dp）の中で上下に余白を残す。
     *
     * v1.5.2: 24 → **18**。6本の丸いバーがひっついて見えるくらいまで縮め、
     * iOS の波形のような「まとまったプロポーション」にした（伸びすぎる縦線を防ぐ）。
     * v1.5.3: 実機の「もう少し縦は大きくしていいかも」を受けて **18 → 26**。
     * 操作ボタン（44dp）とシークバー行（32dp）のあいだで上下の伸縮がはっきり見え、
     * 丸い最小ドット（標準で 3dp）と上下中央揃えはそのまま。
     */
    const val VISUALIZER_HEIGHT_DP = 26f

    /** バーどうしのすき間（dp）。26dp に6本なので、細すぎない 1.6dp にする。 */
    const val VISUALIZER_BAR_GAP_DP = 1.6f

    /** 時間表示（経過・全体）のぶんとして見込む幅（dp）。10sp の数字4桁＋すき間。 */
    const val TIME_LABEL_WIDTH_DP = 22f
    const val TIME_LABEL_GAP_DP = 6f

    /** シークバー行をこの幅以上に保てるなら標準サイズにする（曲情報の幅、dp）。 */
    const val VISUALIZER_WIDE_MIN_CONTENT_DP = 250f
    const val VISUALIZER_COMPACT_MIN_CONTENT_DP = 210f

    /** ビジュアライザーの幅（dp）。曲情報に使える幅に応じて3段階。 */
    fun visualizerWidthDp(contentWidthDp: Float): Float = when {
        contentWidthDp >= VISUALIZER_WIDE_MIN_CONTENT_DP -> VISUALIZER_WIDTH_DP
        contentWidthDp >= VISUALIZER_COMPACT_MIN_CONTENT_DP -> VISUALIZER_COMPACT_WIDTH_DP
        else -> VISUALIZER_NARROW_WIDTH_DP
    }

    /** ビジュアライザーのバーの本数。幅に合わせて減らす。 */
    fun visualizerBarCount(contentWidthDp: Float): Int = when {
        contentWidthDp >= VISUALIZER_WIDE_MIN_CONTENT_DP -> VISUALIZER_BAR_COUNT
        contentWidthDp >= VISUALIZER_COMPACT_MIN_CONTENT_DP -> VISUALIZER_COMPACT_BAR_COUNT
        else -> VISUALIZER_NARROW_BAR_COUNT
    }

    /** ビジュアライザー（左右のすき間を含む）が下段で占める幅（dp）。 */
    fun visualizerBlockWidthDp(contentWidthDp: Float): Float =
        visualizerWidthDp(contentWidthDp) + VISUALIZER_GAP_DP * 2f

    /**
     * バー1本の幅（dp）。描画（`AudioVisualizerBars`）と同じ計算。
     *
     * v1.5.2 から、無音時の最小の高さをこの幅と同じにしている（真円のドット）。
     * v1.5.3 で高さを 26dp に戻したので、伸びしろはドットの約 8.7 倍。
     * 標準サイズ（26dp・6本・すき間 1.6dp）では 3dp の丸い粒が並ぶ。
     */
    fun visualizerBarWidthDp(contentWidthDp: Float): Float {
        val count = visualizerBarCount(contentWidthDp).coerceAtLeast(1)
        val total = visualizerWidthDp(contentWidthDp) -
            VISUALIZER_BAR_GAP_DP * (count - 1)
        return (total / count).coerceAtLeast(0f)
    }

    /** 無音時に見えるドットの直径（dp）。バーの幅と同じなので、縦横が同じ真円になる。 */
    fun visualizerDotDiameterDp(contentWidthDp: Float): Float = visualizerBarWidthDp(contentWidthDp)

    /** 下段でシークバー側に残る幅（dp）。 */
    fun seekRowWidthDp(contentWidthDp: Float, showVisualizer: Boolean): Float {
        val visualizer = if (showVisualizer) visualizerBlockWidthDp(contentWidthDp) else 0f
        return (contentWidthDp - visualizer - CONTROLS_GAP_DP - CONTROLS_WIDTH_DP)
            .coerceAtLeast(0f)
    }

    /** シークバーそのものに残る幅（dp、時間表示を引いたあと）。 */
    fun seekBarWidthDp(contentWidthDp: Float, showVisualizer: Boolean): Float =
        (seekRowWidthDp(contentWidthDp, showVisualizer) -
            (TIME_LABEL_WIDTH_DP * 2f + TIME_LABEL_GAP_DP * 2f)).coerceAtLeast(0f)

    /** 下段（シークバー＋操作ボタン）の高さ（dp）。再生ボタンの直径で決まる。 */
    fun bottomRowHeightDp(): Float = maxOf(SEEK_ROW_HEIGHT_DP, PLAY_BUTTON_SIZE_DP)

    /** ジャケットのぶんだけ差し引いた、曲情報に使える幅（dp）。 */
    private fun contentWidthDp(bandWidthDp: Float, showAlbumArt: Boolean): Float {
        val art = if (showAlbumArt) ART_SIZE_DP + ART_GAP_DP else 0f
        return (bandWidthDp - art).coerceAtLeast(0f)
    }

    /** v1.4.5 の2段構成で、曲名・歌手名に使える幅（dp）。右端までフル幅。 */
    fun titleWidthDp(bandWidthDp: Float, showAlbumArt: Boolean): Float =
        contentWidthDp(bandWidthDp, showAlbumArt)

    /**
     * 提供元クレジットを歌手名の行（2行目）の右端に置いたとき、曲名に使える幅（dp）。v1.6.8
     *
     * v1.4.7〜v1.6.7 はクレジットを曲名と同じ行に並べていたため、曲名の幅が
     * クレジットのぶんだけ詰まっていた。クレジットを2行目へ下げたので、
     * 曲名は帯の幅いっぱい（ジャケットのぶんだけ引いた幅）を使える。
     */
    fun titleWidthWithInlineCreditDp(bandWidthDp: Float, showAlbumArt: Boolean): Float =
        titleWidthDp(bandWidthDp, showAlbumArt)

    /**
     * 曲名の行から、クレジットを横に並べていたぶんの幅（目安）を引いた値。v1.6.7 まで。
     * 回帰確認用（新しい並びでは [titleWidthWithInlineCreditDp] の方が広い）。
     */
    fun titleWidthWithCreditOnTitleRowDp(
        bandWidthDp: Float,
        showAlbumArt: Boolean,
        attributionWidthDp: Float
    ): Float = (titleWidthDp(bandWidthDp, showAlbumArt) - attributionWidthDp)
        .coerceAtLeast(0f)

    /**
     * v1.4.4 までの1段構成で曲名・歌手名に使えていた幅（dp）。
     * 右側に操作ボタン群とその余白があったぶんだけ狭い（比較・回帰確認用）。
     */
    fun previousTitleWidthDp(bandWidthDp: Float, showAlbumArt: Boolean): Float =
        (contentWidthDp(bandWidthDp, showAlbumArt) - CONTROLS_WIDTH_DP - CONTROLS_GAP_DP)
            .coerceAtLeast(0f)

    /** 2段構成にしたことで曲名の幅が何倍になったか（1.0 = 変わらない）。 */
    fun titleWidthRatio(bandWidthDp: Float, showAlbumArt: Boolean): Float {
        val previous = previousTitleWidthDp(bandWidthDp, showAlbumArt)
        if (previous <= 0f) return 1f
        return titleWidthDp(bandWidthDp, showAlbumArt) / previous
    }
}
