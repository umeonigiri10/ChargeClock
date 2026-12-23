package com.umeonigiri.chargescreensaver.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

/**
 * 通常画面と音楽プレーヤーモードで **同じ形・同じ押し心地** の操作ボタン（v1.9.8）。
 *
 * 依頼：「通常画面（縦・横とも）の操作ボタン（前へ・再生/一時停止・次へ）を、
 * 音楽プレーヤーモードのボタンと同じM3Eスタイル（ボタンの背景円・再生/一時停止ボタンの
 * 丸みと色味・アイコン表現）に揃える」。
 *
 * v1.9.7 までは、プレーヤーは M3 1.5.0 の Expressive なアイコンボタン（トーナルな丸が
 * 押すと角丸四角へ近づく）と、形が変わる再生ボタンだったのに対し、通常画面は
 * 地色なしの素の [androidx.compose.material3.IconButton] と、形の変わらない円だった。
 * ここに1組だけ置いて両方から使うことで、見た目と動きが必ず一致する。
 *
 * 大きさは使う側が決める（通常画面は帯に収まる小さめ、プレーヤーは大きめ）。
 */

/**
 * 操作ボタンの色（M3E の階層）。**通常画面と音楽プレーヤーモードで同じ1組**を使う（v1.9.9）。
 *
 * 依頼：「操作ボタンが通常画面だと黒なのに音楽プレーヤーモードだと薄い色だから、
 * どちらかに統一して」。
 *
 * v1.9.8 は形（トーナルな丸・形の変わる再生ボタン）を共通にしたが、色はそれぞれの画面の
 * 配色（`ColorScheme`）から作っていたため、通常画面の配色では `surfaceContainerHigh` が
 * 明度0.13の黒になり、プレーヤーの薄い色と食い違っていた。ここでは **色そのもの** を
 * この1か所で決め、両方の画面が同じ値を使う（遷移中の移動も同じ色でつながる）。
 *
 *  - 再生／一時停止 … M3E の primary（明るい面・記号は暗い色）＝真ん中を主役に
 *  - 前へ／次へ … プレーヤーと同じ **トーナルな薄い丸（白15%・ジャケット色を少し混ぜる）**
 */
internal data class ClockTransportColors(
    val playContainer: Color,
    val playIcon: Color,
    val sideContainer: Color,
    val sideIcon: Color
) {
    companion object {
        /**
         * 前へ／次への丸の地色の濃さ。プレーヤーの `PlayerM3.surfaceContainerHigh` と同じ 15%。
         * 白をこの割合だけ重ねるので、明るい背景でも暗い背景でも「薄い色の丸」に見える。
         */
        const val SIDE_CONTAINER_ALPHA = 0.15f

        /**
         * テーマの [scheme] と夜間減光の [baseAlpha] から、ボタンの色を作る。
         *
         * 前へ／次へは、プレーヤーと同じ作り（[PlayerM3.tonal]）で **同じ明るさの薄い丸**
         * にする（v1.9.9）。以前は通常画面だけ `surfaceContainerHigh` を使っていたため、
         * アルバムの配色から作るダーク配色ではこれが黒（明度0.13）になり、
         * プレーヤーの薄い丸と色が食い違っていた（依頼：「どちらかに統一して」）。
         */
        fun of(scheme: ColorScheme, useMaterialYou: Boolean, baseAlpha: Float): ClockTransportColors {
            val alpha = if (baseAlpha.isFinite()) baseAlpha.coerceIn(0f, 1f) else 1f
            val sideAlpha = (alpha * SIDE_CONTAINER_ALPHA).coerceIn(0f, 1f)
            return if (useMaterialYou) {
                // プレーヤーの `PlayerM3.tonal(tint, 0.15)` と同じ式（白にジャケットの色を混ぜる）。
                val side = PlayerM3.tonal(tint = scheme.primary, alpha = sideAlpha)
                ClockTransportColors(
                    playContainer = scheme.primary.copy(alpha = alpha),
                    playIcon = scheme.onPrimary.copy(alpha = alpha),
                    sideContainer = side,
                    sideIcon = scheme.onSurface.copy(alpha = alpha)
                )
            } else {
                // 白黒テーマでは色を混ぜない（プレーヤーもジャケットが白黒なら白のまま）。
                val side = PlayerM3.tonal(tint = Color.White, alpha = sideAlpha)
                ClockTransportColors(
                    playContainer = Color.White.copy(alpha = alpha),
                    playIcon = Color.Black.copy(alpha = alpha),
                    sideContainer = side,
                    sideIcon = Color.White.copy(alpha = alpha)
                )
            }
        }
    }
}

