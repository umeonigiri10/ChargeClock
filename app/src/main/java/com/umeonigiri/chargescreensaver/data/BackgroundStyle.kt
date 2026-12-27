package com.umeonigiri.chargescreensaver.data

import java.util.Locale
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * ChargeClock v2.1.8: 画面全体の背景色と、充電カード・ニュースカード・テロップ・通知カードなどの
 * カード背景色（スタイル・色・透明度）の設定。
 *
 * 依頼（#65337 / #65343）:
 *  - 「今は黒になってる背景も設定で色変更できたらいいね」（充電カード・ニュースカード・テロップ等の黒い背景）
 *  - 「画面全体の背景も色指定で変更できるようにしたい」
 *
 * 既定は「純黒の画面背景」＋「標準（黒）のカード背景」で、これまで（v2.1.7 まで）と
 * まったく同じ見た目になる（旧 JSON を読み込んでも既定値で補完され、見た目は変わらない）。
 *
 * 色の計算は Android に依存しない純粋な ARGB 計算にして、ここでまとめて扱う。
 * 描画側（Compose）は [cardBackground] の結果をそのまま Color に変換して使う。
 */

/** 画面全体の背景色の指定方法（v2.1.8）。 */
enum class ScreenBackgroundMode(val label: String, val description: String) {
    /** 従来どおりの純黒（#000000）。 */
    PURE_BLACK("純黒", "これまでどおりの純黒（#000000）です"),

    /** カラー指定（プリセットまたは自由な色）。 */
    CUSTOM("カラー指定", "定番色または自由な色（HEX・カラーピッカー）で画面全体の背景を塗ります");

    companion object {
        fun fromName(name: String?): ScreenBackgroundMode? {
            if (name.isNullOrBlank()) return null
            return entries.firstOrNull { it.name == name }
        }
    }
}

/** カード背景のスタイル（v2.1.8）。 */
enum class CardBackgroundMode(val label: String, val description: String) {
    /** 従来どおりの標準（黒）。Material You 設定に応じたこれまでの面の色。 */
    STANDARD("標準（黒）", "これまでどおりの標準のダークカード背景です"),

    /** Material You のテーマ色（壁紙／ジャケット由来）をカードに使う。 */
    MATERIAL_YOU("Material You", "Material You のテーマ色（壁紙・ジャケット由来）をカードに使います"),

    /** 再生中のアルバムジャケットの色をカードに使う（再生中・ジャケットありのとき）。 */
    ALBUM_ART("ジャケット連動", "再生中のアルバムジャケットの色をカードに溶かし込みます（曲情報・ジャケットが無いときはテーマ面）"),

    /** 自由な色を指定（プリセット／カラーピッカー＋透明度）。 */
    CUSTOM("色を指定", "定番色または自由な色と透明度でカードの背景を指定します");

    companion object {
        fun fromName(name: String?): CardBackgroundMode? {
            if (name.isNullOrBlank()) return null
            return entries.firstOrNull { it.name == name }
        }
    }
}

/** 定番色のスウォッチ。 */
data class BackgroundSwatch(val label: String, val hex: String)

/** Material You の面の色（ARGB）を描画側から渡すためのスナップショット。 */
data class CardSchemeSnapshot(
    val primaryArgb: Int,
    val primaryContainerArgb: Int,
    val surfaceContainerArgb: Int,
    val surfaceContainerHighArgb: Int
)

/** カード背景の解決結果（ARGB。アルファ込み）。 */
data class CardBackgroundResult(
    /** 充電カード以外の通常カード（ニュース・テロップ・通知など）の背景。 */
    val cardArgb: Int,
    /** 統合充電カード・分割充電カードの背景。 */
    val chargingArgb: Int,
    /** ニュースカードのサムネイル読み込み中のプレースホルダー。 */
    val placeholderArgb: Int,
    /** カードの上では白文字ではなく暗い文字に切り替えるべき明るさか。 */
    val isLight: Boolean,
    /** 標準（黒）以外が選ばれているか（UI の表示用）。 */
    val isCustomized: Boolean
)

/**
 * 背景色のルール（純粋計算）。
 */
object BackgroundColorRules {

    const val DEFAULT_SCREEN_COLOR_HEX = "#000000"
    const val DEFAULT_CARD_COLOR_HEX = "#1E1E1E"
    const val DEFAULT_CARD_ALPHA_PERCENT = 94
    const val MIN_CARD_ALPHA_PERCENT = 20
    const val MAX_CARD_ALPHA_PERCENT = 100

