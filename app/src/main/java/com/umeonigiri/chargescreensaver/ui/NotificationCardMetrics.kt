package com.umeonigiri.chargescreensaver.ui

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.umeonigiri.chargescreensaver.data.NewsSettings
import com.umeonigiri.chargescreensaver.news.NewsUiState
import com.umeonigiri.chargescreensaver.notifications.NotificationCard
import kotlin.math.min

/**
 * 通知カードの寸法（v1.2.0）。
 *
 * 1枚のときは従来どおりの見やすいサイズ。2枚以上になると、画面下部の
 * メディア＋通知エリアに収まるよう、カードが自動で少しずつ小さくなる。
 * 3枚以上はさらに一段階詰める（本文は1行、余白と文字を最小限に）。
 *
 * Android の型を持たないので、ユニットテストで「枚数が増えるほど小さい」ことを確かめられる。
 */
internal data class CardMetrics(
    val avatarSize: Dp,
    val cornerRadius: Dp,
    val paddingHorizontal: Dp,
    val paddingVertical: Dp,
    val headerGap: Dp,
    val badgeFontSize: Float,
    val badgePaddingHorizontal: Dp,
    val badgePaddingVertical: Dp,
    val titleFontSize: Float,
    val bodyFontSize: Float,
    val bodyLineHeight: Float,
    val bodyMaxLines: Int,
    val elevation: Dp,
    val showDismissHint: Boolean,
    val timerFontSize: Float
)

/**
 * 画面下部に並ぶ枚数 [count] に応じた寸法。
 *
 * v2.5.15（依頼「通知カードの背景に不自然な四角形の境界が出る」）: 影の高さ（[CardMetrics.elevation]）を
 * 枚数によらず **0dp** にした（以前は 1件 8dp・2件 3dp・3件以上 2dp）。
 * `Surface` の `shadowElevation` は角丸の外へ影を描くが、通知カードはどの表示経路でも
 * 親の矩形クリップにカードの幅・高さちょうどで囲まれている：
 *  - 通常表示: [NotificationCardSlot] の縦スクロール `verticalScroll` のビューポート（1件では
 *    高さがカードちょうど）と、`ScreensaverNotificationCard` の `Box.clipToBounds()`
 *  - スタック／枠いっぱい表示: `StackPagesHost` の `clipToBounds()` と、カード＝固定枠ちょうどの
 *    `NotificationFillFit` / `WidgetHeightScale(fillFrame)`
 * そのため角丸の外へ出るはずの影がカードの矩形の内側（角丸の切り欠き）だけで切られ、
 * 「角丸とは別の四角い境界（パッチ）」として見えていた。v2.3.9 でプレーヤー用カード
 * （[playerCardMetrics]）を 0dp にして黒い四角を解消したのと同じ原因なので、通常の通知カードも
 * 影を消す。角丸・背景色・透明度・カード寸法は従来どおり維持する。
 */
// v2.3.16: 余白・角丸・文字サイズを 4dp グリッド / Typography Scale（CcSpace / CcRadius / CcType）へ寄せた。
//   13/7/9/3 などの端数を 12/8/8/4 へ揃え、3枚以上はさらに一段詰める（垂直余白 6）ことで
//   枚数が増えるほど小さくなる階層は保っている。
internal fun cardMetrics(count: Int): CardMetrics = when {
    count <= 1 -> CardMetrics(
        avatarSize = 46.dp,
        cornerRadius = 22.dp,
        paddingHorizontal = CcSpace.CardHorizontal,
        paddingVertical = CcSpace.CardVertical,
        headerGap = CcSpace.S,
        badgeFontSize = 11f,
        badgePaddingHorizontal = CcSpace.S,
        badgePaddingVertical = CcSpace.XS,
        titleFontSize = 17f,
        bodyFontSize = 14f,
        bodyLineHeight = 19f,
        bodyMaxLines = 2,
        elevation = 0.dp,
        showDismissHint = true,
        timerFontSize = 20f
    )
    count == 2 -> CardMetrics(
        avatarSize = 34.dp,
        cornerRadius = 20.dp,
        paddingHorizontal = CcSpace.M,
        paddingVertical = CcSpace.S,
        headerGap = CcSpace.XS,
        badgeFontSize = 10f,
        badgePaddingHorizontal = CcSpace.S,
        badgePaddingVertical = CcSpace.Hair,
        titleFontSize = 14f,
        bodyFontSize = 12f,
        bodyLineHeight = 16f,
        bodyMaxLines = 1,
        elevation = 0.dp,
        showDismissHint = false,
        timerFontSize = 16f
    )
    else -> CardMetrics(
        avatarSize = 30.dp,
        cornerRadius = 16.dp,
        paddingHorizontal = CcSpace.M,
        paddingVertical = 6.dp,
        headerGap = CcSpace.XS,
        badgeFontSize = 9.5f,
        badgePaddingHorizontal = CcSpace.S,
        badgePaddingVertical = CcSpace.Hair,
        titleFontSize = 13.5f,
        bodyFontSize = 11.5f,
        bodyLineHeight = 14.5f,
        bodyMaxLines = 1,
        elevation = 0.dp,
        showDismissHint = false,
        timerFontSize = 15f
    )
}

