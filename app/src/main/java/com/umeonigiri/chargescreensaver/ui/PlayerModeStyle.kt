package com.umeonigiri.chargescreensaver.ui

import com.umeonigiri.chargescreensaver.data.JacketLyricsDisplay
import com.umeonigiri.chargescreensaver.data.LyricsSizeScale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 音楽プレーヤーモード（v1.7.0）の寸法と計算。
 *
 * 依頼：「アルバムジャケットをタップしたら YouTube Music 風の音楽プレーヤーに展開して」
 * ＋「できたら Apple Music のような美しいデザインにしてほしいな」。
 *
 * 画面は上から、①1行ヘッダー（閉じる＋時計／充電）②[曲|歌詞]ピル
 * ③タブの中身 ④1件だけ収まる通知スロット、の順に積む。
 *
 * Android の型を持たない純粋な計算だけをここに置き、端末なしでもユニットテストで
 * 「ジャケットが画面に収まる」「通知カードがちょうど1枚入る」「充電の1行が正しい」を
 * 確かめられるようにしている。
 */
internal object PlayerModeStyle {

    /** 画面の左右の余白（dp）。 */
    const val SIDE_PADDING_DP = 20f

    // ---------------------------------------------------------------- 画面の余白（v1.7.3）

    /**
     * 画面の上端から中身までの最低の余白（dp）。
     *
     * v1.7.2 までは上 8dp で、実機（AQUOS R10）では一番上のヘッダーがステータスバー／
     * インカメラのすぐ際まで詰まっていた（本人の「全体のUIをもう少し下に下げて欲しい」）。
     * インセットが 0 のとき（スクリーンセーバーでバーを隠しているときや、テスト）でも
     * この値は必ず確保する。
     */
    const val CONTENT_TOP_PADDING_MIN_DP = 40f

    /** システムのインセット（ステータスバー・インカメラ）に足す余白（dp）。 */
    const val CONTENT_TOP_INSET_GAP_DP = 14f

    /** 画面の下端の余白（dp）。上を下げたぶん、下も少しだけ広げて全体のバランスを取る。 */
    const val CONTENT_BOTTOM_PADDING_DP = 12f

    /**
     * 中身の上の余白（dp）。[insetTopDp] はステータスバー・インカメラの上インセット。
     * インセット＋[CONTENT_TOP_INSET_GAP_DP] と [CONTENT_TOP_PADDING_MIN_DP] の大きい方。
     */
    fun contentTopPaddingDp(insetTopDp: Float): Float {
        val inset = if (insetTopDp.isFinite()) insetTopDp.coerceAtLeast(0f) else 0f
        return max(CONTENT_TOP_PADDING_MIN_DP, inset + CONTENT_TOP_INSET_GAP_DP)
    }

    // ---------------------------------------------------------------- 横画面の余白（v2.1.20）

    /**
     * 横画面プレーヤーの上端の最低の余白（dp・v2.1.20）。
     *
     * 依頼：「あとUIをもう少し上にずらしてもいいんじゃないかな」。
     * v1.7.3 の 40dp は上端の余白が広く見えていたので、横画面では 20dp まで詰めて
     * ヘッダーと中身を上へ寄せる（パンチホールは左右の displayCutout インセットで避ける）。
     */
    const val LANDSCAPE_CONTENT_TOP_PADDING_MIN_DP = 20f

    /** 横画面でシステムの上インセットに足す余白（dp・v2.1.20）。 */
    const val LANDSCAPE_CONTENT_TOP_INSET_GAP_DP = 8f

    /**
     * 横画面プレーヤーの下端の余白（dp・v2.1.20）。
     *
     * 依頼：「下端の操作ボタンが画面下端ギリギリまで下がっている」。
     * 上を詰めたぶん、下は 12dp から 20dp へ少し広げて操作ボタンを画面の縁から離す。
     */
    const val LANDSCAPE_CONTENT_BOTTOM_PADDING_DP = 20f

    /** 横画面でシステムの下端インセットに足す余白（dp・v2.1.20）。 */
    const val LANDSCAPE_CONTENT_BOTTOM_INSET_GAP_DP = 8f

    /** 横画面プレーヤーの中身の上の余白（dp）。インセット＋余白と最低余白の大きい方。 */
    fun landscapeContentTopPaddingDp(insetTopDp: Float): Float {
        val inset = if (insetTopDp.isFinite()) insetTopDp.coerceAtLeast(0f) else 0f
        return max(LANDSCAPE_CONTENT_TOP_PADDING_MIN_DP, inset + LANDSCAPE_CONTENT_TOP_INSET_GAP_DP)
    }

    /** 横画面プレーヤーの中身の下の余白（dp）。インセット＋余白と最低余白の大きい方。 */
    fun landscapeContentBottomPaddingDp(insetBottomDp: Float): Float {
        val inset = if (insetBottomDp.isFinite()) insetBottomDp.coerceAtLeast(0f) else 0f
        return max(
            LANDSCAPE_CONTENT_BOTTOM_PADDING_DP,
            inset + LANDSCAPE_CONTENT_BOTTOM_INSET_GAP_DP
        )
    }

    /** 縦画面プレーヤーの中身の下の余白（dp）。下端インセットがあればその外まで確保する。 */
    fun portraitContentBottomPaddingDp(insetBottomDp: Float): Float {
        val inset = if (insetBottomDp.isFinite()) insetBottomDp.coerceAtLeast(0f) else 0f
        return if (inset > 0f) max(CONTENT_BOTTOM_PADDING_DP, inset + 8f) else CONTENT_BOTTOM_PADDING_DP
    }

    /**
     * ヘッダー行の高さ（dp）。閉じるボタンの直径で決まる。
     * v2.3.16: 38dp → 44dp のタップ領域（[CcTouch.CompactMin]）に合わせて 40 → 44。
     */
    const val HEADER_HEIGHT_DP = 44f

    /**
     * 閉じるボタン（⌄）の直径（dp）。
     * v2.3.16: 38 → 44。HIG 44pt / Atlassian 44px に合わせた最小タップ領域。
     */
    const val CLOSE_BUTTON_SIZE_DP = 44f

    /** 閉じるボタンの中の記号の大きさ（dp）。 */
    const val CLOSE_ICON_SIZE_DP = 22f

    /**
     * [曲|歌詞] ピルの幅・高さ（dp）。
     * v2.1.19 でピルは削除したが、[PlayerM3.tabCornerDp] の既定高さ（TAB_CHIP_HEIGHT_DP）が
     * 参照するため残している。
     */
    const val TAB_PILL_WIDTH_DP = 176f
    const val TAB_PILL_HEIGHT_DP = 38f

    /** ピルの中の余白（dp）。選択中のお薬の形がこの内側に収まる。 */
    const val TAB_PILL_INSET_DP = 3f

