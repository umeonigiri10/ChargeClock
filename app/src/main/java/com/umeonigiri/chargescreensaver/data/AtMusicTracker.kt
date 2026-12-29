package com.umeonigiri.chargescreensaver.data

import java.util.Locale

/**
 * v1.8.2: 「at Music」の再生時間を数える状態機械（Android 非依存・テスト可能）。
 *
 * 参考元 `Uraaaaan/music-widget` の `MusicNowRepository` の数え方を、そのまま
 * ChargeClock へ持ち込める形に切り出したもの。要点:
 *
 *  - 再生中の曲を1秒ごとに観測し、**再生位置の差**だけを加算する。
 *  - `PlaybackState.position` は「その位置を書いた時刻（`lastPositionUpdateTime`）」と
 *    再生速度から今の位置へ進めてから比べる。Doze でティックが数十秒遅れても、
 *    その間に実際に進んだ分を数えられる（水増ししない）。
 *  - 巻き戻し（後ろへ戻した）・観測間隔から説明できない前進（シーク）は加算しない。
 *    v2.5.13: シークの許容誤差を 1.5 秒から 0.25 秒へ縮め、1 秒単位の短い早送りも
 *    通常の再生として数えないようにした（再生位置は ms 単位で、観測も状態変化の
 *    たびに即座に届くため、通常の再生のぶれは 0.25 秒に収まる）。
 *  - v2.5.12: **1再生の記録条件は「曲全体の 50% 以上を実際に聴いたら」**。
 *    シークで飛ばした分は加算しないので、実際に再生で進んだ秒数の累計
 *    （そのセッション＋持ち越し）が `duration × 50%`（秒へ切り上げ）に達した時点で1回数える。
 *  - 同じ曲を続けて聴いている間は1回だけ数える。一時停止→再開・シーク・連打・
 *    50% を超えて聴き続けても二重に数えない。
 *  - 曲の長さ（duration）が取得できない（0 以下）ときは、誤って数えないよう回数は増やさない
 *    （再生時間の集計だけは続ける）。
 *  - 1秒未満の端数は持ち越す（250ms 間隔で観測しても、たまった 1 秒を落とさない）。
 *  - v2.5.13: **月をまたぐ持ち越し**。再生時間は実際に聴いた月へ、再生回数は
 *    50% に届いた月へ 1 回だけ入れる。前月までに聴いた「次の1回までの進捗」は
 *    翌月に新しい曲の集計を作るときに引き継ぎ、前月側の進捗は 0 にして二重計上を防ぐ。
 *    1秒未満の端数も月をまたいで持ち越す。
 */
internal class AtMusicTracker {

    /** 再生状態を1回ぶん観測したもの。 */
    data class Observation(
        val title: String,
        val artist: String,
        val durationMs: Long,
        val playing: Boolean,
        /** セッションが返した生の再生位置（ms）。不明は -1。 */
        val positionMs: Long,
        /** `PlaybackState.lastPositionUpdateTime`（elapsedRealtime）。不明は -1。 */
        val positionUpdatedAtElapsedMs: Long,
        val playbackSpeed: Float,
        /** 月・日の切り替えに使う端末時刻。 */
        val nowMs: Long,
        /** 経過時間の計算に使う `SystemClock.elapsedRealtime()`。 */
        val elapsedMs: Long
    )

    /** いま数えている曲のキー（曲名｜アーティスト）。 */
    private var sessionKey: String? = null
    private var sessionTitle: String = ""
    private var sessionArtist: String = ""
    private var sessionDurationMs: Long = 0L
    private var sessionSeconds: Long = 0L
    private var sessionCounted: Boolean = false
    private var sessionPlaying: Boolean = false

    /** 前回観測した「再生位置の推定値」（ms）。-1 は未観測。 */
    private var lastPositionMs: Long = -1L
    private var lastTickAtElapsedMs: Long = 0L
    private var lastSpeed: Float = 1f

    /** 1秒未満の端数（ms）。 */
    private var pendingMs: Long = 0L

