package com.umeonigiri.chargescreensaver.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import kotlin.math.min

/**
 * 音楽プレーヤーモードの M3E（Material 3 Expressive）の色と形（v1.7.2）。
 *
 * 依頼：「デザインを M3E に刷新して。背景の薄いジャケット色はそのままでいい。
 * 設定画面と統一感を出して」。
 *
 * 背景（ジャケットの2色を黒に溶かしたアンビエントグラデーション）は v1.7.0 のまま残し、
 * その上に載るボタン・ピル・カード・シークバーだけを M3E のトーンに揃える。
 * 色は [ColorScheme] を土台にして、**ジャケットの主色を少し混ぜる**ことで、
 * 黒一色のアプリでも画面ごとにジャケットに寄ったトーンになる。
 *
 * Android の型を持たない計算（[mix] / 角丸 / 波の振幅）は、そのままユニットテストできる。
 */
internal object PlayerM3 {

    /** サーフェスに混ぜるジャケット色の強さ。強くしすぎると色物のアプリに見えるので控えめ。 */
    const val SURFACE_TINT = 0.42f

    /** アクセント（2色目）を混ぜる強さ。選択中のピルなど、少しだけ強く出す。 */
    const val ACCENT_TINT = 0.58f

    /** [from] から [to] へ [amount]（0..1）だけ混ぜた色。不透明度も混ぜる。 */
    fun mix(from: Color, to: Color, amount: Float): Color {
        val t = if (amount.isFinite()) amount.coerceIn(0f, 1f) else 0f
        return Color(
            red = from.red + (to.red - from.red) * t,
            green = from.green + (to.green - from.green) * t,
            blue = from.blue + (to.blue - from.blue) * t,
            alpha = from.alpha + (to.alpha - from.alpha) * t
        )
    }

    /**
     * トーナルサーフェス（白にジャケット色を混ぜた面）を [alpha] で置く。
     * 背景のグラデーションが透けるよう、面は半透明のまま使う。
     */
    fun tonal(tint: Color, alpha: Float, strength: Float = SURFACE_TINT): Color =
        mix(Color.White, tint, strength).copy(alpha = alpha.coerceIn(0f, 1f))

    /** 夜間減光（[dim]）を掛けた不透明度。 */
    fun alphaOf(base: Float, dim: Float): Float {
        val d = if (dim.isFinite()) dim.coerceIn(0f, 1f) else 1f
        return (base * d).coerceIn(0f, 1f)
    }

    // ---------------------------------------------------------------- 形（M3E）

    /** 再生ボタンの「角丸四角」の角丸（dp）。再生中はこの形。 */
    const val PLAY_CORNER_DP = 22f

    /**
     * 通常画面の小さな再生ボタン（44dp）での角丸（dp・v1.9.8）。
     *
     * プレーヤーの 66dp で 22dp（一辺の 1/3）と同じ比率にそろえ、通常画面でも
     * 再生中だけ角が立つ M3E の形の変化が見えるようにする。
     */
    const val SMALL_PLAY_CORNER_DP = 15f

    /**
     * 再生／一時停止ボタンの角丸（dp）。
     * 再生中は角丸四角（[PLAY_CORNER_DP]）、一時停止中は円（一辺の半分）。
     * 2つの形をバネで行き来させると、M3E の「形が変わる」動きになる。
     */
    fun playCornerDp(
        isPlaying: Boolean,
        sizeDp: Float = PlayerModeStyle.PLAY_BUTTON_DP,
        cornerWhenPlayingDp: Float = PLAY_CORNER_DP
    ): Float {
        val size = if (sizeDp.isFinite() && sizeDp > 0f) sizeDp else PlayerModeStyle.PLAY_BUTTON_DP
        return if (isPlaying) min(cornerWhenPlayingDp, size / 2f) else size / 2f
    }

    /** タブ（ButtonGroup）のチップの角丸（dp）。選択中はピル、非選択は少し角を立てる。 */
    fun tabCornerDp(selected: Boolean, heightDp: Float = PlayerModeStyle.TAB_CHIP_HEIGHT_DP): Float {
        val height = if (heightDp.isFinite() && heightDp > 0f) heightDp else PlayerModeStyle.TAB_CHIP_HEIGHT_DP
        return if (selected) height / 2f else min(14f, height / 2f)
    }

    /** 押したときの縮み（M3E のバウンス）。 */
    const val PRESS_SCALE = 0.9f

    /**
     * 操作バーの丸ボタンを押したときの角丸（dp・v1.7.3）。
     * M3 1.5.0 の `IconButtonDefaults.shapes()` に渡し、押しているあいだだけ
     * 円から角丸四角へ形が変わる（M3E の押下表現）。
     */
    fun iconPressedCornerDp(sizeDp: Float): Float {
        val size = if (sizeDp.isFinite() && sizeDp > 0f) sizeDp else 46f
        return min(16f, size / 2.6f)
    }

    /** 押していないときの倍率。 */
    const val REST_SCALE = 1f

    /** 押下状態から倍率を決める（指を離すと 1.0 へバネで戻る）。 */
    fun pressScale(pressed: Boolean): Float = if (pressed) PRESS_SCALE else REST_SCALE

    // ---------------------------------------------------------------- シークバー

    /** 再生中に波打たせる振幅（1 = 既定）。真空の振幅は 0（真っ直ぐ）。 */
    const val WAVE_AMPLITUDE = 1f