    /** ピルの中のチップの高さ（dp）。M3E の ButtonGroup のチップはこの中で伸び縮みする。 */
    const val TAB_CHIP_HEIGHT_DP = TAB_PILL_HEIGHT_DP - TAB_PILL_INSET_DP * 2f

    /** 曲名の文字サイズ（sp）。 */
    const val TITLE_FONT_SIZE_SP = 26f

    /** 歌手名の文字サイズ（sp）。v2.3.16: 14.5 → 14（[CcType.RowTitle] の役割に統一）。 */
    const val ARTIST_FONT_SIZE_SP = 14f

    /** ジャケットと曲名のあいだ（dp）。 */
    const val ART_TO_TITLE_GAP_DP = 20f

    /** 曲名と歌手名のあいだ（dp）。 */
    const val TITLE_ARTIST_GAP_DP = 4f

    /** 曲情報と1行歌詞プレビューのあいだ（dp）。 */
    const val INFO_TO_PREVIEW_GAP_DP = 14f

    /**
     * 1行歌詞プレビューの高さ（dp・v1.7.1）。
     * 歌詞の行でも間奏の「・・・」でも同じ高さにして、切り替わっても下の要素が動かないようにする。
     */
    const val PREVIEW_HEIGHT_DP = 42f

    /** 1行プレビューの中の「・・・」を、通常画面より少しだけ縮める倍率（v1.7.1）。 */
    const val PREVIEW_DOT_SCALE = 0.9f

    /** 歌詞プレビューとビジュアライザーのあいだ（dp）。 */
    const val PREVIEW_TO_VISUALIZER_GAP_DP = 12f

    /** ビジュアライザーの幅・高さ（dp）。6本の丸いバーが並ぶ。 */
    const val VISUALIZER_WIDTH_DP = 96f
    const val VISUALIZER_HEIGHT_DP = 22f

    /** ビジュアライザーとシークバーのあいだ（dp）。 */
    const val VISUALIZER_TO_SEEK_GAP_DP = 10f

    /** 時刻表示の文字サイズ（sp）。 */
    const val TIME_FONT_SIZE_SP = 11f

    /** シークバー行の高さ（触りやすい当たり判定を含む、dp）。 */
    const val SEEK_ROW_HEIGHT_DP = 26f

    /** シークバー行と再生コントロールのあいだ（dp）。 */
    const val SEEK_TO_CONTROLS_GAP_DP = 10f

    /** 再生／一時停止ボタンの直径（dp）。 */
    const val PLAY_BUTTON_DP = 66f

    /** 再生ボタンの中の記号の大きさ（dp）。 */
    const val PLAY_ICON_DP = 30f

    /** 前へ／次へのタップ領域（dp）。M3E のトーナルなアイコンボタン。 */
    const val SKIP_BUTTON_DP = 52f

    /** 前へ／次への記号の大きさ（dp）。 */
    const val SKIP_ICON_DP = 26f

    /**
     * 前へ／次への記号が、タップ領域の一辺に占める割合（v1.9.7）。
     * 通常画面（[MediaBandStyle.PREV_ICON_FRACTION]）から開閉の移動で補間する。
     */
    const val SKIP_ICON_FRACTION = SKIP_ICON_DP / SKIP_BUTTON_DP

    /** 再生／一時停止の記号が、ボタンの直径に占める割合（v1.9.7）。 */
    const val PLAY_ICON_FRACTION = PLAY_ICON_DP / PLAY_BUTTON_DP

    /**
     * 外側の機能ボタン（-10秒・タイミング調整）のタップ領域（dp）。
     * v2.3.16: 46 → 48。M3 の最小タップ領域（[CcTouch.MinTarget]）へ揃えた。
     */
    const val OUTER_BUTTON_DP = 48f

    /** ジャケットの角丸（dp）。上品な丸み。v2.3.16: 18 → 20（[CcRadius.Artwork]）。 */
    const val ART_CORNER_DP = 20f

    /**
     * ジャケットの影の高さ（dp）。
     *
     * v2.5.18: 依頼「ジャケット画像の切り替わりの時に一瞬カードの背景に不自然な四角が出てくる」。
     * 26dp の影は角丸の外へ広がるが、ジャケットは曲切替の [AnimatedContent]
     * （`SizeTransform(clip = true)` の既定の矩形クリップ）にジャケットの一辺ちょうどで囲まれており、
     * 切り替えのフェード中（半透明）に影が矩形の内側（角丸の切り欠き）だけで切られて
     * 「不自然な四角」として見えていた。v2.5.15 の通知カード・v2.3.9 のプレーヤー通知カードと
     * 同じ原因なので、影を 0dp にして角丸どおりアンビエントが透き通るようにした
     * （角丸 20dp・背景色・寸法は従来どおり）。
     */
    const val ART_SHADOW_DP = 0f

    /** ジャケットの一辺の上限（dp）。タブレット・横向きで大きくなりすぎない。 */
    const val ART_MAX_DP = 326f

    /** ジャケットの一辺が、中身の幅に占める割合。 */
    const val ART_WIDTH_RATIO = 0.84f

    /**
     * 通知が無いときに、縦画面のジャケットを広げる割合（v1.9.8）。
     *
     * 依頼：「縦画面のプレーヤーモードでも、通知が来ていないときはジャケットを最大化」。
     * 横画面の「通知なし時拡大」（[OrientationLayout.PLAYER_ART_FILL_RATIO]）と同じ考えで、
     * 幅の余白も詰めて可能な限り大きくする。
     */
    const val ART_WIDTH_RATIO_FILLED = 0.94f

    /** 通知が無いときのジャケットの一辺の上限（dp・v1.9.8）。 */
    const val ART_MAX_FILLED_DP = 364f

    /** 通知の上に空ける余白（dp・v1.9.8。通知が無いときは詰める）。 */
    const val NOTIFICATION_TOP_GAP_DP = 6f

    // ---------------------------------------------------------------- 縦画面の曲タブ（v1.9.13）

    /**
     * ヘッダーとタブの中身のあいだ（dp・v1.9.13）。
     *
     * 依頼：「音楽プレーヤー中、全体のUIをもう少し上に上げ」。
     * v1.9.12 までの 10dp から詰めて、全体を少し上へ寄せる。
     */
    const val PORTRAIT_HEADER_GAP_DP = 8f

    /**
     * ヘッダーとタブの中身のあいだの余白（dp・v2.1.19）。
     *
     * v2.1.18 までは [曲|歌詞] ピルとタブの中身のあいだ（10dp）だった値を、
     * v2.1.19 でピルを削除したことに伴い、ヘッダーからタブの中身までの余白として引き継ぐ。
     */
    const val PORTRAIT_CONTENT_GAP_DP = 10f

