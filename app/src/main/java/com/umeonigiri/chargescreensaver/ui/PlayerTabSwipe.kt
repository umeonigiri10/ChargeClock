package com.umeonigiri.chargescreensaver.ui

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/**
 * 左右スワイプで「曲」タブ⇄「歌詞」タブを切り替えるための Modifier（v2.1.19）。
 *
 * v1.7.0 から [PlayerTabPill] の帯で拾っていた左右スワイプを、v2.1.19 で [曲|歌詞] ピルを
 * 削除したことに伴い、タブの中身（曲タブの余白・曲情報・1行歌詞プレビュー・横向きの右ペイン）
 * へ移したもの。
 *
 *  - 左へ [PlayerModeStyle.TAB_SWIPE_THRESHOLD_DP] 以上スワイプ → [onSwipeLeft]（曲→歌詞）
 *  - 右へ同量以上スワイプ → [onSwipeRight]（歌詞→曲）
 *
 * 子の要素（ジャケットの曲送りスワイプ、シークバー、歌詞の上下スクロール等）が先に
 * ドラッグを消費したときは、そちらが優先されてここは発火しない。
 * 歌詞タブの右スワイプは [PlayerLyricsViewport] 側が既に持っているので、通常は
 * 曲タブにだけ付ける。
 */
@Composable
internal fun Modifier.playerTabSwipe(
    onSwipeLeft: (() -> Unit)? = null,
    onSwipeRight: (() -> Unit)? = null
): Modifier {
    // 呼び出し側のラムダは組み直しのたびに新しいインスタンスになりうるので、
    // pointerInput を再起動しないよう最新のラムダを覚えておく。
    val swipeLeft by rememberUpdatedState(onSwipeLeft)
    val swipeRight by rememberUpdatedState(onSwipeRight)
    if (onSwipeLeft == null && onSwipeRight == null) return this
    return this.pointerInput(Unit) {
        val thresholdPx = PlayerModeStyle.TAB_SWIPE_THRESHOLD_DP.dp.toPx()
        var dragTotal = 0f
        detectHorizontalDragGestures(
            onDragStart = { dragTotal = 0f },
            onDragEnd = {
                when {
                    dragTotal <= -thresholdPx -> swipeLeft?.invoke()
                    dragTotal >= thresholdPx -> swipeRight?.invoke()
                }
                dragTotal = 0f
            },
            onDragCancel = { dragTotal = 0f },
            onHorizontalDrag = { change, amount ->
                dragTotal += amount
                if (abs(dragTotal) > viewConfiguration.touchSlop) change.consume()
            }
        )
    }
}
