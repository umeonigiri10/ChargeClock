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
 *
 * v2.3.3: カード配色（[CardSurfaceColors]）は、この抽出色を補間してから
 * [resolveCardSurfaceColors] を通すのをやめ、最終出力色そのものを
 * [rememberAnimatedCardSurfaceColors] で補間するようにした（中性色への分岐や
 * 明暗の反転で最終色がジャンプしないようにするため）。ここはプレーヤーモードの
 * M3E 配色のように、抽出した色をそのまま連続的に混ぜて使う場所で使う。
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
    // v2.3.3: isNeutral は target の判定をそのまま返す。以前は遷移中だけ false に
    //   していたが、遷移完了の瞬間に true へ変わるため、中性色へ移る切り替わりで
    //   かえって最終色がジャンプする原因になっていた（カードは最終色を補間する
    //   [rememberAnimatedCardSurfaceColors] へ移行済み）。
    return AlbumArtPalette.Tint(
        primaryArgb = primary.toArgb(),
        accentArgb = accent.toArgb(),
        isNeutral = target.isNeutral,
        thirdArgb = third.toArgb(),
        fourthArgb = fourth.toArgb()
    )
}

/**
 * v2.3.3: 曲切替の直後、ジャケット画像だけが遅れて届くことがある（曲名→ジャケットの
 * 2段階でメタデータが届くアプリ）。その一瞬 [albumArt] が null に戻ると、テーマ・カード・
 * アンビエントの色が「ジャケット無し」の色へ動き出してしまう。
 *
 * 取得を再試行中のあいだ（[pending]）は、色の計算に直前のジャケットを使い続け、
 * 新しいジャケットが届いたら（または未取得が確定したら）そのまま次の色へつなぐ。
 * 表示するジャケット画像そのものには使わない（画像は実際に届いてから出す）。
 */
@Composable
internal fun rememberColorSourceAlbumArt(albumArt: Bitmap?, pending: Boolean): Bitmap? {
    val holder = remember { ColorSourceArtHold() }
    return holder.resolve(albumArt, pending)
}

/** [rememberColorSourceAlbumArt] の保持用（再コンポーズをまたいで直前の色ソースを覚える）。 */
private class ColorSourceArtHold {
    private var last: Bitmap? = null

    fun resolve(albumArt: Bitmap?, pending: Boolean): Bitmap? {
        if (!pending) last = albumArt
        return if (pending) last else albumArt
    }
}
