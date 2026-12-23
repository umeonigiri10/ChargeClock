package com.umeonigiri.chargescreensaver.data

import kotlin.math.roundToInt

/**
 * 充電中の「80%まで / 100%まで」の残り時間を推定する純粋ロジック（v1.0.16）。
 *
 * Android のクラスに触れないので JVM のユニットテストで検証できる。
 *
 * ## 何を解くか
 * これまでは「残量が1%増えるまで履歴がたまらない」「OS の computeChargeTimeRemaining() が -1 の間は
 * 数分間『計算中』のまま」「80%以降を一律 0.55 倍で計算」という弱点があった。
 * ここでは次の3つを組み合わせる。
 *
 * 1. **瞬時ペース**：充電電流（mA・`BATTERY_PROPERTY_CURRENT_NOW` の絶対値）と満充電容量（mAh）から
 *    `%/時間` を出す。ケーブルを挿した直後（電流が読めた最初のバッテリー通知）から予測できる。
 * 2. **物理モデル（CC/CV・区分求積）**：リチウムイオン電池は定電流（CC）で速く充電し、
 *    電圧が上限に達すると定電圧（CV）でゆっくり、最後はトリクル充電になる。残量区間ごとに
 *    速度係数を掛けて積分するので、「80%まで」と「100%まで」の時間関係が現実に合う。
 * 3. **実測履歴とのハイブリッド（EMA）**：充電開始直後は瞬時電流を信じ、充電が進んで
 *    「1%上がるのにかかった時間」の履歴が育つほど履歴側へ寄せる。表示の急な跳ねは指数移動平均で抑える。
 *
 * OS の予測値が正常（1分以上・24時間以内）ならそれを尊重し、80%までの内訳だけを
 * このモデルの比率で割る。OS が -1 や異常値を返したときは自前モデルで即時に埋める。
 */
object BatteryChargeEstimator {

    /** 残量履歴の1サンプル（[elapsedMs] は `SystemClock.elapsedRealtime()` のミリ秒） */
    data class Sample(val elapsedMs: Long, val levelPercent: Int)

    /** 満充電容量が取得できない端末向けの概算（一般的なスマホの 4,500mAh） */
    const val DEFAULT_CAPACITY_MAH = 4500

    /** 充電電流→実際に蓄えられる量への変換効率（充電中の発熱などで数%失われる） */
    const val CURRENT_EFFICIENCY = 0.92f

    /** 充電ペースの下限（%／時間）。これ未満は異常値として丸める */
    const val MIN_RATE_PER_HOUR = 1f

    /** 充電ペースの上限（%／時間）。200W級の超急速充電でも超えない想定値 */
    const val MAX_RATE_PER_HOUR = 300f

    /** 表示する残り時間の上限（分）。これを超える予測は出さない */
    const val MAX_MINUTES_AHEAD = 24 * 60

    /** OS の予測値をそのまま採用する上限（分）。これを超える値は異常値とみなす */
    const val MAX_SYSTEM_MINUTES = 24 * 60

    /** 充電ペースの指数移動平均の係数（新しい値の重み） */
    const val SMOOTHING_ALPHA = 0.4f

    /** 履歴をブレンドし始める最短の計測時間 */
    const val HISTORY_RAMP_START_MS = 60_000L

    /** 履歴の重みが最大になる計測時間（6分） */
    const val HISTORY_RAMP_END_MS = 6 * 60_000L

    /** 履歴に寄せる最大の重み。電流計測より残量の実測を優先するが、完全には置き換えない */
    const val MAX_HISTORY_WEIGHT = 0.75f

    /** CC（定電流）充電が終わり、CV へ移り始める残量 */
    const val CC_END_PERCENT = 75

    /** CV（定電圧）充電が本格化する残量 */
    const val CV_START_PERCENT = 85

    /** トリクル充電へ入る残量 */
    const val TRICKLE_START_PERCENT = 95

