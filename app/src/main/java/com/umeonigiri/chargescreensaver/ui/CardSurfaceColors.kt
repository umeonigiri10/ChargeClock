package com.umeonigiri.chargescreensaver.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.umeonigiri.chargescreensaver.data.AppSettings
import com.umeonigiri.chargescreensaver.data.BackgroundColorRules
import com.umeonigiri.chargescreensaver.data.CardBackgroundMode
import com.umeonigiri.chargescreensaver.data.CardSchemeSnapshot

/**
 * v2.1.8: スクリーンセーバー画面のカード配色（背景色の設定を反映した結果）。
 *
 * カード類（統合・分割充電カード、ニュースカード、ニューステロップ、通知カード、ステータスピル）に
 * 渡す背景色と文字色を 1 か所にまとめたもの。
 *
 * - 背景色の設定が「標準（黒）」のときは、これまでの各画面の計算結果を [legacy] でそのまま入れるので、
 *   既存レイアウトの見た目は一切変わらない。
 * - 「色を指定」等で背景が明るくなったときは [isLight] が true になり、文字色・アクセント・バッジ・
 *   バー下地を暗い色へ切り替えて、明るい背景でも読めるようにする。
 */
internal data class CardSurfaceColors(
    /** 通常カード（ニュース・テロップ・通知）の背景。 */
    val container: Color,
    /** 統合充電カード・分割充電カードの背景。 */
    val chargingContainer: Color,
    /** 充電状態のステータスピルの背景。 */
    val pillContainer: Color,
    /** ニュースサムネイル読み込み中のプレースホルダー。 */
    val placeholder: Color,
    /** カード上のメイン文字色。 */
    val title: Color,
    /** カード上の補助文字色。 */
    val secondary: Color,
    /** カード上のアクセント（バー・アイコンなど）。 */
    val accent: Color,
    /** カード上の仕切り線・控えめな線。 */
    val subtle: Color,
    /** カード上のバーの下地。 */
    val barTrack: Color,
    /** 通知カードのアプリ名バッジの背景。 */
    val badge: Color,
    /** 通知カードのアプリ名バッジの文字色。 */
    val onBadge: Color,
    /** カードの実際の見た目が明るいか（コントラスト配慮中か）。 */
    val isLight: Boolean,
    /** 画面全体の背景色。 */
    val screenBackground: Color
) {
    companion object {
        /** 背景色の設定を使わない（従来の引数だけで描く）ときの値。テストや互換用。 */
        fun legacy(
            container: Color,
            chargingContainer: Color,
            pillContainer: Color,
            placeholder: Color,
            title: Color,
            secondary: Color,
            accent: Color,
            subtle: Color,
            barTrack: Color,
            badge: Color,
            onBadge: Color,
            screenBackground: Color = Color.Black
        ): CardSurfaceColors = CardSurfaceColors(
            container = container,
            chargingContainer = chargingContainer,
            pillContainer = pillContainer,
            placeholder = placeholder,
            title = title,
            secondary = secondary,
            accent = accent,
            subtle = subtle,
            barTrack = barTrack,
            badge = badge,
            onBadge = onBadge,
            isLight = false,
            screenBackground = screenBackground
        )
    }
}

/**
 * v2.3.3: カード配色 [target] の**最終出力色**をそのままなめらかに補間する。
 *
 * v2.3.2 ではジャケット抽出色（[AlbumArtPalette.Tint]）の段階で補間してから
 * [resolveCardSurfaceColors] を通していたため、次の切り替わりで最終色が飛んでいた。
 *  - 白黒・ジャケット無し ⇄ 有彩: `albumTintNeutral` によって標準カードへ丸ごと分岐が
 *    切り替わり、遷移の始点・終点で色が瞬時にジャンプする
 *  - 背景の明暗がしきい値をまたぐ瞬間: `isLight` によって文字・アクセント・バッジが
 *    一括で明↔暗へ反転する
 *  - カード背景モードごとのフォールバックの切り替わり
 *  - 曲切替時にジャケットが一瞬 null になるケース
 * どの判断が切り替わっても必ず滑らかになるよう、判断を済ませた**最終的な色**を
 * [dynamicColorFadeSpec]（ベース600ms × 0.75倍速＝800ms・FastOutSlowInEasing）で
 * 補間する。初回の [animateColorAsState] は現在の [target] から始まるので、
 * 表示直後に色が流れ込むフラッシュは起きない。
 */
@Composable
internal fun rememberAnimatedCardSurfaceColors(target: CardSurfaceColors): CardSurfaceColors {
    val spec = dynamicColorFadeSpec()
    val container by animateColorAsState(target.container, spec, label = "cardContainer")
    val chargingContainer by animateColorAsState(
        target.chargingContainer, spec, label = "cardChargingContainer"
    )
    val pillContainer by animateColorAsState(
        target.pillContainer, spec, label = "cardPillContainer"
    )
    val placeholder by animateColorAsState(target.placeholder, spec, label = "cardPlaceholder")
    val title by animateColorAsState(target.title, spec, label = "cardTitle")
    val secondary by animateColorAsState(target.secondary, spec, label = "cardSecondary")
    val accent by animateColorAsState(target.accent, spec, label = "cardAccent")
    val subtle by animateColorAsState(target.subtle, spec, label = "cardSubtle")
    val barTrack by animateColorAsState(target.barTrack, spec, label = "cardBarTrack")
    val badge by animateColorAsState(target.badge, spec, label = "cardBadge")
    val onBadge by animateColorAsState(target.onBadge, spec, label = "cardOnBadge")
    val screenBackground by animateColorAsState(
        target.screenBackground, spec, label = "cardScreenBackground"
    )
    return CardSurfaceColors(
        container = container,
        chargingContainer = chargingContainer,
        pillContainer = pillContainer,
        placeholder = placeholder,
        title = title,
        secondary = secondary,
        accent = accent,
        subtle = subtle,
        barTrack = barTrack,
        badge = badge,
        onBadge = onBadge,
        isLight = target.isLight,
        screenBackground = screenBackground
    )
}

