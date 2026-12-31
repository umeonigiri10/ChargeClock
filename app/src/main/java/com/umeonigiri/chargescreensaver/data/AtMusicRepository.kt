package com.umeonigiri.chargescreensaver.data

import android.content.Context
import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * v1.8.2: 「at Music」の保存庫（SharedPreferences の JSON）。
 *
 * 画面からも、通知リスナーの1秒ティックからも同じものを読むので、
 * [lock] で読み書きを直列化する。集計の本体は [AtMusicTracker]（純粋ロジック）に任せ、
 * ここは「読み込み・保存・期間の一覧・スナップショット」だけを持つ。
 *
 * 保存は毎秒ディスクへ書かず、再生中のあいだは [SAVE_INTERVAL_MS] おき、
 * 一時停止・曲の切り替え・画面を閉じたとき（[onSessionLost]）は必ず書く。
 */
object AtMusicRepository {

    /** 集計の保存ファイル。設定（本番／疑似）とは別に、端末で1つだけ持つ。 */
    const val PREFS_NAME = "charge_clock_at_music_prefs"

    private const val KEY_MONTHS = "months"

    /** 集計するか（既定は ON。すぐ溜まるように）。 */
    private const val KEY_ENABLED = "collectEnabled"

    /** v1.8.3: 曲リストにアルバムジャケットを表示するか（既定は ON）。 */
    private const val KEY_SHOW_ART = "showSongArt"

    /** まとめて保存する間隔（ミリ秒）。毎秒ディスクに書かない。 */
    internal const val SAVE_INTERVAL_MS = 5_000L

    private val lock = Any()
    private val tracker = AtMusicTracker()

    private var stats: AtMusicStats? = null
    private var lastSaveAtElapsedMs = 0L

    private val _version = MutableStateFlow(0)

    /** 集計が変わるたびに増える（画面はこれを見て読み直す）。 */
    val version: StateFlow<Int> = _version.asStateFlow()

    // ------------------------------------------------------------------ 設定 --

    fun isEnabled(context: Context): Boolean = try {
        prefs(context).getBoolean(KEY_ENABLED, true)
    } catch (_: Throwable) {
        true
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        try {
            prefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply()
        } catch (_: Throwable) {
            // 保存できなくても画面の操作は続けられるようにする。
        }
        if (!enabled) {
            // 集計を止めるときは、いま数えている分を締めてから止める。
            onSessionLost(context)
        }
        bump()
    }

    /**
     * v1.8.3: 曲リストにアルバムジャケットを出すか（既定は ON）。
     *
     * 依頼：「At Music機能にアルバムのジャケットは追加できないのかな／さすがに著作権？」
     *       「設定に追加しといて」。共有画像には入れず、アプリの画面の中だけに出す。
     */
    fun isShowArt(context: Context): Boolean = try {
        prefs(context).getBoolean(KEY_SHOW_ART, true)
    } catch (_: Throwable) {
        true
    }

    /** 表示の ON/OFF を保存する。OFF にしたら、それ以上は保存しない（今のサムネイルは残す）。 */
    fun setShowArt(context: Context, show: Boolean) {
        try {
            prefs(context).edit().putBoolean(KEY_SHOW_ART, show).apply()
        } catch (_: Throwable) {
            // 保存できなくても画面の操作は続けられるようにする。
        }
        bump()
    }

    // ------------------------------------------------------------ 集計の更新 --

