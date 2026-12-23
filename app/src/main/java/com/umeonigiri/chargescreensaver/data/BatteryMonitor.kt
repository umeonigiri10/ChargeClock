package com.umeonigiri.chargescreensaver.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs
import kotlin.math.roundToInt

enum class ChargePlugType(val label: String) {
    AC("AC充電"),
    USB("USB充電"),
    WIRELESS("ワイヤレス充電"),
    OTHER("充電中"),
    NONE("バッテリー駆動")
}

data class BatteryState(
    val levelPercent: Int = 0,
    val isCharging: Boolean = false,
    val isFull: Boolean = false,
    val isBypassPower: Boolean = false,
    val plugType: ChargePlugType = ChargePlugType.NONE,
    val temperatureC: Float = 0f,
    val voltageMv: Int = 0,
    val currentMa: Int? = null,
    val powerWatts: Float? = null,
    val chargeRatePercentPerHour: Float? = null,
    val minutesTo80: Int? = null,      // null = 計算中, -1 = 80%到達済み
    val minutesTo100: Int? = null,     // null = 計算中, -1 = 満充電
    val isEstimateFromSystem: Boolean = false,
    // ---- 未充電（バッテリー駆動）時の稼働目安（v1.0.15） ----
    val isOnBattery: Boolean = false,           // ケーブル未接続でバッテリーのみで動作中
    val drainRatePercentPerHour: Float? = null, // 放電ペース（%/時間・正の値）
    val minutesTo20: Int? = null,               // null = 計測中, -1 = すでに20%以下
    val minutesTo0: Int? = null                 // null = 計測中, -1 = 残量0%
)

class BatteryMonitor(private val context: Context) {

    private data class LevelSample(val elapsedMs: Long, val levelPercent: Int)

    private val _state = MutableStateFlow(BatteryState())
    val state: StateFlow<BatteryState> = _state.asStateFlow()

    private val batteryManager = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
    private val samples = ArrayDeque<LevelSample>()
    private val dischargeSamples = ArrayDeque<LevelSample>()
    private var smoothedDrainRate: Float? = null
    /** 充電ペース（%/時間）の指数移動平均値。v1.0.16 */
    private var smoothedChargeRate: Float? = null
    private var capacityMah: Int? = null
    private var lastPlugType: ChargePlugType = ChargePlugType.NONE
    private var lastMode: MonitorMode? = null
    private var registered = false

