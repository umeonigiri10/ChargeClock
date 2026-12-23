package com.umeonigiri.chargescreensaver.notifications

/**
 * 通知のクロノメーター（`EXTRA_SHOW_CHRONOMETER` / `EXTRA_CHRONOMETER_BASE`）を扱う小さなヘルパー。
 *
 * 通知の base は、アプリによって次の2通りが混在する。
 * - `SystemClock.elapsedRealtime()` 基準（端末の起動からの経過ミリ秒）
 * - `System.currentTimeMillis()` 基準（`Notification.Builder.setWhen()` に壁時計を渡した場合）
 *
 * 値の大きさ（2001年以降の壁時計は 1e12 を超える）で見分けて、
 * 画面側で扱いやすい elapsedRealtime 基準に揃える。Android 型を持たないのでテストできる。
 */
object Chronometer {

    /** ミリ秒の壁時計（2001-09-09 以降）は必ずこの値より大きい。 */
    private const val WALL_CLOCK_THRESHOLD = 1_000_000_000_000L

    /**
     * クロノメーターの開始時刻が入る extras のキー。
     * `Notification.EXTRA_CHRONOMETER_BASE` は公開 API に無いため、値（文字列）で持つ。
     */
    const val EXTRA_CHRONOMETER_BASE = "android.chronometerBase"

    /**
     * 通知に入っている base を `SystemClock.elapsedRealtime()` 基準へ変換する。
     * 値が無い（0 以下）なら null。
     */
    fun toElapsedBase(rawBaseMs: Long, nowWallMs: Long, nowElapsedMs: Long): Long? {
        if (rawBaseMs <= 0L) return null
        return if (rawBaseMs >= WALL_CLOCK_THRESHOLD) {
            // 壁時計 → 経過時間へ。未来の時刻なら「0秒から」に丸める。
            nowElapsedMs - (nowWallMs - rawBaseMs)
        } else {
            rawBaseMs
        }.coerceAtLeast(0L)
    }

    /**
     * 表示する経過（または残り）ミリ秒。
     * [countDown] のときは base までの残り時間。過去なら 0。
     */
    fun elapsedMs(baseElapsedMs: Long, nowElapsedMs: Long, countDown: Boolean = false): Long {
        val delta = if (countDown) {
            baseElapsedMs - nowElapsedMs
        } else {
            nowElapsedMs - baseElapsedMs
        }
        return delta.coerceAtLeast(0L)
    }

    /**
     * タイマー表示用の文字列。1時間未満は `MM:SS`（例 25:30）、1時間以上は `H:MM:SS`（例 1:05:12）。
     */
    fun format(durationMs: Long): String {
        val totalSec = (durationMs.coerceAtLeast(0L)) / 1000L
        val hours = totalSec / 3600L
        val minutes = (totalSec % 3600L) / 60L
        val seconds = totalSec % 60L
        return if (hours > 0L) {
            "$hours:${minutes.toString().padStart(2, '0')}:${seconds.toString().padStart(2, '0')}"
        } else {
            "${minutes.toString().padStart(2, '0')}:${seconds.toString().padStart(2, '0')}"
        }
    }
}
