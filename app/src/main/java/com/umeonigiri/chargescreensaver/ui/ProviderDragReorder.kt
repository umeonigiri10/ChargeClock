package com.umeonigiri.chargescreensaver.ui

import com.umeonigiri.chargescreensaver.lyrics.LyricsProvider

/**
 * 歌詞の提供元を、長押しドラッグで並び替えるときの判定（v1.6.6 / v1.6.7）。
 *
 * v1.6.6 は「となりの行と半分以上重なったら、その場でリストを入れ替える」方式だった。
 * 入れ替えのたびに `working`（表示順）を書き換えていたため、
 *  - 行の `pointerInput` が作り直されてドラッグが途切れる
 *  - 入れ替わった瞬間に行が指の下から逃げる／めり込む
 * というガクつきが出た（実機の動画で確認）。
 *
 * v1.6.7 は**ドラッグ中にリストを書き換えない**方式に変える。
 *  - つかんだ行だけが `translationY = dragOffset` で指に追従する
 *  - ほかの行は「いま何番目の位置まで来たか（[targetIndex]）」に応じて
 *    1行ぶん上／下へずらす（[displacementY]）。ずらす量はアニメーションで動かす
 *  - 指を離したときに [reorder] で新しい並びを確定する
 *
 * UI から切り離した純粋なロジックなので、境目・端の扱い・ずらす量をユニットテストで確かめられる。
 */
internal object ProviderDragReorder {

    /**
     * いま何番目の位置まで運ばれているか（ドラッグ中の行の行き先）。
     *
     * ドラッグ中の行の中心が、元の並びのどの行の帯（その行の高さ＋その上の区切り線）に
     * 入っているかで決める。行の高さが違っても、中心が相手の帯に入ってから移るので
     * 見た目と一致する。
     *
     * @param draggingIndex つかんだ行の位置
     * @param heights 全行の高さ（px、元の並び）
     * @param dividerHeight 行と行のあいだの区切り線の高さ（px）
     * @param dragOffset つかんだ行の、元の位置からの縦のずれ（px。下が＋）
     */
    fun targetIndex(
        draggingIndex: Int,
        dragOffset: Float,
        heights: List<Float>,
        dividerHeight: Float = 0f
    ): Int {
        if (heights.isEmpty()) return draggingIndex
        val from = draggingIndex.coerceIn(0, heights.lastIndex)
        if (heights.any { it <= 0f }) return from
        val gap = dividerHeight.coerceAtLeast(0f)
        // 元の並びでの各行の上端。
        val tops = FloatArray(heights.size)
        var top = 0f
        for (i in heights.indices) {
            tops[i] = top
            top += heights[i] + if (i < heights.lastIndex) gap else 0f
        }
        val center = tops[from] + heights[from] / 2f + dragOffset
        var target = 0
        for (i in heights.indices) {
            if (center >= tops[i]) target = i
        }
        return target.coerceIn(0, heights.lastIndex)
    }

    /**
     * ドラッグ中に、行 [index] を縦へどれだけずらして見せるか（px）。
     *
     * つかんだ行より下へ運んでいるあいだは、あいだの行が上へ1行ぶんずれる。
     * 上へ運んでいるあいだは、あいだの行が下へ1行ぶんずれる。
     * ずらす量は「つかんだ行の高さ＋区切り線」で、詰め物をしたときに隙間ができない。
     */
    fun displacementY(
        index: Int,
        draggingIndex: Int?,
        targetIndex: Int,
        draggingHeight: Float,
        dividerHeight: Float = 0f
    ): Float {
        if (draggingIndex == null || index == draggingIndex || targetIndex == draggingIndex) return 0f
        if (draggingHeight <= 0f) return 0f
        val step = draggingHeight + dividerHeight.coerceAtLeast(0f)
        return when {
            targetIndex > draggingIndex && index in (draggingIndex + 1)..targetIndex -> -step
            targetIndex < draggingIndex && index in targetIndex until draggingIndex -> step
            else -> 0f
        }
    }

    /** 指を離したときの並び。[from] の行を [to] の位置へ移す（範囲外は端に丸める）。 */
    fun reorder(order: List<LyricsProvider>, from: Int, to: Int): List<LyricsProvider> {
        if (order.isEmpty()) return order
        val start = from.coerceIn(0, order.lastIndex)
        val end = to.coerceIn(0, order.lastIndex)
        if (start == end) return order
        return order.toMutableList().also { it.add(end, it.removeAt(start)) }
    }
}
