package com.umeonigiri.chargescreensaver.ui

import java.util.Locale

/**
 * 音楽プレーヤーモードの最上部に出す充電の1行（v1.7.0）。
 *
 * 依頼：「左：閉じるボタン（⌄）＋現在時刻。右：充電アイコン（⚡）＋バッテリー残量％・
 * 満充電までの残り時間（例 `82% · 満充電まで 24分`、充電完了やダイレクト給電時は
 * それに合わせた短い1行表記）を必ず1行で」。
 *
 * 文字列を作るだけの純粋な関数にして、端末なしでテストできるようにしている。
 */
internal object PlayerHeaderInfo {

    /** 分を `24分` / `1時間5分` / `2時間` の形にする。 */
    fun durationLabel(minutes: Int): String {
        if (minutes <= 0) return "まもなく"
        if (minutes < 60) return "${minutes}分"
        val hours = minutes / 60
        val rest = minutes % 60
        return if (rest == 0) "${hours}時間" else "${hours}時間${rest}分"
    }

    /**
     * ヘッダー右側の1行。
     *
     *  - 満充電：`100% · 満充電`
     *  - ダイレクト給電：`82% · ダイレクト給電`
     *  - 充電中（残り時間あり）：`82% · 満充電まで 24分`
     *  - 充電中（計算中）：`82% · 充電中`
     *  - バッテリー駆動（稼働の目安あり）：`82% · 残り 3時間12分`
     *  - バッテリー駆動（計測中）：`82% · バッテリー駆動`
     *  - それ以外：`82% · 未充電`
     *
     * `minutes` は充電中なら満充電まで、バッテリー駆動なら残量0%までの分（-1 は到達済み）。
     */
    fun batteryLine(
        levelPercent: Int,
        isCharging: Boolean,
        isFull: Boolean,
        isBypassPower: Boolean,
        isOnBattery: Boolean,
        minutes: Int?
    ): String {
        val level = levelPercent.coerceIn(0, 100)
        val head = "$level%"
        val tail = when {
            isFull -> "満充電"
            isBypassPower -> "ダイレクト給電"
            isCharging -> when {
                minutes == null -> "充電中"
                minutes <= 0 -> "まもなく満充電"
                else -> "満充電まで ${durationLabel(minutes)}"
            }
            isOnBattery -> when {
                minutes == null -> "バッテリー駆動"
                minutes <= 0 -> "残量わずか"
                else -> "残り ${durationLabel(minutes)}"
            }
            else -> "未充電"
        }
        return "$head · $tail"
    }

    /** 24時間表示・12時間表示の時刻（画面の設定に合わせる）。 */
    fun timeLabel(hourOfDay: Int, minute: Int, use24HourFormat: Boolean): String {
        val h = hourOfDay.coerceIn(0, 23)
        val m = minute.coerceIn(0, 59)
        if (use24HourFormat) return String.format(Locale.US, "%02d:%02d", h, m)
        val hour12 = when {
            h == 0 -> 12
            h in 1..12 -> h
            else -> h - 12
        }
        return String.format(Locale.US, "%d:%02d", hour12, m)
    }
}