    /**
     * ヘッダーからタブの中身までの高さ（dp・v2.1.19）。
     * ジャケットの一辺を、画面の高さからこの高さを引いて決める。
     * v2.1.19 で [曲|歌詞] ピル（38dp）を削除したので、そのぶんタブの中身が広がる。
     */
    const val PORTRAIT_HEADER_BLOCK_DP =
        HEADER_HEIGHT_DP + PORTRAIT_HEADER_GAP_DP + PORTRAIT_CONTENT_GAP_DP

    /**
     * 曲名・歌手名の塊の高さ（dp）。曲名の行（[SONG_INFO_TITLE_LINE_DP]）＋すき間＋歌手名の行。
     */
    const val SONG_INFO_HEIGHT_DP = 34f + TITLE_ARTIST_GAP_DP + 20f

    /** 曲名の行の高さ（dp）。ビジュアライザーをこの行の真横に揃える。 */
    const val SONG_INFO_TITLE_LINE_DP = 34f

    /**
     * 歌詞拡大モード（横向きの歌詞タブ）の左ペインで、曲名・歌手名の下に空けていた
     * 2行クレジットの高さ（dp・v2.2.10）。
     *
     * v2.3.8: 提供元クレジットを右ペインの「歌詞の上」へ移したため、左ペインの高さ予約は
     * 廃止した（[WIDE_LYRICS_INFO_BLOCK_DP] を使う）。定数は旧版との比較用に残す。
     */
    const val LYRICS_CREDIT_BLOCK_DP = 30f

    /**
     * 横向き・歌詞拡大モード（通知なし）の左ペインで、大ジャケットの下に積む曲情報の高さ（dp・v2.3.8）。
     *
     * ジャケットと曲名のあいだ（[ART_TO_TITLE_GAP_DP]）＋曲名・歌手名の塊（[SONG_INFO_HEIGHT_DP]）。
     * クレジットを歌詞の上へ移したので [LYRICS_CREDIT_BLOCK_DP] の予約は含めない。
     * 空いた高さ（従来 30dp）はそのまま大ジャケットに回る。
     */
    const val WIDE_LYRICS_INFO_BLOCK_DP = ART_TO_TITLE_GAP_DP + SONG_INFO_HEIGHT_DP

    /**
     * v2.3.8: 横向き・歌詞拡大モードの右ペインで、歌詞の上に置いた提供元クレジットと
     * 歌詞エリアのあいだ（dp）。
     */
    const val LYRICS_CREDIT_BELOW_GAP_DP = 2f

    /**
     * 歌詞拡大モード（縦・横の歌詞タブ）で、曲名・歌手名の横に置く2行クレジットの横幅の上限（v2.3.5）。
     *
     * 曲名・歌手名の行の幅に対する割合。曲名・歌手名側は `weight(1f)` で残りいっぱいを使い、
     * クレジット側は `widthIn(max = ...)` で中身の幅だけ（上限は行の約 36%）にする。
     * これで投稿者名が長くても曲名・アーティスト名を潰さず、クレジットの2行
     * （submitted by ／ Lyrics from）も見切れない。
     *
     * v2.3.7: 0.36 → 0.58。依頼「誰が提供してくれたのかが切れてる」への対応。
     * 36% の固定上限では曲名・歌手名が短くても余白があるのにクレジットが省略されていた。
     * 実際の上限は `LyricsCreditWidth.maxWidthPx` が曲名・歌手名の実測幅とこの割合から決め、
     * 曲名・歌手名が短いときは残りいっぱい・長いときは行幅の 58% までをクレジットに許す。
     */
    const val LYRICS_CREDIT_MAX_FRACTION = 0.58f

    // v2.3.8: 提供元クレジットを歌詞の上へ移したため、曲名・歌手名の横で使っていた
    //   [LYRICS_CREDIT_MAX_FRACTION] は現在の画面では使っていない（[PlayerCreditLayout] と
    //   そのテストは残している）。

    /** 曲名・歌手名と、その右横のビジュアライザーのあいだ（dp・v1.9.13）。 */
    const val TITLE_TO_VISUALIZER_GAP_DP = 10f

    /** 1行歌詞プレビューと操作バーのあいだ（dp・v1.9.13）。ビジュアライザーを曲名の行へ移したぶん。 */
    const val PREVIEW_TO_TRANSPORT_GAP_DP = 10f

    /** シークバーの下の時刻表示の行の高さ（dp）。 */
    const val TIME_ROW_HEIGHT_DP = 16f

    /**
     * ジャケットの下に積むものの高さの見積もりに足す余白（dp・v1.9.13）。
     *
     * 文字の大きさは端末・テーマで数dp変わるので、その分をここで先に空けておく。
     * 足りないと、下の操作バーが通知に重なってしまう。
     */
    const val ART_HEIGHT_SAFETY_DP = 10f

    /**
     * 操作バー（シークバー行＋時刻＋再生コントロール）の高さの見積もり（dp・v2.1.15）。
     * 横向き歌詞タブの大ジャケットを、通知の有無で再測定しない固定サイズにするために使う。
     */
    const val PLAYER_TRANSPORT_HEIGHT_DP =
        SEEK_ROW_HEIGHT_DP + TIME_ROW_HEIGHT_DP + SEEK_TO_CONTROLS_GAP_DP + PLAY_BUTTON_DP

    /**
     * 縦画面の曲タブで、ジャケットの下に積むものの高さ（dp・v1.9.13）。
     *
     * 曲名と歌手名、1行歌詞、シークバーと時刻、再生コントロール。
     * ビジュアライザーは曲名の行の右横へ移したので、ここには入らない。
     */
    const val PORTRAIT_CHROME_BELOW_ART_DP =
        ART_TO_TITLE_GAP_DP + SONG_INFO_HEIGHT_DP + INFO_TO_PREVIEW_GAP_DP +
            PREVIEW_HEIGHT_DP + PREVIEW_TO_TRANSPORT_GAP_DP +
            SEEK_ROW_HEIGHT_DP + TIME_ROW_HEIGHT_DP +
            SEEK_TO_CONTROLS_GAP_DP + PLAY_BUTTON_DP + ART_HEIGHT_SAFETY_DP

    /**
     * v2.3.15: 縦画面のジャケット拡大中に、複数行の歌詞（歌詞拡大モード風）を出すときの
     * 曲名・歌手名の行と歌詞エリアのあいだ（dp）。
     */
    const val PORTRAIT_JACKET_LYRICS_TOP_GAP_DP = 8f

    /**
     * v2.3.17: 縦画面のジャケット拡大中に出す複数行の歌詞エリアの高さ（dp）。
     *
     * 依頼「ジャケットをもっと大きくし、歌詞のエリアは小さくして」への対応。
     * v2.3.15 は 152dp（残りの高さを weight(1f) で全部食っていたため実機では約290dp）で、
     * ジャケットが 255dp までしか広がらなかった。100% の文字サイズで現在行（29dp）＋
     * 前後2行（22dp＋行間10dp）がギリギリ 2〜3 行見えるだけのコンパクトな高さに縮める
     * （上余白 8dp＋現在行 29＋行間 10＋前後行 22＋行間 10＋前後行 22＋下端 11dp ≒ 112dp）。
     * 実際の表示では [portraitJacketLyricsHeightDp] を上限にして、残りの高さをジャケットに回す。
     */
    const val PORTRAIT_JACKET_LYRICS_HEIGHT_DP = 112f

