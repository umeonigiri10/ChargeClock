package com.umeonigiri.chargescreensaver.ui.widgets

import com.umeonigiri.chargescreensaver.data.EffectiveWidget
import com.umeonigiri.chargescreensaver.data.LayoutConfig
import com.umeonigiri.chargescreensaver.data.WidgetConfig
import com.umeonigiri.chargescreensaver.data.WidgetId
import kotlin.math.roundToInt

/**
 * スタック（合体カード）の枠サイズと、その中のカードの中身が描かれる大きさの関係を
 * 計算する純粋関数群（[StackPagesHost] から切り出し）。
 *
 * v2.3.10: スタックの基準高さ計測（[StackBaseKey.contentRevision]）を導入。
 * v2.4.1: 横向きニュースカードの縦潰れを根本修正するため、枠の高さが常に
 *   中身の描かれる高さ以上になるよう `max(幅比×高さ比, 連動倍率)` を使っていた。
 * v2.4.4（縦横リサイズ独立化）: 中身の連動倍率 [WidgetConfig.contentLinkScale] を
 *   「枠が基準より小さいときだけ縮める」倍率（`min(1, 幅比, 高さ比)`）に変更し、
 *   枠の高さは **高さ比だけで決まる** ようにした。
 *
 * 新しい関係:
 *  - 枠の幅 = 幅設定だけで決まる（[stackFrameWidthPx]。高さ設定の影響を受けない）。
 *  - 枠の高さ = 基準の自然な高さ × 高さ比 × カードサイズ比
 *    （[stackScaledBaseHeightPx]。幅設定の影響を受けない）。
 *  - 中身の高さ = 基準の自然な高さ × カードサイズ比 × 連動倍率
 *    （[stackMemberContentHeightPx]）。連動倍率は `min(1, 幅比, 高さ比)` なので
 *    常に `連動倍率 <= 高さ比` → **枠の高さ >= 中身の高さ** が式として常に成立する。
 *    したがって v2.4.1 で直した「横向きニュースカードの縦潰れ」も起きない
 *    （幅を広げても連動倍率が上がらず、高さ比を下げたときは中身も同じ比まで縮む）。
 *
 * つまり幅ドラッグでは高さが変わらず、高さドラッグでは幅が変わらない。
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
 * v2.4.4: 「枠が基準より小さいときだけ縮める」倍率（`min(1, 幅比, 高さ比)`）。
 * 幅比・高さ比がどちらも 1 以上のときは 1.0 のまま（拡大しない）。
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
 * v2.4.4: 高さ比だけで決まる（幅比は使わない）。カードサイズ比は [stackScaledBaseHeightPx] で掛ける。
 */
internal fun stackMemberFrameHeightScale(member: EffectiveWidget, landscape: Boolean): Float =
    stackMemberHeightRatio(member)

/**
 * 基準計測で得たメンバーの自然な高さ（基準幅・等倍）に、
 * 枠の高さの倍率（[stackMemberFrameHeightScale]）とカードサイズ比を掛けた高さ（px）。
 *
 * v2.4.4: `基準高さ × 高さ比 × カードサイズ比`。幅設定には依存しない。
 * これは常に中身が描かれる高さ（[stackMemberContentHeightPx]）以上になる。
 */
internal fun stackScaledBaseHeightPx(
    baseHeightPx: Int,
    member: EffectiveWidget,
    landscape: Boolean
): Int = (baseHeightPx * stackMemberFrameHeightScale(member, landscape) *
    stackMemberCardScale(member)).roundToInt()

/** スタックの枠幅（各メンバーの幅割合の最大値 × 上限幅、上限内にクランプ）。高さ設定には依存しない。 */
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

// -------------------------------------------------- 単体カード（v2.4.5）

/**
 * v2.4.5: 単体カード（スタックに入っていないカード）の中身の連動倍率。
 *
 * [com.umeonigiri.chargescreensaver.ui.ScreensaverWidgetCard] の NONE パスと同じ式。
 * 幅比が 1 未満のときは [WidgetConfig.contentLinkScale] に加えて幅比でも頭打ちにする
 * （狭い幅で文字がはみ出して切れないように）。
 */
internal fun singleCardContentLinkScale(widthRatio: Float, heightRatio: Float): Float {
    val raw = WidgetConfig.contentLinkScale(widthRatio, heightRatio)
    return if (widthRatio < 1f) {
        raw.coerceAtMost(widthRatio.coerceAtLeast(WidgetConfig.MIN_CONTENT_LINK_SCALE))
    } else {
        raw
    }
}

/**
 * v2.4.5: 単体カードの枠（[WidgetHeightScale] に渡す高さ倍率）。
 *
 * `max(1, 高さ比 / 連動倍率)`。連動倍率は `min(1, 幅比, 高さ比)` なので常に `連動倍率 <= 高さ比`、
 * つまり枠の高さ（基準の自然な高さ × カードサイズ比 × この倍率 × 連動倍率）は
 * `基準の自然な高さ × カードサイズ比 × 高さ比` と等しい。幅比には依存しない（v2.4.4 の縦横独立を維持）。
 */
internal fun singleCardFrameHeightScale(heightRatio: Float, linkScale: Float): Float =
    linkedHeightFrameScale(heightRatio, linkScale)

/**
 * v2.4.6: 単体カードの枠が指定どおりの高さになるか（幅比・高さ比・カードサイズの全範囲で）。
 * `基準の自然な高さ × 高さ比 × カードサイズ比` が枠の高さの式。
 */
internal fun singleCardFrameHeightMatchesSpec(
    baseHeightPx: Float,
    heightRatio: Float,
    cardScale: Float,
    linkScale: Float,
    frameHeightScale: Float
): Boolean {
    val spec = baseHeightPx * heightRatio * cardScale
    val actual = baseHeightPx * cardScale * linkScale * frameHeightScale
    return kotlin.math.abs(spec - actual) <= 0.5f + spec * 0.0001f
}

/**
 * v2.4.5: 単体カードの枠が、中身の自然な高さ（連動倍率ぶんの高さ）より高いか。
 *
 * true のとき、カード背景（Surface / Box.background）を枠いっぱいに広げる
 * （[WidgetHeightScale] の fillFrame）。false のときは中身がちょうど枠の高さに収まっている。
 */
internal fun singleCardFrameIsTallerThanContent(frameHeightScale: Float): Boolean =
    frameHeightScale.isFinite() && frameHeightScale > 1f + 0.0001f

/** v2.4.5: 単体カードの枠の高さ（px 相当）。基準の自然な高さ × 高さ比 × カードサイズ比。 */
internal fun singleCardFrameHeightPx(
    baseHeightPx: Int,
    heightRatio: Float,
    cardScale: Float
): Int = (baseHeightPx * heightRatio * cardScale).roundToInt()