    /** 曲ごとの端数の持ち越し（曲を切り替えて戻ってきても数え直せる）。 */
    private val carryMsBySong = HashMap<String, Long>()

    /**
     * 1回ぶん観測する。[stats] を直接書き換え、何か書き換えたら true を返す
     * （呼び出し側は保存のタイミングを決める）。
     */
    fun observe(stats: AtMusicStats, observation: Observation): Boolean {
        val title = observation.title.trim()
        val artist = observation.artist.trim()
        if (title.isBlank() || artist.isBlank()) return false
        val key = songKey(title, artist)
        var changed = false

        if (sessionKey != key) {
            // 曲が変わった（または初回）。前の曲を締めてから新しいセッションを始める。
            changed = closeSession(stats, observation.nowMs, observation.elapsedMs) || changed
            startSession(stats, key, title, artist, observation.durationMs, observation.elapsedMs)
        }
        sessionTitle = title
        sessionArtist = artist
        // v2.5.12: 曲の長さは、取得できた正の値を覚えておく（0 の瞬間があっても
        //   最後に分かった長さで 50% を判定し続ける）。
        if (observation.durationMs > 0L) sessionDurationMs = observation.durationMs

        // 再生位置が取れないときは、時計の差で水増ししない。
        if (observation.positionMs < 0L) {
            if (!observation.playing) {
                sessionPlaying = false
                lastPositionMs = -1L
                lastTickAtElapsedMs = observation.elapsedMs
            }
            return changed
        }

        val positionNow = estimatedPositionMs(
            positionMs = observation.positionMs,
            positionUpdatedAtMs = observation.positionUpdatedAtElapsedMs,
            playbackSpeed = observation.playbackSpeed,
            playing = observation.playing,
            atElapsedMs = observation.elapsedMs,
            durationMs = sessionDurationMs
        )
        val deltaMs = progressDeltaMs(positionNow, observation.elapsedMs, observation.playbackSpeed)
        if (deltaMs > 0L) {
            pendingMs += deltaMs
            val deltaSeconds = pendingMs / 1000L
            if (deltaSeconds > 0L) {
                pendingMs %= 1000L
                addSeconds(
                    stats = stats,
                    title = title,
                    artist = artist,
                    durationMs = sessionDurationMs,
                    deltaSeconds = deltaSeconds,
                    nowMs = observation.nowMs
                )
                changed = true
            }
        }
        lastPositionMs = positionNow
        lastTickAtElapsedMs = observation.elapsedMs
        lastSpeed = observation.playbackSpeed
        sessionPlaying = observation.playing
        if (!observation.playing) {
            // 一時停止・停止・バッファリング中は基準を捨てる（再開後は位置の差で数える）。
            lastPositionMs = -1L
        }
        return changed
    }

    /**
     * 曲が変わった・止まったことを、セッションの消滅で知ったとき。
     * 最後に観測できた位置までを締める（それ以上は足さない）。
     */
    fun onSessionLost(stats: AtMusicStats, nowMs: Long, elapsedMs: Long): Boolean =
        closeSession(stats, nowMs, elapsedMs)

    /** いまのセッション（テスト用）。 */
    fun sessionSnapshot(): Triple<String?, Long, Boolean> =
        Triple(sessionKey, sessionSeconds, sessionCounted)

    /** テスト用: セッション状態を初期化する。 */
    fun resetSession() {
        sessionKey = null
        sessionTitle = ""
        sessionArtist = ""
        sessionDurationMs = 0L
        sessionSeconds = 0L
        sessionCounted = false
        sessionPlaying = false
        lastPositionMs = -1L
        lastSpeed = 1f
        lastTickAtElapsedMs = 0L
        pendingMs = 0L
        carryMsBySong.clear()
    }

    // ------------------------------------------------------------------ 内部 --

