package com.umeonigiri.chargescreensaver.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.res.ResourcesCompat
import com.umeonigiri.chargescreensaver.R
import java.util.Random
import kotlin.math.min
import kotlin.math.pow

/**
 * v2.5.28: at Music の新デザイン（テーマ連動・モノクロ＋差し色1色）。
 *
 * うらん（@zip629）の『Music Widget』v4.0.2 の AtMusicTheme.kt を、承諾を得て
 * ChargeClock の at Music 画面・共有カード用に移植したもの。
 *
 *  - 背景・文字・線はモノクロ（白/黒・グレー）で統一し、差し色はアプリテーマの
 *    アクセント色（MaterialTheme.colorScheme.primary）の1色だけ。
 *  - ダーク: 深いアプリテーマ色のマット背景（主役色相・低明度）。
 *    ライト: 淡いアプリテーマ色の紙ベース。
 *  - 背景の大きくランダムな M3 Expressive 図形は [AtMusicShapes]（RankBadgeShapes の
 *    25種を流用）がセッションのシードから決定的に配置する。
 *  - 英数字（見出し「at Music」・大きな再生時間・順位数字）は Anton（SIL OFL）を
 *    res/font に同梱して使う（ライセンス: `licenses/Anton-OFL.txt`）。
 *    日本語の本文はシステムフォントのまま。
 */
internal data class AtMusicThemeColors(
    val dark: Boolean,
    /** ページの下地（ダークは深いテーマ色、ライトは淡い紙色）。 */
    val background: Int,
    /** 主文字色（白 / 濃色）。 */
    val ink: Int,
    /** 補助文字色。 */
    val subInk: Int,
    /** 回数・詳細など控えめな文字色。 */
    val mutedInk: Int,
    /** 差し色（1色だけ）。 */
    val accent: Int,
    /** 差し色の上に置く文字色。 */
    val accentInk: Int,
    /** 背景の大きい図形（アウトライン・薄塗り）。 */
    val shapeStroke: Int,
    val shapeFill: Int,
    /** 細い区切り線。 */
    val divider: Int,
    /** 2位・3位バッジ（モノクロでメリハリ）。 */
    val rank2Fill: Int,
    val rank2Ink: Int,
    val rank3Fill: Int,
    val rank3Ink: Int,
    val rank3Stroke: Int
)

internal object AtMusicTheme {

    /**
     * 実際に画面へ適用されているアクセント色 [primary] から配色を作る。
     * ChargeClock の画面配色は `MaterialTheme.colorScheme` が正なので、その
     * `primary` と背景の明暗から組み立てる。
     */
    fun fromPrimary(primary: Int, dark: Boolean, mono: Boolean = false): AtMusicThemeColors {
        val hsv = FloatArray(3)
        var hue = 0f
        var sat = 0f
        try {
            Color.colorToHSV(primary, hsv)
            hue = hsv[0]
            sat = hsv[1]
        } catch (_: Throwable) {
            hue = 0f
            sat = 0f
        }
        val colored = !mono && sat >= 0.08f
        return if (dark) {
            val bgSat = if (colored) (sat * 0.42f).coerceIn(0.16f, 0.40f) else 0f
            val background = hsvColor(hue, bgSat, 0.115f)
            val accent = if (colored) {
                hsvColor(hue, sat.coerceAtLeast(0.55f), 0.93f)
            } else {
                0xFFE6E6E6.toInt()
            }
            val ink = 0xFFFFFFFF.toInt()
            val accentInk = readableInk(accent)
            // 1〜3位を「同じテーマ色相の3段階」に統一する。
            // 1位 = 濃い差し色（accent）／2位 = 少し柔らかな中間トーン／
            // 3位 = 淡い同系色ティント塗り＋同系色の枠線。
            val rank2Fill = blend(accent, background, 0.45f)
            val rank3Fill = blend(background, accent, 0.24f)
            AtMusicThemeColors(
                dark = true,
                background = background,
                ink = ink,
                subInk = withAlpha(ink, 0xC4),
                mutedInk = withAlpha(ink, 0x8C),
                accent = accent,
                accentInk = accentInk,
                shapeStroke = withAlpha(if (colored) accent else ink, 0x2C),
                shapeFill = withAlpha(if (colored) accent else ink, 0x12),
                divider = withAlpha(ink, 0x30),
                rank2Fill = rank2Fill,
                rank2Ink = readableInk(rank2Fill),
                rank3Fill = rank3Fill,
                rank3Ink = readableInk(rank3Fill),
                rank3Stroke = withAlpha(accent, 0xB0)
            )
        } else {
            val bgSat = if (colored) (sat * 0.16f).coerceIn(0f, 0.10f) else 0f
            val background = hsvColor(hue, bgSat, 0.955f)
            val accent = if (colored) {
                hsvColor(hue, sat.coerceAtLeast(0.60f), 0.44f)
            } else {
                0xFF1B1B1D.toInt()
            }
            val ink = 0xFF1B1B1D.toInt()
            val accentInk = readableInk(accent)
            // ライトも同じ色相の3段階（濃い差し色 → 中間 → 淡いティント＋枠線）。
            val rank2Fill = blend(accent, background, 0.42f)
            val rank3Fill = blend(background, accent, 0.20f)
            AtMusicThemeColors(
                dark = false,
                background = background,
                ink = ink,
                subInk = withAlpha(ink, 0xAA),
                mutedInk = withAlpha(ink, 0x80),
                accent = accent,
                accentInk = accentInk,
                shapeStroke = withAlpha(ink, 0x1E),
                shapeFill = withAlpha(ink, 0x0C),
                divider = withAlpha(ink, 0x2A),
                rank2Fill = rank2Fill,
                rank2Ink = readableInk(rank2Fill),
                rank3Fill = rank3Fill,
                rank3Ink = readableInk(rank3Fill),
                rank3Stroke = withAlpha(accent, 0xB0)
            )
        }
    }

