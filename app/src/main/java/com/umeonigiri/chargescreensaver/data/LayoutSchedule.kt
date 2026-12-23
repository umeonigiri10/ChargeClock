package com.umeonigiri.chargescreensaver.data

/**
 * v2.0.9: 時間帯ごとにレイアウトを自動で切り替えるときのルール1件分（旧モデル）。
 *
 * v2.1 では [LayoutTimeBand] / [ProfileLayoutPlan] へ移行したが、旧端末データの読み込みと
 * 移行（[LayoutConfigCodec]・LayoutRepository の `migrateIfNeeded`）のためにこの形は残す。
 *
 *  - [startMinutes] / [endMinutes]: 0:00 からの分（0〜1439）。
 *  - `startMinutes < endMinutes` は同じ日の通常範囲（例 09:00〜18:00）。
 *  - `startMinutes > endMinutes` は日またぎ範囲（例 22:00〜06:00 = 22:00 以降または 06:00 より前）。
 *  - `startMinutes == endMinutes` は終日（24時間ずっと一致）。
 *  - [targetSlotId] が指定されていて、そのスロットが [LayoutConfig.customSlots] に存在するときは
 *    そのスロット（Custom レイアウト）へ切り替える。指定が無い・見つからないときは
 *    [targetPreset] へ切り替える。
 */
data class LayoutScheduleRule(
    val id: String,
    val enabled: Boolean = true,
    val startMinutes: Int = 0,
    val endMinutes: Int = 0,
    val targetPreset: LayoutPreset = LayoutPreset.DASHBOARD,
    val targetSlotId: String? = null
) {
    /** 範囲内に収めた開始分（0〜1439）。 */
    val safeStart: Int get() = startMinutes.coerceIn(0, LayoutSchedule.MINUTES_PER_DAY - 1)

    /** 範囲内に収めた終了分（0〜1439）。 */
    val safeEnd: Int get() = endMinutes.coerceIn(0, LayoutSchedule.MINUTES_PER_DAY - 1)

    /** 空でないスロット指定（あれば）。 */
    val slotIdOrNull: String? get() = targetSlotId?.trim()?.takeIf { it.isNotEmpty() }
}

/**
 * v2.0.9: 時間帯によるレイアウト自動切替の旧モデル用の定数と表示ヘルパー。
 *
 * 旧端末データの読み込み・移行で使う最小限だけを残している（v2.1.16）。
 */
object LayoutSchedule {
    /** 1日の分数。 */
    const val MINUTES_PER_DAY = 24 * 60

    /** 登録できるルールの上限。 */
    const val MAX_RULES = 10

    /** ルールの時間帯を表示用の短い文にする（例 "22:00〜翌06:00"・"終日"）。 */
    fun rangeText(rule: LayoutScheduleRule): String {
        val s = rule.safeStart
        val e = rule.safeEnd
        return when {
            s == e -> "終日"
            s < e -> "${formatTime(s)}〜${formatTime(e)}"
            else -> "${formatTime(s)}〜翌${formatTime(e)}"
        }
    }

    /** 分（0〜1439）を "HH:mm" にする。 */
    private fun formatTime(minutes: Int): String =
        LayoutTimeBandRules.formatTime(minutes)
}