    private fun startSession(
        stats: AtMusicStats,
        key: String,
        title: String,
        artist: String,
        durationMs: Long,
        elapsedMs: Long
    ) {
        sessionKey = key
        sessionTitle = title
        sessionArtist = artist
        sessionDurationMs = durationMs
        sessionSeconds = 0L
        sessionCounted = false
        sessionPlaying = false
        lastPositionMs = -1L
        lastSpeed = 1f
        lastTickAtElapsedMs = elapsedMs
        pendingMs = (
            carryMsBySong[key] ?: carriedMsOf(stats, key) ?: 0L
            ).coerceIn(0L, 999L)
    }

    /**
     * セッションを締める。最後の観測から曲が変わるまでが [TRACK_TAIL_MAX_GAP_MS]
     * 以内なら、その分を前の曲にだけ足す（1秒ティックの最後の1秒を落とさない）。
     * それ以上空いているとき（Doze）は、いつ切り替わったか分からないので足さない。
     */
    private fun closeSession(stats: AtMusicStats, nowMs: Long, elapsedMs: Long): Boolean {
        val key = sessionKey
        if (!sessionPlaying || key == null || sessionTitle.isBlank()) {
            resetSessionFields(elapsedMs)
            return false
        }
        var tailMs = 0L
        if (lastPositionMs >= 0L) {
            val gap = elapsedMs - lastTickAtElapsedMs
            if (gap in 0L..TRACK_TAIL_MAX_GAP_MS) {
                val speed = lastSpeed.coerceAtLeast(1f)
                var position = lastPositionMs + (gap * speed).toLong()
                if (sessionDurationMs > 0L) position = position.coerceAtMost(sessionDurationMs)
                tailMs = (position - lastPositionMs).coerceAtLeast(0L)
            }
        }
        pendingMs += tailMs
        val deltaSeconds = pendingMs / 1000L
        pendingMs %= 1000L
        var changed = false
        if (deltaSeconds > 0L) {
            addSeconds(
                stats = stats,
                title = sessionTitle,
                artist = sessionArtist,
                durationMs = sessionDurationMs,
                deltaSeconds = deltaSeconds,
                nowMs = nowMs
            )
            changed = true
        }
        storeCarry(stats, key, pendingMs)
        resetSessionFields(elapsedMs)
        return changed
    }

    private fun resetSessionFields(elapsedMs: Long) {
        sessionKey = null
        sessionTitle = ""
        sessionArtist = ""
        sessionDurationMs = 0L
        sessionSeconds = 0L
        sessionCounted = false
        sessionPlaying = false
        lastPositionMs = -1L
        lastSpeed = 1f
        lastTickAtElapsedMs = elapsedMs
        pendingMs = 0L
    }