/**
 * v2.1.15: 音楽プレーヤー最下部の通知スロット用、1件カードの寸法。
 *
 * プレーヤーでは通知エリアを少しコンパクトにしたいので、1件カードから上下の余白と
 * 行間だけを少し詰める。文字の大きさ・2行表示・アバターはそのままなので、通知1件が
 * 窮屈にならず切れない。通常画面の1件カード（[cardMetrics](1)）は変えない。
 *
 * v2.3.9（依頼「ジャケット拡大時の通知カードの左下に黒い四角が見えてる」）:
 * 影（`shadowElevation`）を **0dp** にする。プレーヤーの通知カードは、横スワイプ用の
 * `graphicsLayer` と通知スロットのクリップにカード幅いちょうどで囲まれているため、
 * 角丸の外へ出るはずの影がカードの矩形の内側（角丸の切り欠き）でだけ切られて残り、
 * 明るいジャケット色のアンビエントの上で**黒い四角**として見えていた（右上・左上にも
 * うっすら出るが、左下がいちばん目立つ）。カードの色・文字・形はそのままで、影だけを
 * 消してアンビエントが角丸どおりに透き通るようにする（M3E は影よりトーナルな面で
 * 区切りをつけるので、プレーヤーでは影がないほうが自然）。
 *
 * v2.5.15: 通常の通知カード（[cardMetrics]）も同じ矩形クリップで影が切られることが
 * 分かったため 0dp にした。プレーヤー用は引き続き上下余白・行間を詰めた専用寸法を使う。
 */
internal fun playerCardMetrics(): CardMetrics = cardMetrics(1).copy(
    paddingVertical = 10.dp,
    headerGap = CcSpace.XS,
    bodyLineHeight = 18f,
    elevation = 0.dp
)

/** カード同士の間隔。1枚のときは不要なので 0。v2.3.16: 7/6 → 8/4（4dp グリッド）。 */
internal fun cardGap(count: Int): Dp = when {
    count <= 1 -> 0.dp
    count == 2 -> CcSpace.CardGap
    else -> CcSpace.XS
}

/**
 * v2.2.5 / v2.2.6: スタックの枠（FILL）の中で、通知カードの中身を枠の大きさに合わせて
 * 拡大縮小するための倍率。
 *
 * カードは枠いっぱいの1枚の Surface として描き、その中の文字（アプリ名チップ・タイトル・
 * 本文・操作ヒント）・アイコン・余白を [scale] 倍する（[WidgetRenderScale] 経由で dp/sp を一括拡大）。
 *
 *  - 高さ：枠の高さ ÷ カードの自然な高さ（枚数に応じた [metrics] と実際のカード内容から算出）
 *  - 幅：枠の幅 ÷ [WIDTH_REFERENCE_DP]（狭い枠では縮める、広い枠ではある程度まで拡大）
 * この2つの小さい方を採用し、[MIN_SCALE]〜[MAX_SCALE] にクランプする。
 *
 * v2.2.6: 狭い枠でも文字・アイコン・余白がはみ出さないよう、最低倍率を 0.55 から
 * [MIN_SCALE]（0.15。WidgetRenderScale の下限と同じ）へ下げた。また高さの見積もりに
 * まとめカードの複数行・「ほか N件」・進捗バーの有無を含め、内容が枠に収まる倍率を選ぶ。
 */