    /**
     * v2.3.17: 縦画面ジャケット拡大中の複数行歌詞（コンパクト表示）の上フェード・上余白・
     * 下フェード（dp）。
     *
     * 歌詞タブの広い表示（上フェード 28＋上余白 34＋下フェード 34dp）のまま 112dp の箱に入れると、
     * ほとんどがフェードに消えて現在行 1 行しか見えない。4dp グリッドに沿って小さくし、
     * 2〜3 行がギリギリ見えるようにする。
     */
    const val JACKET_LYRICS_TOP_FADE_DP = 8f
    const val JACKET_LYRICS_TOP_PADDING_DP = 8f
    const val JACKET_LYRICS_BOTTOM_FADE_DP = 16f

    /**
     * v2.3.17: 縦画面ジャケット拡大中の複数行歌詞で、ジャケットが使う幅の割合。
     *
     * 1行プレビューのときの [ART_WIDTH_RATIO_FILLED]（0.94）ではなく、画面の左右余白
     * （[SIDE_PADDING_DP] 20dp）の内側いっぱいに近い 98% まで使う。411dp 幅の端末なら
     * 左右とも約 24dp の余白になり、スクショのように左右に大きな空きが残らない。
     * 上限は [ART_MAX_FILLED_DP]（364dp）。
     */
    const val PORTRAIT_JACKET_LYRICS_ART_WIDTH_RATIO = 0.98f

    /** v2.3.17: 縦画面ジャケット拡大中の複数行歌詞エリアの高さ（dp）。文字サイズの倍率に連動する。 */
    fun portraitJacketLyricsHeightDp(
        lyricsFontScalePercent: Int,
        /** v2.3.18: 端末のシステム文字サイズ倍率（1f で従来どおり）。 */
        systemFontScale: Float = 1f
    ): Float =
        LyricsSizeScale.dp(PORTRAIT_JACKET_LYRICS_HEIGHT_DP, lyricsFontScalePercent) * safeSystemFontScale(systemFontScale)

    /** v2.3.18: 端末のシステム文字サイズ倍率を安全な範囲に丸める（異常値は 1f）。 */
    fun safeSystemFontScale(fontScale: Float): Float =
        if (fontScale.isFinite() && fontScale > 0f) fontScale.coerceIn(0.8f, 2f) else 1f

    /**
     * 曲名・歌手名、時刻表示のように、端末のシステム文字サイズで高さが増える部分（dp）。
     * 基準は 1f（既定）。v2.3.18 で安全な高さ計算に使う。
     */
    private fun scaledTextHeightDp(systemFontScale: Float): Float {
        val font = safeSystemFontScale(systemFontScale)
        return (SONG_INFO_HEIGHT_DP + TIME_ROW_HEIGHT_DP) * (font - 1f)
    }

    /**
     * v2.3.15: 縦画面のジャケットの下に積むものの高さ（dp）。歌詞表示スタイルで変わる。
     *
     * 1行の歌詞プレビュー（ピル型）のときは従来の [PORTRAIT_CHROME_BELOW_ART_DP]。
     * 複数行のときは 1行プレビューの高さを、複数行の歌詞エリアの高さに差し替える。
     * v2.3.17: 複数行の歌詞エリアの高さは文字サイズの倍率（[lyricsFontScalePercent]）に連動する。
     * v2.3.18: 端末のシステム文字サイズ倍率（[systemFontScale]）で曲名・歌手名・時刻の行が
     *   高くなるぶんも見込む（既定 1f は従来の値のまま）。
     */
    fun portraitChromeBelowArtDp(
        lyricsStyle: JacketLyricsDisplay = JacketLyricsDisplay.SINGLE_LINE,
        lyricsFontScalePercent: Int = LyricsSizeScale.DEFAULT_PERCENT,
        systemFontScale: Float = 1f
    ): Float {
        val scaledBase = PORTRAIT_CHROME_BELOW_ART_DP + scaledTextHeightDp(systemFontScale)
        return if (lyricsStyle == JacketLyricsDisplay.MULTI_LINE) {
            scaledBase -
                (INFO_TO_PREVIEW_GAP_DP + PREVIEW_HEIGHT_DP) +
                PORTRAIT_JACKET_LYRICS_TOP_GAP_DP +
                portraitJacketLyricsHeightDp(lyricsFontScalePercent, systemFontScale)
        } else {
            scaledBase
        }
    }

    /** 極端に小さい画面でも確保するジャケットの一辺（dp）。v2.3.18: 96 → 48（小画面でも溢れないため）。 */
    const val ART_MIN_DP = 48f

    /**
     * ジャケットの下に必要な高さ（dp）。曲名・歌手名・歌詞プレビュー・ビジュアライザー・
     * シークバー・時刻・再生コントロールと、そのあいだの余白の合計。
     * ジャケットの一辺は「中身の高さ − この高さ」から決める。
     */
    const val CHROME_BELOW_ART_DP =
        ART_TO_TITLE_GAP_DP + 34f + TITLE_ARTIST_GAP_DP + 20f + INFO_TO_PREVIEW_GAP_DP +
            38f + PREVIEW_TO_VISUALIZER_GAP_DP + VISUALIZER_HEIGHT_DP +
            VISUALIZER_TO_SEEK_GAP_DP + SEEK_ROW_HEIGHT_DP + 16f +
            SEEK_TO_CONTROLS_GAP_DP + PLAY_BUTTON_DP + 18f

    /**
     * ジャケットの一辺（dp）。中身の幅の [ART_WIDTH_RATIO] と、残りの高さの両方に収める。
     *
     * 縦長のスマホ（411×891dp）では幅で決まる約 300dp。
     * 小さい画面では高さで縮み、[ART_MIN_DP] は下回らない（そのぶん下が少し詰まる）。
     *
     * v1.9.8: [hasNotifications] が false（通知が来ていない）ときは、下に空けていた
     * 通知エリアの高さと余白をジャケットに回し、幅の割合も広げて最大化する。
     *
     * v1.9.13: 縦画面の曲タブは [portraitArtSizeDp] に移した（通知の有無で大きさが
     * 変わらないようにするため）。ここは横向きなど、通知の場所を別に持つ画面と、
     * 寸法の検算（テスト）のために残している。
     */
    fun artSizeDp(
        contentWidthDp: Float,
        contentHeightDp: Float,
        hasNotifications: Boolean = true
    ): Float {
        val width = if (contentWidthDp.isFinite() && contentWidthDp > 0f) contentWidthDp else 0f
        val height = if (contentHeightDp.isFinite() && contentHeightDp > 0f) contentHeightDp else 0f
        if (width <= 0f) return ART_MIN_DP
        val ratio = if (hasNotifications) ART_WIDTH_RATIO else ART_WIDTH_RATIO_FILLED
        val maxSize = if (hasNotifications) ART_MAX_DP else ART_MAX_FILLED_DP
        val byWidth = width * ratio
        // 高さに余裕が無いときは最小の一辺まで縮める（負の値で大きくならないように）。
        val byHeight = if (height > 0f) {
            val chrome = if (hasNotifications) {
                CHROME_BELOW_ART_DP
            } else {
                CHROME_BELOW_ART_DP - NOTIFICATION_AREA_HEIGHT_DP - NOTIFICATION_TOP_GAP_DP
            }
            (height - chrome).coerceAtLeast(ART_MIN_DP)
        } else {
            byWidth
        }
        val wanted = min(byWidth, byHeight)
        return wanted.coerceIn(min(ART_MIN_DP, width), maxSize).coerceAtMost(width)
    }