/** v2.1.8: 画面全体の背景色（設定から解決）。 */
internal fun screenBackgroundColorOf(settings: AppSettings): Color =
    Color(
        BackgroundColorRules.screenBackgroundArgb(
            settings.screenBackgroundMode,
            settings.screenBackgroundColorHex
        )
    )

/**
 * v2.1.8: カード背景の設定（[AppSettings.cardBackgroundMode] など）と、これまでの標準の色
 * （[legacyCardColor] 等）から、実際に描くカード配色を解決する。
 *
 * 標準（黒）のときは渡された [legacyCardColor] 等をそのまま返すため、見た目は変わらない。
 */
internal fun resolveCardSurfaceColors(
    settings: AppSettings,
    colorScheme: ColorScheme,
    albumTint: AlbumArtPalette.Tint?,
    baseAlpha: Float,
    legacyCardColor: Color,
    legacyChargingColor: Color,
    legacyPillColor: Color,
    legacyPlaceholderColor: Color,
    baseTitle: Color,
    baseSecondary: Color,
    baseAccent: Color,
    baseSubtle: Color,
    baseBarTrack: Color,
    baseBadge: Color,
    baseOnBadge: Color
): CardSurfaceColors {
    val screenBgArgb = BackgroundColorRules.screenBackgroundArgb(
        settings.screenBackgroundMode,
        settings.screenBackgroundColorHex
    )
    val tint = albumTint ?: AlbumArtPalette.Tint(
        primaryArgb = 0xFF000000.toInt(),
        accentArgb = 0xFF000000.toInt(),
        isNeutral = true
    )
    val scheme = CardSchemeSnapshot(
        primaryArgb = colorScheme.primary.toArgb(),
        primaryContainerArgb = colorScheme.primaryContainer.toArgb(),
        surfaceContainerArgb = colorScheme.surfaceContainer.toArgb(),
        surfaceContainerHighArgb = colorScheme.surfaceContainerHigh.toArgb()
    )
    val result = BackgroundColorRules.cardBackground(
        mode = settings.cardBackgroundMode,
        customHex = settings.cardBackgroundColorHex,
        alphaPercent = settings.cardBackgroundAlphaPercent,
        scheme = scheme,
        albumPrimaryArgb = if (tint.isNeutral) null else tint.primaryArgb,
        albumAccentArgb = if (tint.isNeutral) null else tint.accentArgb,
        albumTintNeutral = tint.isNeutral,
        legacyCardArgb = legacyCardColor.toArgb(),
        legacyChargingArgb = legacyChargingColor.toArgb(),
        legacyPlaceholderArgb = legacyPlaceholderColor.toArgb(),
        screenBackgroundArgb = screenBgArgb
    )
    val container = Color(result.cardArgb)
    val charging = Color(result.chargingArgb)
    // v2.4.3: 標準（黒）以外のピルはカード面の色相をそのまま 85% の不透明度で使う。
    // ジャケット連動の曲情報なしフォールバックも不透明RGBのテーマ面（surfaceContainerHigh 系）
    // になったので、ここで translucent な白（従来の White α0.10）から α0.85 の白ピルが
    // できてしまうことはなくなった。
    val pill = if (settings.cardBackgroundMode == CardBackgroundMode.STANDARD) {
        legacyPillColor
    } else {
        Color(BackgroundColorRules.withAlpha(result.cardArgb, 0.85f))
    }
    if (!result.isLight) {
        return CardSurfaceColors.legacy(
            container = container,
            chargingContainer = charging,
            pillContainer = pill,
            placeholder = Color(result.placeholderArgb),
            title = baseTitle,
            secondary = baseSecondary,
            accent = baseAccent,
            subtle = baseSubtle,
            barTrack = baseBarTrack,
            badge = baseBadge,
            onBadge = baseOnBadge,
            screenBackground = Color(screenBgArgb)
        )
    }
    // 明るい背景: 白文字では読めなくなるため、暗い文字と暗めのアクセントへ切り替える。
    val alpha = baseAlpha.coerceIn(0f, 1f)
    val accentBase = if (settings.useMaterialYou) colorScheme.primary.toArgb() else BackgroundColorRules.WHITE
    return CardSurfaceColors(
        container = container,
        chargingContainer = charging,
        pillContainer = pill,
        placeholder = Color(result.placeholderArgb),
        title = Color(BackgroundColorRules.withAlpha(BackgroundColorRules.LIGHT_CARD_TEXT_ARGB, alpha)),
        secondary = Color(BackgroundColorRules.withAlpha(BackgroundColorRules.LIGHT_CARD_SUBTEXT_ARGB, alpha * 0.9f)),
        accent = Color(BackgroundColorRules.withAlpha(BackgroundColorRules.darkenArgb(accentBase, 0.58f), alpha)),
        subtle = Color(BackgroundColorRules.withAlpha(BackgroundColorRules.LIGHT_CARD_TEXT_ARGB, alpha * 0.22f)),
        barTrack = Color(BackgroundColorRules.withAlpha(BackgroundColorRules.BLACK, 0.14f)),
        badge = Color(BackgroundColorRules.withAlpha(BackgroundColorRules.BLACK, 0.10f)),
        onBadge = Color(BackgroundColorRules.withAlpha(BackgroundColorRules.LIGHT_CARD_TEXT_ARGB, alpha)),
        isLight = true,
        screenBackground = Color(screenBgArgb)
    )
}
