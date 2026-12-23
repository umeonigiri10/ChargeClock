package com.umeonigiri.chargescreensaver.data

import kotlin.math.roundToInt

/**
 * 未充電（バッテリー駆動）時の「20%まで / 0%まで」の残り稼働時間を推定する純粋ロジック。
 *
 * Android のクラスに触れないので JVM のユニットテストで検証できる。放電ペース（%／時間）は
 *  1. 残量の変化履歴（%）
 *  2. 現在の放電電流（mA・絶対値）と満充電容量（mAh）
 * の両方から求め、片方しか無ければそれを使い、両方あれば平均する。
 * 瞬間的な電流のブレや端末ごとの差で極端な値にならないよう、ペースは
 * [MIN_RATE_PER_HOUR]〜[MAX_RATE_PER_HOUR]、表示する時間は [MAX_MINUTES_AHEAD] 分でクランプする。
 */
object BatteryDrainEstimator {

    /** 残量履歴の1サンプル（[elapsedMs] は `SystemClock.elapsedRealtime()` のミリ秒） */
    data class Sample(val elapsedMs: Long, val levelPercent: Int)

    /** 満充電容量が取得できない端末向けの概算（一般的なスマホの 4,500mAh） */
    const val DEFAULT_CAPACITY_MAH = 4500

    /** 放電ペースの下限（%／時間）。これ未満は「ほぼ使っていない」とみなして下限に丸める */
    const val MIN_RATE_PER_HOUR = 0.15f

    /** 放電ペースの上限（%／時間）。重いゲーム＋高輝度でも超えない想定値 */
    const val MAX_RATE_PER_HOUR = 60f

    /** 表示する残り時間の上限（分）。3日を超える予測は出さない */
    const val MAX_MINUTES_AHEAD = 72 * 60

    /** 履歴から放電ペースを出すのに必要な、最短の計測時間 */
    const val MIN_HISTORY_SPAN_MS = 60_000L

    /** 指数移動平均の係数（新しい値の重み） */
    const val SMOOTHING_ALPHA = 0.35f

    /**
     * 残量カウンタ（`BATTERY_PROPERTY_CHARGE_COUNTER`・µAh）と現在の残量%から満充電容量（mAh）を推定する。
     * 値が異常（未対応端末は `Int.MIN_VALUE`、残量0%など）なら null。
     */
    fun capacityMahFromChargeCounter(chargeCounterUah: Int?, levelPercent: Int): Int? {
        if (chargeCounterUah == null || chargeCounterUah <= 0 || levelPercent <= 0) return null
        val mah = chargeCounterUah / 1000f * 100f / levelPercent
        return if (mah in 800f..20_000f) mah.roundToInt() else null
    }

    /** 放電電流の絶対値（mA）から放電ペース（%／時間）を求める。0 や未取得は null。 */
    fun rateFromCurrent(currentMa: Int?, capacityMah: Int?): Float? {
        if (currentMa == null || currentMa <= 0) return null
        val capacity = (capacityMah ?: DEFAULT_CAPACITY_MAH).toFloat().coerceAtLeast(500f)
        return clampRate(currentMa / capacity * 100f)
    }

    /**
     * 残量履歴から放電ペース（%／時間・正の値）を求める。
     * 十分な時間（[MIN_HISTORY_SPAN_MS]）をかけて1%以上減っていなければ、まだ推定しない（null）。
     */
    fun rateFromHistory(samples: List<Sample>, nowMs: Long): Float? {
        if (samples.size < 2) return null
        val first = samples.first()
        val last = samples.last()
        val spanMs = last.elapsedMs - first.elapsedMs
        if (spanMs < MIN_HISTORY_SPAN_MS) return null
        if (nowMs - first.elapsedMs < MIN_HISTORY_SPAN_MS) return null
        val dropPct = first.levelPercent - last.levelPercent
        // 1%未満は電池残量の丸め誤差なのか実際の減少なのか分からないので使わない
        if (dropPct < 1) return null
        val hours = spanMs / 3_600_000f
        return clampRate(dropPct / hours)
    }

    /** 2つの推定値を平均する。片方だけならそれ、どちらも無ければ null。 */
    fun combineRates(historyRate: Float?, currentRate: Float?): Float? {
        val history = historyRate?.let { clampRate(it) }
        val current = currentRate?.let { clampRate(it) }
        return when {
            history != null && current != null -> clampRate((history + current) / 2f)
            history != null -> history
            current != null -> current
            else -> null
        }
    }

    /** 指数移動平均で放電ペースを平滑化する（急な電流スパイクで表示が跳ねないように）。 */
    fun smooth(previous: Float?, next: Float?, alpha: Float = SMOOTHING_ALPHA): Float? {
        if (next == null) return previous
        if (previous == null) return next
        val a = alpha.coerceIn(0f, 1f)
        return clampRate(previous + (next - previous) * a)
    }

    /** ペースを [MIN_RATE_PER_HOUR]〜[MAX_RATE_PER_HOUR] に丸める（NaN は下限）。 */
    fun clampRate(rate: Float): Float {
        if (rate.isNaN()) return MIN_RATE_PER_HOUR
        return rate.coerceIn(MIN_RATE_PER_HOUR, MAX_RATE_PER_HOUR)
    }

    /**
     * [targetPercent] まで下がるまでの分数。
     * すでに target 以下なら -1、ペースが分からなければ null。
     */
    fun minutesUntil(targetPercent: Int, levelPercent: Int, ratePerHour: Float?): Int? {
        if (levelPercent <= targetPercent) return -1
        val rate = ratePerHour?.let { clampRate(it) } ?: return null
        val minutes = ((levelPercent - targetPercent) / rate * 60f).roundToInt()
        return minutes.coerceIn(1, MAX_MINUTES_AHEAD)
    }

    /**
     * 未充電時だけ「20% / 0%まで」の残り時間を返す。充電中・満充電・バイパス給電中は null
     * （画面は従来どおり 80% / 100% 側を出す）。
     */
    fun dischargeMinutesUntil(
        targetPercent: Int,
        levelPercent: Int,
        ratePerHour: Float?,
        isOnBattery: Boolean
    ): Int? {
        if (!isOnBattery) return null
        return minutesUntil(targetPercent, levelPercent, ratePerHour)
    }
}
