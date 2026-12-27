package com.umeonigiri.chargescreensaver.ui.widgets

import com.umeonigiri.chargescreensaver.data.EffectiveWidget
import com.umeonigiri.chargescreensaver.data.LayoutConfig
import com.umeonigiri.chargescreensaver.data.WidgetConfig
import com.umeonigiri.chargescreensaver.data.WidgetId
import kotlin.math.roundToInt

/**
 * v2.3.10: スタック（合体カード）の枠サイズと、その中のカードの中身が描かれる大きさの関係を
 * 計算する純粋関数群（[StackPagesHost] から切り出し。挙動・式は従来どおり）。
 *
 * v2.3.10 の不具合（自由配置でニュースカードと通知カードを合体していると、配置プレビューでは
 * 大きく見えるのに、実際の通常会画面では下が削れて見えない）の根本原因は、
 * スタックの基準高さ計測（[StackBaseKey.contentRevision]）が通知の変化しか見ていなかったこと:
 * 起動直後にニュースが「ニュースを取得中…」の小さい枠（基準幅で自然な高さ約 45dp）で
 * 計測されると、記事が届いても枠がその高さのまま固定され（幅100%・高さ110%・カードサイズ70%の
 * 設定では約 75dp）、実際の中身（自然な高さ約 89dp → 描画時 約 136dp）が枠に収まらず
 * 潰れて切れていた。
 *
 * ここに切り出した式を使い、ユニットテストで
 *  「枠の高さ >= 中身が描かれる高さ（＝切れない）」を設定値ごとに確かめられるようにしている。
 */

/** メンバーの幅比（基準幅に対する幅%の比）。[StackPagesHost] の widthRatioOf と同じ式。 */
internal fun stackMemberWidthRatio(member: EffectiveWidget, landscape: Boolean): Float {
    val baseline = LayoutConfig.defaultWidthFor(member.id, landscape).coerceAtLeast(1f)
    return (member.config.widthPercent / baseline).coerceIn(0.1f, 8f)
}

/** メンバーの高さ比（高さ% / 100）。 */
internal fun stackMemberHeightRatio(member: EffectiveWidget): Float =
    (member.config.heightPercent / 100f).coerceIn(0.25f, 4f)

/** メンバーのカードサイズ比（カードサイズ% / 100）。 */
internal fun stackMemberCardScale(member: EffectiveWidget): Float =
    (member.config.cardScalePercent / 100f).coerceIn(0.25f, 3f)

/**
 * メンバーの中身が描画時に掛けられる連動倍率（[WidgetConfig.contentLinkScale] と
 * [com.umeonigiri.chargescreensaver.ui.ScreensaverWidgetCard] の頭打ちを同じ式で表したもの）。
 *
 * 幅比が 1 未満のときは拡大を幅比までに抑える。
 */
internal fun stackMemberContentLinkScale(member: EffectiveWidget, landscape: Boolean): Float {
    val w = stackMemberWidthRatio(member, landscape)
    val h = stackMemberHeightRatio(member)
    val raw = WidgetConfig.contentLinkScale(w, h)
    return if (w < 1f) raw.coerceAtMost(w.coerceAtLeast(0.15f)) else raw
}

/**
 * 基準計測で得たメンバーの自然な高さ（基準幅・等倍）に掛ける、枠の高さの倍率。
 *
 * v2.4.1（横向きニュースカードの縦潰れ根本修正）:
 * 以前は「幅比 × 高さ比 × カードサイズ比」だった。これは中身が
 * `カードサイズ比 × contentLinkScale(幅比, 高さ比)` 倍で描かれるのと食い違い、
 * **幅を広げつつ高さを 100% 未満に下げた**（例: 横向きで幅100%・高さ45%・カードサイズ70%）ときに
 * 枠だけが極端に低く計算され（89dp × 2.17 × 0.45 × 0.70 ≒ 61dp）、中身は約101dp必要なので
 * 記事本体の行が 20dp ほどに潰れて切れていた。
 * そこで「実際に中身が描かれる高さ（カードサイズ比 × 連動倍率）」を下限として保証する。
 * 幅比・高さ比がどちらも 100% 以上のときは従来どおり 幅比 × 高さ比（≥ 連動倍率）なので
 * 既存の見た目は変わらない。
 */
internal fun stackMemberFrameHeightScale(member: EffectiveWidget, landscape: Boolean): Float {
    val w = stackMemberWidthRatio(member, landscape)
    val h = stackMemberHeightRatio(member)
    val link = stackMemberContentLinkScale(member, landscape)
    return maxOf(w * h, link)
}

/**
 * 基準計測で得たメンバーの自然な高さ（基準幅・等倍）に、
 * 枠の高さの倍率（[stackMemberFrameHeightScale]）とカードサイズ比を掛けた高さ（px）。
 * 必ず中身が描かれる高さ（[stackMemberContentHeightPx]）以上になる。
 */
internal fun stackScaledBaseHeightPx(
    baseHeightPx: Int,
    member: EffectiveWidget,
    landscape: Boolean
): Int = (baseHeightPx * stackMemberFrameHeightScale(member, landscape) *
    stackMemberCardScale(member)).roundToInt()

/** スタックの枠幅（各メンバーの幅割合の最大値 × 上限幅、上限内にクランプ）。 */
internal fun stackFrameWidthPx(members: List<EffectiveWidget>, capWidth: Int): Int {
    val safeCap = capWidth.coerceAtLeast(1)
    return members.maxOf { widgetCardWidthFraction(it.id, it.config.widthPercent) * safeCap }
        .roundToInt().coerceIn(1, safeCap)
}

/**
 * スタックの枠高さ（メンバーごとの [stackScaledBaseHeightPx] の最大値、上限内にクランプ）。
 * [baseHeights] は基準幅・等倍での自然な高さ（px。未計測のメンバーは 0 として扱う）。
 */
internal fun stackFrameHeightPx(
    members: List<EffectiveWidget>,
    baseHeights: Map<WidgetId, Int>,
    landscape: Boolean,
    capHeight: Int
): Int {
    if (members.isEmpty()) return 1
    return members.maxOf { member ->
        stackScaledBaseHeightPx(baseHeights[member.id] ?: 0, member, landscape)
    }.coerceIn(1, capHeight.coerceAtLeast(1))
}

/**
 * 枠（[StackPageFillMode.FILL]）の中で、カードの中身が実際に描かれる高さ（px）。
 *
 * [com.umeonigiri.chargescreensaver.ui.ScreensaverWidgetCard] は中身を
 * `カードサイズ比 × contentLinkScale(幅比, 高さ比)` 倍して描き（幅比が 1 未満のときは
 * さらに幅比で頭打ち）、枠いっぱいに広がる背景を持つウィジェットはその高さを枠に収める。
 * 自然な高さ（[baseHeightPx]）にこの倍率を掛けたものが、中身が本来必要とする高さになる。
 */
internal fun stackMemberContentHeightPx(
    baseHeightPx: Int,
    member: EffectiveWidget,
    landscape: Boolean
): Int {
    val cs = stackMemberCardScale(member)
    val link = stackMemberContentLinkScale(member, landscape)
    return (baseHeightPx * cs * link).roundToInt()
}