    /** 秒数を今月の集計へ足し、しきい値を超えたら1回として数える。 */
    private fun addSeconds(
        stats: AtMusicStats,
        title: String,
        artist: String,
        durationMs: Long,
        deltaSeconds: Long,
        nowMs: Long
    ) {
        val key = songKey(title, artist)
        val monthKey = AtMusicTime.monthKey(nowMs)
        val month = stats.months.getOrPut(monthKey) { AtMusicMonth() }
        val existing = month.songs[key]
        val song = existing ?: AtMusicSongData(title = title, artist = artist).also {
            month.songs[key] = it
        }
        // v2.5.13: 新しい月でこの曲を初めて数えるときは、前月までの「次の1回までの進捗」を
        //   引き継ぐ（前月側の進捗は 0 にするので二重には数えない）。
        //   すでにこのセッションで1回数えたあとは引き継がない。
        if (existing == null && !sessionCounted) {
            adoptPlayProgressFromPreviousMonths(stats, monthKey, key, song)
        }
        song.title = title
        song.artist = artist
        song.seconds += deltaSeconds
        val artistData = month.artists.getOrPut(artist) { AtMusicArtistData() }
        artistData.seconds += deltaSeconds
        month.seconds += deltaSeconds
        sessionSeconds += deltaSeconds

        // v2.5.12: 1再生は「曲全体の 50% 以上を実際に聴いたら」。曲の長さが不明な
        //   ときは threshold が null になり、回数は増やさない（誤カウント防止）。
        val threshold = playThresholdSeconds(durationMs)
        if (!sessionCounted) {
            // 曲の途中でアプリが落ちたり、別の曲をはさんで戻ってきたりしても、
            // 聴いた秒数を消さないよう「あと何秒で1回か」を曲ごとに持ち越す。
            song.pending += deltaSeconds
            if (threshold != null && (sessionSeconds >= threshold || song.pending >= threshold)) {
                sessionCounted = true
                clearPendingAcrossMonths(stats, key)
                song.plays += 1
                artistData.plays += 1
                month.plays += 1
            }
        } else {
            // すでにこのセッションで1回数えた。50% を超えて聴き続けても二重に数えず、
            // その分を次の再生の進捗（持ち越し）にも積まない。
            clearPendingAcrossMonths(stats, key)
        }
        month.lastActiveAt = nowMs
        // v2.5.13: 1秒未満の端数は月をまたいでも同じ値を見るよう、全月の曲へ揃える
        //   （以前は今月の曲にしか書かず、古い月の残り値が優先されて端数が消えていた）。
        storeCarry(stats, key, pendingMs % 1000L)

        // 直近7日のグラフ用に、日ごとの秒数も残す（古い日は落とす）。
        val dayKey = AtMusicTime.dayKey(nowMs)
        month.days[dayKey] = (month.days[dayKey] ?: 0L) + deltaSeconds
        while (month.days.size > DAY_HISTORY_LIMIT) {
            val oldest = month.days.keys.minOrNull() ?: break
            month.days.remove(oldest)
        }
    }

    /**
     * 前の月までにこの曲へ貯まった「次の1回までの進捗（秒）」を、新しい月の曲へ引き継ぐ。
     *
     * 引き継ぎ元（いちばん新しい月のもの）以外の月の進捗は 0 にする。こうしないと、
     * 月をまたいで同じ曲を聴いたときに前月と今月の両方の進捗が足し合わされて
     * 二重に1回と数えられてしまう。
     */
    private fun adoptPlayProgressFromPreviousMonths(
        stats: AtMusicStats,
        monthKey: String,
        key: String,
        song: AtMusicSongData
    ) {
        var carried = 0L
        var carriedFrom: String? = null
        for ((otherKey, month) in stats.months) {
            if (otherKey == monthKey) continue
            val other = month.songs[key] ?: continue
            if (other.pending > 0L) {
                if (carriedFrom == null || otherKey > carriedFrom) {
                    carried = other.pending
                    carriedFrom = otherKey
                }
                other.pending = 0L
            }
        }
        if (carried > 0L) song.pending = carried
    }

    /** その曲の「次の1回までの進捗」を、すべての月で 0 にする。 */
    private fun clearPendingAcrossMonths(stats: AtMusicStats, key: String) {
        for (month in stats.months.values) {
            month.songs[key]?.pending = 0L
        }
    }

    /**
     * その曲の1秒未満の端数（ms）。保存が無ければ null。
     *
     * v2.5.13: いちばん新しい月の曲の値を見る（以前は挿入順の最初＝いちばん古い月の
     *   値を返していたため、その月の値が更新されないまま残ると端数が引き継がれなかった）。
     */
    private fun carriedMsOf(stats: AtMusicStats, key: String): Long? =
        stats.months.values.lastOrNull { it.songs[key] != null }?.songs?.get(key)?.carryMs

    private fun storeCarry(stats: AtMusicStats, key: String, carryMs: Long) {
        val safe = carryMs.coerceIn(0L, 999L)
        carryMsBySong[key] = safe
        for (month in stats.months.values) {
            month.songs[key]?.carryMs = safe
        }
    }