internal object NotificationFillFit {

    /** v2.2.6: 0.55 では狭い枠に収まらなかったため、WidgetRenderScale の下限まで縮められるようにした。 */
    const val MIN_SCALE = 0.15f
    const val MAX_SCALE = 2.2f

    /** この幅（dp）を基準に、幅方向の拡大率を決める。 */
    const val WIDTH_REFERENCE_DP = 260f

    /** 1枚（[metrics]）と [count] 枚のときの、カードの自然な高さ（dp）の目安。 */
    fun naturalHeightDp(metrics: CardMetrics, count: Int): Float {
        val one = naturalCardHeightDp(metrics, null)
        val n = count.coerceAtLeast(1)
        return one * n + cardGap(n).value * (n - 1)
    }

    /**
     * v2.2.6: 1枚の通知カードの自然な高さ（dp）。
     * [card] が分かるときは、まとめカードの複数行・「ほか N件」・進捗バーも
     * [NotificationCardView] と同じ条件で見積もり、実際の内容が枠に収まるようにする。
     */
    fun naturalCardHeightDp(metrics: CardMetrics, card: NotificationCard?): Float {
        val badgeRow = metrics.badgeFontSize * 1.2f + metrics.badgePaddingVertical.value * 2f
        val title = metrics.titleFontSize * 1.2f
        val messageLines = if (card == null) {
            0
        } else {
            card.visibleMessages.size.takeIf { it > 0 }
                ?: if (card.body.isNotBlank()) 1 else 0
        }
        val body = if (card == null) {
            // カード内容が分からないときは、従来どおり既定の本文行数を目安にする。
            (if (metrics.bodyMaxLines > 1) 2f else 1f) + metrics.bodyLineHeight * metrics.bodyMaxLines
        } else if (messageLines <= 0) {
            0f
        } else {
            val lineGap = if (metrics.bodyMaxLines > 1) 2f else 1f
            val latest = metrics.bodyLineHeight * metrics.bodyMaxLines
            val others = (messageLines - 1) * (metrics.bodyLineHeight * 0.92f + 1f)
            val hidden = if (card.hiddenMessageCount > 0) 12f else 0f
            lineGap + latest + others + hidden
        }
        val progress = if (card != null && card.showBody && card.progress != null && card.progressMax > 0) 4f else 0f
        val inner = maxOf(
            metrics.avatarSize.value,
            badgeRow + metrics.headerGap.value + title + body + progress
        )
        return inner + metrics.paddingVertical.value * 2f
    }

    /** v2.2.6: 実際のカードの並びから、枠の高さに必要な自然な高さ（dp）を求める。 */
    fun naturalHeightDp(metrics: CardMetrics, cards: List<NotificationCard>): Float {
        val n = cards.size.coerceAtLeast(1)
        if (cards.isEmpty()) return naturalHeightDp(metrics, n)
        val sum = cards.sumOf { naturalCardHeightDp(metrics, it).toDouble() }.toFloat()
        return sum + cardGap(n).value * (n - 1)
    }

    /**
     * 枠の幅・高さ（dp）と枚数から、中身の拡大率を求める。
     * [contentHeightDp] を渡すと、その高さに収まる倍率を使う（未指定なら枚数からの目安）。
     */
    fun scale(
        frameWidthDp: Float,
        frameHeightDp: Float,
        count: Int,
        contentHeightDp: Float = Float.NaN
    ): Float {
        if (!(frameWidthDp > 0f) || !(frameHeightDp > 0f) || count <= 0) return 1f
        val naturalHeight = if (contentHeightDp.isFinite() && contentHeightDp > 0f) {
            contentHeightDp
        } else {
            naturalHeightDp(cardMetrics(count), count)
        }.coerceAtLeast(1f)
        val byHeight = frameHeightDp / naturalHeight
        val byWidth = frameWidthDp / WIDTH_REFERENCE_DP
        return minOf(byHeight, byWidth).coerceIn(MIN_SCALE, MAX_SCALE)
    }
}

