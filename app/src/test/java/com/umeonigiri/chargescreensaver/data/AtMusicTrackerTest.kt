package com.umeonigiri.chargescreensaver.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

/**
 * v1.8.2: 「at Music」の再生時間の数え方。
 *
 * 参考元 `Uraaaaan/music-widget` の `MusicNowRepository` の挙動（15秒／短い曲は40%、
 * シーク・巻き戻しの除外、月替わり、過去月の保存）を、そのままここで確かめる。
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

    @Test
    fun `15秒聴くと1回として数える`() {
        val stats = AtMusicStats()
        observe(stats, positionMs = 0L, atElapsedMs = 0L)
        play(stats, fromElapsedMs = 0L, seconds = 14)
        val month = stats.months.getValue(AtMusicTime.monthKey(baseNowMs))
        assertEquals(14L, month.seconds)
        assertEquals(0, month.plays)

        play(stats, fromElapsedMs = 14_000L, seconds = 1)
        assertEquals(15L, month.seconds)
        assertEquals(1, month.plays)
        assertEquals(1, month.songs.values.first().plays)
        assertEquals(1, month.artists.getValue("Aozora Band").plays)
    }

    @Test
    fun `15秒に満たない再生は回数0で秒数だけ残る`() {
        val stats = AtMusicStats()
        observe(stats, positionMs = 0L, atElapsedMs = 0L)
        play(stats, fromElapsedMs = 0L, seconds = 8)
        val month = stats.months.getValue(AtMusicTime.monthKey(baseNowMs))
        assertEquals(8L, month.seconds)
        assertEquals(0, month.plays)
    }

    @Test
    fun `短い曲は曲の長さの40パーセントで1回`() {
        val stats = AtMusicStats()
        // 30秒の曲 → 12秒で1回
        observe(stats, positionMs = 0L, atElapsedMs = 0L, durationMs = 30_000L)
        play(stats, fromElapsedMs = 0L, seconds = 11, durationMs = 30_000L)
        assertEquals(0, stats.months.getValue(AtMusicTime.monthKey(baseNowMs)).plays)
        play(stats, fromElapsedMs = 11_000L, seconds = 1, durationMs = 30_000L)
        assertEquals(1, stats.months.getValue(AtMusicTime.monthKey(baseNowMs)).plays)
    }

    @Test
    fun `しきい値は15秒と40パーセントの小さいほう`() {
        assertEquals(15L, AtMusicTracker.playThresholdSeconds(0L))
        assertEquals(15L, AtMusicTracker.playThresholdSeconds(240_000L))
        assertEquals(12L, AtMusicTracker.playThresholdSeconds(30_000L))
        assertEquals(4L, AtMusicTracker.playThresholdSeconds(10_000L))
        // 極端に短い曲でも最低1秒
        assertEquals(1L, AtMusicTracker.playThresholdSeconds(1_000L))
    }

    @Test
    fun `前に飛ばしたシークは数えない`() {
        val stats = AtMusicStats()
        observe(stats, positionMs = 0L, atElapsedMs = 0L)
        var elapsed = play(stats, fromElapsedMs = 0L, seconds = 5)
        // 5秒ぶん聴いたあと、2分先へ飛ばす（次のティックは1秒後）
        elapsed += 1_000L
        observe(stats, positionMs = 125_000L, atElapsedMs = elapsed)
        val month = stats.months.getValue(AtMusicTime.monthKey(baseNowMs))
        assertEquals(5L, month.seconds)
        // 飛ばした先からは普通に数え直せる
        elapsed = play(
            stats,
            fromElapsedMs = elapsed,
            seconds = 13,
            startPositionMs = 125_000L
        )
        assertEquals(18L, month.seconds)
    }

    @Test
    fun `巻き戻しは数えない`() {
        val stats = AtMusicStats()
        observe(stats, positionMs = 0L, atElapsedMs = 0L)
        var elapsed = play(stats, fromElapsedMs = 0L, seconds = 5)
        // 先頭へ戻す（巻き戻し）。基準も戻るので、戻した先から数え直す。
        elapsed += 1_000L
        observe(stats, positionMs = 1_000L, atElapsedMs = elapsed)
        val month = stats.months.getValue(AtMusicTime.monthKey(baseNowMs))
        assertEquals(5L, month.seconds)
        elapsed += 1_000L
        observe(stats, positionMs = 2_000L, atElapsedMs = elapsed)
        assertEquals(6L, month.seconds)
    }

    @Test
    fun `一時停止して再開しても同じ曲は1回だけ`() {
        val stats = AtMusicStats()
        observe(stats, positionMs = 0L, atElapsedMs = 0L)
        var elapsed = play(stats, fromElapsedMs = 0L, seconds = 10)
        // 一時停止（同じ位置で止まる）
        elapsed += 1_000L
        observe(stats, positionMs = 10_000L, atElapsedMs = elapsed, playing = false)
        // 30秒休んでから再開（位置は進んでいない）
        elapsed += 30_000L
        observe(stats, positionMs = 10_000L, atElapsedMs = elapsed, playing = false)
        // 再開して6秒
        elapsed += 1_000L
        observe(stats, positionMs = 11_000L, atElapsedMs = elapsed)
        for (i in 2..6) {
            elapsed += 1_000L
            observe(stats, positionMs = 10_000L + i * 1_000L, atElapsedMs = elapsed)
        }
        val month = stats.months.getValue(AtMusicTime.monthKey(baseNowMs))
        assertEquals(15L, month.seconds)
        assertEquals(1, month.plays)
    }

    @Test
    fun `曲を変えても回数は曲ごとに数える`() {
        val stats = AtMusicStats()
        observe(stats, positionMs = 0L, atElapsedMs = 0L, title = "A", artist = "X")
        var elapsed = play(stats, fromElapsedMs = 0L, seconds = 15, title = "A", artist = "X")
        observe(stats, positionMs = 0L, atElapsedMs = elapsed, title = "B", artist = "Y")
        // 曲の切り替え直後の1ティックは基準合わせなので、2曲目は16秒で15秒ぶん数える
        play(
            stats,
            fromElapsedMs = elapsed,
            seconds = 16,
            startPositionMs = 0L,
            title = "B",
            artist = "Y"
        )
        val month = stats.months.getValue(AtMusicTime.monthKey(baseNowMs))
        assertEquals(31L, month.seconds)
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
        // 23:59:50 から20秒再生（年をまたぐ）
        var elapsed = 0L
        var expectedDecember = 0L
        var expectedJanuary = 0L
        val decemberKey = AtMusicTime.monthKey(endOfYear)
        for (i in 1..20) {
            if (AtMusicTime.monthKey(endOfYear + i * 1_000L) == decemberKey) expectedDecember++
            else expectedJanuary++
        }
        observe(stats, positionMs = 0L, atElapsedMs = 0L, nowMs = endOfYear)
        for (i in 1..20) {
            elapsed += 1_000L
            observe(
                stats = stats,
                positionMs = i * 1_000L,
                atElapsedMs = elapsed,
                nowMs = endOfYear + i * 1_000L
            )
        }
        val december = stats.months.getValue(decemberKey)
        val january = stats.months.getValue(AtMusicTime.monthKey(endOfYear + 20_000L))
        assertEquals(expectedDecember, december.seconds)
        assertEquals(expectedJanuary, january.seconds)
        assertEquals(20L, december.seconds + january.seconds)
        // 回数は、しきい値（15秒）を超えた側の月に1回だけ入る
        assertEquals(1, december.plays + january.plays)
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
}
