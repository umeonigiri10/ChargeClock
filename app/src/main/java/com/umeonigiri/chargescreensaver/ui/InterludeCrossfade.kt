package com.umeonigiri.chargescreensaver.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

/**
 * 歌詞の行と「・・・」を、同じ枠の中で滑らかに入れ替える（v1.7.4）。
 *
 * 本人の「『・・・』が出たり消えたりするとき、ガクッってなってるから滑らかなアニメーションにして」。
 *
 * v1.7.3 までは `when { 歌詞 -> Text; 間奏 -> InterludeRow }` で即座に切り替えていたので、
 * いまの行の文字が一瞬で消え、「・・・」がポンと現れていた。ここでは
 *  - 2枚（歌詞 / 「・・・」）を同じ枠に重ね、
 *  - 濃さを [PlayerLyricShelf.interludeCrossfadeMillis]（0.75倍速）で補間し、
 *  - 「・・・」は少し縮んだ所（[PlayerLyricShelf.dotsScale]）から 1.0 倍へ伸ばす
 * ことで、出入りを滑らかにする。
 *
 * 濃さは `graphicsLayer` の中で読むので、アニメーションのあいだ文字を組み直さない
 * （＝フレームごとの再レイアウトが起きない）。枠の高さは呼び出し側が決めており、
 * ここでは高さを持たない（入れ替わっても下の行・下の要素が動かない）。
 */
@Composable
internal fun InterludeCrossfade(
    /** 歌詞の行を出すか。 */
    showText: Boolean,
    /** 「・・・」を出すか。 */
    showDots: Boolean,
    modifier: Modifier = Modifier,
    contentAlignment: Alignment = Alignment.CenterStart,
    text: @Composable BoxScope.() -> Unit,
    dots: @Composable BoxScope.() -> Unit
) {
    val textMix = remember { Animatable(if (showText) 1f else 0f) }
    val dotsMix = remember { Animatable(if (showDots) 1f else 0f) }
    // 消えきるまでは組み立てたままにしておく（フェードアウトの途中で消さない）。
    var textMounted by remember { mutableStateOf(showText) }
    var dotsMounted by remember { mutableStateOf(showDots) }

    LaunchedEffect(showText) {
        if (showText) textMounted = true
        textMix.animateTo(
            targetValue = if (showText) 1f else 0f,
            animationSpec = tween(durationMillis = PlayerLyricShelf.interludeCrossfadeMillis())
        )
        if (!showText) textMounted = false
    }
    LaunchedEffect(showDots) {
        if (showDots) dotsMounted = true
        dotsMix.animateTo(
            targetValue = if (showDots) 1f else 0f,
            animationSpec = tween(durationMillis = PlayerLyricShelf.interludeCrossfadeMillis())
        )
        if (!showDots) dotsMounted = false
    }

    Box(modifier = modifier, contentAlignment = contentAlignment) {
        if (textMounted) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { alpha = textMix.value },
                contentAlignment = contentAlignment,
                content = text
            )
        }
        if (dotsMounted) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = dotsMix.value
                        val scale = PlayerLyricShelf.dotsScale(dotsMix.value)
                        scaleX = scale
                        scaleY = scale
                    },
                contentAlignment = contentAlignment,
                content = dots
            )
        }
    }
}