/**
 * v2.2.6: スタックの基準サイズ計測（[StackBaseKey]）に含める通知の内容キー。
 *
 * 通知カードの自然な高さは件数（1件・2件・3件以上で寸法が変わる）やまとめカードの行数で
 * 変わるため、件数や表示内容が変わったらスタックの枠を再計測して枠と中身を同期させる。
 *
 * v2.2.7: 件数が同じまま本文の内容だけが更新されて折り返しの行数が変わる場合にも
 * 再計測できるよう、[notificationCardTextLayoutKey]（表示している本文の文字数と改行数）を
 * 追加した。
 */
internal fun notificationStackRevisionKey(
    cards: List<NotificationCard>,
    heldCount: Int,
    dummyShown: Boolean
): String = buildString {
    append(cards.size).append('|').append(heldCount).append('|').append(if (dummyShown) 1 else 0)
    cards.forEach { card ->
        append('#').append(card.id)
        append(':').append(if (card.showBody) 1 else 0)
        append(':').append(card.visibleMessages.size)
        append(':').append(if (card.body.isNotBlank()) 1 else 0)
        append(':').append(if (card.showBody && card.chronometerBaseElapsedMs != null) 1 else 0)
        append(':').append(if (card.showBody && card.progress != null && card.progressMax > 0) 1 else 0)
        append(':').append(card.hiddenMessageCount)
        append(':').append(notificationCardTextLayoutKey(card))
    }
}

/**
 * v2.3.10: スタック（合体カード）の基準サイズ計測（[StackBaseKey.contentRevision]）に含める、
 * ニュースカードのうち「高さ」を変える状態のキー。
 *
 * 計測パス（NATURAL）では見出し2行の仮カード（newsStackMeasurementArticles）で測るので、
 * 記事の見出し・本文の文字そのものでは変わらない（12秒ごとの記事切替でも再計測しない）。
 * 高さが変わるのは次の項目だけ:
 *  - ニュース機能／ニュースカードの ON/OFF（表示そのもの）
 *  - 記事画像の有無（showCardImages）
 *  - 配信元・日時の有無（showCardSourceAndTime）
 *  - 記事が1件か2件以上か（2件以上は前へ／次へボタンとページドット行が付く）
 * 取得中（isLoading）は仮カードで測るので含めない（取得のたびに再計測して画面が揺れないように）。
 */
internal fun newsStackRevisionKey(news: NewsUiState, newsSettings: NewsSettings): String = buildString {
    append(if (newsSettings.enabled) 1 else 0).append('|')
    append(if (newsSettings.cardsEnabled) 1 else 0).append('|')
    append(if (newsSettings.showCardImages) 1 else 0).append('|')
    append(if (newsSettings.showCardSourceAndTime) 1 else 0).append('|')
    append(if (news.cards.size >= 2) 1 else 0)
}

/**
 * v2.3.10: スタック再計測キー（[StackBaseKey.contentRevision] に渡す値）。
 *
 * 通知（件数・本文の行数など）に加えて、ニュースカードの高さを決める状態
 * （[newsStackRevisionKey]）と、充電情報のセル構成（統合1枠か・セル数・残量表示の有無）を含める。
 * 以前は通知の変化だけを見ていたため、ニュースカードが「取得中」の小さい状態で計測されると
 * 記事が届いてもスタックの枠が小さいまま固定され、カードの下が切れていた（v2.3.10 で修正）。
 */
internal fun stackContentRevisionKey(
    notifications: List<NotificationCard>,
    heldCount: Int,
    dummyShown: Boolean,
    news: NewsUiState,
    newsSettings: NewsSettings,
    chargingKey: String = ""
): String = notificationStackRevisionKey(notifications, heldCount, dummyShown) +
    "|news:" + newsStackRevisionKey(news, newsSettings) +
    "|chg:" + chargingKey