    const val BLACK = 0xFF000000.toInt()
    const val WHITE = 0xFFFFFFFF.toInt()

    /**
     * v2.4.3: 「テーマ面」（Material You の surfaceContainerHigh / surfaceContainer 系）を
     * カードに重ねるときの不透明度。曲情報がないときのフォールバックと有彩ジャケット時の
     * 下地で同じ値を使い、曲の停止・再開でアルファが飛ばないようにする。
     */
    const val THEME_SURFACE_CARD_ALPHA = 0.94f
    const val THEME_SURFACE_CHARGING_ALPHA = 0.90f
    const val THEME_SURFACE_PLACEHOLDER_ALPHA = 0.90f

    /** 明るいカードの上でのメイン文字色（ほぼ黒）。 */
    const val LIGHT_CARD_TEXT_ARGB = 0xFF111111.toInt()

    /** 明るいカードの上での補助文字色（ダークグレー）。 */
    const val LIGHT_CARD_SUBTEXT_ARGB = 0xFF3C3C43.toInt()

    /**
     * 明るい背景とみなす相対輝度のしきい値。
     * これより明るい色は黒文字のほうが読みやすい（白文字だとコントラストが下がる）。
     */
    const val LIGHT_BACKGROUND_LUMINANCE_THRESHOLD = 0.20f

    /** 画面全体の背景色の定番スウォッチ。 */
    val SCREEN_SWATCHES: List<BackgroundSwatch> = listOf(
        BackgroundSwatch("純黒", "#000000"),
        BackgroundSwatch("チャコール", "#1A1A1E"),
        BackgroundSwatch("ディープネイビー", "#121826"),
        BackgroundSwatch("フォレスト", "#1B261E"),
        BackgroundSwatch("ボルドー", "#2A1418")
    )

    /** カード背景色の定番スウォッチ（自由指定のプリセット）。 */
    val CARD_SWATCHES: List<BackgroundSwatch> = listOf(
        BackgroundSwatch("黒", "#141414"),
        BackgroundSwatch("チャコール", "#2A2A2E"),
        BackgroundSwatch("ネイビー", "#16203A"),
        BackgroundSwatch("フォレスト", "#163024"),
        BackgroundSwatch("プラム", "#2C1B2E"),
        BackgroundSwatch("ワイン", "#3A1A22"),
        BackgroundSwatch("くすみグリーン", "#1F3530"),
        BackgroundSwatch("ダークブラウン", "#2E2118")
    )

    /**
     * HEX 文字列を `#RRGGBB`（大文字）へ正規化する。
     * `#` の有無・3桁の省略形（`#abc`）も受け付ける。壊れていれば null。
     */
    fun normalizeHex(raw: String?): String? {
        if (raw == null) return null
        var s = raw.trim().removePrefix("#").removePrefix("＃").uppercase(Locale.US)
        if (s.length == 3 && s.all { it.isHexDigit() }) {
            s = buildString { s.forEach { append(it); append(it) } }
        }
        if (s.length == 6 && s.all { it.isHexDigit() }) return "#$s"
        return null
    }

    /** `#RRGGBB` を不透明の ARGB へ。壊れていれば null。 */
    fun parseHexColor(hex: String?): Int? {
        val normalized = normalizeHex(hex) ?: return null
        val rgb = normalized.substring(1).toLongOrNull(16) ?: return null
        return (0xFF000000L or rgb).toInt()
    }

    /** 不透明 ARGB を `#RRGGBB` にする（透明度は捨てる）。 */
    fun formatHex(argb: Int): String = String.format(Locale.US, "#%06X", argb and 0xFFFFFF)

    private fun Char.isHexDigit(): Boolean = this in '0'..'9' || this in 'A'..'F'

