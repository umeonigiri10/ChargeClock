package com.umeonigiri.chargescreensaver.data

import java.util.Locale

/** 充電情報カードのセルの種類（アイコンの出し分けに使う）。 */
enum class ChargingCellKind {
    STATUS,
    SPEED,
    TEMPERATURE,
    VOLTAGE,
    POWER,
    ESTIMATE
}

/**
 * 充電情報カードの1マス分（v2.0.0）。
 *
 * バッテリー関連情報（状態・速度・温度・電圧・電力・予測）を1つの枠にまとめるため、
 * 取得できた値だけを [ChargingCell] の一覧にして返す。
 */
data class ChargingCell(
    val key: String,
    val label: String,
    val value: String,
    val sub: String? = null,
    val kind: ChargingCellKind
)

/**
 * バッテリー情報を1つの枠にまとめるための値づくり（v2.0.0）。
 *
 * - 端末から取得できなかった値はセル自体を作らない（0 や推定値で埋めない）。
 * - 既存の v1.x のトグル（showTemperature / showPowerWatt / showVoltage /
 *   showChargeSpeed / showChargeEstimate）で表示する項目を選ぶ。
 * - 状態（充電中／放電中／満充電など）は常に取得できるので最初のセルに置く。
 */
object ChargingInfo {

    fun cells(settings: AppSettings, battery: BatteryState): List<ChargingCell> = buildList {
        // 1) 状態（充電中／放電中／満充電／ダイレクト給電など）
        val statusValue = when {
            battery.isFull -> "満充電"
            battery.isBypassPower -> "ダイレクト給電"
            battery.isCharging -> "充電中"
            battery.isOnBattery && battery.levelPercent <= 15 -> "残量少"
            battery.isOnBattery -> "バッテリー駆動"
            else -> "未充電"
        }
        val statusSub = if (battery.plugType != ChargePlugType.NONE) {
            battery.plugType.label
        } else {
            null
        }
        add(
            ChargingCell(
                key = "status",
                label = "状態",
                value = statusValue,
                sub = statusSub,
                kind = ChargingCellKind.STATUS
            )
        )

        // 2) 充電／放電速度（%/h または mA）
        if (settings.showChargeSpeed) {
            if (battery.isOnBattery) {
                val drain = battery.drainRatePercentPerHour
                if (drain != null && drain.isFinite() && drain > 0f) {
                    add(
                        ChargingCell(
                            key = "speed",
                            label = "放電速度",
                            value = String.format(Locale.US, "-%.1f%%/h", drain),
                            kind = ChargingCellKind.SPEED
                        )
                    )
                }
            } else {
                val chargeRate = battery.chargeRatePercentPerHour
                val ma = battery.currentMa
                val value = when {
                    chargeRate != null && chargeRate.isFinite() && chargeRate > 0f ->
                        String.format(Locale.US, "+%.0f%%/h", chargeRate)
                    ma != null && ma > 0 -> "${ma}mA"
                    else -> null
                }
                if (value != null) {
                    val sub = if (
                        chargeRate != null && chargeRate.isFinite() && chargeRate > 0f &&
                        ma != null && ma > 0
                    ) {
                        "${ma}mA"
                    } else {
                        null
                    }
                    add(
                        ChargingCell(
                            key = "speed",
                            label = "充電速度",
                            value = value,
                            sub = sub,
                            kind = ChargingCellKind.SPEED
                        )
                    )
                }
            }
        }

        // 3) 温度（取得できない端末では 0 のままなので出さない）
        val temp = battery.temperatureC
        if (settings.showTemperature && temp.isFinite() && temp > 0f && temp < 100f) {
            add(
                ChargingCell(
                    key = "temp",
                    label = "温度",
                    value = String.format(Locale.US, "%.1f°C", temp),
                    kind = ChargingCellKind.TEMPERATURE
                )
            )
        }

        // 4) 電圧（取得できない端末では 0 のままなので出さない）
        if (settings.showVoltage && battery.voltageMv > 0) {
            add(
                ChargingCell(
                    key = "voltage",
                    label = "電圧",
                    value = String.format(Locale.US, "%.2fV", battery.voltageMv / 1000f),
                    kind = ChargingCellKind.VOLTAGE
                )
            )
        }

        // 5) 電力（W）。電流・電圧が取れて充電中と分かったときだけ値が入る
        val watts = battery.powerWatts
        if (settings.showPowerWatt && watts != null && watts.isFinite() && watts > 0f) {
            add(
                ChargingCell(
                    key = "power",
                    label = "電力",
                    value = String.format(Locale.US, "%.1fW", watts),
                    kind = ChargingCellKind.POWER
                )
            )
        }

        // 6) 残り時間の予測（充電中は 80% / 100%、未充電時は 20% / 0%）
        if (settings.showChargeEstimate) {
            val onBattery = battery.isOnBattery
            val pausedLabel = if (battery.isBypassPower) "給電中" else "給電停止中"
            if (onBattery) {
                add(
                    ChargingCell(
                        key = "estimate20",
                        label = "20%まで",
                        value = estimateValue(
                            minutes = battery.minutesTo20,
                            reachedLabel = "20%以下",
                            pausedLabel = pausedLabel,
                            calculatingLabel = "計測中"
                        ),
                        kind = ChargingCellKind.ESTIMATE
                    )
                )
                add(
                    ChargingCell(
                        key = "estimate0",
                        label = "0%まで",
                        value = estimateValue(
                            minutes = battery.minutesTo0,
                            reachedLabel = "残量0%",
                            pausedLabel = pausedLabel,
                            calculatingLabel = "計測中"
                        ),
                        kind = ChargingCellKind.ESTIMATE
                    )
                )
            } else {
                add(
                    ChargingCell(
                        key = "estimate80",
                        label = "80%まで",
                        value = estimateValue(
                            minutes = battery.minutesTo80,
                            reachedLabel = "達成済み",
                            pausedLabel = pausedLabel,
                            calculatingLabel = "計算中"
                        ),
                        kind = ChargingCellKind.ESTIMATE
                    )
                )
                add(
                    ChargingCell(
                        key = "estimate100",
                        label = "100%まで",
                        value = estimateValue(
                            minutes = battery.minutesTo100,
                            reachedLabel = "満充電",
                            pausedLabel = pausedLabel,
                            calculatingLabel = "計算中"
                        ),
                        kind = ChargingCellKind.ESTIMATE
                    )
                )
            }
        }
    }

    /** 予測時間の表示（既存の EstimateColumn と同じ言い回し）。 */
    internal fun estimateValue(
        minutes: Int?,
        reachedLabel: String,
        pausedLabel: String,
        calculatingLabel: String
    ): String = when {
        minutes == -1 -> reachedLabel
        minutes == -2 -> pausedLabel
        minutes == null -> calculatingLabel
        minutes >= 60 -> "${minutes / 60}時間${minutes % 60}分"
        minutes >= 0 -> "${minutes}分"
        else -> calculatingLabel
    }
}