    private enum class MonitorMode { CHARGING, ON_BATTERY, PLUGGED_IDLE }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_BATTERY_CHANGED) {
                updateFromIntent(intent)
            }
        }
    }

    fun start() {
        if (registered) return
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        val sticky = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            context.registerReceiver(receiver, filter)
        }
        registered = true
        sticky?.let { updateFromIntent(it) }
    }

    fun stop() {
        if (!registered) return
        try {
            context.unregisterReceiver(receiver)
        } catch (_: IllegalArgumentException) {
        }
        registered = false
    }

    fun refresh() {
        val sticky = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED), Context.RECEIVER_NOT_EXPORTED)
        } else {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }
        sticky?.let { updateFromIntent(it) }
    }

    private fun updateFromIntent(intent: Intent) {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        val percent = if (level >= 0) ((level * 100f) / scale).roundToInt().coerceIn(0, 100) else 0

        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)
        val isChargingStatus = status == BatteryManager.BATTERY_STATUS_CHARGING
        val isFull = status == BatteryManager.BATTERY_STATUS_FULL || percent >= 100

        val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
        val plugType = when {
            plugged and BatteryManager.BATTERY_PLUGGED_AC != 0 -> ChargePlugType.AC
            plugged and BatteryManager.BATTERY_PLUGGED_USB != 0 -> ChargePlugType.USB
            plugged and BatteryManager.BATTERY_PLUGGED_WIRELESS != 0 -> ChargePlugType.WIRELESS
            plugged != 0 -> ChargePlugType.OTHER
            else -> ChargePlugType.NONE
        }

        val rawCurrentUa = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
        val currentMa = if (rawCurrentUa != Int.MIN_VALUE) {
            val ma = abs(rawCurrentUa) / 1000
            if (ma in 0..20000) ma else null
        } else {
            null
        }

        val isBypassPower = plugType != ChargePlugType.NONE &&
            !isFull &&
            (
                // ケーブルは挿さっているのに CHARGING ではない＝給電のみ（ダイレクト給電など）
                !isChargingStatus ||
                    (currentMa != null && currentMa <= 50)
                )

        val isCharging = isChargingStatus && !isBypassPower
        // 未充電（ケーブル未接続）でバッテリーだけで動いている状態。v1.0.15
        val isOnBattery = !isCharging && !isFull && !isBypassPower

        val nowMs = SystemClock.elapsedRealtime()

        // 充電中 → 未充電 → 給電のみ、と状態が変わったら履歴と平滑化をリセットして
        // 充電ペースと放電ペースが混ざらないようにする。
        val mode = when {
            isCharging -> MonitorMode.CHARGING
            isOnBattery -> MonitorMode.ON_BATTERY
            else -> MonitorMode.PLUGGED_IDLE
        }
        if (mode != lastMode || (isCharging && plugType != lastPlugType)) {
            samples.clear()
            dischargeSamples.clear()
            smoothedDrainRate = null
            smoothedChargeRate = null
            lastMode = mode
        }
        lastPlugType = plugType

        if (isCharging) {
            val last = samples.lastOrNull()
            if (last == null || last.levelPercent != percent) {
                samples.addLast(LevelSample(nowMs, percent))
                while (samples.size > 12) {
                    samples.removeFirst()
                }
            }
        }
        if (isOnBattery) {
            // 残量が変わったときだけ履歴に足す（同じ残量の連投を貯めない）
            val last = dischargeSamples.lastOrNull()
            if (last == null || last.levelPercent != percent) {
                dischargeSamples.addLast(LevelSample(nowMs, percent))
                while (dischargeSamples.size > 24) {
                    dischargeSamples.removeFirst()
                }
            }
        }

        // 満充電容量（mAh）を残量カウンタから推定して平滑化しておく（放電電流→%/時間の換算に使う）
        val chargeCounterUah = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)
        if (chargeCounterUah != Int.MIN_VALUE) {
            BatteryDrainEstimator.capacityMahFromChargeCounter(chargeCounterUah, percent)?.let { measured ->
                capacityMah = capacityMah?.let { (it * 0.8f + measured * 0.2f).roundToInt() } ?: measured
            }
        }

        val tempDeciC = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0)
        val temperatureC = tempDeciC / 10f
        val voltageMv = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0)

        val powerWatts = if (currentMa != null && voltageMv > 0 && isCharging) {
            (currentMa / 1000f) * (voltageMv / 1000f)
        } else {
            null
        }

        // 充電速度履歴 (%/h) と計測時間
        val chargeSamples = samples.map { BatteryChargeEstimator.Sample(it.elapsedMs, it.levelPercent) }
        val historyRatePerHour = BatteryChargeEstimator.rateFromHistory(chargeSamples, nowMs)
        val historySpanMs = BatteryChargeEstimator.historySpanMs(chargeSamples)

        // 充電電流からの瞬時ペース。ケーブルを挿した直後から使える（v1.0.16）
        val currentRatePerHour = if (isCharging) {
            BatteryChargeEstimator.rateFromCurrent(currentMa, capacityMah)
        } else {
            null
        }

        // Androidシステムからの100%予測 (API 28+)
        val systemRemainingMs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && isCharging && !isFull) {
            batteryManager.computeChargeTimeRemaining()
        } else {
            -1L
        }
        val systemMinutesTo100 = if (systemRemainingMs > 0L) {
            (systemRemainingMs / 60_000L).toInt().coerceAtLeast(1)
        } else {
            null
        }

        // 電流も履歴も取れない端末向けの最終フォールバック（充電方式ごとの概算）
        val fallbackRatePerHour = if (isCharging) {
            estimateRateFromPlugAndPower(plugType, powerWatts)
        } else {
            null
        }

        // 瞬時電流＋実測履歴＋CC/CV物理モデルで「80%まで / 100%まで」をまとめて推定する
        val chargeEstimate = BatteryChargeEstimator.estimate(
            levelPercent = percent,
            isCharging = isCharging,
            isFull = isFull,
            isBypassPower = isBypassPower,
            systemMinutesTo100 = systemMinutesTo100,
            historyRatePerHour = historyRatePerHour,
            currentRatePerHour = currentRatePerHour,
            historySpanMs = historySpanMs,
            previousSmoothedRatePerHour = smoothedChargeRate,
            fallbackRatePerHour = fallbackRatePerHour
        )
        smoothedChargeRate = if (isCharging) chargeEstimate.ratePerHour else null

        val minutesTo100: Int? = chargeEstimate.minutesTo100
        val minutesTo80: Int? = chargeEstimate.minutesTo80

        // 未充電時：残量履歴と放電電流から「20%まで / 0%まで」の稼働目安を推定する
        val drainRate: Float? = if (isOnBattery) {
            val measured = BatteryDrainEstimator.combineRates(
                historyRate = BatteryDrainEstimator.rateFromHistory(
                    dischargeSamples.map { BatteryDrainEstimator.Sample(it.elapsedMs, it.levelPercent) },
                    nowMs
                ),
                currentRate = BatteryDrainEstimator.rateFromCurrent(currentMa, capacityMah)
            )
            BatteryDrainEstimator.smooth(smoothedDrainRate, measured).also { smoothedDrainRate = it }
        } else {
            smoothedDrainRate = null
            null
        }
        val minutesTo20 = BatteryDrainEstimator.dischargeMinutesUntil(20, percent, drainRate, isOnBattery)
        val minutesTo0 = BatteryDrainEstimator.dischargeMinutesUntil(0, percent, drainRate, isOnBattery)

        _state.value = BatteryState(
            levelPercent = percent,
            isCharging = isCharging,
            isFull = isFull,
            isBypassPower = isBypassPower,
            plugType = plugType,
            temperatureC = temperatureC,
            voltageMv = voltageMv,
            currentMa = currentMa,
            powerWatts = powerWatts,
            chargeRatePercentPerHour = chargeEstimate.ratePerHour,
            minutesTo80 = minutesTo80,
            minutesTo100 = minutesTo100,
            isEstimateFromSystem = chargeEstimate.usedSystemEstimate,
            isOnBattery = isOnBattery,
            drainRatePercentPerHour = drainRate,
            minutesTo20 = minutesTo20,
            minutesTo0 = minutesTo0
        )
    }

    private fun estimateRateFromPlugAndPower(plugType: ChargePlugType, powerWatts: Float?): Float? {
        if (powerWatts != null && powerWatts > 1f) {
            // 一般的な5000mAh(約19Wh)バッテリー想定の概算
            return (powerWatts / 19f) * 90f
        }
        return when (plugType) {
            ChargePlugType.AC -> 55f
            ChargePlugType.WIRELESS -> 30f
            ChargePlugType.USB -> 20f
            else -> null
        }
    }
}
