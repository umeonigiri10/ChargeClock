package com.umeonigiri.chargescreensaver.news

import kotlin.math.abs

/** ニュースカードを横スワイプしたときに送る向き（v2.6.0）。 */
enum class NewsSwipeDirection {
    /** 左スワイプ：次の記事へ（末尾の次は先頭へ戻る）。 */
    NEXT,

    /** 右スワイプ：前の記事へ（先頭の前は末尾へ戻る）。 */
    PREVIOUS
}

/**
 * ニュースカードの横スワイプで記事を切り替える判定（v2.6.0）。
 *
 * 指に追従して動かした距離が閾値を超えたら、その方向の記事へ送る。
 * 閾値はカード幅に対する割合を基本にし、小さすぎ・大きすぎを dp で挟む
 * （小さい画面で軽く触っただけで送れない／大きい画面で振り切れない、を防ぐ）。
 * 軽いフリックでも送れるよう、離した瞬間の速さも見る。
 * Android の型を持たない（px と density を渡す）ので、そのままユニットテストできる。
 */
object NewsSwipeGesture {

    /** 記事を送るのに必要な移動量の、カード幅に対する割合。 */
    const val THRESHOLD_FRACTION = 0.2f

    /** 閾値の下限。 */
    const val MIN_THRESHOLD_DP = 44f

    /** 閾値の上限。 */
    const val MAX_THRESHOLD_DP = 120f

    /** 軽いフリックとして記事を送る指の速さ（dp/秒）。 */
    const val FLING_VELOCITY_DP_PER_SEC = 450f

    /**
     * 横スワイプとみなすために必要な「横 ÷ 縦」の比率。
     * 縦寄りの動き（通知カードの縦スクロールやスタックの上下スワイプ）と
     * 取り違えないよう、通知カード（NotificationSwipeGesture）と同じ考え方で判定する。
     */
    const val HORIZONTAL_CLAIM_RATIO = 1.35f

    /** 1ページ送り切るアニメーションの基準時間（ms）。motionMillis() を通して 0.75 倍速になる。 */
    const val SLIDE_MILLIS = 260

    /** 閾値に届かず指を離したとき、元の位置へ戻すバネの硬さ。 */
    const val SNAP_BACK_STIFFNESS = 420f

    /** 記事が2件以上あり、スワイプが許された表示（通常表示・編集モード以外）のときだけ送れる。 */
    fun enabled(articleCount: Int, swipeAllowed: Boolean): Boolean = swipeAllowed && articleCount > 1

    /** この動き（指の移動量の合計）を横スワイプとして扱うか。 */
    fun claimsHorizontal(totalX: Float, totalY: Float): Boolean =
        abs(totalX) > abs(totalY) * HORIZONTAL_CLAIM_RATIO

    fun thresholdPx(cardWidthPx: Float, density: Float): Float {
        if (density <= 0f) return MIN_THRESHOLD_DP
        if (cardWidthPx <= 0f) return MIN_THRESHOLD_DP * density
        return (cardWidthPx * THRESHOLD_FRACTION)
            .coerceIn(MIN_THRESHOLD_DP * density, MAX_THRESHOLD_DP * density)
    }

    /** 次の記事の番号。末尾の次は先頭へ戻る（範囲外の値も循環させて正規化する）。 */
    fun nextIndex(current: Int, count: Int): Int {
        if (count <= 0) return 0
        val normalized = ((current % count) + count) % count
        return (normalized + 1) % count
    }

    /** 前の記事の番号。先頭の前は末尾へ戻る（範囲外の値も循環させて正規化する）。 */
    fun previousIndex(current: Int, count: Int): Int {
        if (count <= 0) return 0
        val normalized = ((current % count) + count) % count
        return (normalized - 1 + count) % count
    }

    /** 向きに応じた行き先の記事番号。 */
    fun indexFor(current: Int, count: Int, direction: NewsSwipeDirection): Int = when (direction) {
        NewsSwipeDirection.NEXT -> nextIndex(current, count)
        NewsSwipeDirection.PREVIOUS -> previousIndex(current, count)
    }

    /**
     * 指を離したときの移動量 [offsetPx] と速さ [velocityPxPerSec] から、送る向きを決める。
     * 届いていなければ null（元の位置へ戻す）。
     *
     * 移動量は左がマイナス・右がプラス。左スワイプで次の記事、右スワイプで前の記事。
     * 移動量が閾値に届いていなくても、その方向へ十分に速く振り切れていれば送る。
     */
    fun directionFor(
        offsetPx: Float,
        widthPx: Float,
        velocityPxPerSec: Float = 0f,
        density: Float = 0f
    ): NewsSwipeDirection? {
        if (widthPx <= 0f) return null
        val threshold = thresholdPx(widthPx, density)
        val flingVelocity = FLING_VELOCITY_DP_PER_SEC * density.coerceAtLeast(0f)
        val left = offsetPx < 0f && (
            offsetPx <= -threshold ||
                (flingVelocity > 0f && velocityPxPerSec <= -flingVelocity)
            )
        val right = offsetPx > 0f && (
            offsetPx >= threshold ||
                (flingVelocity > 0f && velocityPxPerSec >= flingVelocity)
            )
        return when {
            left -> NewsSwipeDirection.NEXT
            right -> NewsSwipeDirection.PREVIOUS
            else -> null
        }
    }

    /**
     * その向きへ送り切るときの、カード幅に対する移動先（px）。
     * 次の記事なら左いっぱい（マイナス）、前の記事なら右いっぱい（プラス）。
     * 隣のページがちょうど中央に来た位置で、記事の番号を切り替える。
     */
    fun exitOffsetPx(widthPx: Float, direction: NewsSwipeDirection): Float {
        val width = widthPx.coerceAtLeast(1f)
        return when (direction) {
            NewsSwipeDirection.NEXT -> -width
            NewsSwipeDirection.PREVIOUS -> width
        }
    }

    /** 指を離してから送り切るまでの残り時間（ms）。残りの距離に比例させ、最低 90ms は確保する。 */
    fun settleDurationMillis(offsetPx: Float, widthPx: Float, direction: NewsSwipeDirection): Int {
        val width = widthPx.coerceAtLeast(1f)
        val remainingFraction = (abs(exitOffsetPx(width, direction) - offsetPx) / width).coerceIn(0f, 1f)
        return (SLIDE_MILLIS * remainingFraction).toInt().coerceAtLeast(90)
    }
}