/**
 * v2.2.7: 通知カード1枚の、高さ（本文の行数）に効く文字の要素だけを並べたキー。
 *
 * 件数やまとめ行数（[NotificationCard.visibleMessages] の数）が同じまま、同じ通知の
 * 本文だけが更新されて1行⇔2行に折り返しが変わることがあるため、表示している本文
 * （まとめの各行・通常の本文）の文字数と改行の数を含める。
 *
 * 文字そのものや、クロノメーター・進捗バーのように値が毎秒変わりうる表示は含めないので、
 * タイマー更新のたびに再計測が走ることはない（高さが変わる要素だけを見る）。
 */
private fun notificationCardTextLayoutKey(card: NotificationCard): String {
    val visible = card.visibleMessages
    if (visible.isEmpty()) {
        val body = card.body
        return "b${body.length}/${body.count { it == '\n' }}"
    }
    return buildString {
        append('m')
        visible.forEach { message ->
            val line = messageLine(card, message)
            append(line.length).append('/').append(line.count { it == '\n' }).append(',')
        }
    }
}

/**
 * v2.0.10: 通知リストのスクロール領域が伸びてもよい「実際に見えている下端」（画面ルート座標の px）。
 *
 * v2.0.7 までは画面の高さの割合（32%）や固定値（104dp / 96dp など）だけでスクロール領域の高さを
 * 決めていたため、通知カードが画面の下寄りに置かれていると、スクロール領域の下側が
 * 画面の外・ニューステロップの裏・編集パネルの裏にはみ出していた。
 * その状態だと `Column.verticalScroll` の `maxValue` は「内容 − 領域の高さ」で計算されるので、
 * 見えない部分のぶんだけ最大スクロール量が足りなくなり、最後のカードの下や本文の続きに
 * 届かない（1枚だけのときは `maxValue` が 0 になって 1px も動かない）ことがあった。
 *
 * 画面・キャンバスの側で「ここより下には出さない」という下端をこの CompositionLocal で渡し、
 * [notificationViewportHeightPx] で実際に残っている高さに収める。
 * 既定値（[Float.MAX_VALUE]）は従来どおり上限だけで決める。
 */
internal val LocalNotificationBottomLimitPx = compositionLocalOf { Float.MAX_VALUE }

/**
 * v2.0.10: 通知リストのスクロール領域の高さの上限（px）。自由配置キャンバス（[FreeWidgetCanvas]）で、
 * ウィジェットの設定位置（画面高に対する %）から決まる「その位置に置いたときに残っている高さ」
 * を渡す。
 *
 * キャンバスではウィジェットの高さ自体で位置のクランプ（画面内に収める）が変わるため、
 * 「上端の実測位置 → 高さ → クランプで上端が動く → 実測位置が変わる」の循環で値が
 * 行ったり来たりすることがある。設定位置（高さに依存しない値）から上限を決めることで、
 * この循環を防ぐ。
 */
internal val LocalNotificationViewportCapPx = compositionLocalOf { Float.MAX_VALUE }

/**
 * v2.0.10: 通知リストのスクロール領域の高さ（px）。
 *
 * 「要求された上限 [requestedMaxPx]」と「スクロール領域の上端 [slotTopPx] から実際に
 * 見えている下端 [bottomLimitPx] までの残り」の小さいほうを返す。
 * 残りが 0 以下（スロットが画面外）のときや、下端が未設定（[Float.MAX_VALUE]）のときは
 * 従来どおり [requestedMaxPx] をそのまま返す。
 */
internal fun notificationViewportHeightPx(
    requestedMaxPx: Float,
    slotTopPx: Float,
    bottomLimitPx: Float
): Float {
    if (requestedMaxPx <= 0f) return 0f
    if (bottomLimitPx == Float.MAX_VALUE || !slotTopPx.isFinite() || bottomLimitPx <= 0f) {
        return requestedMaxPx
    }
    val available = bottomLimitPx - slotTopPx
    return if (available > 0f) min(requestedMaxPx, available) else requestedMaxPx
}