    /**
     * 観測した再生位置を、いまの位置まで進める。再生中はセッションが位置を書いた
     * 時刻からの経過×速度だけ進める（位置を数秒更新しなくても取りこぼさない）。
     * 一時停止・バッファリング中は報告された位置をそのまま使う（勝手に進めない）。
     */
    fun estimatedPositionMs(
        positionMs: Long,
        positionUpdatedAtMs: Long,
        playbackSpeed: Float,
        playing: Boolean,
        atElapsedMs: Long,
        durationMs: Long = 0L
    ): Long {
        if (!playing) return positionMs
        if (positionMs < 0L) return -1L
        val base = positionMs.coerceAtLeast(0L)
        val speed = playbackSpeed.coerceAtLeast(0f)
        val progressed = if (positionUpdatedAtMs > 0L && positionUpdatedAtMs <= atElapsedMs) {
            base + ((atElapsedMs - positionUpdatedAtMs) * speed).toLong()
        } else {
            base
        }
        return if (durationMs > 0L) progressed.coerceAtMost(durationMs) else progressed
    }

    /**
     * 前回の観測から今回までに「実際に再生で進んだ」ミリ秒。
     * 観測間隔から進みうる最大量（間隔×速度＋[SEEK_TOLERANCE_MS]）を超える前進は
     * シークとして足さない。巻き戻しも足さない（基準だけ合わせ直す）。
     *
     * v2.5.13: 許容誤差を 1.5 秒 → 0.25 秒に縮めた。前は 1 秒ティックの間に 1.5 秒までの
     *   早送りが「通常の再生」に紛れて加算されていた。再生位置は ms 単位で届き、
     *   観測は状態が変わるたびに即座に来るので、通常の再生とのずれは 0.25 秒に収まる。
     */
    fun progressDeltaMs(positionMs: Long, atElapsedMs: Long, speed: Float): Long {
        val previous = lastPositionMs
        if (previous < 0L) return 0L
        val gap = (atElapsedMs - lastTickAtElapsedMs).coerceAtLeast(0L)
        val delta = positionMs - previous
        if (delta <= 0L) return 0L
        val fastest = maxOf(speed, lastSpeed, 1f)
        val maxAllowed = (gap * fastest).toLong() + SEEK_TOLERANCE_MS
        if (delta > maxAllowed) return 0L
        return delta
    }

    companion object {

        /** 1再生として数える、曲全体に対する再生時間の割合（%）。v2.5.12: 50%。 */
        const val PLAY_THRESHOLD_PERCENT = 50L

        /** 日ごとの秒数をどれだけ残すか（直近7日を見るので余裕を持たせる）。 */
        const val DAY_HISTORY_LIMIT = 40

        /**
         * シーク（前へ飛ばした）とみなす余裕（ミリ秒）。
         * v2.5.13: 1,500 → 250。短い早送りも通常の再生として数えないため。
         */
        const val SEEK_TOLERANCE_MS = 250L

        /** 巻き戻し（後ろへ戻した）とみなす余裕（ミリ秒）。 */
        const val REWIND_TOLERANCE_MS = 1_000L

        /** 曲の切り替えで、前の曲に端数を足してよい観測間隔の上限（ミリ秒）。 */
        const val TRACK_TAIL_MAX_GAP_MS = 2_500L

        /** 曲を区別するキー（曲名とアーティスト名。大文字小文字・前後の空白は無視）。 */
        fun songKey(title: String, artist: String): String =
            title.trim().lowercase(Locale.ROOT) + "\u0001" + artist.trim().lowercase(Locale.ROOT)

        /**
         * 1再生と数えるまでの再生秒数（v2.5.12）。曲の長さの 50% を秒へ切り上げた値
         * （最低1秒）。4分の曲なら120秒、30秒の曲なら15秒。
         *
         * 曲の長さが取得できない（0 以下）ときは null を返す。その場合は回数を数えない
         * （全体の 50% が分からないので、誤って「1再生」にしない）。
         */
        fun playThresholdSeconds(durationMs: Long): Long? {
            if (durationMs <= 0L) return null
            val halfMs = durationMs * PLAY_THRESHOLD_PERCENT / 100L
            return maxOf(1L, (halfMs + 999L) / 1000L)
        }
    }
}