    /**
     * 再生状態を1回ぶん観測する（再生中は1秒ごと）。
     *
     * @param positionUpdatedAtElapsedMs `PlaybackState.lastPositionUpdateTime`（不明は -1）
     * @param playbackSpeed `PlaybackState.playbackSpeed`（不明は 1.0）
     */
    fun observe(
        context: Context,
        title: String,
        artist: String,
        durationMs: Long,
        playing: Boolean,
        positionMs: Long,
        positionUpdatedAtElapsedMs: Long,
        playbackSpeed: Float,
        nowMs: Long = System.currentTimeMillis(),
        elapsedMs: Long = SystemClock.elapsedRealtime(),
        /** v2.5.27: 広告セッションの除外判定に使う mediaId（無ければ空）。 */
        mediaId: String = ""
    ) {
        if (title.isBlank() || artist.isBlank()) return
        if (!isEnabled(context)) return
        synchronized(lock) {
            val data = statsLocked(context)
            // v2.5.27: 広告セッション（Spotify の Advertisement 等）は曲として数えない。
            //   再生中だった曲のセッションは広告に切り替わった時点で締める。
            if (AtMusicAdFilter.isAd(title, artist, mediaId)) {
                val changed = tracker.onSessionLost(data, nowMs, elapsedMs)
                if (changed) {
                    bump()
                    saveLocked(context)
                }
                return
            }
            val changed = tracker.observe(
                data,
                AtMusicTracker.Observation(
                    title = title,
                    artist = artist,
                    durationMs = durationMs,
                    playing = playing,
                    positionMs = positionMs,
                    positionUpdatedAtElapsedMs = positionUpdatedAtElapsedMs,
                    playbackSpeed = playbackSpeed,
                    nowMs = nowMs,
                    elapsedMs = elapsedMs
                )
            )
            if (changed) {
                bump()
                maybeSave(context, elapsedMs, force = !playing)
            }
        }
    }

    /**
     * セッションが消えた（再生中のアプリが終了した・曲名が消えた）。
     *
     * v1.9.12: 数えているセッションが無いときは保存しない。
     * v1.9.11 までは、音楽が鳴っていないときにも `MediaSessionHolder` の更新のたびに
     * ここが呼ばれ、**何も変わっていないのに毎回 SharedPreferences へ書いていた**
     * （画面を開いている間の無駄なディスク書き込み）。
     */
    fun onSessionLost(
        context: Context,
        nowMs: Long = System.currentTimeMillis(),
        elapsedMs: Long = SystemClock.elapsedRealtime()
    ) {
        synchronized(lock) {
            val data = statsLocked(context)
            val changed = tracker.onSessionLost(data, nowMs, elapsedMs)
            if (!changed) return
            bump()
            saveLocked(context)
        }
    }

    /** いまのセッション（診断・テスト用）。 */
    internal fun sessionSnapshot(): Triple<String?, Long, Boolean> = tracker.sessionSnapshot()

    // ------------------------------------------------------------------ 読み出し --

    fun snapshot(context: Context, period: AtMusicPeriod): AtMusicSnapshot = synchronized(lock) {
        AtMusicRanking.snapshot(statsLocked(context), period)
    }

    /** 直近 [days] 日（今日を含む・古い順）の日別秒数。 */
    fun recentDays(
        context: Context,
        days: Int = 7,
        nowMs: Long = System.currentTimeMillis()
    ): List<AtMusicDay> = synchronized(lock) {
        AtMusicRanking.recentDays(statsLocked(context), nowMs, days)
    }

    /** 切り替えできる期間（保存した月＋その年の年間まとめ）。新しい順。 */
    fun periods(context: Context, nowMs: Long = System.currentTimeMillis()): List<AtMusicPeriodLabel> =
        synchronized(lock) {
            val data = statsLocked(context)
            val currentKey = AtMusicTime.monthKey(nowMs)
            val months = (data.months.keys.toList() + currentKey).distinct().sortedDescending()
            val out = ArrayList<AtMusicPeriodLabel>(months.size + 4)
            for (key in months) {
                val label = AtMusicPeriod.Month(key)
                out += AtMusicPeriodLabel(
                    period = label,
                    title = label.title,
                    subtitle = if (key == currentKey) "今月" else "保存した月"
                )
            }
            val years = months.map { AtMusicTime.yearOf(it) }
                .filter { it > 0 }
                .distinct()
                .sortedDescending()
            for (year in years) {
                val label = AtMusicPeriod.Year(year)
                out += AtMusicPeriodLabel(
                    period = label,
                    title = label.title,
                    subtitle = "保存した全月の合算"
                )
            }
            out
        }