    /** アルファ（0..1）を掛けた ARGB。 */
    fun withAlpha(colorArgb: Int, alpha: Float): Int {
        val a = (alpha.coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(0, 255)
        return (a shl 24) or (colorArgb and 0xFFFFFF)
    }

    /** アルファ（0..100%）を掛けた ARGB。 */
    fun withAlphaPercent(colorArgb: Int, percent: Int): Int =
        withAlpha(colorArgb, percent.coerceIn(0, 100) / 100f)

    /** 2色を割合 [fraction]（0=from, 1=to）で混ぜる（不透明）。 */
    fun blendArgb(from: Int, to: Int, fraction: Float): Int {
        val f = if (fraction.isFinite()) fraction.coerceIn(0f, 1f) else 0f
        fun channel(shift: Int): Int {
            val a = (from shr shift) and 0xFF
            val b = (to shr shift) and 0xFF
            return (a + (b - a) * f).roundToInt().coerceIn(0, 255)
        }
        return (0xFF shl 24) or (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
    }

    /** 色を暗い方向へ寄せる（[towardBlack] の割合だけ黒へ混ぜる）。 */
    fun darkenArgb(colorArgb: Int, towardBlack: Float): Int = blendArgb(colorArgb, BLACK, towardBlack)

    /** 色の相対輝度（WCAG 2.x、0..1）。 */
    fun relativeLuminance(argb: Int): Float {
        fun channel(c255: Int): Float {
            val c = c255.coerceIn(0, 255) / 255f
            return if (c <= 0.03928f) c / 12.92f else ((c + 0.055f) / 1.055f).pow(2.4f)
        }
        return 0.2126f * channel((argb shr 16) and 0xFF) +
            0.7152f * channel((argb shr 8) and 0xFF) +
            0.0722f * channel(argb and 0xFF)
    }

    /** 半透明の [topArgb] を背面 [bottomArgb] の上に重ねたときに実際に見える色（不透明）。 */
    fun compositeOver(topArgb: Int, bottomArgb: Int): Int {
        val alpha = ((topArgb ushr 24) and 0xFF) / 255f
        fun channel(shift: Int): Int {
            val top = (topArgb shr shift) and 0xFF
            val bottom = (bottomArgb shr shift) and 0xFF
            return (top * alpha + bottom * (1f - alpha)).roundToInt().coerceIn(0, 255)
        }
        return (0xFF shl 24) or (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
    }

    /**
     * [cardArgb] を [screenBackgroundArgb] の上に重ねた実際の見た目が明るいか。
     * 透明度が低くても、下地の画面背景が明るければ明るいカードになる。
     */
    fun isLightCard(cardArgb: Int, screenBackgroundArgb: Int): Boolean =
        relativeLuminance(compositeOver(cardArgb, screenBackgroundArgb)) > LIGHT_BACKGROUND_LUMINANCE_THRESHOLD

    /** 画面全体の背景色（ARGB）。純黒なら #FF000000、カラー指定なら HEX（壊れていれば純黒）。 */
    fun screenBackgroundArgb(mode: ScreenBackgroundMode, hex: String?): Int = when (mode) {
        ScreenBackgroundMode.PURE_BLACK -> BLACK
        ScreenBackgroundMode.CUSTOM -> parseHexColor(hex) ?: BLACK
    }

    /**
     * カード背景を解決する。
     *
     * @param legacyCardArgb 標準（黒）の通常カード背景（これまでの見た目そのまま）
     * @param legacyChargingArgb 標準（黒）の充電カード背景（これまでの見た目そのまま）
     * @param legacyPlaceholderArgb 標準（黒）のニュースサムネのプレースホルダー
     * @param albumPrimaryArgb 再生中のジャケットの主色（無い・白黒なら null）
     * @param albumAccentArgb 再生中のジャケットのアクセント色
     */
    fun cardBackground(
        mode: CardBackgroundMode,
        customHex: String?,
        alphaPercent: Int,
        scheme: CardSchemeSnapshot,
        albumPrimaryArgb: Int?,
        albumAccentArgb: Int?,
        albumTintNeutral: Boolean,
        legacyCardArgb: Int,
        legacyChargingArgb: Int,
        legacyPlaceholderArgb: Int,
        screenBackgroundArgb: Int
    ): CardBackgroundResult {
        fun result(card: Int, charging: Int, placeholder: Int): CardBackgroundResult =
            CardBackgroundResult(
                cardArgb = card,
                chargingArgb = charging,
                placeholderArgb = placeholder,
                isLight = isLightCard(card, screenBackgroundArgb),
                isCustomized = mode != CardBackgroundMode.STANDARD
            )

        return when (mode) {
            CardBackgroundMode.STANDARD -> CardBackgroundResult(
                cardArgb = legacyCardArgb,
                chargingArgb = legacyChargingArgb,
                placeholderArgb = legacyPlaceholderArgb,
                isLight = isLightCard(legacyCardArgb, screenBackgroundArgb),
                isCustomized = false
            )

            CardBackgroundMode.MATERIAL_YOU -> {
                // 標準の面（暗いニュートラル）に Material You のコンテナ色を混ぜて、
                // 壁紙／ジャケットの色味がはっきり分かるカードにする。
                val card = withAlpha(
                    blendArgb(scheme.surfaceContainerHighArgb, scheme.primaryContainerArgb, 0.65f),
                    THEME_SURFACE_CARD_ALPHA
                )
                val charging = withAlpha(
                    blendArgb(scheme.surfaceContainerArgb, scheme.primaryContainerArgb, 0.65f),
                    THEME_SURFACE_CHARGING_ALPHA
                )
                val placeholder = withAlpha(
                    blendArgb(scheme.surfaceContainerArgb, scheme.primaryContainerArgb, 0.45f),
                    THEME_SURFACE_PLACEHOLDER_ALPHA
                )
                result(card, charging, placeholder)
            }

            CardBackgroundMode.ALBUM_ART -> {
                val primary = albumPrimaryArgb
                if (albumTintNeutral || primary == null) {
                    // v2.4.3: 曲情報・ジャケットが無い・白黒（albumTintNeutral || primary == null）の
                    // ときは、純黒に溶かさずカードの輪郭が残る「テーマ面」（Material You の
                    // surfaceContainerHigh / surfaceContainer 系のダークグレー）に統一する
                    // （依頼「曲情報がないときはカードは黒くなるようにしてるんだよね」→
                    // 「カードの輪郭は残したい」）。Material You の ON/OFF に関係なく同じ式で、
                    // OFF のときは FallbackDarkColors（surfaceContainerHigh #1E1E1E /
                    // surfaceContainer #141414）が届くので真っ黒にはならない。
                    // 有彩ジャケット時の計算（この下地に primary を混ぜる）と同じ下地・同じ
                    // 不透明度なので、曲の停止・再開や曲切替でも面やアルファが飛ばずに溶け合う。
                    val card = withAlpha(scheme.surfaceContainerHighArgb, THEME_SURFACE_CARD_ALPHA)
                    val charging = withAlpha(scheme.surfaceContainerArgb, THEME_SURFACE_CHARGING_ALPHA)
                    val placeholder = withAlpha(
                        scheme.surfaceContainerArgb,
                        THEME_SURFACE_PLACEHOLDER_ALPHA
                    )
                    result(card, charging, placeholder)
                } else {
                    val accent = albumAccentArgb ?: primary
                    val card = withAlpha(
                        blendArgb(scheme.surfaceContainerHighArgb, primary, 0.42f),
                        THEME_SURFACE_CARD_ALPHA
                    )
                    val charging = withAlpha(
                        blendArgb(scheme.surfaceContainerArgb, accent, 0.34f),
                        THEME_SURFACE_CHARGING_ALPHA
                    )
                    val placeholder = withAlpha(
                        blendArgb(scheme.surfaceContainerArgb, primary, 0.28f),
                        THEME_SURFACE_PLACEHOLDER_ALPHA
                    )
                    result(card, charging, placeholder)
                }
            }

            CardBackgroundMode.CUSTOM -> {
                val base = parseHexColor(customHex) ?: parseHexColor(DEFAULT_CARD_COLOR_HEX) ?: BLACK
                val pct = alphaPercent.coerceIn(MIN_CARD_ALPHA_PERCENT, MAX_CARD_ALPHA_PERCENT)
                val card = withAlphaPercent(base, pct)
                val charging = withAlphaPercent(base, pct)
                val placeholder = withAlphaPercent(darkenArgb(base, 0.22f), pct)
                result(card, charging, placeholder)
            }
        }
    }

    /** 背景色まわりの設定値が壊れていても安全な範囲に収める。 */
    fun sanitizeScreenHex(hex: String?): String = normalizeHex(hex) ?: DEFAULT_SCREEN_COLOR_HEX

    fun sanitizeCardHex(hex: String?): String = normalizeHex(hex) ?: DEFAULT_CARD_COLOR_HEX

    fun sanitizeCardAlphaPercent(percent: Int): Int =
        percent.coerceIn(MIN_CARD_ALPHA_PERCENT, MAX_CARD_ALPHA_PERCENT)
}
