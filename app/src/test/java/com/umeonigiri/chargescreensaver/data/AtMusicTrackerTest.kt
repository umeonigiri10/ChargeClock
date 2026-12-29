package com.umeonigiri.chargescreensaver.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

/**
 * v1.8.2: 「at Music」の再生時間・再生回数の数え方。
 *
 * v2.5.12 から **1再生の記録条件は「曲全体の 50% 以上を実際に聴いたら」**。
 * シークで飛ばした分は数えず、実際に再生で進んだ秒数の累計で判定する。
 * ここでは 50% のしきい値、シーク・巻き戻しの除外、二重カウント防止、
 * 曲の長さが不明なときの扱い、月替わり・持ち越しを確かめる。
 */
class AtMusicTrackerTest {

    private val tracker = AtMusicTracker()

    /** 2026-12-12 12:00:00（端末のタイムゾーン）を起点にする。 */
    private val baseNowMs: Long = Calendar.getInstance().apply {
        set(2026, Calendar.DECEMBER, 12, 12, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun observe(
        stats: AtMusicStats,
        positionMs: Long,
        atElapsedMs: Long,
        playing: Boolean = true,
        durationMs: Long = 240_000L,
        nowMs: Long = baseNowMs + atElapsedMs,
        title: String = "夜明けのテスト曲",
        artist: String = "Aozora Band",
        updatedAtMs: Long = atElapsedMs,
        speed: Float = 1f
    ): Boolean = tracker.observe(
        stats,
        AtMusicTracker.Observation(
            title = title,
            artist = artist,
            durationMs = durationMs,
            playing = playing,
            positionMs = positionMs,
            positionUpdatedAtElapsedMs = updatedAtMs,
            playbackSpeed = speed,
            nowMs = nowMs,
            elapsedMs = atElapsedMs
        )
    )

    /** 1秒おきに、位置を1秒ずつ進めて観測する（実際の再生と同じ）。 */
    private fun play(
        stats: AtMusicStats,
        fromElapsedMs: Long,
        seconds: Int,
        startPositionMs: Long = fromElapsedMs,
        durationMs: Long = 240_000L,
        title: String = "夜明けのテスト曲",
        artist: String = "Aozora Band",
        nowMsAt: (Long) -> Long = { baseNowMs + it }
    ): Long {
        var elapsed = fromElapsedMs
        for (i in 1..seconds) {
            elapsed += 1_000L
            observe(
                stats = stats,
                positionMs = startPositionMs + i * 1_000L,
                atElapsedMs = elapsed,
                durationMs = durationMs,
                title = title,
                artist = artist,
                nowMs = nowMsAt(elapsed)
            )
        }
        return elapsed
    }

    private fun monthPlays(stats: AtMusicStats): Int =
        stats.months.getValue(AtMusicTime.monthKey(baseNowMs)).plays

    @Test
    fun `49パーセントでは数えず50パーセントぴったりで1回として数える`() {
        val stats = AtMusicStats()
        // 4分の曲 → 50% は 120 秒
        observe(stats, positionMs = 0L, atElapsedMs = 0L)
        play(stats, fromElapsedMs = 0L, seconds = 119)
        val month = stats.months.getValue(AtMusicTime.monthKey(baseNowMs))
        assertEquals(119L, month.seconds)
        assertEquals(0, month.plays)

        play(stats, fromElapsedMs = 119_000L, seconds = 1)
        assertEquals(120L, month.seconds)
        assertEquals(1, month.plays)
        assertEquals(1, month.songs.values.first().plays)
        assertEquals(1, month.artists.getValue("Aozora Band").plays)
    }

    @Test
    fun `15秒を超えて聴いても50パーセント未満なら回数は増えない`() {
        val stats = AtMusicStats()
        observe(stats, positionMs = 0L, atElapsedMs = 0L)
        play(stats, fromElapsedMs = 0L, seconds = 60)
        val month = stats.months.getValue(AtMusicTime.monthKey(baseNowMs))
        assertEquals(60L, month.seconds)
        assertEquals(0, month.plays)
    }

    @Test
    fun `短い曲は曲の長さの50パーセントで1回`() {
        val stats = AtMusicStats()
        // 30秒の曲 → 15秒で1回
        observe(stats, positionMs = 0L, atElapsedMs = 0L, durationMs = 30_000L)
        play(stats, fromElapsedMs = 0L, seconds = 14, durationMs = 30_000L)
        assertEquals(0, monthPlays(stats))
        play(stats, fromElapsedMs = 14_000L, seconds = 1, durationMs = 30_000L)
        assertEquals(1, monthPlays(stats))
    }

    @Test
    fun `しきい値は曲の長さの50パーセントを切り上げた秒数で長さ不明はnull`() {
        assertEquals(50L, AtMusicTracker.PLAY_THRESHOLD_PERCENT)
        assertEquals(120L, AtMusicTracker.playThresholdSeconds(240_000L))
        assertEquals(15L, AtMusicTracker.playThresholdSeconds(30_000L))
        assertEquals(5L, AtMusicTracker.playThresholdSeconds(10_000L))
        // 奇数ミリ秒は切り上げ（241秒の曲 → 120.5秒 → 121秒）
        assertEquals(121L, AtMusicTracker.playThresholdSeconds(241_000L))
        // 3秒の曲 → 1.5秒 → 2秒
        assertEquals(2L, AtMusicTracker.playThresholdSeconds(3_000L))
        // 極端に短い曲でも最低1秒
        assertEquals(1L, AtMusicTracker.playThresholdSeconds(1_000L))
        // 曲の長さが不明・0以下なら回数を数えない（null）
        assertNull(AtMusicTracker.playThresholdSeconds(0L))
        assertNull(AtMusicTracker.playThresholdSeconds(-1L))
    }

    @Test
    fun `前に飛ばしたシークは50パーセントの判定に含めない`() {
        val stats = AtMusicStats()
        observe(stats, positionMs = 0L, atElapsedMs = 0L)
        // 0〜30秒（30秒ぶん聴いた）
        var elapsed = play(stats, fromElapsedMs = 0L, seconds = 30)
        // 100秒地点へ飛ばす（飛ばした70秒は数えない）
        elapsed += 1_000L
        observe(stats, positionMs = 101_000L, atElapsedMs = elapsed)
        // 飛ばした先から30秒聴いても、実際に聴いたのは 30 + 30 = 60 秒（< 120 秒）
        elapsed = play(stats, fromElapsedMs = elapsed, seconds = 30, startPositionMs = 101_000L)
        val month = stats.months.getValue(AtMusicTime.monthKey(baseNowMs))
        assertEquals(60L, month.seconds)
        assertEquals(0, month.plays)
        // さらに60秒聴いて、実際の累計 120 秒（50%）で1回
        play(stats, fromElapsedMs = elapsed, seconds = 60, startPositionMs = 131_000L)
        assertEquals(120L, month.seconds)
        assertEquals(1, month.plays)
    }

    @Test
    fun `シークで残りだけ聴いても50パーセントに満たなければ数えない`() {
        val stats = AtMusicStats()
        // 4分の曲のうち、30秒聴いてから残り30秒だけ聴く（実際は60秒＝25%）
        observe(stats, positionMs = 0L, atElapsedMs = 0L)
        var elapsed = play(stats, fromElapsedMs = 0L, seconds = 30)
        elapsed += 1_000L
        observe(stats, positionMs = 181_000L, atElapsedMs = elapsed) // 150秒飛ばす
        play(stats, fromElapsedMs = elapsed, seconds = 30, startPositionMs = 181_000L)
        val month = stats.months.getValue(AtMusicTime.monthKey(baseNowMs))
        assertEquals(60L, month.seconds)
        assertEquals(0, month.plays)
    }

    @Test
    fun `巻き戻して聴き直した分も実際に聴いた累計として数える`() {
        val stats = AtMusicStats()
        observe(stats, positionMs = 0L, atElapsedMs = 0L)
        // 0〜60秒
        var elapsed = play(stats, fromElapsedMs = 0L, seconds = 60)
        // 先頭へ戻す（巻き戻しは加算せず、基準だけ戻す）
        elapsed += 1_000L
        observe(stats, positionMs = 1_000L, atElapsedMs = elapsed)
        var month = stats.months.getValue(AtMusicTime.monthKey(baseNowMs))
        assertEquals(60L, month.seconds)
        assertEquals(0, month.plays)
        // もう一度 60 秒聴く → 実際の累計 120 秒（50%）で1回
        play(stats, fromElapsedMs = elapsed, seconds = 60, startPositionMs = 1_000L)
        month = stats.months.getValue(AtMusicTime.monthKey(baseNowMs))
        assertEquals(120L, month.seconds)
        assertEquals(1, month.plays)
    }

    @Test
    fun `50パーセントを超えて聴き続けても1回のまま`() {
        val stats = AtMusicStats()
        observe(stats, positionMs = 0L, atElapsedMs = 0L)
        // 4分の曲を最後まで（240秒）聴く
        play(stats, fromElapsedMs = 0L, seconds = 240)
        val month = stats.months.getValue(AtMusicTime.monthKey(baseNowMs))
        assertEquals(240L, month.seconds)
        assertEquals(1, month.plays)
        // 50% を超えたぶんは次の再生の進捗として持ち越さない
        assertEquals(0L, month.songs.values.first().pending)
    }

    @Test
    fun `一度数えた曲は別の曲をはさんで戻っても次の50パーセントを聴くまで数えない`() {
        val stats = AtMusicStats()
        observe(stats, positionMs = 0L, atElapsedMs = 0L, title = "A", artist = "X")
        // A を最後まで聴く（240秒）→ 1回。超過分は持ち越さない
        var elapsed = play(stats, fromElapsedMs = 0L, seconds = 240, title = "A", artist = "X")
        assertEquals(1, monthPlays(stats))

        // 別の曲 B を一瞬観測してから
        observe(stats, positionMs = 0L, atElapsedMs = elapsed, title = "B", artist = "Y")
        // A にもどって頭から 119 秒 → まだ 1 回のまま
        observe(stats, positionMs = 0L, atElapsedMs = elapsed, title = "A", artist = "X")
        elapsed = play(
            stats,
            fromElapsedMs = elapsed,
            seconds = 119,
            startPositionMs = 0L,
            title = "A",
            artist = "X"
        )
        assertEquals(1, monthPlays(stats))
        // 120 秒目で 2 回目
        play(
            stats,
            fromElapsedMs = elapsed,
            seconds = 1,
            startPositionMs = 119_000L,
            title = "A",
            artist = "X"
        )
        assertEquals(2, monthPlays(stats))
    }

    @Test
    fun `曲の長さが分からないときは回数を数えず再生時間だけ残す`() {
        val stats = AtMusicStats()
        observe(stats, positionMs = 0L, atElapsedMs = 0L, durationMs = 0L)
        // 長さ不明のまま 300 秒聴いても回数は 0
        play(stats, fromElapsedMs = 0L, seconds = 300, durationMs = 0L)
        val month = stats.months.getValue(AtMusicTime.monthKey(baseNowMs))
        assertEquals(300L, month.seconds)
        assertEquals(0, month.plays)
    }

    @Test
    fun `途中で曲の長さが分かったら50パーセントの判定を始める`() {
        val stats = AtMusicStats()
        observe(stats, positionMs = 0L, atElapsedMs = 0L, durationMs = 0L)
        var elapsed = play(stats, fromElapsedMs = 0L, seconds = 60, durationMs = 0L)
        assertEquals(0, monthPlays(stats))
        // 曲の長さ 240 秒と分かった → 60 秒時点はまだ 25%
        elapsed = play(stats, fromElapsedMs = elapsed, seconds = 59, startPositionMs = 60_000L, durationMs = 240_000L)
        assertEquals(0, monthPlays(stats))
        // 120 秒（50%）で1回
        play(stats, fromElapsedMs = elapsed, seconds = 1, startPositionMs = 119_000L, durationMs = 240_000L)
        assertEquals(1, monthPlays(stats))
    }

    @Test
    fun `別の曲をはさんでも50パーセントまでの聴取は持ち越す`() {
        val stats = AtMusicStats()
        // 20秒の曲（しきい値 10 秒）
        observe(stats, positionMs = 0L, atElapsedMs = 0L, durationMs = 20_000L, title = "A", artist = "X")
        var elapsed = play(stats, fromElapsedMs = 0L, seconds = 6, durationMs = 20_000L, title = "A", artist = "X")
        // 別の曲 B へ切り替えてすぐ戻る
        observe(stats, positionMs = 0L, atElapsedMs = elapsed, durationMs = 20_000L, title = "B", artist = "Y")
        observe(stats, positionMs = 0L, atElapsedMs = elapsed, durationMs = 20_000L, title = "A", artist = "X")
        // 戻ってきて 3 秒（累計 9 秒）→ まだ数えない
        elapsed = play(
            stats,
            fromElapsedMs = elapsed,
            seconds = 3,
            startPositionMs = 0L,
            durationMs = 20_000L,
            title = "A",
            artist = "X"
        )
        assertEquals(0, monthPlays(stats))
        // もう 1 秒で累計 10 秒（50%）→ 1回
        play(
            stats,
            fromElapsedMs = elapsed,
            seconds = 1,
            startPositionMs = 3_000L,
            durationMs = 20_000L,
            title = "A",
            artist = "X"
        )
        assertEquals(1, monthPlays(stats))
    }

    @Test
    fun `一時停止して再開しても同じ曲は1回だけ`() {
        val stats = AtMusicStats()
        // 30秒の曲（しきい値 15 秒）
        observe(stats, positionMs = 0L, atElapsedMs = 0L, durationMs = 30_000L)
        var elapsed = play(stats, fromElapsedMs = 0L, seconds = 10, durationMs = 30_000L)
        // 一時停止（同じ位置で止まる）
        elapsed += 1_000L
        observe(stats, positionMs = 10_000L, atElapsedMs = elapsed, playing = false, durationMs = 30_000L)
        // 30秒休んでから再開（位置は進んでいない）
        elapsed += 30_000L
        observe(stats, positionMs = 10_000L, atElapsedMs = elapsed, playing = false, durationMs = 30_000L)
        // 再開（11秒地点）→ そこから5秒進んだ 16 秒地点で累計15秒（50%）→ 1回
        elapsed += 1_000L
        observe(stats, positionMs = 11_000L, atElapsedMs = elapsed, durationMs = 30_000L)
        for (i in 2..6) {
            elapsed += 1_000L
            observe(stats, positionMs = 10_000L + i * 1_000L, atElapsedMs = elapsed, durationMs = 30_000L)
        }
        val month = stats.months.getValue(AtMusicTime.monthKey(baseNowMs))
        assertEquals(15L, month.seconds)
        assertEquals(1, month.plays)
    }

    @Test
    fun `曲を変えても回数は曲ごとに数える`() {
        val stats = AtMusicStats()
        // 20秒の曲（しきい値 10 秒）
        observe(stats, positionMs = 0L, atElapsedMs = 0L, durationMs = 20_000L, title = "A", artist = "X")
        var elapsed = play(
            stats,
            fromElapsedMs = 0L,
            seconds = 10,
            durationMs = 20_000L,
            title = "A",
            artist = "X"
        )
        observe(stats, positionMs = 0L, atElapsedMs = elapsed, durationMs = 20_000L, title = "B", artist = "Y")
        // 曲の切り替え直後の1ティックは基準合わせなので、2曲目は11秒で10秒ぶん数える
        play(
            stats,
            fromElapsedMs = elapsed,
            seconds = 11,
            startPositionMs = 0L,
            durationMs = 20_000L,
            title = "B",
            artist = "Y"
        )
        val month = stats.months.getValue(AtMusicTime.monthKey(baseNowMs))
        assertEquals(21L, month.seconds)
        assertEquals(2, month.plays)
        assertEquals(2, month.songs.size)
        assertEquals(1, month.artists.getValue("X").plays)
        assertEquals(1, month.artists.getValue("Y").plays)
    }

    @Test
    fun `月が変わっても過去の月を消さず、それぞれに足す`() {
        val stats = AtMusicStats()
        val endOfYear = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 31, 23, 59, 50)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        // 23:59:50 から20秒再生（年をまたぐ）。30秒の曲（しきい値 15 秒）
        var elapsed = 0L
        var expectedDecember = 0L
        var expectedJanuary = 0L
        val decemberKey = AtMusicTime.monthKey(endOfYear)
        for (i in 1..20) {
            if (AtMusicTime.monthKey(endOfYear + i * 1_000L) == decemberKey) expectedDecember++
            else expectedJanuary++
        }
        observe(stats, positionMs = 0L, atElapsedMs = 0L, nowMs = endOfYear, durationMs = 30_000L)
        for (i in 1..20) {
            elapsed += 1_000L
            observe(
                stats = stats,
                positionMs = i * 1_000L,
                atElapsedMs = elapsed,
                nowMs = endOfYear + i * 1_000L,
                durationMs = 30_000L
            )
        }
        val december = stats.months.getValue(decemberKey)
        val january = stats.months.getValue(AtMusicTime.monthKey(endOfYear + 20_000L))
        assertEquals(expectedDecember, december.seconds)
        assertEquals(expectedJanuary, january.seconds)
        assertEquals(20L, december.seconds + january.seconds)
        // 回数は、50%（15秒）に届いた側の月に1回だけ入る（20秒中15秒目は年明け）
        assertEquals(1, december.plays + january.plays)
        assertEquals(1, january.plays)
    }

    @Test
    fun `日別の履歴を残す`() {
        val stats = AtMusicStats()
        observe(stats, positionMs = 0L, atElapsedMs = 0L)
        play(stats, fromElapsedMs = 0L, seconds = 10)
        val month = stats.months.getValue(AtMusicTime.monthKey(baseNowMs))
        assertEquals(10L, month.days.getValue(AtMusicTime.dayKey(baseNowMs)))
    }

    @Test
    fun `曲名かアーティストが空なら数えない`() {
        val stats = AtMusicStats()
        val changed = observe(stats, positionMs = 0L, atElapsedMs = 0L, artist = "  ")
        assertFalse(changed)
        assertTrue(stats.isEmpty())
    }

    @Test
    fun `セッションが消えたら最後の端数を足して締める`() {
        val stats = AtMusicStats()
        observe(stats, positionMs = 0L, atElapsedMs = 0L)
        var elapsed = play(stats, fromElapsedMs = 0L, seconds = 3)
        // 最後のティックから0.6秒後にセッションが消える（端数を持ち越す）
        elapsed += 600L
        tracker.onSessionLost(stats, nowMs = baseNowMs + elapsed, elapsedMs = elapsed)
        val month = stats.months.getValue(AtMusicTime.monthKey(baseNowMs))
        // 3秒 + 0.6秒 → 3秒（1秒未満は切り捨て）、端数は次のセッションへ
        assertEquals(3L, month.seconds)
        assertEquals(600L, month.songs.values.first().carryMs)
    }

    @Test
    fun `同じ曲に戻ったときは1秒未満の端数から数え直す`() {
        val stats = AtMusicStats()
        observe(stats, positionMs = 0L, atElapsedMs = 0L)
        var elapsed = play(stats, fromElapsedMs = 0L, seconds = 1)
        // 0.7秒ぶん余分に進んだところで別の曲へ
        elapsed += 700L
        observe(stats, positionMs = 1_700L, atElapsedMs = elapsed)
        observe(stats, positionMs = 0L, atElapsedMs = elapsed, title = "別の曲", artist = "Z")
        // 元の曲へ戻る（端数 0.7 秒が持ち越されている）
        observe(stats, positionMs = 1_700L, atElapsedMs = elapsed, title = "夜明けのテスト曲", artist = "Aozora Band")
        elapsed += 300L
        observe(stats, positionMs = 2_000L, atElapsedMs = elapsed)
        val month = stats.months.getValue(AtMusicTime.monthKey(baseNowMs))
        // 1.7秒 → 1秒。戻ってきて0.3秒 → 合わせて2秒
        assertEquals(2L, month.seconds)
    }

    // --------------------------------------------- v2.5.13: 月をまたぐ持ち越し

    private fun dec31At235900(): Long = Calendar.getInstance().apply {
        set(2026, Calendar.DECEMBER, 31, 23, 59, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun jan1At000010(): Long = Calendar.getInstance().apply {
        set(2027, Calendar.JANUARY, 1, 0, 0, 10)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    @Test
    fun `年をまたいでセッションが切れても50パーセントの進捗を翌月へ引き継ぐ`() {
        val stats = AtMusicStats()
        val decStart = dec31At235900()
        val janStart = jan1At000010()
        val decKey = AtMusicTime.monthKey(decStart)
        val janKey = AtMusicTime.monthKey(janStart)
        val key = AtMusicTracker.songKey("A", "X")

        // 30秒の曲（50% は 15 秒）。
        var elapsed = 0L
        observe(stats, positionMs = 0L, atElapsedMs = 0L, nowMs = decStart, durationMs = 30_000L, title = "A", artist = "X")
        // 12月31日に 10 秒聴く。
        for (i in 1..10) {
            elapsed += 1_000L
            observe(
                stats = stats,
                positionMs = i * 1_000L,
                atElapsedMs = elapsed,
                nowMs = decStart + i * 1_000L,
                durationMs = 30_000L,
                title = "A",
                artist = "X"
            )
        }
        // 再生途中でセッション終了（アプリが閉じた・曲が消えた）。
        elapsed += 500L
        tracker.onSessionLost(stats, nowMs = decStart + elapsed, elapsedMs = elapsed)

        val december = stats.months.getValue(decKey)
        assertEquals("12月に聴いた10秒は12月へ", 10L, december.seconds)
        assertEquals("50%未満なので回数はまだ0", 0, december.plays)
        assertEquals("次の1回までの進捗は10秒", 10L, december.songs.getValue(key).pending)

        // 1月1日、同じ曲をもう一度（頭から）。まず 4 秒（累計 14 秒 < 15 秒）。
        elapsed += 5_000L
        val janElapsed0 = elapsed
        val janNow: (Long) -> Long = { janStart + (it - janElapsed0) }
        observe(
            stats = stats,
            positionMs = 0L,
            atElapsedMs = elapsed,
            nowMs = janNow(elapsed),
            durationMs = 30_000L,
            title = "A",
            artist = "X"
        )
        elapsed = play(
            stats = stats,
            fromElapsedMs = elapsed,
            seconds = 4,
            startPositionMs = 0L,
            durationMs = 30_000L,
            title = "A",
            artist = "X",
            nowMsAt = janNow
        )
        val january = stats.months.getValue(janKey)
        assertEquals(4L, january.seconds)
        assertEquals("4 + 10 = 14 秒ではまだ数えない", 0, january.plays)
        assertEquals(14L, january.songs.getValue(key).pending)
        assertEquals("前月の進捗は引き継ぎ済みで0（二重に数えない）", 0L, december.songs.getValue(key).pending)

        // もう 1 秒で累計 15 秒 → 1月に1回だけ数える。
        elapsed = play(
            stats = stats,
            fromElapsedMs = elapsed,
            seconds = 1,
            startPositionMs = 4_000L,
            durationMs = 30_000L,
            title = "A",
            artist = "X",
            nowMsAt = janNow
        )
        assertEquals("回数は1月側に1回", 1, january.plays)
        assertEquals("12月の回数は0のまま", 0, december.plays)
        assertEquals("12月の秒数は消えない", 10L, december.seconds)
        assertEquals("1月の秒数は5秒", 5L, january.seconds)
        assertEquals(0L, january.songs.getValue(key).pending)
        assertEquals(0L, december.songs.getValue(key).pending)

        // 同じセッションで50%を超えて聴き続けても二重に数えない。
        elapsed = play(
            stats = stats,
            fromElapsedMs = elapsed,
            seconds = 5,
            startPositionMs = 5_000L,
            durationMs = 30_000L,
            title = "A",
            artist = "X",
            nowMsAt = janNow
        )
        assertEquals(1, january.plays)
        assertEquals(10L, january.seconds)
        elapsed += 500L
        tracker.onSessionLost(stats, nowMs = janNow(elapsed), elapsedMs = elapsed)

        // 新しいセッションで 14 秒 → まだ1回のまま、15 秒目で2回目。
        elapsed += 5_000L
        val janElapsed1 = elapsed
        val janNow2: (Long) -> Long = { janStart + (it - janElapsed1) }
        observe(
            stats = stats,
            positionMs = 0L,
            atElapsedMs = elapsed,
            nowMs = janNow2(elapsed),
            durationMs = 30_000L,
            title = "A",
            artist = "X"
        )
        elapsed = play(
            stats = stats,
            fromElapsedMs = elapsed,
            seconds = 14,
            startPositionMs = 0L,
            durationMs = 30_000L,
            title = "A",
            artist = "X",
            nowMsAt = janNow2
        )
        assertEquals("前月の進捗の残りで余分に数えない", 1, january.plays)
        play(
            stats = stats,
            fromElapsedMs = elapsed,
            seconds = 1,
            startPositionMs = 14_000L,
            durationMs = 30_000L,
            title = "A",
            artist = "X",
            nowMsAt = janNow2
        )
        assertEquals(2, january.plays)
    }

    @Test
    fun `前月に1回数えた曲は翌月の14秒では数えず15秒で次の1回になる`() {
        val stats = AtMusicStats()
        val decStart = dec31At235900()
        val janStart = jan1At000010()
        val decKey = AtMusicTime.monthKey(decStart)
        val janKey = AtMusicTime.monthKey(janStart)
        val key = AtMusicTracker.songKey("A", "X")

        var elapsed = 0L
        observe(stats, positionMs = 0L, atElapsedMs = 0L, nowMs = decStart, durationMs = 30_000L, title = "A", artist = "X")
        // 12月に16秒（15秒で1回、超えた分は持ち越さない）。
        elapsed = play(
            stats = stats,
            fromElapsedMs = 0L,
            seconds = 16,
            startPositionMs = 0L,
            durationMs = 30_000L,
            title = "A",
            artist = "X",
            nowMsAt = { decStart + it }
        )
        val december = stats.months.getValue(decKey)
        assertEquals(16L, december.seconds)
        assertEquals(1, december.plays)
        assertEquals(0L, december.songs.getValue(key).pending)
        elapsed += 500L
        tracker.onSessionLost(stats, nowMs = decStart + elapsed, elapsedMs = elapsed)

        // 1月に14秒 → 数えず、15秒で次の1回。
        elapsed += 5_000L
        val janElapsed0 = elapsed
        val janNow: (Long) -> Long = { janStart + (it - janElapsed0) }
        observe(
            stats = stats,
            positionMs = 0L,
            atElapsedMs = elapsed,
            nowMs = janNow(elapsed),
            durationMs = 30_000L,
            title = "A",
            artist = "X"
        )
        elapsed = play(
            stats = stats,
            fromElapsedMs = elapsed,
            seconds = 14,
            startPositionMs = 0L,
            durationMs = 30_000L,
            title = "A",
            artist = "X",
            nowMsAt = janNow
        )
        val january = stats.months.getValue(janKey)
        assertEquals("12月の1回は消えない", 1, december.plays)
        assertEquals("1月はまだ0回", 0, january.plays)
        assertEquals("12月の秒数は16秒のまま", 16L, december.seconds)
        assertEquals("1月は14秒", 14L, january.seconds)
        play(
            stats = stats,
            fromElapsedMs = elapsed,
            seconds = 1,
            startPositionMs = 14_000L,
            durationMs = 30_000L,
            title = "A",
            artist = "X",
            nowMsAt = janNow
        )
        assertEquals("1月に1回", 1, january.plays)
        assertEquals("合計は2回（二重計上なし）", 2, december.plays + january.plays)
    }

    @Test
    fun `月をまたいでも1秒未満の端数を持ち越し、古い月の残り値に食われない`() {
        val stats = AtMusicStats()
        val decStart = dec31At235900()
        val janStart = jan1At000010()
        val janKey = AtMusicTime.monthKey(janStart)
        val key = AtMusicTracker.songKey("A", "X")
        val duration = 30_000L

        // 12月: 1.7秒まで聴いて終了 → 1秒と端数0.8秒（セッション終了の0.1秒も足す）。
        var elapsed = 0L
        observe(stats, positionMs = 0L, atElapsedMs = 0L, nowMs = decStart, durationMs = duration, title = "A", artist = "X")
        elapsed += 1_000L
        observe(stats, positionMs = 1_000L, atElapsedMs = elapsed, nowMs = decStart + elapsed, durationMs = duration, title = "A", artist = "X")
        elapsed += 700L
        observe(stats, positionMs = 1_700L, atElapsedMs = elapsed, nowMs = decStart + elapsed, durationMs = duration, title = "A", artist = "X")
        elapsed += 100L
        tracker.onSessionLost(stats, nowMs = decStart + elapsed, elapsedMs = elapsed)
        val december = stats.months.getValue(AtMusicTime.monthKey(decStart))
        assertEquals(1L, december.seconds)
        assertEquals(800L, december.songs.getValue(key).carryMs)

        // 1月: 0.3秒進むと端数 0.8 + 0.3 = 1.1 秒 → 1秒入る。残りは 0.1 秒。
        elapsed = 10_000L
        var janElapsed = elapsed
        val janNow: (Long) -> Long = { janStart + (it - janElapsed) }
        observe(stats, positionMs = 0L, atElapsedMs = elapsed, nowMs = janNow(elapsed), durationMs = duration, title = "A", artist = "X")
        elapsed += 300L
        observe(stats, positionMs = 300L, atElapsedMs = elapsed, nowMs = janNow(elapsed), durationMs = duration, title = "A", artist = "X")
        val january = stats.months.getValue(janKey)
        assertEquals(1L, january.seconds)
        assertEquals(100L, january.songs.getValue(key).carryMs)
        assertEquals("端数は古い月にも同じ値で揃う", 100L, december.songs.getValue(key).carryMs)

        // アプリを再起動した想定（メモリ上の端数を持ち越さない）。
        tracker.resetSession()
        elapsed += 1_000L
        janElapsed = elapsed
        val janNow2: (Long) -> Long = { janStart + (it - janElapsed) }
        observe(stats, positionMs = 0L, atElapsedMs = elapsed, nowMs = janNow2(elapsed), durationMs = duration, title = "A", artist = "X")
        elapsed += 200L
        observe(stats, positionMs = 200L, atElapsedMs = elapsed, nowMs = janNow2(elapsed), durationMs = duration, title = "A", artist = "X")
        // 端数 0.1 秒 + 0.2 秒 = 0.3 秒 → まだ1秒に満たない（古い月の0.8秒で誤って1秒にしない）。
        assertEquals(1L, january.seconds)
    }

    // --------------------------------------------- v2.5.13: シーク判定の精度

    @Test
    fun `1秒だけの短い早送りも通常の再生として数えない`() {
        val stats = AtMusicStats()
        observe(stats, positionMs = 0L, atElapsedMs = 0L)
        var elapsed = play(stats, fromElapsedMs = 0L, seconds = 5)
        val month = stats.months.getValue(AtMusicTime.monthKey(baseNowMs))
        assertEquals(5L, month.seconds)

        // 1秒ティックの間に、1秒ぶん早送りした（再生1秒 + 早送り1秒 = 位置が2秒進む）。
        elapsed += 1_000L
        observe(stats, positionMs = 7_000L, atElapsedMs = elapsed)
        assertEquals("早送りを含む区間は加算しない", 5L, month.seconds)

        // そのあと 4 秒再生 → 4 秒だけ加算。
        elapsed = play(stats, fromElapsedMs = elapsed, seconds = 4, startPositionMs = 7_000L)
        assertEquals(9L, month.seconds)
        assertEquals(0, month.plays)

        // ティック直後に 0.05 秒だけ経って 1 秒の早送りをした場合も同じ。
        elapsed += 50L
        observe(stats, positionMs = 11_050L, atElapsedMs = elapsed)
        assertEquals(9L, month.seconds)
    }

    @Test
    fun `巻き戻しの前後は聴いた分だけを数え、戻した先の重複は数えない`() {
        val stats = AtMusicStats()
        observe(stats, positionMs = 0L, atElapsedMs = 0L)
        var elapsed = play(stats, fromElapsedMs = 0L, seconds = 30)
        val month = stats.months.getValue(AtMusicTime.monthKey(baseNowMs))
        assertEquals(30L, month.seconds)

        // 10秒地点へ巻き戻す（巻き戻しでは何も足さない）。
        elapsed += 200L
        observe(stats, positionMs = 10_000L, atElapsedMs = elapsed)
        assertEquals(30L, month.seconds)

        // 巻き戻した先から 10 秒聴く → 聴いた 10 秒だけ足す（30 + 10 = 40）。
        elapsed = play(stats, fromElapsedMs = elapsed, seconds = 10, startPositionMs = 10_000L)
        assertEquals(40L, month.seconds)
    }

    @Test
    fun `連続したシークはどれも加算せず、シーク後に聴いた分だけ数える`() {
        val stats = AtMusicStats()
        observe(stats, positionMs = 0L, atElapsedMs = 0L)
        var elapsed = play(stats, fromElapsedMs = 0L, seconds = 2)
        val month = stats.months.getValue(AtMusicTime.monthKey(baseNowMs))
        assertEquals(2L, month.seconds)

        var position = 2_000L
        repeat(3) {
            elapsed += 200L
            position += 1_000L
            observe(stats, positionMs = position, atElapsedMs = elapsed)
        }
        assertEquals("3回の早送りでは1秒も足さない", 2L, month.seconds)

        play(stats, fromElapsedMs = elapsed, seconds = 3, startPositionMs = position)
        assertEquals(5L, month.seconds)
    }

    @Test
    fun `一時停止からの復帰では止まっていた時間を数えず再開後に聴いた分だけ数える`() {
        val stats = AtMusicStats()
        observe(stats, positionMs = 0L, atElapsedMs = 0L)
        var elapsed = play(stats, fromElapsedMs = 0L, seconds = 5)
        // 5秒地点で一時停止。
        elapsed += 1_000L
        observe(stats, positionMs = 5_000L, atElapsedMs = elapsed, playing = false)
        // 30秒休む。
        elapsed += 30_000L
        observe(stats, positionMs = 5_000L, atElapsedMs = elapsed, playing = false)
        // 同じ位置から再開。
        elapsed += 500L
        observe(stats, positionMs = 5_000L, atElapsedMs = elapsed, playing = true)
        elapsed = play(stats, fromElapsedMs = elapsed, seconds = 4, startPositionMs = 5_000L)
        val month = stats.months.getValue(AtMusicTime.monthKey(baseNowMs))
        assertEquals("止まっていた30秒は数えない", 9L, month.seconds)
    }

    @Test
    fun `再生速度を変えても実際に進んだ時間だけを数える`() {
        val stats = AtMusicStats()
        observe(stats, positionMs = 0L, atElapsedMs = 0L, speed = 2f)
        var elapsed = 0L
        var position = 0L
        // 2倍速で5秒 → 10秒ぶん。
        repeat(5) {
            elapsed += 1_000L
            position += 2_000L
            observe(stats, positionMs = position, atElapsedMs = elapsed, speed = 2f)
        }
        val month = stats.months.getValue(AtMusicTime.monthKey(baseNowMs))
        assertEquals(10L, month.seconds)

        // 1倍速へ変更して5秒 → 5秒ぶん。
        repeat(5) {
            elapsed += 1_000L
            position += 1_000L
            observe(stats, positionMs = position, atElapsedMs = elapsed, speed = 1f)
        }
        assertEquals(15L, month.seconds)

        // 2倍速のときに1秒ぶん早送りしても数えない（2秒再生 + 1秒早送り = 3秒進む）。
        elapsed += 1_000L
        position += 3_000L
        observe(stats, positionMs = position, atElapsedMs = elapsed, speed = 2f)
        assertEquals(15L, month.seconds)
    }

    @Test
    fun `位置の更新が遅れた状態でも再生速度どおりに実際に進んだ分を計算する`() {
        val stats = AtMusicStats()
        // 0秒: 1倍速。
        observe(stats, positionMs = 0L, atElapsedMs = 0L, speed = 1f, updatedAtMs = 0L)
        var elapsed = 0L
        elapsed += 1_000L
        // 1秒時点で位置1000ms・更新時刻も1秒。
        observe(stats, positionMs = 1_000L, atElapsedMs = elapsed, speed = 1f, updatedAtMs = elapsed)
        val month = stats.months.getValue(AtMusicTime.monthKey(baseNowMs))
        // そこから2倍速に変わり、位置の更新は1秒時点のまま（2秒後に観測）。
        elapsed = 2_000L
        observe(stats, positionMs = 1_000L, atElapsedMs = elapsed, speed = 2f, updatedAtMs = 1_000L)
        // 1 + 2 = 3秒ぶんになっている。
        assertEquals(3L, month.seconds)
        // 3秒時点でアプリが位置5000ms（1秒からの2倍速=4000ms進んだ）を返す。
        elapsed = 3_000L
        observe(stats, positionMs = 5_000L, atElapsedMs = elapsed, speed = 2f, updatedAtMs = 3_000L)
        assertEquals(5L, month.seconds)
    }

    @Test
    fun `シーク許容の余白は0_25秒で短い早送りを見逃さない`() {
        assertEquals(250L, AtMusicTracker.SEEK_TOLERANCE_MS)
    }
}