    /**
     * シークバーの波の振幅。**再生中だけ**波打たせ、一時停止中とドラッグ中は真っ直ぐにする
     * （M3E の Expressive な表現。正確な位置を合わせたいときは波を止める）。
     */
    fun seekAmplitude(isPlaying: Boolean, isScrubbing: Boolean): Float =
        if (isPlaying && !isScrubbing) WAVE_AMPLITUDE else 0f

    /** 再生済みのバーの太さ（dp）。M3E の標準より少し太め。 */
    const val SEEK_STROKE_DP = 3.5f

    /** 未再生のトラックの太さ（dp）。 */
    const val SEEK_TRACK_STROKE_DP = 2.5f

    /** シークバーを描く高さ（dp。波の上下ぶんの余裕を含む）。 */
    const val SEEK_HEIGHT_DP = 14f

    // ---------------------------------------------------------------- サーフェス

    const val PANEL_CORNER_DP = 24f
    const val CHIP_CORNER_DP = 16f
}

/**
 * プレーヤーモードで使う色を、テーマの [ColorScheme] とジャケットの2色から組み立てたもの。
 *
 * アプリは AMOLED の黒地なので、面の色は「白にジャケット色を混ぜた半透明」にして
 * 背景のアンビエントグラデーションを透かす。文字はテーマの onSurface 系を土台にする。
 */
internal data class PlayerM3Colors(
    val onSurface: Color,
    val onSurfaceVariant: Color,
    val onSurfaceFaint: Color,
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
    val surfaceContainerLow: Color,
    val surfaceContainer: Color,
    val surfaceContainerHigh: Color,
    val surfaceContainerHighest: Color,
    val outline: Color,
    val outlineVariant: Color,
    /**
     * 通知スロットの上に重ねるシート（歌詞タイミング調整）の地色（v1.7.3）。
     * 下の通知カードが透けないよう、黒地にジャケットの色をごく薄く混ぜた不透明な面。
     */
    val panelOverlay: Color
) {
    companion object {
        /**
         * [colorScheme] を土台に、ジャケットの [tint]（主色）と [accent]（2色目）を混ぜた色。
         * [dim] は夜間減光の明るさ（1 = そのまま）。
         */
        fun of(
            colorScheme: ColorScheme,
            tint: Color,
            accent: Color,
            dim: Float
        ): PlayerM3Colors {
            val d = if (dim.isFinite()) dim.coerceIn(0.3f, 1f) else 1f
            fun alpha(base: Float) = PlayerM3.alphaOf(base, d)
            // 文字はジャケットの色に寄せすぎず、ほぼ白のまま（黒地での読みやすさ優先）。
            val text = PlayerM3.mix(Color.White, tint, 0.12f)
            // v1.7.2: 選択中のピルの文字色は、**実際の地の色**（混ぜた後）の明るさで決める。
            //   （セカンドオピニオンの指摘：混ぜる前の明るさで判定すると、地色と文字色が逆になることがある）
            val container = PlayerM3.mix(colorScheme.primaryContainer, accent, PlayerM3.ACCENT_TINT)
                .copy(alpha = alpha(0.92f))
            val containerIsLight = container.luminanceLike() * container.alpha > 0.5f
            return PlayerM3Colors(
                onSurface = text.copy(alpha = alpha(1f)),
                // v2.3.16: 第2階層の文字と補足の下限をコントラスト基準（CcAlpha）へ揃えた。
                onSurfaceVariant = text.copy(alpha = alpha(CcAlpha.Secondary)),
                onSurfaceFaint = text.copy(alpha = alpha(0.58f)),
                // 再生ボタン＝M3E の primary（白地に黒の記号）
                primary = PlayerM3.mix(colorScheme.primary, tint, 0.10f).copy(alpha = alpha(0.94f)),
                onPrimary = colorScheme.onPrimary.copy(alpha = alpha(1f)),
                // 選択中のピル＝primaryContainer（ジャケットの色を混ぜたトーン）
                primaryContainer = container,
                onPrimaryContainer = if (containerIsLight) {
                    CcColor.OnLightContainer.copy(alpha = alpha(1f))
                } else {
                    colorScheme.onPrimaryContainer.copy(alpha = alpha(1f))
                },
                secondaryContainer = PlayerM3.tonal(accent, alpha(0.30f), PlayerM3.ACCENT_TINT),
                onSecondaryContainer = text.copy(alpha = alpha(0.92f)),
                surfaceContainerLow = PlayerM3.tonal(tint, alpha(0.06f)),
                surfaceContainer = PlayerM3.tonal(tint, alpha(0.10f)),
                surfaceContainerHigh = PlayerM3.tonal(tint, alpha(0.15f)),
                surfaceContainerHighest = PlayerM3.tonal(accent, alpha(0.22f)),
                outline = text.copy(alpha = alpha(0.30f)),
                outlineVariant = text.copy(alpha = alpha(0.16f)),
                panelOverlay = PlayerM3.mix(CcColor.PanelOverlayBase, tint, 0.18f).copy(alpha = alpha(1f))
            )
        }
    }
}

/** 色の明るさの目安（0 = 黒、1 = 白）。文字色を黒にするか白にするかの判断に使う。 */
internal fun Color.luminanceLike(): Float =
    0.2126f * red + 0.7152f * green + 0.0722f * blue