    /**
     * 残量区間ごとの充電速度係数（CC を 1.0 とした相対値）。
     * 75〜85% は CC→CV の移行期、85〜95% は CV、95% 以降はトリクル。
     */
    private data class Segment(val fromPercent: Int, val toPercent: Int, val factor: Float)

    private val segments = listOf(
        Segment(0, CC_END_PERCENT, 1.0f),
        Segment(CC_END_PERCENT, CV_START_PERCENT, 0.80f),
        Segment(CV_START_PERCENT, TRICKLE_START_PERCENT, 0.45f),
        Segment(TRICKLE_START_PERCENT, 100, 0.20f)
    )

    /** その残量での充電速度係数（表示・デバッグ用）。 */
    fun factorAt(levelPercent: Float): Float {
        val level = levelPercent.coerceIn(0f, 100f)
        val segment = segments.firstOrNull { level >= it.fromPercent && level < it.toPercent }
            ?: segments.last()
        return segment.factor
    }

    /**
     * [fromPercent] から [toPercent] まで充電するのにかかる分数。
     * [ccRatePerHour] は CC 区間（0〜75%）でのペース（%／時間）。
     * 区間ごとに速度係数で割って足し合わせる（区分求積）。
     * すでに [toPercent] 以上なら 0、ペースが不正なら null。
     */
    fun chargeMinutes(fromPercent: Float, toPercent: Float, ccRatePerHour: Float): Float? {
        if (ccRatePerHour.isNaN() || ccRatePerHour <= 0f) return null
        val from = fromPercent.coerceIn(0f, 100f)
        val to = toPercent.coerceIn(0f, 100f)
        if (to <= from) return 0f
        var minutes = 0f
        for (segment in segments) {
            val lo = maxOf(from, segment.fromPercent.toFloat())
            val hi = minOf(to, segment.toPercent.toFloat())
            if (hi <= lo) continue
            val rate = (ccRatePerHour * segment.factor).coerceAtLeast(0.01f)
            minutes += (hi - lo) / rate * 60f
        }
        return minutes
    }

    /**
     * 充電電流（mA・正の値）と満充電容量（mAh）から充電ペース（%／時間）を求める。
     * 電流が読めない端末（null・0 以下）は null。
     */
    fun rateFromCurrent(
        currentMa: Int?,
        capacityMah: Int?,
        efficiency: Float = CURRENT_EFFICIENCY
    ): Float? {
        if (currentMa == null || currentMa <= 0) return null
        val capacity = (capacityMah ?: DEFAULT_CAPACITY_MAH).coerceIn(500, 20_000).toFloat()
        val eff = efficiency.takeIf { it > 0f && it <= 1f } ?: CURRENT_EFFICIENCY
        return clampRate(currentMa * eff / capacity * 100f)
    }

    /**
     * 実測履歴に寄せる重み（0〜[MAX_HISTORY_WEIGHT]）。
     * 充電開始から1分未満は 0（＝瞬時電流だけ）、6分で最大になる。
     */
    fun historyWeight(historySpanMs: Long): Float {
        if (historySpanMs <= HISTORY_RAMP_START_MS) return 0f
        val progress = ((historySpanMs - HISTORY_RAMP_START_MS).toFloat() /
            (HISTORY_RAMP_END_MS - HISTORY_RAMP_START_MS)).coerceIn(0f, 1f)
        return progress * MAX_HISTORY_WEIGHT
    }

    /**
     * 瞬時電流のペースと実測履歴のペースを、計測時間に応じてブレンドする。
     * 片方しか無ければそれを使い、どちらも無ければ null。
     */
    fun blendRate(historyRate: Float?, currentRate: Float?, historySpanMs: Long): Float? {
        val history = historyRate?.let { clampRate(it) }
        val current = currentRate?.let { clampRate(it) }
        return when {
            history != null && current != null -> {
                val weight = historyWeight(historySpanMs)
                clampRate(current + (history - current) * weight)
            }
            history != null -> history
            current != null -> current
            else -> null
        }
    }

    /** 指数移動平均で充電ペースを平滑化する（急な電流スパイクで表示が跳ねないように）。 */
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