    /** 再生中は少し大きく、一時停止中はわずかに縮む（Apple Music 風）。 */
    const val SCALE_PLAYING = 1.0f
    const val SCALE_PAUSED = 0.94f

    /** 再生状態に応じたジャケットの倍率。 */
    fun artScale(isPlaying: Boolean): Float = if (isPlaying) SCALE_PLAYING else SCALE_PAUSED

    /**
     * 縦画面の曲タブのジャケットの一辺（dp・v1.9.13）。
     *
     * 依頼：「常にジャケットは最大化するようにしてほしい」。
     * v1.9.12 までは通知があるとジャケットを小さくしていた（通知が来るたびに縮んで見えた）が、
     * v1.9.13 からは**通知1件ぶんの場所も見込んだ上で、いちばん大きい一辺**にする。
     * 通知が来ても行かないので、画面が勝手に動かない。
     *
     * [tabHeightDp] は「通知の場所も含めた、タブの中身に使える高さ」（画面の高さから
     * ヘッダー・上下の余白を引いたもの）。
     */
    fun portraitArtSizeDp(
        contentWidthDp: Float,
        tabHeightDp: Float,
        /** v2.3.15: 歌詞表示スタイル。複数行のときは歌詞エリアの高さも見込んでジャケットを少し小さくする。 */
        lyricsStyle: JacketLyricsDisplay = JacketLyricsDisplay.SINGLE_LINE,
        /** v2.3.17: 複数行の歌詞エリアの高さに掛ける文字サイズの倍率（%）。 */
        lyricsFontScalePercent: Int = LyricsSizeScale.DEFAULT_PERCENT,
        /** v2.3.18: 端末のシステム文字サイズ倍率。 */
        systemFontScale: Float = 1f
    ): Float {
        val width = if (contentWidthDp.isFinite() && contentWidthDp > 0f) contentWidthDp else 0f
        if (width <= 0f) return ART_MIN_DP
        val multiLine = lyricsStyle == JacketLyricsDisplay.MULTI_LINE
        // v2.3.17: 複数行のときは画面幅いっぱい近く（左右約24dp余白）まで広げる。
        val byWidth = width * if (multiLine) PORTRAIT_JACKET_LYRICS_ART_WIDTH_RATIO else ART_WIDTH_RATIO_FILLED
        val height = if (tabHeightDp.isFinite() && tabHeightDp > 0f) tabHeightDp else 0f
        val byHeight = if (height > 0f) {
            // v2.3.17: 複数行のときは通知1件ぶんの予約を挟まず、残りの高さをまずジャケットに
            //   最優先で配分する（通知が来ているときは [portraitJacketLayout] が実際の
            //   タブの高さで絞る）。1行表示のときは従来どおり通知ぶんを見込んで固定する。
            val notificationReserve = if (multiLine) 0f else {
                NOTIFICATION_AREA_HEIGHT_DP + NOTIFICATION_TOP_GAP_DP
            }
            height - (portraitChromeBelowArtDp(lyricsStyle, lyricsFontScalePercent, systemFontScale) + notificationReserve)
        } else {
            byWidth
        }
        val wanted = min(byWidth, byHeight.coerceAtLeast(ART_MIN_DP))
        return wanted.coerceIn(min(ART_MIN_DP, width), ART_MAX_FILLED_DP).coerceAtMost(width)
    }

    /**
     * v2.3.18: 縦画面のジャケットと複数行歌詞エリアの高さの配分結果。
     *
     * [artSizeDp] はジャケットの一辺、[lyricsMaxHeightDp] は複数行歌詞エリアの上限（1行表示では使わない）。
     */
    data class PortraitJacketLayout(
        val artSizeDp: Float,
        val lyricsMaxHeightDp: Float
    )

    /**
     * v2.3.18: 実際のタブの高さ [availableHeightDp]（通知スロットを除いた残り）から、
     * ジャケットの一辺と複数行歌詞エリアの高さ上限を同時に配分する。
     *
     * v2.3.17 までの `fittedPortraitArtSizeDp` は歌詞エリアを常に最大（112dp×設定倍率）確保してから
     * ジャケットを縮め、下端は 96dp で止めていたため、極小画面＋システム文字拡大＋通知＋歌詞140%で
     * 固定要素がタブの高さを超え、操作バーが通知と重なる余地があった。
     *
     * v2.3.18 では、まず希望の歌詞上限（AQUOS R10 級・100% で 112dp）を確保できるだけの
     * ジャケットを幅の上限まで広げ、残りが足りないときはジャケットを下限 [ART_MIN_DP] まで
     * 縮め、それでも足りない分は歌詞エリアの上限を減らす。これで
     * `art + 固定要素 + 歌詞上限 <= available` を満たす（通常の端末では v2.3.17 と同じ見え方）。
     */
    fun portraitJacketLayout(
        contentWidthDp: Float,
        availableHeightDp: Float,
        lyricsStyle: JacketLyricsDisplay = JacketLyricsDisplay.SINGLE_LINE,
        lyricsFontScalePercent: Int = LyricsSizeScale.DEFAULT_PERCENT,
        systemFontScale: Float = 1f
    ): PortraitJacketLayout {
        val width = if (contentWidthDp.isFinite() && contentWidthDp > 0f) contentWidthDp else 0f
        val available = if (availableHeightDp.isFinite() && availableHeightDp > 0f) availableHeightDp else 0f
        val desiredLyrics = if (lyricsStyle == JacketLyricsDisplay.MULTI_LINE) {
            portraitJacketLyricsHeightDp(lyricsFontScalePercent, systemFontScale)
        } else {
            0f
        }
        if (width <= 0f) {
            return PortraitJacketLayout(ART_MIN_DP, desiredLyrics)
        }
        val minArt = min(ART_MIN_DP, width)
        val multiLine = lyricsStyle == JacketLyricsDisplay.MULTI_LINE
        val byWidth = width * if (multiLine) PORTRAIT_JACKET_LYRICS_ART_WIDTH_RATIO else ART_WIDTH_RATIO_FILLED
        val wanted = min(byWidth, ART_MAX_FILLED_DP).coerceIn(minArt, ART_MAX_FILLED_DP).coerceAtMost(width)
        if (available <= 0f || !multiLine) {
            // 1行表示・高さ不明のときは従来どおり（高さ不明なら幅で決めた希望サイズ）。
            val chrome = portraitChromeBelowArtDp(lyricsStyle, lyricsFontScalePercent, systemFontScale)
            val fits = if (available > 0f) available - chrome else wanted
            val art = min(wanted, fits.coerceAtLeast(minArt)).coerceAtMost(width)
            return PortraitJacketLayout(art, 0f)
        }
        val chrome = portraitChromeBelowArtDp(lyricsStyle, lyricsFontScalePercent, systemFontScale)
        val fixedChrome = (chrome - desiredLyrics).coerceAtLeast(0f)
        val budget = (available - fixedChrome).coerceAtLeast(0f)
        // ジャケットを下限まで縮めてでも歌詞は希望の高さを確保し、それでも足りないときだけ歌詞を削る。
        val art = min(wanted, max(minArt, budget - desiredLyrics)).coerceAtMost(budget)
        val lyricsMax = min(desiredLyrics, (budget - art).coerceAtLeast(0f))
        return PortraitJacketLayout(art, lyricsMax)
    }