    /** 差し色の上に置く文字（白 or 濃色）を、コントラストが高くなる方で選ぶ。 */
    internal fun readableInk(bg: Int): Int {
        val l = luminance(bg)
        val white = 1.05f / (l + 0.05f)
        val dark = (l + 0.05f) / (0.017f + 0.05f)
        return if (dark >= white) 0xFF15120F.toInt() else 0xFFFFFFFF.toInt()
    }

    /** sRGB の相対輝度（0..1）。 */
    internal fun luminance(argb: Int): Float {
        fun channel(c: Int): Float {
            val v = c / 255f
            return if (v <= 0.03928f) v / 12.92f else ((v + 0.055f) / 1.055f).pow(2.4f)
        }
        val r = channel((argb shr 16) and 0xFF)
        val g = channel((argb shr 8) and 0xFF)
        val b = channel(argb and 0xFF)
        return 0.2126f * r + 0.7152f * g + 0.0722f * b
    }

    private fun hsvColor(h: Float, s: Float, v: Float): Int = try {
        Color.HSVToColor(floatArrayOf(h, s.coerceIn(0f, 1f), v.coerceIn(0f, 1f)))
    } catch (_: Throwable) {
        0xFF111111.toInt()
    }

    internal fun withAlpha(color: Int, alpha: Int): Int =
        (color and 0x00FFFFFF) or ((alpha.coerceIn(0, 255)) shl 24)

    /**
     * 2色を混ぜる（t=0 で [from]、t=1 で [to]）。順位バッジの同系色3段階を作る。
     * アルファは [from] の不透明値（0xFF）にそろえる。
     */
    internal fun blend(from: Int, to: Int, t: Float): Int {
        val tt = t.coerceIn(0f, 1f)
        fun ch(c: Int, s: Int) = (c ushr s) and 0xFF
        val a = (ch(from, 24) + (ch(to, 24) - ch(from, 24)) * tt).toInt().coerceIn(0, 255)
        val r = (ch(from, 16) + (ch(to, 16) - ch(from, 16)) * tt).toInt().coerceIn(0, 255)
        val g = (ch(from, 8) + (ch(to, 8) - ch(from, 8)) * tt).toInt().coerceIn(0, 255)
        val b = (ch(from, 0) + (ch(to, 0) - ch(from, 0)) * tt).toInt().coerceIn(0, 255)
        return (a shl 24) or (r shl 16) or (g shl 8) or b
    }
}

/** at Music の背景に置く大きな M3 Expressive 図形の1つ（正規化座標）。 */
internal data class AtMusicBackdropShape(
    val id: String,
    val cx: Float,
    val cy: Float,
    /** 幅に対する大きさ（0.3〜0.75 程度。画面端で見切れるポスター風）。 */
    val sizeFrac: Float,
    val rotationDeg: Float,
    val outline: Boolean,
    val alpha: Float
)

internal object AtMusicShapes {