    /** 残量履歴から充電ペース（%／時間・正の値）を求める。1%以上の増加と1分以上の区間が必要。 */
    fun rateFromHistory(samples: List<Sample>, nowMs: Long): Float? {
        if (samples.size < 2) return null
        val first = samples.first()
        val last = samples.last()
        val spanMs = last.elapsedMs - first.elapsedMs
        if (spanMs < HISTORY_RAMP_START_MS) return null
        if (nowMs - first.elapsedMs < HISTORY_RAMP_START_MS) return null
        val gainedPct = last.levelPercent - first.levelPercent
        if (gainedPct < 1) return null
        val hours = spanMs / 3_600_000f
        return clampRate(gainedPct / hours)
    }

    /** 履歴サンプルの計測時間（最初から最後まで）。2件未満なら 0。 */
    fun historySpanMs(samples: List<Sample>): Long {
        if (samples.size < 2) return 0L
        return (samples.last().elapsedMs - samples.first().elapsedMs).coerceAtLeast(0L)
    }

    /** 推定結果。`-1` は到達済み、`-2` はバイパス給電（時間を出さない）、`null` は計算中。 */
    data class ChargeEstimate(
        val minutesTo80: Int? = null,
        val minutesTo100: Int? = null,
        val ratePerHour: Float? = null,
        val usedSystemEstimate: Boolean = false
    )

    /**
     * 充電中の残り時間をまとめて推定する。
     *
     * - 満充電：80% / 100% とも `-1`
     * - バイパス給電（ケーブルは挿さっているが充電していない）：`-2`
     * - 未充電：`null`
     * - OS の予測が正常：100% までは OS の値、80% まではモデルの区間比率で按分
     * - OS が -1 / 異常値：瞬時電流＋履歴のペースから CC/CV モデルで計算
     */
    fun estimate(
        levelPercent: Int,
        isCharging: Boolean,
        isFull: Boolean,
        isBypassPower: Boolean,
        systemMinutesTo100: Int?,
        historyRatePerHour: Float?,
        currentRatePerHour: Float?,
        historySpanMs: Long,
        previousSmoothedRatePerHour: Float? = null,
        fallbackRatePerHour: Float? = null
    ): ChargeEstimate {
        val level = levelPercent.coerceIn(0, 100)
        if (isFull || level >= 100) return ChargeEstimate(minutesTo80 = -1, minutesTo100 = -1)
        if (isBypassPower) return ChargeEstimate(minutesTo80 = -2, minutesTo100 = -2)
        if (!isCharging) return ChargeEstimate()
        val raw = blendRate(historyRatePerHour, currentRatePerHour, historySpanMs)
            ?: fallbackRatePerHour?.let { clampRate(it) }
        val smoothed = smooth(previousSmoothedRatePerHour, raw)
        if (smoothed == null) return ChargeEstimate()

        val modelTo80 = chargeMinutes(level.toFloat(), 80f, smoothed)
        val modelTo100 = chargeMinutes(level.toFloat(), 100f, smoothed)
        val systemMinutes = systemMinutesTo100
            ?.takeIf { it in 1..MAX_SYSTEM_MINUTES }

        val minutesTo80 = when {
            level >= 80 -> -1
            systemMinutes != null && modelTo80 != null && modelTo100 != null && modelTo100 > 0f ->
                (systemMinutes * (modelTo80 / modelTo100))
                    .roundToInt()
                    .coerceIn(1, systemMinutes)
            modelTo80 != null -> modelTo80.roundToInt().coerceIn(1, MAX_MINUTES_AHEAD)
            else -> null
        }

        val minutesTo100 = when {
            systemMinutes != null -> systemMinutes
            modelTo100 != null -> modelTo100.roundToInt().coerceIn(1, MAX_MINUTES_AHEAD)
            else -> null
        }

        return ChargeEstimate(
            minutesTo80 = minutesTo80,
            minutesTo100 = minutesTo100,
            ratePerHour = smoothed,
            usedSystemEstimate = systemMinutes != null
        )
    }
}