    /**
     * 実際のタブの高さいっぱいに収まるよう、[wantedDp] を絞る（v1.9.13）。
     *
     * [portraitArtSizeDp] は文字の高さを見積もって決めているので、少しだけ大きめに出ることがある。
     * 使う直前に本当の高さで確かめて、操作バーが通知に重ならないようにする。
     * v2.3.18: 歌詞上限と同時に配分する [portraitJacketLayout] を新設（こちらは互換用に残す）。
     */
    fun fittedPortraitArtSizeDp(
        wantedDp: Float,
        availableHeightDp: Float,
        /** v2.3.15: 歌詞表示スタイル。複数行のときは歌詞エリアの高さも見込んで縮める。 */
        lyricsStyle: JacketLyricsDisplay = JacketLyricsDisplay.SINGLE_LINE,
        /** v2.3.17: 複数行の歌詞エリアの高さに掛ける文字サイズの倍率（%）。 */
        lyricsFontScalePercent: Int = LyricsSizeScale.DEFAULT_PERCENT,
        systemFontScale: Float = 1f
    ): Float {
        if (!wantedDp.isFinite() || wantedDp <= 0f) return ART_MIN_DP
        val available = if (availableHeightDp.isFinite() && availableHeightDp > 0f) {
            availableHeightDp
        } else {
            return wantedDp
        }
        val fits = (available - portraitChromeBelowArtDp(lyricsStyle, lyricsFontScalePercent, systemFontScale))
            .coerceAtLeast(ART_MIN_DP)
        return min(wantedDp, fits)
    }

    // ---------------------------------------------------------------- 歌詞タブ

    /** 歌詞タブの曲ヘッダー（ミニジャケット）の一辺（dp）。 */
    const val MINI_ART_DP = 46f

    /** 歌詞タブの曲ヘッダーの角丸（dp）。 */
    const val MINI_HEADER_CORNER_DP = 14f

    /** 現在行の文字サイズ（sp）。曲タブより大きく、歌詞に集中できる大きさ。 */
    const val LYRIC_CURRENT_FONT_SIZE_SP = 21f
    const val LYRIC_CURRENT_LINE_HEIGHT_SP = 29f

    /**
     * 横向きの歌詞タブで、右ペインの歌詞エリアを左から詰める余白（dp・v2.1.19）。
     *
     * v2.1.19 で横シフトを廃止した代わりに、歌詞コンテナだけ左にこの余白を取って
     * 左ペイン（ジャケット・曲情報・操作ボタン）との間隔を広げ、歌詞ブロックが画面の
     * 中央付近に窮屈に固まらないようにする（左揃えはそのまま）。
     */
    const val PLAYER_LYRICS_WIDE_START_INSET_DP = 28f

    /**
     * 横向きの歌詞タブで、右ペインの中に置く歌詞ブロックの幅の割合（v2.1.20）。
     *
     * 依頼：「まだ歌詞拡大モードの右の空きが気になる」「左揃えはキープしたい」。
     * 歌詞の行頭・文字自体は左揃え（TextAlign.Start）のまま、ブロック全体を
     * 右ペインの中央に置いて左右の余白を均等にする。右ペインの 86% を使うので
     * 折り返しも自然に収まり、右側だけが大きく空くのを防ぐ。
     */
    const val PLAYER_LYRICS_WIDE_BLOCK_WIDTH_FRACTION = 0.86f

    /**
     * 横向きの歌詞タブで、内容幅に合わせた歌詞ブロックに足す左右の余白（dp・v2.1.20）。
     * いちばん長い行の幅にこれを足し、文字が枠で切れないようにする。
     */
    const val PLAYER_LYRICS_WIDE_BLOCK_SIDE_SAFETY_DP = 8f

    /**
     * 横向きの歌詞タブで、横画面の歌詞文字を少し大きくする追加の倍率（%・v2.1.20）。
     *
     * 右ペインの歌詞エリアに余裕がある横画面では、ユーザー設定の歌詞大きさ
     * （[LyricsSizeScale]）に +20% して、右側の空きが目立たないようにする。
     * 上限（[LyricsSizeScale.MAX_PERCENT]）で頭打ち。
     */
    const val WIDE_LYRICS_SCALE_BONUS_PERCENT = 20

    /** 横向きの歌詞タブで使う歌詞大きさ（%）。ユーザー設定に [WIDE_LYRICS_SCALE_BONUS_PERCENT] を足す。 */
    fun wideLyricsScalePercent(percent: Int): Int =
        LyricsSizeScale.snap(LyricsSizeScale.snap(percent) + WIDE_LYRICS_SCALE_BONUS_PERCENT)

    // ---------------------------------------------------------------- 横画面のタブ切替（v2.1.20・v2.3.15で見直し）

    /**
     * 横画面で曲⇄歌詞タブを切り替えるとき、出ていく側を消す時間（ms・0.75倍速前の値）。
     *
     * v2.3.15: 140 → 120。共有部品（ジャケット・曲名/歌手名・操作バー）が前の位置から
     * そのまま動き出すので、出ていく側のペインは素早く靄のように消す。
     */
    const val WIDE_TAB_EXIT_MS = 120

    /**
     * 横画面のタブ切替で、入ってくる側を出し始めるまでの待ち（ms・0.75倍速前の値）。
     *
     * v2.3.15: 180 → 100。共有部品の移動（[WIDE_TAB_ART_MOVE_MS]）と入場が同時に終わるよう調整。
     */
    const val WIDE_TAB_ENTER_DELAY_MS = 100

