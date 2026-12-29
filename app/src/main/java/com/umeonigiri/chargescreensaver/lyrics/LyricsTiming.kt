package com.umeonigiri.chargescreensaver.lyrics

import java.util.Locale
import kotlin.math.roundToInt

/**
 * 歌詞のタイミング調整（v1.6.9）。
 *
 * 依頼：「カラオケ式の歌詞は0.2秒くらい次の行への切り替えを速くしてくれたら合うかも」「そこら辺調整できるようにして」。
 *
 * 曲の再生位置（シークバー・残り時間・ビジュアライザー）はそのままにして、
 * **歌詞の同期にだけ** [offsetMs] を足す。プラスが「歌詞を早く進める」、マイナスが「遅らせる」。
 *
 * 実際に効かせる場所は [apply] の1か所にまとめてあり、行の切り替え（[LyricWindow.at]）も
 * カラオケの色・浮き上がり（`SweptLyricRow` の60fps補間）も間奏の「・・・」も、
 * 同じ「ずらした再生位置」を見る。そのため行の切り替えと色の変わり目がずれない。
 */
object LyricsTiming {

    /** いちばん遅らせられる量（ミリ秒）。 */
    const val MIN_OFFSET_MS = -1_000

    /** いちばん早められる量（ミリ秒）。 */
    const val MAX_OFFSET_MS = 1_000

    /** 設定スライダーの刻み（ミリ秒）。0.05秒ずつ。 */
    const val STEP_MS = 50

    /**
     * 初期値（標準）。v2.5.18: 依頼「歌詞の標準がきょくによってはなぜか0.20秒早くになってるから
     * 0.0秒に統一して」により、0.2秒早める既定（200）から **0（0.00秒・標準）** へ変更した。
     *
     * v1.6.9〜v2.5.17 は「歌詞が歌より少し遅れて見える端末が多い」として 200ms を初期値にしていた。
     * 手動の調整（-1.00〜+1.00秒・0.05秒刻み）と、曲ごとの保存値はそのまま使える。
     */
    const val DEFAULT_OFFSET_MS = 0

    /**
     * v2.5.18: v2.5.17 までの初期値（0.2秒早める）。保存済みの設定・レイアウト・曲ごとの値が
     * この値のままなら「標準（未調整）」とみなして [DEFAULT_OFFSET_MS] へ移行する。
     */
    const val LEGACY_DEFAULT_OFFSET_MS = 200

    /**
     * v2.5.18: 旧既定値（+0.20秒）を 0へ移行する一度きりの変換。
     *
     * 移行済み（[migrated] = true）なら保存値をそのまま使う。未移行で、保存値が旧既定値ちょうど
     * （[LEGACY_DEFAULT_OFFSET_MS]）のときだけ [DEFAULT_OFFSET_MS] を返す。ほかの値
     * （手動で合わせた値）は触らない。
     */
    fun migrateLegacyDefault(savedMs: Int, migrated: Boolean): Int {
        val snapped = snap(savedMs)
        if (migrated) return snapped
        return if (snapped == LEGACY_DEFAULT_OFFSET_MS) DEFAULT_OFFSET_MS else snapped
    }

    /**
     * 設定スライダーの目盛りの数（両端を除いた中間の数）。
     * -1.00秒〜+1.00秒を 0.05秒刻みにすると41段階なので、中間は39。
     */
    const val SLIDER_STEPS = 39

    /** 設定に出すラベルの「標準」の文言。 */
    private const val STANDARD_LABEL = "0.00秒（標準）"

    /**
     * 設定された値を、範囲内・[STEP_MS] 刻みに丸める。
     * 保存値が壊れていても（範囲外・刻みから外れた値）ここで整う。
     */
    fun snap(offsetMs: Int): Int {
        val rounded = (offsetMs.toFloat() / STEP_MS).roundToInt() * STEP_MS
        return rounded.coerceIn(MIN_OFFSET_MS, MAX_OFFSET_MS)
    }

    /**
     * 歌詞が見る再生位置。[positionMs] に [offsetMs] を足し、曲の範囲へ収める。
     *
     * - 曲の長さが分からない（[durationMs] が0以下）ときは、0未満にしないだけ。
     * - 曲の頭では0、曲の終わりでは [durationMs] で止まる（行の切り替えが飛ばない）。
     */
    fun apply(positionMs: Long, offsetMs: Int, durationMs: Long = 0L): Long {
        val shifted = positionMs + offsetMs
        if (durationMs <= 0L) return shifted.coerceAtLeast(0L)
        return shifted.coerceIn(0L, durationMs)
    }

    /** 設定スライダーの位置（秒、-1f..1f）。 */
    fun toSeconds(offsetMs: Int): Float = snap(offsetMs) / 1000f

    /**
     * 設定スライダーの位置（秒）から保存する値（ミリ秒）へ。
     * 触った場所が細かくても [STEP_MS] 刻みに丸める。
     */
    fun fromSeconds(seconds: Float): Int = snap((seconds * 1000f).roundToInt())

    /**
     * 設定画面に出す文言（例：`+0.20秒（早く）` / `0.00秒（標準）` / `-0.20秒（遅く）`）。
     * 符号と「早く／遅く」の両方で、どちらへ動かすのかがひと目で分かるようにする。
     */
    fun label(offsetMs: Int): String {
        val snapped = snap(offsetMs)
        if (snapped == 0) return STANDARD_LABEL
        val sign = if (snapped > 0) "+" else ""
        val seconds = String.format(Locale.JAPAN, "%.2f", snapped / 1000.0)
        val direction = if (snapped > 0) "早く" else "遅く"
        return "$sign${seconds}秒（$direction）"
    }

    /** 補助説明に出す短い文言（例：`歌詞を0.20秒早くします`）。 */
    fun description(offsetMs: Int): String {
        val snapped = snap(offsetMs)
        if (snapped == 0) return "歌詞を曲のタイミングどおりに出します"
        val seconds = String.format(Locale.JAPAN, "%.2f", kotlin.math.abs(snapped) / 1000.0)
        val direction = if (snapped > 0) "早く" else "遅く"
        return "歌詞を曲より${seconds}秒${direction}出します"
    }
}