    /** いま選べる最初の期間（今月）。 */
    fun currentPeriod(nowMs: Long = System.currentTimeMillis()): AtMusicPeriod =
        AtMusicPeriod.Month(AtMusicTime.monthKey(nowMs))

    /** 設定トップの1行サマリー用（今月の集計＋ON/OFF）。 */
    fun categorySummary(context: Context, nowMs: Long = System.currentTimeMillis()): AtMusicCategorySummary {
        val enabled = isEnabled(context)
        val snapshot = snapshot(context, AtMusicPeriod.Month(AtMusicTime.monthKey(nowMs)))
        return AtMusicCategorySummary(
            enabled = enabled,
            monthSeconds = snapshot.totalSeconds,
            monthPlays = snapshot.totalPlays
        )
    }

    // ------------------------------------------------------------------ リセット --

    /** 指定した期間（月／年）の集計だけを消す。ほかの期間は残す。 */
    fun resetPeriod(context: Context, period: AtMusicPeriod) {
        synchronized(lock) {
            val data = statsLocked(context)
            val removed = when (period) {
                is AtMusicPeriod.Month -> data.months.remove(period.key) != null
                is AtMusicPeriod.Year -> {
                    val keys = data.months.keys.filter { AtMusicTime.yearOf(it) == period.year }
                    keys.forEach { data.months.remove(it) }
                    keys.isNotEmpty()
                }
            }
            if (removed) {
                val now = AtMusicTime.monthKey()
                val touchedCurrent = when (period) {
                    is AtMusicPeriod.Month -> period.key == now
                    is AtMusicPeriod.Year -> AtMusicTime.yearOf(now) == period.year
                }
                if (touchedCurrent) {
                    // いま聴いている途中なら、数え直しになる（セッションも0へ）。
                    tracker.resetSession()
                }
                saveLocked(context)
                bump()
            }
        }
    }

    /** すべての集計を消す。 */
    fun clearAll(context: Context) {
        synchronized(lock) {
            stats = AtMusicStats()
            tracker.resetSession()
            try {
                prefs(context).edit().remove(KEY_MONTHS).apply()
            } catch (_: Throwable) {
                // 消せなくてもメモリ上は空になっている。
            }
            // v1.8.3: 集計を消すときは、集めたジャケットのサムネイルも一緒に消す。
            AtMusicArtCache.clear(context)
            bump()
        }
    }

    // ------------------------------------------------------------------ 保存 --

    private fun prefs(context: Context) = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun statsLocked(context: Context): AtMusicStats {
        val cached = stats
        if (cached != null) return cached
        val loaded = try {
            AtMusicCodec.decode(prefs(context).getString(KEY_MONTHS, null))
        } catch (_: Throwable) {
            AtMusicStats()
        }
        stats = loaded
        return loaded
    }

    private fun maybeSave(context: Context, elapsedMs: Long, force: Boolean) {
        if (!force && elapsedMs - lastSaveAtElapsedMs < SAVE_INTERVAL_MS) return
        saveLocked(context, elapsedMs)
    }

    private fun saveLocked(context: Context, elapsedMs: Long = SystemClock.elapsedRealtime()) {
        val data = stats ?: return
        lastSaveAtElapsedMs = elapsedMs
        try {
            prefs(context).edit().putString(KEY_MONTHS, AtMusicCodec.encode(data)).apply()
        } catch (_: Throwable) {
            // 保存できなくても集計は続ける（次の保存で書き直す）。
        }
    }

    private fun bump() {
        _version.value = _version.value + 1
    }

    /** テスト用: メモリ上の集計を捨てて、次に読むときに保存から読み直す。 */
    internal fun forgetForTest() {
        synchronized(lock) {
            stats = null
            lastSaveAtElapsedMs = 0L
            tracker.resetSession()
        }
    }
}
