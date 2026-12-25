package com.umeonigiri.chargescreensaver.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.umeonigiri.chargescreensaver.lyrics.LyricInterlude

/**
 * 間奏・イントロの「・・・」（v1.3.2 → v1.3.3 → v1.7.1）。
 *
 * v1.3.3: 単純なループ明滅ではなく、間奏の区間（[startMs]〜[endMs]）に対する
 * 現在の再生位置 [positionMs] の割合で、左のドット→真ん中→右の順に濃くしていく。
 * 右のドットが濃くなりきるころに次の歌詞へ切り替わる。
 *
 * 区間が分からない（曲の長さが不明など）ときだけ、控えめな明滅に落とす。
 * 描画フェーズだけで進むので、文字を組み直さずに済む。
 *
 * v1.7.1: プレーヤーモード（曲タブの1行プレビュー・歌詞タブ）でも同じ「・・・」を
 * 使うため、`ScreensaverScreen.kt` の private から共通の internal へ移した。
 *  - [animated] = false のときは動かさず、控えめな濃さの3点だけを置く
 *    （歌詞タブで「まだ来ていない間奏」を通り過ぎるときに使う）。
 *  - [dotScale] で、1行プレビューのような小さい枠でも収まる大きさに縮められる。
 */
@Composable
internal fun InterludeRow(
    color: Color,
    minRowHeight: Dp,
    positionMs: Long = -1L,
    startMs: Long = -1L,
    endMs: Long = -1L,
    /** 呼吸するように動かすか（いま間奏のところにいるときだけ true）。 */
    animated: Boolean = true,
    /** ドットの大きさの倍率（1.0 で通常画面と同じ）。 */
    dotScale: Float = 1f,
    /**
     * 3点を左端から並べるか（v1.7.2）。
     * 歌詞が左揃えのときは、ドットも歌詞と同じ左端から出す（本人の「・・・も左寄せに」）。
     */
    startAligned: Boolean = false,
    modifier: Modifier = Modifier
) {
    val progress = LyricInterlude.progress(positionMs, startMs, endMs)
    val scale = dotScale.coerceIn(0.4f, 2f)

    // 区間が分かるとき：再生位置の進みに合わせて濃くする。
    // 250ms ごとの更新をそのまま見せるとカクつくので、短いアニメーションでならす。
    // v2.3.8: アニメーションの値は **描画フェーズ（Canvas の中）でだけ** 読む。
    //   以前は `by animateFloatAsState` / `by animateFloat` でコンポーズ中に読んでいたため、
    //   間奏の「・・・」が出ているあいだ中（数秒間）、毎フレーム再コンポーズが走っていた。
    val smoothed = animateFloatAsState(
        targetValue = progress ?: 0f,
        animationSpec = tween(durationMillis = 260, easing = LinearEasing),
        label = "interludeProgress"
    )

    // 動かさないとき（＝通り過ぎる間奏の行）は、アニメーションを起こさず
    // 控えめな濃さのまま止めておく。焼き付き防止にもなる。
    val restingAlpha = InterludeDots.RESTING_ALPHA

    val breathState = if (!animated) {
        null
    } else {
        // 区間が分からないときだけ、ゆっくりした明滅。
        val fallback = rememberInfiniteTransition(label = "interludeFallback")
        fallback.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3_200.motionMillis(), easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "interludeBreath"
        )
    }

    val pulseState = if (!animated) {
        null
    } else {
        // v1.3.5: 3つのドットを小さく拡大縮小する。
        // v1.3.7: 位相のずれをなくし、3つが同じタイミングで同時に拡大縮小するようにした。
        // 1周期2.6秒（0.75倍で約3.5秒）のゆっくりした波で、息をするように動く。
        val pulse = rememberInfiniteTransition(label = "interludePulse")
        pulse.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2_600.motionMillis(), easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "interludePulsePhase"
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = minRowHeight),
        contentAlignment = if (startAligned) Alignment.CenterStart else Alignment.Center
    ) {
        Canvas(
            modifier = Modifier.size(
                width = LyricsMetrics.INTERLUDE_DOTS_WIDTH * scale,
                height = LyricsMetrics.INTERLUDE_DOTS_HEIGHT * scale
            )
        ) {
            // v2.3.8: 描画のたびに読む（再コンポーズは起きない）。
            val smoothedNow = smoothed.value
            val breath = breathState?.value ?: 0f
            val pulsePhase = pulseState?.value ?: 0f
            val radius = LyricsMetrics.INTERLUDE_DOT_RADIUS_DP.dp.toPx() * scale
            val gap = LyricsMetrics.INTERLUDE_DOT_GAP_DP.dp.toPx() * scale
            val step = radius * 2f + gap
            val firstX = size.width / 2f - step
            val centerY = size.height / 2f
            for (index in 0 until LyricsMetrics.INTERLUDE_DOT_COUNT) {
                val alpha = when {
                    !animated -> restingAlpha
                    progress != null -> InterludeDots.alphaOf(
                        index = index,
                        progress = smoothedNow,
                        minAlpha = LyricsMetrics.INTERLUDE_DOT_MIN_ALPHA,
                        maxAlpha = LyricsMetrics.INTERLUDE_DOT_MAX_ALPHA
                    )
                    else -> LyricsMetrics.INTERLUDE_FALLBACK_MIN_ALPHA +
                        (LyricsMetrics.INTERLUDE_FALLBACK_MAX_ALPHA -
                            LyricsMetrics.INTERLUDE_FALLBACK_MIN_ALPHA) * breath
                }
                // 拡大縮小（v1.3.5 / v1.3.7）。3つとも同じ phase なので、同時に拡大縮小する。
                val dotScaleFactor = if (animated) {
                    InterludeDots.scaleOf(index, pulsePhase)
                } else {
                    1f
                }
                drawCircle(
                    color = color.copy(alpha = color.alpha * alpha),
                    radius = radius * dotScaleFactor,
                    center = Offset(firstX + step * index, centerY)
                )
            }
        }
    }
}
