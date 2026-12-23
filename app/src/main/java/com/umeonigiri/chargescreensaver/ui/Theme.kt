package com.umeonigiri.chargescreensaver.ui

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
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

/** 曲が変わったときのテーマ色の切り替え時間（0.75倍速のアプリ全体に合わせた控えめな長さ）。 */
private const val THEME_COLOR_FADE_MS = 520

/**
 * アプリ全体のテーマ。
 *
 * v1.8.0: Material You の色を**再生中のアルバムジャケットから**作れるようにした。
 *  - [materialYouSource] が [MaterialYouSource.ALBUM_ART] で、ジャケットが有彩色なら
 *    [AlbumArtColorScheme] でその色からダーク配色を作る。
 *  - ジャケットが無い・白黒・読み込み前は、システムのダイナミックカラー（壁紙）へ戻る
 *    （[AlbumArtColorScheme.from] が null を返す）。
 *  - [materialYouSource] が [MaterialYouSource.WALLPAPER] なら従来どおり壁紙ベース。
 *
 * 曲が変わって配色が変わるときは、主要な色を [animateColorAsState] でつないで
 * ふわっと切り替わるようにしている（ジャケットが変わった瞬間に画面がパッと
 * 別の色にならない）。
 */
@Composable
fun ChargeClockTheme(
    useMaterialYou: Boolean,
    /** v1.8.0: Material You の色を壁紙から作るか、ジャケットから作るか。 */
    materialYouSource: MaterialYouSource = MaterialYouSource.WALLPAPER,
    /** v1.8.0: 再生中のアルバムジャケット（ジャケット色ベースのときに使う）。 */
    albumArt: Bitmap? = null,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current

    // ジャケット色ベースの配色。ジャケットが変わったときだけ作り直す。
    val jacketScheme = remember(materialYouSource, albumArt) {
        if (materialYouSource == MaterialYouSource.ALBUM_ART) {
            AlbumArtColorScheme.from(AlbumArtPalette.tintOf(albumArt))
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

    // Material 3 1.5.0: Expressive テーマ。スイッチ・スライダー・ダイアログなどの
    // 既定の動きが MotionScheme.expressive() のバネ的なモーションになる。
    // アプリ全体の動きは slowerMotion() で速度0.75倍（所要時間4/3倍）に調整している。
    MaterialExpressiveTheme(
        colorScheme = scheme,
        motionScheme = MotionScheme.expressive().slowerMotion(),
        shapes = ExpressiveShapes,
        content = content
    )
}

/**
 * 配色の切り替えをなめらかにする。画面でよく見える色だけをアニメーションさせ、
 * 残り（背景の黒など）はそのまま使う。
 */
@Composable
private fun rememberAnimatedColorScheme(target: ColorScheme): ColorScheme {
    val spec = tween<Color>(durationMillis = THEME_COLOR_FADE_MS)
    val primary by animateColorAsState(target.primary, spec, label = "themePrimary")
    val onPrimary by animateColorAsState(target.onPrimary, spec, label = "themeOnPrimary")
    val primaryContainer by animateColorAsState(
        target.primaryContainer, spec, label = "themePrimaryContainer"
    )
    val onPrimaryContainer by animateColorAsState(
        target.onPrimaryContainer, spec, label = "themeOnPrimaryContainer"
    )
    val secondary by animateColorAsState(target.secondary, spec, label = "themeSecondary")
    val secondaryContainer by animateColorAsState(
        target.secondaryContainer, spec, label = "themeSecondaryContainer"
    )
    val tertiary by animateColorAsState(target.tertiary, spec, label = "themeTertiary")
    val onSurfaceVariant by animateColorAsState(
        target.onSurfaceVariant, spec, label = "themeOnSurfaceVariant"
    )
    val surfaceContainer by animateColorAsState(
        target.surfaceContainer, spec, label = "themeSurfaceContainer"
    )
    val surfaceContainerHigh by animateColorAsState(
        target.surfaceContainerHigh, spec, label = "themeSurfaceContainerHigh"
    )
    val outlineVariant by animateColorAsState(
        target.outlineVariant, spec, label = "themeOutlineVariant"
    )
    return target.copy(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = secondary,
        secondaryContainer = secondaryContainer,
        tertiary = tertiary,
        onSurfaceVariant = onSurfaceVariant,
        surfaceContainer = surfaceContainer,
        surfaceContainerHigh = surfaceContainerHigh,
        outlineVariant = outlineVariant
    )
}