    /**
     * シードから背景の図形配置を作る（同じシードなら同じ配置＝表示中はチラつかない）。
     * 4×4 のセルに少しずつずらして配置し、画面の端ではみ出す大きさにする。
     */
    fun backdrop(seed: Long, count: Int = 16): List<AtMusicBackdropShape> {
        val rnd = Random(seed)
        val cols = 4
        val rows = 4
        val cells = (0 until cols * rows).toMutableList()
        // Fisher-Yates（java.util.Random で決定的）
        for (i in cells.lastIndex downTo 1) {
            val j = rnd.nextInt(i + 1)
            val tmp = cells[i]
            cells[i] = cells[j]
            cells[j] = tmp
        }
        val out = ArrayList<AtMusicBackdropShape>(count)
        val maxCount = count.coerceIn(0, cols * rows)
        for (i in 0 until maxCount) {
            val cell = cells[i]
            val col = cell % cols
            val row = cell / cols
            val cx = -0.08f + (col + 0.10f + rnd.nextFloat() * 0.80f) / cols * 1.16f
            val cy = -0.05f + (row + 0.10f + rnd.nextFloat() * 0.80f) / rows * 1.10f
            val id = RankBadgeShapes.IDS[rnd.nextInt(RankBadgeShapes.IDS.size)]
            val size = 0.30f + rnd.nextFloat() * 0.46f
            val rotation = -34f + rnd.nextFloat() * 68f
            val outline = rnd.nextBoolean()
            val alpha = 0.55f + rnd.nextFloat() * 0.45f
            out += AtMusicBackdropShape(id, cx, cy, size, rotation, outline, alpha)
        }
        return out
    }

    /** 1つの図形を [canvas] に描く（Compose の Canvas・共有カードの両方で使う）。 */
    fun drawBackdrop(
        canvas: Canvas,
        width: Float,
        height: Float,
        shapes: List<AtMusicBackdropShape>,
        strokeColor: Int,
        fillColor: Int,
        density: Float = 1f
    ) {
        if (width <= 0f || height <= 0f) return
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val base = min(width, height).coerceAtLeast(1f)
        for (s in shapes) {
            val size = s.sizeFrac * base
            if (size <= 0f) continue
            val path = try {
                RankBadgeShapes.unitPath(s.id)
            } catch (_: Throwable) {
                continue
            }
            canvas.save()
            canvas.translate(s.cx * width, s.cy * height)
            canvas.rotate(s.rotationDeg)
            canvas.translate(-size / 2f, -size / 2f)
            canvas.scale(size, size)
            if (s.outline) {
                stroke.color = scaleAlpha(strokeColor, s.alpha)
                stroke.strokeWidth = (1.7f * density.coerceAtLeast(0.5f)) / size
                canvas.drawPath(path, stroke)
            } else {
                fill.color = scaleAlpha(fillColor, s.alpha)
                canvas.drawPath(path, fill)
            }
            canvas.restore()
        }
    }

    internal fun scaleAlpha(color: Int, mul: Float): Int {
        val a = (((color ushr 24) and 0xFF) * mul.coerceIn(0f, 1.5f)).toInt().coerceIn(0, 255)
        return (color and 0x00FFFFFF) or (a shl 24)
    }
}

/** at Music の図形シード（アプリ起動中は固定）。テストでは値を差し替えられるよう var。 */
internal object AtMusicSeed {
    var session: Long = Random().nextLong()
}

/** v2.5.28: 期間ごとの図形シードを作る（セッション固定＋期間で変化）。 */
internal fun atMusicShapeSeed(sessionSeed: Long, periodId: String): Long =
    Random(sessionSeed xor (periodId.hashCode().toLong() * -7046029254386353131L)).nextLong()

/** at Music の配色（画面の各所へ配る）。 */
internal val LocalAtMusicTheme = staticCompositionLocalOf {
    AtMusicThemeColors(
        dark = true,
        background = 0xFF141414.toInt(),
        ink = 0xFFFFFFFF.toInt(),
        subInk = 0xFFC4C4C4.toInt(),
        mutedInk = 0xFF8C8C8C.toInt(),
        accent = 0xFFE7E7E7.toInt(),
        accentInk = 0xFF151515.toInt(),
        shapeStroke = 0x2CFFFFFF,
        shapeFill = 0x12FFFFFF,
        divider = 0x30FFFFFF,
        rank2Fill = 0xFFB36B6B.toInt(),
        rank2Ink = 0xFF15120F.toInt(),
        rank3Fill = 0xFF3A2525.toInt(),
        rank3Ink = 0xFFFFFFFF.toInt(),
        rank3Stroke = 0xB0D06B6B.toInt()
    )
}

/** 英数字用の太字コンデンスド書体 Anton（SIL OFL・licenses/Anton-OFL.txt）。 */
internal object AtMusicFont {

    const val FONT_RES = R.font.anton_regular

    /** Compose 用の FontFamily（読めない環境では既定の SansSerif）。 */
    fun family(): FontFamily = try {
        FontFamily(Font(FONT_RES, FontWeight.Normal))
    } catch (_: Throwable) {
        FontFamily.SansSerif
    }

    /** Canvas / Paint 用の Typeface（共有カード・順位バッジ）。 */
    fun typeface(context: Context): Typeface? = try {
        ResourcesCompat.getFont(context, FONT_RES)
    } catch (_: Throwable) {
        null
    }
}
