package com.umeonigiri.chargescreensaver.ui

/**
 * 再生バーの現在位置の縦棒（サム）の描き方（v1.3.1）。
 *
 * 実機（夜間減光中の 04:40）で、縦棒が半透明になり、その後ろを通る波線の
 * 丸い線端が透けて見えていた。原因は、夜間減光を各要素の色の alpha でかけていたため、
 * 縦棒（alpha 0.78）の下に重なる波線・トラック（同じく alpha）が透けていたこと。
 *
 * 対策は2段構え。
 *  1. 縦棒より左右 1dp ずつ太い「不透明な黒の下地」を先に引いて、後ろの波線とトラックを塞ぐ。
 *  2. 縦棒の色は alpha のまま描かず、黒背景へ合成した**不透明な色**にして描く
 *     （見た目の暗さはそのまま、透ける要素だけ無くす）。
 */
internal object SeekThumbStyle {

    /** 縦棒の太さ（dp）。 */
    const val WIDTH_DP = 3.5f

    /** 縦棒の高さ（dp）。 */
    const val HEIGHT_DP = 14f

    /** シーク中（指を置いている間）の高さ（dp）。 */
    const val SCRUB_HEIGHT_DP = 16f

    /** 下地を縦棒より左右へ広げる量（合計 dp）。 */
    const val BACKING_EXTRA_DP = 2f

    /** 縦棒本体を描くときの alpha（黒へ合成済みなので不透明）。 */
    const val OPAQUE_ALPHA = 1f

    /** 下地の太さ（dp）。 */
    fun backingWidthDp(): Float = WIDTH_DP + BACKING_EXTRA_DP

    /**
     * 下地が波線の丸い線端を隠せるか。
     * 波線は進捗の頭（縦棒の中心）から線幅の半分だけ外へ出るので、
     * 下地の半幅がその半分以上であれば透けない。
     */
    fun coversWaveEnd(waveStrokeDp: Float): Boolean =
        backingWidthDp() / 2f >= waveStrokeDp / 2f

    /**
     * 半透明の色成分（0..1）を黒背景に合成した、不透明な色成分（0..1）。
     * 黒（0,0,0）の上では `成分 × alpha` が合成後の見た目になる。
     */
    fun overBlack(component: Float, alpha: Float): Float =
        (component.coerceIn(0f, 1f) * alpha.coerceIn(0f, 1f)).coerceIn(0f, 1f)
}