    /**
     * 横画面のタブ切替で、入ってくる側をフェードインさせる時間（ms・0.75倍速前の値）。
     *
     * v2.3.15: 200 → 220。[WIDE_TAB_ENTER_DELAY_MS] と合わせて [WIDE_TAB_ART_MOVE_MS] ちょうどで
     * 入り切るので、ジャケットが着地したあとに歌詞が遅れて出る「間」がなくなる。
     */
    const val WIDE_TAB_ENTER_MS = 220

    /**
     * 横画面のタブ切替で、共有ジャケットが新しい枠へ縮小・移動する時間（ms・0.75倍速前の値）。
     *
     * v2.3.15: 180 → 320。これまでは 240ms（30fpsの画面録画でわずか7フレーム）で、
     * 曲線も相まって途中の1フレームに移動量の半分以上が集中していた（動画の実測：
     * ジャケットが 348→213→164→138px と2フレーム目で一気に縮んだ）。
     * 0.75倍速で 427ms に伸ばし、[TabMoveEasing] で最初と最後をゆっくりにした。
     * 戻る方向（歌詞拡大→ジャケット拡大）も待ち時間なしでこの時間だけ動く。
     */
    const val WIDE_TAB_ART_MOVE_MS = 320

    /**
     * v2.3.15: タブ切替で共有部品（ART / INFO / TRANSPORT）が入れ替わる瞬間の、
     * 出ていく側だけのフェードアウト時間（ms・0.75倍速前の値）。
     *
     * 入ってくる側は前の位置からフェードなしで（[TabMoveEasing] で）動き出す。
     * これで同じキーの2つが重なって「錠剤錠剤」のような二重写りになるのを防ぐ。
     */
    const val SHARED_HANDOFF_FADE_MS = 60

    /**
     * 縦画面の曲⇄歌詞タブ切替で、共有部品（ジャケット・曲名/歌手名・操作バー）が
     * 新しい枠へ移動する時間（ms・0.75倍速前の値・v2.3.9）。
     * タブ本体のスライド（`playerTabTransitionSpec` の 320）と同じ時間・同じ曲線にそろえ、
     * 共有部品と中身がバラバラに動かないようにする。
     */
    const val TAB_BOUNDS_MOVE_MS = 320

    /** 前後の行の文字サイズ（sp）。 */
    const val LYRIC_NEIGHBOR_FONT_SIZE_SP = 15f
    const val LYRIC_NEIGHBOR_LINE_HEIGHT_SP = 22f

    /**
     * 行と行のあいだ（dp）。
     *
     * v1.7.2: 現在行を一番上に置いて下へたっぷり並べるので、22dp から詰めた。
     */
    const val LYRIC_LINE_GAP_DP = 10f

    /**
     * 文字の無い（間奏の）行の高さ（dp）。v1.7.2
     * 歌詞1行（29dp）より低くして、歌詞を詰めて並べても間奏の空きが広がりすぎないようにする。
     * 「・・・」の高さ（16dp）はこの中に収まる。
     */
    const val LYRIC_INTERLUDE_ROW_DP = 22f

    /**
     * 歌詞エリアの**上端**を滑らかに消すフェードの高さ（dp）。
     * v1.7.2: 54dp は行を消しすぎて「5行くらいしか見えない」原因にもなっていたため狭めた。
     * 現在行の位置（[LYRIC_TOP_PADDING_DP]）もこの値を基準に決めている。
     */
    const val LYRIC_FADE_DP = 28f

    /**
     * 歌詞エリアの**下端**を消すフェードの高さ（dp・v1.7.7）。
     *
     * v1.7.5 は 8dp に詰めて「歌詞とシークバーの不自然な隙間」を無くしたが、
     * 歌詞エリアの高さで行が打ち切られていたため、下端が文字の途中で**硬く切れて**いた
     * （本人の「なんか歌詞の下の方が切れてる」「下の方はフェードアウト？って言ったらいいのかな
     * 薄くなって消えていくようにして」）。
     * v1.7.7 は行が歌詞エリアの下端まで並ぶようになったので、下端は [LYRIC_FADE_DP]（上端と同じ
     * 28dp）より少し広い 34dp で、薄くなりながら自然に消えるようにする。
     */
    const val LYRIC_BOTTOM_FADE_DP = 34f

    /**
     * 歌詞エリアと操作バー（シークバー）のあいだ（dp・v1.7.5）。
     * v1.7.4 は 6dp あった。下端のフェードを詰めたのに合わせて、指で押せる当たり判定
     * （シークバー行 26dp）だけを残すよう 2dp まで縮める。
     */
    const val LYRIC_TO_TRANSPORT_GAP_DP = 2f

    /**
     * 歌詞エリアの上端から現在行の上端までの余白（dp）。
     *
     * v1.7.1 までは現在行を画面の38%の高さに置いていたため、曲の頭では歌詞エリアの
     * 上半分が大きく空いていた（本人の「真ん中じゃなくて一番上にして」「途中から5行くらいしか
     * 表示されない」）。v1.7.2 は現在行をエリアの一番上（ミニ曲ヘッダーのすぐ下）に置いた。
     *
     * v1.7.4: 6dp だと現在行が曲ヘッダーのすぐ下に張り付き、さらに歌詞エリア上端の
     * フェード（[LYRIC_FADE_DP]）にもかかって薄く見えていた（本人の「もう少し歌詞は
     * 下にずらしてほしい（上過ぎて見づらいから）」）。フェードを抜けた所まで下げる。
     */
    const val LYRIC_TOP_PADDING_DP = LYRIC_FADE_DP + 6f

    /** 過去の行の不透明度（控えめな半透明白）。 */
    const val LYRIC_PAST_ALPHA = 0.46f

    /** 未来の行の不透明度（過去よりさらに控えめ）。 */
    const val LYRIC_FUTURE_ALPHA = 0.34f

    // ---------------------------------------------------------------- 通知スロット

    /**
     * 通知カード1枚ぶんの高さ（dp）。カードの実測がまだ無いときの値でもある。
     *
     * v2.1.15: プレーヤーの通知カード用寸法（[playerCardMetrics]）を少し詰めたのに合わせ、
     * 126dp → 112dp へコンパクト化。標準の文字サイズで1件（約100〜106dp）が窮屈にならず
     * 下端まできれいに収まり、2件目は見えない高さ。文字を大きくしている端末では、
     * 実測に合わせて少しずつ広がる（切れない）。
     */
    const val NOTIFICATION_SLOT_FALLBACK_DP = 112f

    /** 1枚だけ見せるとき、次のカードの気配を残すわずかな余白（dp）。 */
    const val NOTIFICATION_SLOT_PEEK_DP = 2f

    /** 通知の見出し行（「通知 · 1 / 3件」）の高さ（dp・v2.1.15で 20→16）。 */
    const val NOTIFICATION_HEADER_HEIGHT_DP = 16f

