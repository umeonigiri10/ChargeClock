package com.umeonigiri.chargescreensaver.ui

import android.graphics.Bitmap
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.updateTransition
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

/**
 * 曲が変わったときに、ジャケットから取り出した色（[AlbumArtPalette.Tint]）を
 * 急に切り替えず、なめらかに補間する（v2.3.2）。
 *
 * 依頼：「カードとかの色、曲が変わると色も変わるけどその変わりが急すぎるから
 * アニメーションで滑らかに色変化するようにして」。
 *
 * テーマの配色（[ChargeClockTheme] の [rememberAnimatedColorScheme]）は
 * `ColorScheme` を通してすべてアニメーションするが、そこを通らずジャケットの
 * 抽出色を**直接**使っている場所が2か所あった。
 *
 *  - 通常画面の「ジャケット連動」カード背景（`ScreensaverScreen` の `cardAlbumTint`）
 *  - プレーヤーモードの M3E 配色（`PlayerMode` の `PlayerM3Colors.of`）
 *
 * これらは抽出した色をそのまま計算に渡していたため、曲が変わった瞬間に
 * カード・ボタン・ピル・パネルの色だけがパッと切り替わっていた。
 * ここでテーマ配色と同じ [dynamicColorFadeSpec]（ベース600ms × 0.75倍速＝800ms、
 * FastOutSlowInEasing）で色を補間してから渡すことで、画面全体が同じ速さ・
 * 同じ曲線でひとつながりに変わって見える。
 *
 * [updateTransition] は最初のコンポーズでは現在の（＝最初から表示されている）
 * 色で始まるので、表示直後に色が流れ込むフラッシュは起きない。
 */
@Composable
internal fun rememberAnimatedAlbumTint(albumArt: Bitmap?): AlbumArtPalette.Tint {
    val target = remember(albumArt) { AlbumArtPalette.tintOf(albumArt) }
    return rememberAnimatedAlbumTint(target)
}

/** 抽出済みの [target] を、同じ仕様でなめらかに補間した色に変える。 */
@Composable
internal fun rememberAnimatedAlbumTint(target: AlbumArtPalette.Tint): AlbumArtPalette.Tint {
    val transition = updateTransition(targetState = target, label = "albumTintTransition")
    val spec = dynamicColorFadeSpec()
    val primary by transition.animateColor(transitionSpec = { spec }, label = "albumTintPrimary") {
        Color(it.primaryArgb)
    }
    val accent by transition.animateColor(transitionSpec = { spec }, label = "albumTintAccent") {
        Color(it.accentArgb)
    }
    // 3色目・4色目は無いときは近い色で埋める（AlbumAmbientColor.colors と同じ組み方）。
    val third by transition.animateColor(transitionSpec = { spec }, label = "albumTintThird") {
        Color(it.thirdArgb ?: it.accentArgb)
    }
    val fourth by transition.animateColor(transitionSpec = { spec }, label = "albumTintFourth") {
        Color(it.fourthArgb ?: it.primaryArgb)
    }
    // 白黒・ジャケット無しへ移るときは、色が中性色へ寄りきるまで「色あり」として扱い、
    // カード背景が切り替わり途中で飛ばないようにする（落ち着いたら中性の判定に戻す）。
    val settled = transition.currentState == transition.targetState
    return AlbumArtPalette.Tint(
        primaryArgb = primary.toArgb(),
        accentArgb = accent.toArgb(),
        isNeutral = if (settled) target.isNeutral else false,
        thirdArgb = third.toArgb(),
        fourthArgb = fourth.toArgb()
    )
}
