package com.umeonigiri.chargescreensaver.ui

import android.graphics.Bitmap
import android.os.SystemClock
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.updateTransition
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlinx.coroutines.delay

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
 * v2.3.3 / v2.5.8: 曲切替の直後、ジャケット画像だけが遅れて届くことがある（曲名→ジャケットの
 * 2段階でメタデータが届くアプリ）。その一瞬 [albumArt] が null に戻ると、テーマ・カード・
 * アンビエントの色が「ジャケット無し」の色へ動き出してしまう。
 *
 * v2.5.8: 次の2つの一瞬の途中状態でも直前の色を保つようにした。
 *  - ジャケットの取得待ち（[pending]）のあいだ。
 *  - 曲切替の途中で再生状態が一瞬 false になる／曲名が空のメタデータが届く（[mediaActive] が
 *    短く false になる）あいだ。[ColorSourceArtHold.INACTIVE_GRACE_MS] までは直前の
 *    ジャケットを色ソースに使い続け、本当に再生が止まったときだけ手放す。
 * これにより、曲を飛ばしたときに一度暗くなってから前の曲のアンビエントが一瞬戻る
 * 「暗転 → 旧色フラッシュ」を起こさず、新しい曲の確定色が届いたタイミングでそのまま
 * 滑らかに遷移する。
 *
 * 表示するジャケット画像そのものには使わない（画像は実際に届いてから出す）。
 */
@Composable
internal fun rememberColorSourceAlbumArt(
    albumArt: Bitmap?,
    pending: Boolean,
    mediaActive: Boolean = true
): Bitmap? {
    val holder = remember { ColorSourceArtHold<Bitmap>() }
    // 再生が止まった（false）ときに猶予時間の経過後にもう一度評価するためのきっかけ。
    var expiredTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(mediaActive) {
        if (!mediaActive) {
            delay(ColorSourceArtHold.INACTIVE_GRACE_MS)
            expiredTick += 1
        }
    }
    val nowMs = SystemClock.elapsedRealtime()
    // expiredTick を読むことで、猶予時間の満了時に再評価されるようにする。
    if (expiredTick < 0) return null
    return holder.resolve(albumArt, pending, mediaActive, nowMs)
}

/**
 * [rememberColorSourceAlbumArt] の保持ロジック（v2.5.8: 純粋な状態機械に整理）。
 *
 * [T] はジャケット画像の型（本番は `android.graphics.Bitmap`、テストでは文字列など）。
 *
 *  - 再生中（[active] = true）:
 *    - 新しいジャケット [art] が届いたら、それを新しい色ソースにする（前の色から滑らかに遷移）。
 *    - 届いていないが取得待ち（[pending]）なら、直前の色ソース [last] を保つ。
 *    - 届かず取得待ちでもない＝この曲にはジャケットが無いと確定したら、前の曲の色を
 *      引きずらないよう手放す。
 *  - 再生中でない（[active] = false）:
 *    - 曲切替の途中の一瞬の false かもしれないので、[inactiveGraceMs] のあいだは直前の
 *      色ソースを保つ。そのあいだに再生中へ戻ればそのまま継続する。
 *    - [inactiveGraceMs] 以上 false が続いたら本当に止まったとみなして手放す。
 */
internal class ColorSourceArtHold<T : Any>(
    private val inactiveGraceMs: Long = INACTIVE_GRACE_MS
) {
    private var last: T? = null
    private var inactiveSinceMs: Long? = null

    fun resolve(art: T?, pending: Boolean, active: Boolean, nowMs: Long): T? {
        if (art != null) last = art
        if (active) {
            inactiveSinceMs = null
            if (art != null) return art
            if (pending) return last
            last = null
            return null
        }
        val since = inactiveSinceMs ?: nowMs.also { inactiveSinceMs = it }
        if (nowMs - since >= inactiveGraceMs) {
            last = null
            return null
        }
        return last
    }

    companion object {
        /** 曲切替の途中で一瞬 false になっても前の色を保つ猶予（プレーヤーの自動クローズ猶予と同等）。 */
        const val INACTIVE_GRACE_MS = 1_200L
    }
}
