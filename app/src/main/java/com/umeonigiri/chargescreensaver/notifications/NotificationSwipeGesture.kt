package com.umeonigiri.chargescreensaver.notifications

import kotlin.math.abs

/** 通知カードを横に振ったときの行き先（v1.4.0）。 */
enum class NotificationSwipeAction {
    /** 左スワイプ：カードを消す。 */
    DELETE,

    /** 右スワイプ：保留して裏に退避する。 */
    HOLD
}

/**
 * 通知カードの横スワイプの判定（v1.4.0）。
 *
 * 指に追従して動かした距離が閾値を超えたら、その方向の操作を確定する。
 * 閾値はカード幅に対する割合を基本にし、小さすぎ・大きすぎを dp で挟む
 * （小さい画面で軽く触っただけで消えない／大きい画面で振り切れない、を防ぐ）。
 * Android の型を持たない（px と density を渡す）ので、そのままユニットテストできる。
 */
object NotificationSwipeGesture {

    /** カード幅に対する閾値の割合。 */
    const val THRESHOLD_FRACTION = 0.32f

    /** 閾値の下限。 */
    const val MIN_THRESHOLD_DP = 64f

    /** 閾値の上限。 */
    const val MAX_THRESHOLD_DP = 150f

    /**
     * 指を離すのを待たずに確定させる距離の割合（v1.4.1）。
     * カード幅の半分弱まで来たら、そのまま最後まで滑り抜けて操作を続ける。
     */
    const val AUTO_COMMIT_FRACTION = 0.48f

    /** 自動確定の距離の下限（小さい画面で軽く触っただけで確定しない）。 */
    const val MIN_AUTO_COMMIT_DP = 88f

    /** 自動確定の距離の上限（大きい画面で振り切れない）。 */
    const val MAX_AUTO_COMMIT_DP = 220f

    /**
     * v2.0.10: 横スワイプとみなすために必要な「横 ÷ 縦」の比率。
     *
     * 以前は `|dx| > |dy|` だけで横と縦を分けていたため、指の少し斜めな縦スワイプで
     * 最初のタッチスロップを超えた瞬間に横がわずかに勝つと、カードの横スワイプとして
     * イベントを消費してしまい、通知欄の縦スクロールが動かなくなることがあった。
     * 縦に少しの傾きがあるくらいでは横に取らず、通知欄のスクロールへ任せる。
     */
    const val HORIZONTAL_CLAIM_RATIO = 1.35f

    /** v2.0.10: この動き（指の移動量の合計）を横スワイプとして扱うか。 */
    fun claimsHorizontal(totalX: Float, totalY: Float): Boolean =
        abs(totalX) > abs(totalY) * HORIZONTAL_CLAIM_RATIO

    fun thresholdPx(cardWidthPx: Float, density: Float): Float {
        if (density <= 0f) return MIN_THRESHOLD_DP
        if (cardWidthPx <= 0f) return MIN_THRESHOLD_DP * density
        return (cardWidthPx * THRESHOLD_FRACTION)
            .coerceIn(MIN_THRESHOLD_DP * density, MAX_THRESHOLD_DP * density)
    }

    /**
     * 指を離す前に確定させる距離（px）。[thresholdPx] より必ず遠い。
     * 幅が分からないときは最小値（dp を px に直したもの）へ。
     */
    fun autoCommitThresholdPx(cardWidthPx: Float, density: Float): Float {
        if (density <= 0f) return MIN_AUTO_COMMIT_DP
        if (cardWidthPx <= 0f) return MIN_AUTO_COMMIT_DP * density
        val threshold = thresholdPx(cardWidthPx, density)
        return (cardWidthPx * AUTO_COMMIT_FRACTION)
            .coerceIn(MIN_AUTO_COMMIT_DP * density, MAX_AUTO_COMMIT_DP * density)
            .coerceAtLeast(threshold + 1f)
    }

    /**
     * 指を離す前に確定する操作（v1.4.1）。[autoCommitThresholdPx] に届いていなければ null。
     * 判定は離したときの [actionFor] と同じで、左が削除・右が保留。
     */
    fun autoCommitAction(offsetPx: Float, autoCommitThresholdPx: Float): NotificationSwipeAction? =
        actionFor(offsetPx, autoCommitThresholdPx)

    /**
     * いまの横移動 [offsetPx] で確定する操作。閾値に届いていなければ null。
     * 左（マイナス）が削除、右（プラス）が保留。
     */
    fun actionFor(offsetPx: Float, thresholdPx: Float): NotificationSwipeAction? {
        if (thresholdPx <= 0f) return null
        return when {
            offsetPx <= -thresholdPx -> NotificationSwipeAction.DELETE
            offsetPx >= thresholdPx -> NotificationSwipeAction.HOLD
            else -> null
        }
    }

    /** フィードバック（背景・ラベルの濃さ）用の進み具合。0〜1。 */
    fun progress(offsetPx: Float, thresholdPx: Float): Float {
        if (thresholdPx <= 0f) return 0f
        return (abs(offsetPx) / thresholdPx).coerceIn(0f, 1f)
    }

    /** 確定した操作の向き（1 = 右、-1 = 左）。 */
    fun direction(offsetPx: Float): Int = if (offsetPx >= 0f) 1 else -1

    /**
     * 指を離す前に確定したとき、そのまま滑り抜ける先までの距離（px）。
     * 自動確定した位置からでも残りが短くならないよう、カード幅＋余白を必ず確保する。
     */
    fun exitDistancePx(cardWidthPx: Float, offsetPx: Float): Float {
        val width = cardWidthPx.coerceAtLeast(320f)
        val target = width * 1.15f
        return if (offsetPx >= 0f) maxOf(target, offsetPx + width * 0.35f)
        else -maxOf(target, abs(offsetPx) + width * 0.35f)
    }

    /**
     * 確定した操作でカードを飛ばす先の x（v1.4.2）。
     * 指を離す前の自動確定でも、離してからの確定でも同じ計算を通す。
     * 削除は必ずマイナス、保留は必ずプラスへ逃げ切る。
     */
    fun exitTargetPx(
        action: NotificationSwipeAction,
        cardWidthPx: Float,
        offsetPx: Float
    ): Float {
        val distance = exitDistancePx(cardWidthPx, offsetPx)
        return when (action) {
            NotificationSwipeAction.DELETE -> distance.coerceAtMost(-1f)
            NotificationSwipeAction.HOLD -> distance.coerceAtLeast(1f)
        }
    }
}