/**
 * M3 1.5.0 のトーナルなアイコンボタン（プレーヤーの前へ／次へ・-10秒・調整ボタン）。
 *
 * 押しているあいだだけ円から角丸四角へ形が変わる（`IconButtonDefaults.shapes()`）。
 * 大きさは [sizeDp] で指定し、中央の再生ボタン（[M3ePlayButton]）と並べる。
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun M3eTonalIconButton(
    sizeDp: Float,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    FilledTonalIconButton(
        onClick = onClick,
        shapes = IconButtonDefaults.shapes(
            shape = CircleShape,
            pressedShape = RoundedCornerShape(PlayerM3.iconPressedCornerDp(sizeDp).dp)
        ),
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        modifier = modifier.size(sizeDp.dp),
        content = content
    )
}

/**
 * 再生／一時停止ボタン（M3E Expressive）。通常画面・プレーヤー共通（v1.9.8）。
 *
 * 再生中は角丸四角、一時停止中は円へ、バネ（0.75 倍速）でゆっくり形が変わる。
 * 記号もフェードと小さな拡大で入れ替わる。押すと縮んで弾む。
 *
 * @param cornerWhenPlayingDp 再生中の角丸（dp）。プレーヤーは 22dp（66dp の一辺に対して）、
 *   通常画面は [PlayerM3.SMALL_PLAY_CORNER_DP]（44dp の一辺に対して同じ比率）。
 * @param testTag テストから掴むためのタグ（null なら付けない）。
 */
@Composable
internal fun M3ePlayButton(
    isPlaying: Boolean,
    sizeDp: Float,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cornerWhenPlayingDp: Float = PlayerM3.PLAY_CORNER_DP,
    iconFraction: Float = PlayerModeStyle.PLAY_ICON_FRACTION,
    testTag: String? = null
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = PlayerM3.pressScale(pressed),
        animationSpec = spring(dampingRatio = 0.44f, stiffness = 700f.motionStiffness()),
        label = "m3ePlayScale"
    )
    val corner by animateDpAsState(
        targetValue = PlayerM3.playCornerDp(
            isPlaying = isPlaying,
            sizeDp = sizeDp,
            cornerWhenPlayingDp = cornerWhenPlayingDp
        ).dp,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 320f.motionStiffness()),
        label = "m3ePlayCorner"
    )
    val tagged = if (testTag != null) modifier.testTag(testTag) else modifier
    Surface(
        onClick = onClick,
        color = containerColor,
        contentColor = contentColor,
        shape = RoundedCornerShape(corner),
        interactionSource = interaction,
        modifier = tagged
            .size(sizeDp.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
    ) {
        Box(contentAlignment = Alignment.Center) {
            // v1.8.4: パッと入れ替えず、記号が小さな所からバネで弾んで入れ替わる。
            AnimatedContent(
                targetState = isPlaying,
                transitionSpec = {
                    (fadeIn(tween(180.motionMillis())) +
                        scaleIn(
                            initialScale = 0.62f,
                            animationSpec = spring(
                                dampingRatio = 0.5f,
                                stiffness = 520f.motionStiffness()
                            )
                        )) togetherWith
                        (fadeOut(tween(130.motionMillis())) +
                            scaleOut(
                                targetScale = 0.62f,
                                animationSpec = tween(130.motionMillis())
                            ))
                },
                label = "m3ePlayIcon"
            ) { playing ->
                Icon(
                    imageVector = if (playing) AppIcons.Pause else AppIcons.PlayArrow,
                    contentDescription = if (playing) "一時停止" else "再生",
                    tint = contentColor,
                    modifier = Modifier.size((sizeDp * iconFraction).dp)
                )
            }
        }
    }
}