    /** 見出しとカードのあいだ（dp・v2.1.15で 8→4）。 */
    const val NOTIFICATION_HEADER_GAP_DP = 4f

    /**
     * 通知スロットの高さアニメーションの長さ（ms・v2.1.15）。
     * ジャケットの縮小サイズ補間と曲線を揃えて、チラつかず滑らかにする。
     */
    const val NOTIFICATION_SLOT_ANIM_MS = 300

    /**
     * 通知スロットの高さ（dp）。カード1枚の実測値に少しだけ足して、
     * 初期状態で1件だけが綺麗に収まり、下へスライドすると次が見える高さにする。
     */
    fun notificationSlotDp(measuredCardDp: Float): Float {
        if (!measuredCardDp.isFinite() || measuredCardDp <= 0f) return NOTIFICATION_SLOT_FALLBACK_DP
        // 実測が小さくても1枚ぶんは確保する（初回の測定で縮んで見えないように）。
        return maxOf(NOTIFICATION_SLOT_FALLBACK_DP, measuredCardDp + NOTIFICATION_SLOT_PEEK_DP)
    }

    /**
     * プレーヤー最下部の通知エリア全体の高さ（dp）。v1.7.2
     *
     * 見出し（「通知 · 1 / 3件」）＋すき間＋カード1枚ぶんのスロット。
     * 通知が0件のときも **同じ高さを空けておく** ので、通知の有無でシークバーと
     * 再生コントロールの位置が上下にガクッと変わらない。
     */
    fun notificationAreaHeightDp(measuredCardDp: Float, count: Int): Float =
        NOTIFICATION_HEADER_HEIGHT_DP + NOTIFICATION_HEADER_GAP_DP +
            if (count <= 0) NOTIFICATION_SLOT_FALLBACK_DP else notificationSlotDp(measuredCardDp)

    /**
     * 通知エリア全体が占める高さ（dp）の目安（v1.9.8）。
     *
     * 通知が無いときにこの高さを空けず、ジャケットに回す。
     */
    const val NOTIFICATION_AREA_HEIGHT_DP =
        NOTIFICATION_HEADER_HEIGHT_DP + NOTIFICATION_HEADER_GAP_DP + NOTIFICATION_SLOT_FALLBACK_DP

    /**
     * いま何件目まで見えているか（1始まり）。スクロール位置から求める。
     * 見出しの「通知 · 1 / 3件」をスクロールに合わせて進めるために使う。
     */
    fun visibleNotificationIndex(
        scrollPx: Float,
        cardHeightPx: Float,
        gapPx: Float,
        count: Int
    ): Int {
        if (count <= 1) return if (count == 1) 1 else 0
        val step = cardHeightPx + gapPx
        if (step <= 0f) return 1
        val scrolled = if (scrollPx.isFinite() && scrollPx > 0f) scrollPx else 0f
        val index = (scrolled / step).roundToInt() + 1
        return index.coerceIn(1, count)
    }

    /** 見出しの文（例：`通知 · 1 / 3件`）。 */
    fun notificationHeaderLabel(index: Int, count: Int): String =
        "通知 · ${index.coerceAtLeast(1)} / ${count}件"

    /** 見出しの右側の案内。スクロールできる方向を短く示す。 */
    fun notificationHintLabel(index: Int, count: Int): String = when {
        count <= 1 -> ""
        index >= count -> "↑ スライドで戻る"
        else -> "↓ スライドで他の通知"
    }

    // ---------------------------------------------------------------- 背景

    /** アンビエントグラデーションの主色の濃さ（黒地に対する不透明度）。 */
    const val AMBIENT_PRIMARY_ALPHA = 0.58f

    /** アクセント色の濃さ。 */
    const val AMBIENT_ACCENT_ALPHA = 0.40f

    /** グラデーションを敷く高さ（画面の高さに対する割合）。v1.9.2: 0.64 → 0.72。 */
    const val AMBIENT_HEIGHT_FRACTION = 0.72f

    /** ジャケットの後ろに置く光の濃さ。v1.9.2: 0.28 → 0.32。 */
    const val AMBIENT_GLOW_ALPHA = 0.32f

    /**
     * 複数色のブロブ（上・左下・右下）の濃さ（v1.9.8）。
     *
     * 依頼：「アンビエントを複数色の組み合わせに」。縦グラデーションを主役にしたまま、
     * 別の位置の色（3色目・4色目など）がうっすら溶け合う濃さにする。
     */
    const val AMBIENT_BLOB_ALPHA = 0.26f

    // v1.8.1: 音に合わせた動き（低音で脈打ち・中高音で揺れる）

    /** 低音が最大のときに、グラデーションを下へ伸ばす割合（画面の高さに対して）。 */
    const val AMBIENT_HEIGHT_PULSE = 0.09f

    /** 低音が最大のときに、光の半径を広げる割合（画面の幅に対して）。 */
    const val AMBIENT_GLOW_RADIUS_PULSE = 0.30f

    /** 光の中心を左右へ振る割合（画面の幅に対して・揺れの値 -1f..1f に掛ける）。 */
    const val AMBIENT_SWAY_FRACTION = 0.06f

    /** 低音が最大のときに、光の中心を少し下げる割合（画面の高さに対して）。 */
    const val AMBIENT_PULSE_CENTER_SHIFT = 0.02f

    /** 低音に合わせて、主色と光の濃さを持ち上げる量（1f = 2倍まで）。 */
    const val AMBIENT_BASS_BOOST = 0.55f

    /** 全体のエネルギーに合わせて、アクセント色を持ち上げる量。 */
    const val AMBIENT_ENERGY_BOOST = 0.40f

    // ---------------------------------------------------------------- タブ

    /** 曲タブでジャケットを横に振って前後の曲へ送るときの距離（dp）。 */
    const val ART_SWIPE_THRESHOLD_DP = 56f

    /** 歌詞タブから曲タブへ戻る横スワイプの距離（dp）。 */
    const val TAB_SWIPE_THRESHOLD_DP = 64f

    /** ミリ秒を `3:28` の形にする（0以下は `0:00`）。 */
    fun durationLabel(ms: Long): String {
        if (ms <= 0L) return "0:00"
        val totalSec = ms / 1000L
        val min = totalSec / 60L
        val sec = totalSec % 60L
        return "$min:${sec.toString().padStart(2, '0')}"
    }

    /** 秒の値を、シークの移動量として使える範囲に収める。 */
    fun shiftedPositionMs(currentMs: Long, deltaMs: Long, durationMs: Long): Long {
        val wanted = currentMs + deltaMs
        val floor = wanted.coerceAtLeast(0L)
        return if (durationMs > 0L) floor.coerceAtMost(durationMs) else floor
    }

    /** 2つの値の差の絶対値（テスト用）。 */
    fun distance(a: Float, b: Float): Float = abs(a - b)

}
