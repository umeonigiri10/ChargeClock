package com.umeonigiri.chargescreensaver.ui

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import com.umeonigiri.chargescreensaver.data.MaterialYouSource

private val FallbackDarkColors = darkColorScheme(
    primary = Color.White,
    onPrimary = Color.Black,
    primaryContainer = Color(0xFF262626),
    onPrimaryContainer = Color.White,
    secondary = Color(0xFFBDBDBD),
    onSecondary = Color.Black,
    background = Color.Black,
    onBackground = Color.White,
    surface = Color.Black,
    onSurface = Color.White,
    surfaceContainer = Color(0xFF141414),
    surfaceContainerHigh = Color(0xFF1E1E1E),
    onSurfaceVariant = Color(0xFFA0A0A0),
    outline = Color(0xFF333333)
)

/**
 * v2.1.16: M3E（Material 3 Expressive）の角丸トークン。
 * 標準 M3 より大きめの角丸にして、ダイアログ・カード・テキストフィールドの既定形状を
 * アプリ全体で M3E に揃える（個別の RoundedCornerShape 指定より優先されるべき既定値）。
 */
internal val ExpressiveShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp)
)

/**
 * v2.3.3: アニメーション前の（遷移先の）[ColorScheme]。
 *
 * カード配色は最終出力色を [rememberAnimatedCardSurfaceColors] で補間するため、
 * その入力にはフレームごとに動くアニメーション後の配色ではなく、こちらの
 * 遷移先の配色を使う（入力と出力の両方を動かすと二重に遅れてしまう）。
 */
internal val LocalTargetColorScheme = compositionLocalOf<ColorScheme?> { null }

/**
 * アプリ全体のテーマ。
 *
 * v1.8.0: Material You の色を**再生中のアルバムジャケットから**作れるようにした。
 *  - [materialYouSource] が [MaterialYouSource.ALBUM_ART] で、ジャケットが有彩色なら
 *    [AlbumArtColorScheme] でその色からダーク配色を作る。
 *  - ジャケットが無い・白黒・読み込み前は、システムのダイナミックカラー（壁紙）へ戻る
 *    （[AlbumArtColorScheme.from] が null を返す）。
 *  - [materialYouSource] が [MaterialYouSource.WALLPAPER] なら従来どおり壁紙ベース。
 *  - v2.5.29: [materialYouSource] の既定を [MaterialYouSource.ALBUM_ART]（ジャケット色ベース）に変更した。
 *  - v2.5.4: 配色の背景色からダーク／ライトを判定し、ステータスバー・ナビゲーションバーの
 *    アイコン明暗（[SystemBarAppearance]）を描画中のテーマと同期する。
 *
 * 曲が変わって配色が変わるときは、ジャケット由来で変わる色をすべて
 * [animateColorAsState] でつないで、ひとつながりに滑らかに切り替わるようにしている
 * （v2.3.2: 依頼「カードとかの色、曲が変わると色も変わるけどその変わりが急すぎるから
 * アニメーションで滑らかに色変化するようにして」。対象の色を主要色だけから
 * `onSurface`・`onSecondaryContainer`・`tertiaryContainer` など全配色へ広げ、
 * 時間も 520ms → [dynamicColorFadeSpec]（ベース600ms × 0.75倍速＝800ms、
 * FastOutSlowInEasing）に伸ばした。初回表示は現在色から始まるのでフラッシュしない）。
 */
