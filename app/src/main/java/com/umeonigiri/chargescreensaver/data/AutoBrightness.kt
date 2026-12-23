package com.umeonigiri.chargescreensaver.data

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.pow

/**
 * 照度センサー（lux）からアプリ内の画面輝度を決める計算（v1.9.24）。
 *
 * 依頼（メール2）「照度センサー（Android Sensor.TYPE_LIGHT）を利用した自動制御」
 * 「lux値と画面輝度の対応関係は、後から調整しやすい設計にする」「平滑化、ヒステリシス、
 * 補間などを利用して、明るさを自然に変化させる」。
 *
 * Android に依存しない計算だけをここに集めている（センサーの購読と画面への適用は
 * [LightSensorSource]・`WindowBrightnessController`）。調整したい値はすべてこの
 * object の定数にあり、曲線は [level] の1か所だけなので、実機で見て「暗い場所が
 * 明るすぎる」等があればここを触ればよい。
 *
 * 曲線：lux を対数で 0..1 にならす（人間の目の感じ方に近い）。
 *   1 lux → 0.00、10 lux → 0.30、100 lux → 0.61、1000 lux → 0.91、1500 lux → 1.00
 *   （[GAMMA] で下側を持ち上げ気味にしている）
 * その 0..1 を、設定された最低輝度〜最高輝度の範囲に写す（[target]）。
 */
internal object AutoBrightness {

    /** これ以下は「真っ暗」とみなす照度（lux）。 */
    const val MIN_LUX = 1f

    /** これ以上は「十分に明るい」（屋外の日向）とみなす照度（lux）。 */
    const val MAX_LUX = 1_500f

    /**
     * 対数でならした値にかける指数。1.0 でそのまま、1より小さいほど暗い側が明るくなる。
     * 0.85 は、夜の部屋（10〜30 lux）でも文字が読める程度に下側を持ち上げる値。
     */
    const val GAMMA = 0.85f

    /**
     * 照度の平滑化の時定数（ms）。センサーの値の細かな揺れ（手をかざした等）を均す。
     * 大きくするほど、ゆっくり追従する。
     */
    const val LUX_SMOOTH_MS = 900f

    /**
     * 画面輝度を動かせる速さ（1秒あたり。0..1 の輝度に対する値）。
     *
     * 0.55 は、真っ暗から明るい場所まで約1.5秒かけて動く速さ。急に変えず、
     * 画面がちらついたり瞬時に切り替わったりしないようにする。
     */
    const val LEVEL_STEP_PER_SECOND = 0.55f

    /**
     * ヒステリシス（不感帯）。目標との差がこれ未満なら書き換えない。
     * 照度がわずかに揺れても、輝度が細かく上下しないようにする。
     */
    const val DEAD_BAND = 0.012f

    /** 画面輝度の下限（真っ暗でもこれ以下にはしない）。 */
    const val FLOOR = 0.02f

    /** 自動モードの最低輝度の既定値。 */
    const val DEFAULT_MIN = 0.12f

    /** 自動モードの最高輝度の既定値。 */
    const val DEFAULT_MAX = 1.0f

    /** 最低輝度・最高輝度として選べる範囲。 */
    val LEVEL_RANGE = 0.02f..1.0f

    /** [lux] を 0f..1f の明るさにならす（対数＋[GAMMA]）。 */
    fun level(lux: Float): Float {
        val safe = if (lux.isFinite()) lux else MIN_LUX
        val clamped = safe.coerceIn(MIN_LUX, MAX_LUX)
        val raw = ln(clamped / MIN_LUX) / ln(MAX_LUX / MIN_LUX)
        return raw.coerceIn(0f, 1f).pow(GAMMA)
    }

    /**
     * 最低輝度 [minLevel]・最高輝度 [maxLevel] の範囲へ写した目標輝度。
     * 必ず [minLevel]..[maxLevel]（順序が逆でも入れ替える）に収まる。
     */
    fun target(lux: Float, minLevel: Float, maxLevel: Float): Float {
        val (low, high) = bounds(minLevel, maxLevel)
        return (low + (high - low) * level(lux)).coerceIn(low, high)
    }

    /** 最低・最高輝度を、順序を直して [FLOOR]..1 に収めた組（low, high）。 */
    fun bounds(minLevel: Float, maxLevel: Float): Pair<Float, Float> {
        val a = sanitize(minLevel, DEFAULT_MIN)
        val b = sanitize(maxLevel, DEFAULT_MAX)
        val low = minOf(a, b)
        val high = maxOf(a, b)
        return low to high
    }

    private fun sanitize(level: Float, fallback: Float): Float {
        val value = if (level.isFinite()) level else fallback
        return value.coerceIn(FLOOR, 1f)
    }

    /**
     * 照度を指数移動平均で平滑化する。
     *
     * @param previous 前回の値（初回は null。そのときは今回の値をそのまま使う）
     * @param dtMs 前回からの経過（ms）
     */
    fun smoothLux(previous: Float?, lux: Float, dtMs: Float): Float {
        val sample = if (lux.isFinite()) lux.coerceAtLeast(0f) else 0f
        val prev = previous ?: return sample
        if (!prev.isFinite()) return sample
        val dt = dtMs.coerceIn(1f, 1_000f)
        val alpha = 1f - exp(-dt / LUX_SMOOTH_MS)
        return prev + (sample - prev) * alpha
    }

    /**
     * いまの輝度 [current] を目標 [target] へ、[LEVEL_STEP_PER_SECOND] の速さで近づける。
     * 差が1回ぶん以下なら目標にぴったり合わせる（いつまでも近づき続けない）。
     */
    fun approach(current: Float, target: Float, dtMs: Float): Float {
        if (!current.isFinite()) return target
        val dt = dtMs.coerceIn(1f, 1_000f)
        val step = LEVEL_STEP_PER_SECOND * (dt / 1_000f)
        val diff = target - current
        return if (abs(diff) <= step) target else current + if (diff > 0f) step else -step
    }

    /** 書き換える価値のある差か（ヒステリシス）。 */
    fun isMeaningfulChange(current: Float, next: Float): Boolean =
        !current.isFinite() || abs(next - current) >= DEAD_BAND
}
