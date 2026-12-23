package com.umeonigiri.chargescreensaver.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import com.umeonigiri.chargescreensaver.audio.AmbientPulse
import com.umeonigiri.chargescreensaver.audio.AmbientPulseAnimator

/**
 * 再生中の音に合わせたアンビエントの値を作る（v1.8.1）。
 *
 * 依頼：「あとアンビエントをもう少し強化したい」「たとえば音に合わせて動くとか」。
 *
 * オーディオビジュアライザーの帯域（[levels]）を、**表示のフレームごと**に
 * [AmbientPulseAnimator] で滑らかに追いかける。FFT は 30fps 程度でしか届かないので、
 * そのまま背景に写すとカクつく。ここで 60fps（以上）のフレームに合わせて補間し、
 * 音が止まったときは 0 へ静かに戻してからループを止める（点滅させない）。
 *
 * 値は描画フェーズ（Canvas の draw）で読む想定なので、フレームごとに再コンポーズは起きない。
 *
 * @param levels ビジュアライザーのバー（0f..1f）。権限なし・無音のときは 0 が並ぶ。
 * @param active いま音が鳴っていて、動かしてよいか（再生中 かつ 設定ON）。
 * @param enabled ユーザーの設定「音に合わせて動かす」がONか。
 */
@Composable
internal fun rememberAmbientPulse(
    levels: State<FloatArray>,
    active: Boolean,
    enabled: Boolean
): State<AmbientPulse> {
    val animator = remember { AmbientPulseAnimator() }
    val state = remember { mutableStateOf(AmbientPulse.Still) }

    LaunchedEffect(active, enabled) {
        if (!active || !enabled) {
            // 音が止まった・設定を切った：いまの値から静かに0へ戻す
            if (!animator.pulse.isStill) {
                var last = withFrameNanos { it }
                while (!animator.pulse.isStill) {
                    val now = withFrameNanos { it }
                    val dt = frameDeltaMs(last, now)
                    last = now
                    state.value = animator.advance(AmbientPulse.Still, dt)
                }
            }
            animator.reset()
            state.value = AmbientPulse.Still
            return@LaunchedEffect
        }

        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val dt = frameDeltaMs(last, now)
            last = now
            val next = animator.advance(levels.value, dt)
            if (next != state.value) state.value = next
        }
    }

    return state
}

/** 前のフレームからの経過ミリ秒（初回・巻き戻りは0、長すぎる停止は上限で丸める）。 */
internal fun frameDeltaMs(previousNanos: Long, nowNanos: Long): Float {
    val delta = nowNanos - previousNanos
    if (delta <= 0L) return 0f
    return (delta / 1_000_000f).coerceAtMost(AmbientPulseAnimator.MAX_STEP_MS)
}