@Composable
fun ChargeClockTheme(
    useMaterialYou: Boolean,
    /** v1.8.0: Material You の色を壁紙から作るか、ジャケットから作るか（v2.5.29 からの既定はジャケット色）。 */
    materialYouSource: MaterialYouSource = MaterialYouSource.ALBUM_ART,
    /** v1.8.0: 再生中のアルバムジャケット（ジャケット色ベースのときに使う）。 */
    albumArt: Bitmap? = null,
    /** v2.3.3: 曲切替直後でジャケット画像だけがまだ届かず、再取得待ちのあいだ true。 */
    albumArtPending: Boolean = false,
    /** v2.5.8: 再生中か（曲切替の一瞬の false でも直前のジャケットの色を保つために使う）。 */
    albumArtActive: Boolean = true,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current

    // v2.3.3: ジャケットだけが遅れて届く曲切替の一瞬の null で、配色が壁紙の色へ
    //   動き出さないよう、取得待ちのあいだは直前のジャケットを色の計算に使う。
    val colorAlbumArt = rememberColorSourceAlbumArt(albumArt, albumArtPending, albumArtActive)

    // ジャケット色ベースの配色。ジャケットが変わったときだけ作り直す。
    val jacketScheme = remember(materialYouSource, colorAlbumArt) {
        if (materialYouSource == MaterialYouSource.ALBUM_ART) {
            AlbumArtColorScheme.from(AlbumArtPalette.tintOf(colorAlbumArt))
        } else {
            null
        }
    }

    val baseScheme = when {
        !useMaterialYou -> FallbackDarkColors
        // ジャケットが有彩色のときだけジャケット色ベース（無ければ壁紙へフォールバック）
        jacketScheme != null -> jacketScheme
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> dynamicDarkColorScheme(context).copy(
            background = Color.Black,
            surface = Color.Black
        )
        else -> FallbackDarkColors
    }

    val scheme = rememberAnimatedColorScheme(baseScheme)

    // v2.5.4: ステータスバー・ナビゲーションバーの時計・電池・アイコンを、いま描いている配色の
    //   明暗へ同期する（ダークなら白アイコン、ライトなら黒アイコン）。端末のライト／ダーク設定に
    //   関係なく、実際に描画している配色（baseScheme.background）から判定する。
    val darkTheme = SystemBarAppearance.isDarkBackground(baseScheme.background.toArgb())
    val view = LocalView.current
    SideEffect { SystemBarAppearance.applyToView(view, darkTheme) }

    // Material 3 1.5.0: Expressive テーマ。スイッチ・スライダー・ダイアログなどの
    // 既定の動きが MotionScheme.expressive() のバネ的なモーションになる。
    // アプリ全体の動きは slowerMotion() で速度0.75倍（所要時間4/3倍）に調整している。
    CompositionLocalProvider(LocalTargetColorScheme provides baseScheme) {
        MaterialExpressiveTheme(
            colorScheme = scheme,
            motionScheme = MotionScheme.expressive().slowerMotion(),
            shapes = ExpressiveShapes,
            content = content
        )
    }
}

/**
 * 配色の切り替えをなめらかにする（v2.3.2）。
 *
 * ジャケットの色から作る配色（[AlbumArtColorScheme]）は、主色・コンテナ色だけでなく
 * 文字色（`onSurface` / `onBackground`）・面の色（`surfaceContainer*`）・線（`outline`）まで
 * 色相が変わる。画面で使うものを漏らすと、その部分だけがパッと切り替わってしまうため、
 * ジャケット由来で変わりうる色をひととおりアニメーションさせる。
 * 黒のままの背景・`scrim` と、ジャケットで変わらない `error` 系はそのまま使う。
 * 初回の [animateColorAsState] は現在の [target] の色から始まるので、表示直後に
 * 色が流れ込むようなフラッシュは起きない。
 */
