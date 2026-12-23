package com.umeonigiri.chargescreensaver.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * アルバムジャケットの色から、AMOLED の黒地に映える Material 3 のダーク配色を作る（v1.8.0）。
 *
 * 依頼：「MaterialYouの色をアルバムのジャケット色ベースにできる設定を追加して」。
 *
 * [AlbumArtPalette] が取り出した2色（主色・アクセント色）の**色相だけ**を借りて、
 * 暗い画面で読みやすい明度・彩度に組み直す。ジャケットの色をそのまま使うと
 * 暗すぎて文字やシークバーが見えなくなるため、
 *
 *  - `primary` は黒地で十分に見える明るいアクセント（明度 0.80 前後）
 *  - `onPrimary` は黒（primary が明るいので、その上に載る記号・文字は黒）
 *  - `primaryContainer` は少し沈んだ同系色、`onPrimaryContainer` はほぼ白
 *  - 背景・サーフェスは AMOLED の黒のまま（従来の画面の暗さを保つ）
 *
 * のように役割ごとに作り直す。白黒のジャケット・ジャケット無し（[AlbumArtPalette.Tint.isNeutral]）
 * のときは null を返し、呼び出し側がシステムのダイナミックカラー（壁紙）へ戻せるようにする。
 *
 * Android の型（Bitmap など）を持たない純粋な計算なので、ユニットテストできる。
 */
internal object AlbumArtColorScheme {

    /** 文字と地の明暗差の目安（WCAG の通常文字と同じ 4.5:1）。 */
    const val MIN_TEXT_CONTRAST = 4.5f

    /** primary（アクセント）の明度。黒地でもシークバー・ボタン・文字として見える明るさ。 */
    const val PRIMARY_LIGHTNESS = 0.80f

    /** primaryContainer の明度。押されたピル・カードの地。 */
    const val CONTAINER_LIGHTNESS = 0.34f

    /** primary の上に載る文字・記号の色（ほぼ黒）。 */
    private const val ON_ACCENT_ARGB = 0xFF101012.toInt()