@Composable
private fun rememberAnimatedColorScheme(target: ColorScheme): ColorScheme {
    val spec = dynamicColorFadeSpec()
    val primary by animateColorAsState(target.primary, spec, label = "themePrimary")
    val onPrimary by animateColorAsState(target.onPrimary, spec, label = "themeOnPrimary")
    val primaryContainer by animateColorAsState(
        target.primaryContainer, spec, label = "themePrimaryContainer"
    )
    val onPrimaryContainer by animateColorAsState(
        target.onPrimaryContainer, spec, label = "themeOnPrimaryContainer"
    )
    val inversePrimary by animateColorAsState(
        target.inversePrimary, spec, label = "themeInversePrimary"
    )
    val secondary by animateColorAsState(target.secondary, spec, label = "themeSecondary")
    val onSecondary by animateColorAsState(target.onSecondary, spec, label = "themeOnSecondary")
    val secondaryContainer by animateColorAsState(
        target.secondaryContainer, spec, label = "themeSecondaryContainer"
    )
    val onSecondaryContainer by animateColorAsState(
        target.onSecondaryContainer, spec, label = "themeOnSecondaryContainer"
    )
    val tertiary by animateColorAsState(target.tertiary, spec, label = "themeTertiary")
    val onTertiary by animateColorAsState(target.onTertiary, spec, label = "themeOnTertiary")
    val tertiaryContainer by animateColorAsState(
        target.tertiaryContainer, spec, label = "themeTertiaryContainer"
    )
    val onTertiaryContainer by animateColorAsState(
        target.onTertiaryContainer, spec, label = "themeOnTertiaryContainer"
    )
    val onBackground by animateColorAsState(
        target.onBackground, spec, label = "themeOnBackground"
    )
    val onSurface by animateColorAsState(target.onSurface, spec, label = "themeOnSurface")
    val surfaceVariant by animateColorAsState(
        target.surfaceVariant, spec, label = "themeSurfaceVariant"
    )
    val onSurfaceVariant by animateColorAsState(
        target.onSurfaceVariant, spec, label = "themeOnSurfaceVariant"
    )
    val inverseSurface by animateColorAsState(
        target.inverseSurface, spec, label = "themeInverseSurface"
    )
    val inverseOnSurface by animateColorAsState(
        target.inverseOnSurface, spec, label = "themeInverseOnSurface"
    )
    val outline by animateColorAsState(target.outline, spec, label = "themeOutline")
    val outlineVariant by animateColorAsState(
        target.outlineVariant, spec, label = "themeOutlineVariant"
    )
    val surfaceBright by animateColorAsState(
        target.surfaceBright, spec, label = "themeSurfaceBright"
    )
    val surfaceDim by animateColorAsState(
        target.surfaceDim, spec, label = "themeSurfaceDim"
    )
    val surfaceContainerLowest by animateColorAsState(
        target.surfaceContainerLowest, spec, label = "themeSurfaceContainerLowest"
    )
    val surfaceContainerLow by animateColorAsState(
        target.surfaceContainerLow, spec, label = "themeSurfaceContainerLow"
    )
    val surfaceContainer by animateColorAsState(
        target.surfaceContainer, spec, label = "themeSurfaceContainer"
    )
    val surfaceContainerHigh by animateColorAsState(
        target.surfaceContainerHigh, spec, label = "themeSurfaceContainerHigh"
    )
    val surfaceContainerHighest by animateColorAsState(
        target.surfaceContainerHighest, spec, label = "themeSurfaceContainerHighest"
    )
    return target.copy(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        inversePrimary = inversePrimary,
        secondary = secondary,
        onSecondary = onSecondary,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        tertiary = tertiary,
        onTertiary = onTertiary,
        tertiaryContainer = tertiaryContainer,
        onTertiaryContainer = onTertiaryContainer,
        onBackground = onBackground,
        onSurface = onSurface,
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = onSurfaceVariant,
        surfaceTint = primary,
        inverseSurface = inverseSurface,
        inverseOnSurface = inverseOnSurface,
        outline = outline,
        outlineVariant = outlineVariant,
        surfaceBright = surfaceBright,
        surfaceDim = surfaceDim,
        surfaceContainerLowest = surfaceContainerLowest,
        surfaceContainerLow = surfaceContainerLow,
        surfaceContainer = surfaceContainer,
        surfaceContainerHigh = surfaceContainerHigh,
        surfaceContainerHighest = surfaceContainerHighest
    )
}