    /**
     * ジャケットの2色からダーク配色を作る。
     * 白黒・無彩色のジャケット（[AlbumArtPalette.Tint.isNeutral]）なら null。
     */
    fun from(tint: AlbumArtPalette.Tint): ColorScheme? {
        if (tint.isNeutral) return null
        val (primaryHue, primarySaturation, _) = hslOf(tint.primaryArgb)
        if (primarySaturation < 0.08f) return null
        val (accentHue, accentSaturation, _) = hslOf(tint.accentArgb)
        val accentSat = if (accentSaturation >= 0.08f) accentSaturation else primarySaturation
        val accentHue2 = if (accentSaturation >= 0.08f && hueDistance(primaryHue, accentHue) >= 20f) {
            accentHue
        } else {
            primaryHue + 48f
        }

        // 主色系の彩度。ジャケットの彩度をそのまま使うとドギツいので、ほどほどに抑える。
        val sat = primarySaturation.coerceIn(0.30f, 0.70f)
        val accent = accentSat.coerceIn(0.25f, 0.60f)

        val primary = hsl(primaryHue, sat * 0.95f, PRIMARY_LIGHTNESS)
        val onPrimary = Color(ON_ACCENT_ARGB)
        val primaryContainer = hsl(primaryHue, sat * 0.80f, CONTAINER_LIGHTNESS)
        val onPrimaryContainer = hsl(primaryHue, sat * 0.35f, 0.95f)

        val secondary = hsl(accentHue2, accent * 0.65f, 0.76f)
        val secondaryContainer = hsl(accentHue2, accent * 0.60f, 0.30f)
        val onSecondaryContainer = hsl(accentHue2, accent * 0.30f, 0.94f)

        val tertiaryHue = primaryHue + 120f
        val tertiary = hsl(tertiaryHue, sat * 0.55f, 0.78f)
        val tertiaryContainer = hsl(tertiaryHue, sat * 0.50f, 0.32f)
        val onTertiaryContainer = hsl(tertiaryHue, sat * 0.30f, 0.94f)

        // 背景・面は黒のまま。面だけ色相をごく薄く混ぜて、画面全体がジャケットに寄る。
        val onSurface = hsl(primaryHue, 0.06f, 0.96f)
        val onSurfaceVariant = hsl(primaryHue, sat * 0.22f, 0.82f)
        val outline = hsl(primaryHue, sat * 0.25f, 0.45f)
        val outlineVariant = hsl(primaryHue, sat * 0.20f, 0.26f)

        return darkColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
            inversePrimary = hsl(primaryHue, sat * 0.85f, 0.40f),
            secondary = secondary,
            onSecondary = Color(ON_ACCENT_ARGB),
            secondaryContainer = secondaryContainer,
            onSecondaryContainer = onSecondaryContainer,
            tertiary = tertiary,
            onTertiary = Color(ON_ACCENT_ARGB),
            tertiaryContainer = tertiaryContainer,
            onTertiaryContainer = onTertiaryContainer,
            background = Color.Black,
            onBackground = onSurface,
            surface = Color.Black,
            onSurface = onSurface,
            surfaceVariant = hsl(primaryHue, sat * 0.25f, 0.16f),
            onSurfaceVariant = onSurfaceVariant,
            surfaceTint = primary,
            inverseSurface = hsl(primaryHue, sat * 0.10f, 0.92f),
            inverseOnSurface = hsl(primaryHue, sat * 0.20f, 0.16f),
            outline = outline,
            outlineVariant = outlineVariant,
            scrim = Color.Black,
            surfaceBright = hsl(primaryHue, sat * 0.30f, 0.24f),
            surfaceDim = Color.Black,
            surfaceContainerLowest = Color.Black,
            surfaceContainerLow = hsl(primaryHue, sat * 0.30f, 0.06f),
            surfaceContainer = hsl(primaryHue, sat * 0.30f, 0.09f),
            surfaceContainerHigh = hsl(primaryHue, sat * 0.30f, 0.13f),
            surfaceContainerHighest = hsl(primaryHue, sat * 0.30f, 0.17f)
        )
    }

    /** 2つの色の明暗差（WCAG のコントラスト比。1:1〜21:1）。 */
    fun contrastRatio(a: Color, b: Color): Float {
        val la = relativeLuminance(a)
        val lb = relativeLuminance(b)
        val lighter = max(la, lb)
        val darker = min(la, lb)
        return (lighter + 0.05f) / (darker + 0.05f)
    }

    /** 色の相対輝度（WCAG 2.x）。 */
    fun relativeLuminance(color: Color): Float {
        fun channel(value: Float): Float {
            val c = value.coerceIn(0f, 1f)
            return if (c <= 0.03928f) c / 12.92f else ((c + 0.055f) / 1.055f).pow(2.4f)
        }
        return 0.2126f * channel(color.red) +
            0.7152f * channel(color.green) +
            0.0722f * channel(color.blue)
    }

    /** パックした ARGB から色相・彩度・明度（0..1）を取り出す。 */
    private fun hslOf(argb: Int): Triple<Float, Float, Float> = AlbumArtPalette.rgbToHsl(
        ((argb shr 16) and 0xFF) / 255f,
        ((argb shr 8) and 0xFF) / 255f,
        (argb and 0xFF) / 255f
    )

    /** 色相・彩度・明度から [Color] を作る。 */
    private fun hsl(hue: Float, saturation: Float, lightness: Float): Color =
        Color(AlbumArtPalette.hslToArgb(hue, saturation, lightness))

    /** 色相の差（0..180度）。 */
    private fun hueDistance(a: Float, b: Float): Float {
        val diff = abs(((a % 360f) + 360f) % 360f - ((b % 360f) + 360f) % 360f)
        return min(diff, 360f - diff)
    }
}
