package com.umeonigiri.chargescreensaver.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.8.2: at Music の保存（JSON）・期間の集計・表示の文言。
 *
 * 「壊れた JSON でも落ちない」「過去の月を消さない」「年間まとめが正しい」
 * 「1回も数えていない曲はランキングに出ない」を、Android なしで確かめる。
 */
class AtMusicStatsTest {

    private fun statsWith(vararg months: Pair<String, AtMusicMonth>): AtMusicStats =
        AtMusicStats().apply { months.forEach { (key, value) -> this.months[key] = value } }

    private fun month(
        seconds: Long,
        plays: Int,
        songs: List<AtMusicSongData> = emptyList(),
        days: Map<String, Long> = emptyMap()
    ): AtMusicMonth = AtMusicMonth().apply {
        this.seconds = seconds
        this.plays = plays
        songs.forEach { songsMap ->
            this.songs[AtMusicTracker.songKey(songsMap.title, songsMap.artist)] = songsMap
            val artist = this.artists.getOrPut(songsMap.artist) { AtMusicArtistData() }
            artist.plays += songsMap.plays
            artist.seconds += songsMap.seconds
        }
        days.forEach { logged -> this.days[logged.key] = logged.value }
    }

    // ------------------------------------------------------------------ 保存 --

    @Test
    fun `保存した JSON を読み戻すと中身が同じ`() {
        val original = statsWith(
            "2026-11" to month(
                seconds = 3600L,
                plays = 12,
                songs = listOf(
                    AtMusicSongData("曲A", "歌手A", plays = 7, seconds = 2400L, pending = 3L, carryMs = 120L),
                    AtMusicSongData("曲B", "歌手B", plays = 5, seconds = 1200L)
                ),
                days = mapOf("2026-11-30" to 1200L)
            ),
            "2026-12" to month(
                seconds = 900L,
                plays = 4,
                songs = listOf(AtMusicSongData("曲C", "歌手C", plays = 4, seconds = 900L))
            )
        )
        val decoded = AtMusicCodec.decode(AtMusicCodec.encode(original))
        assertEquals(listOf("2026-11", "2026-12"), decoded.months.keys.toList())
        val november = decoded.months.getValue("2026-11")
        assertEquals(3600L, november.seconds)
        assertEquals(12, november.plays)
        assertEquals(2400L, november.songs.getValue(AtMusicTracker.songKey("曲A", "歌手A")).seconds)
        assertEquals(120L, november.songs.getValue(AtMusicTracker.songKey("曲A", "歌手A")).carryMs)
        assertEquals(1200L, november.days.getValue("2026-11-30"))
        assertEquals(7, november.artists.getValue("歌手A").plays)
    }

    @Test
    fun `壊れた JSON は空の集計として読み直す`() {
        listOf(null, "", "{", "null", "{\"months\":3}", "{\"months\":{\"2026-13\":{}}}").forEach { raw ->
            val decoded = AtMusicCodec.decode(raw)
            assertTrue("raw=$raw", decoded.isEmpty())
        }
    }

    @Test
    fun `壊れた項目だけを捨てて読める月は残す`() {
        val raw = """
            {"v":1,"months":{"2026-12":{"seconds":42,"plays":2,
            "songs":[{"title":"","artist":"A","plays":1,"seconds":10},
                     {"title":"曲","artist":"A","plays":1,"seconds":32}],
            "artists":[{"name":"A","plays":2,"seconds":42}],
            "days":{"2026-12-12":42}}}}
        """.trimIndent()
        val decoded = AtMusicCodec.decode(raw)
        val month = decoded.months.getValue("2026-12")
        assertEquals(42L, month.seconds)
        // 曲名が空の行は読み飛ばす
        assertEquals(1, month.songs.size)
        assertEquals("曲", month.songs.values.first().title)
        assertEquals(42L, month.days.getValue("2026-12-12"))
    }

    @Test
    fun `負の値は0に丸める`() {
        val raw = """{"months":{"2026-12":{"seconds":-5,"plays":-1}}}"""
        val decoded = AtMusicCodec.decode(raw)
        // 中身が空になった月は残さない（負の値がそのまま残ることは無い）
        assertTrue(decoded.isEmpty())
    }

    // ------------------------------------------------------------- 期間の集計 --

    @Test
    fun `年間まとめはその年の月だけを合算する`() {
        val stats = statsWith(
            "2025-12" to month(100L, 1, listOf(AtMusicSongData("去年", "A", 1, 100L))),
            "2026-01" to month(200L, 2, listOf(AtMusicSongData("1月", "B", 2, 200L))),
            "2026-02" to month(300L, 3, listOf(AtMusicSongData("2月", "C", 3, 300L)))
        )
        val year = AtMusicRanking.snapshot(stats, AtMusicPeriod.Year(2026))
        assertEquals(500L, year.totalSeconds)
        assertEquals(5, year.totalPlays)
        assertEquals(2, year.songs.size)
        assertEquals("2026年 年間まとめ", year.title)
    }

    @Test
    fun `月の集計はその月だけ`() {
        val stats = statsWith(
            "2026-11" to month(100L, 1),
            "2026-12" to month(200L, 2)
        )
        val snapshot = AtMusicRanking.snapshot(stats, AtMusicPeriod.Month("2026-12"))
        assertEquals(200L, snapshot.totalSeconds)
        assertEquals(2, snapshot.totalPlays)
        assertEquals("2026年12月", snapshot.title)
        // 保存が無い月は空（0）
        assertTrue(AtMusicRanking.snapshot(stats, AtMusicPeriod.Month("2026-10")).isEmpty)
    }

    @Test
    fun `ランキングは回数が多い順で1回も数えていない曲は出さない`() {
        val stats = statsWith(
            "2026-12" to month(
                seconds = 1000L,
                plays = 5,
                songs = listOf(
                    AtMusicSongData("3回", "A", plays = 3, seconds = 400L),
                    AtMusicSongData("途中だけ", "B", plays = 0, seconds = 100L),
                    AtMusicSongData("2回", "C", plays = 2, seconds = 500L)
                )
            )
        )
        val snapshot = AtMusicRanking.snapshot(stats, AtMusicPeriod.Month("2026-12"))
        assertEquals(listOf("3回", "2回"), snapshot.songs.map { it.title })
        // 総再生時間には途中の秒数も含める
        assertEquals(1000L, snapshot.totalSeconds)
        // アーティストも1回以上のものだけ
        assertEquals(listOf("A", "C"), snapshot.artists.map { it.artist })
    }

    @Test
    fun `直近7日は月をまたいでも合算し、記録の無い日は0`() {
        val stats = statsWith(
            "2026-11" to month(0L, 0, days = mapOf("2026-11-30" to 60L)),
            "2026-12" to month(0L, 0, days = mapOf("2026-12-11" to 30L, "2026-12-12" to 10L))
        )
        val now = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.DECEMBER, 12, 12, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        val days = AtMusicRanking.recentDays(stats, now, 7)
        assertEquals(7, days.size)
        assertEquals("2026-12-12", days.last().day)
        assertEquals("2026-12-06", days.first().day)
        assertEquals(10L, days.last().seconds)
        // 12/6〜12/10 は記録なし
        assertEquals(listOf(0L, 0L, 0L, 0L, 0L, 30L, 10L), days.map { it.seconds })
    }

    // ------------------------------------------------------------------ 文言 --

    @Test
    fun `再生時間の表記は時間と分に丸める`() {
        assertEquals("0分", AtMusicText.durationText(0L))
        assertEquals("42分", AtMusicText.durationText(42 * 60L))
        assertEquals("4時間38分", AtMusicText.durationText(4 * 3600L + 38 * 60L))
        // 59分30秒は「1時間0分」（桁が増えても崩れない）
        assertEquals(1L to 0L, AtMusicText.durationParts(59 * 60L + 30L))
    }

    @Test
    fun `回数の表記`() {
        assertEquals("128回", AtMusicText.playsText(128))
        assertEquals("0回", AtMusicText.playsText(-3))
        assertEquals("12回 ・ 1時間2分", AtMusicText.playsAndTimeText(12, 3720L))
    }

    @Test
    fun `グラフの棒は記録が無くても上り坂で形を見せる`() {
        val empty = AtMusicGraph.barHeights(emptyList())
        assertEquals(7, empty.size)
        assertTrue(empty.last() > empty.first())

        val days = listOf(
            AtMusicDay("2026-12-06", 0L),
            AtMusicDay("2026-12-07", 60L),
            AtMusicDay("2026-12-08", 120L),
            AtMusicDay("2026-12-09", 0L),
            AtMusicDay("2026-12-10", 240L),
            AtMusicDay("2026-12-11", 30L),
            AtMusicDay("2026-12-12", 90L)
        )
        val heights = AtMusicGraph.barHeights(days)
        assertEquals(7, heights.size)
        // いちばん多い日が 1.0、0 の日も 15% は残す
        assertEquals(1f, heights.max())
        assertTrue(heights[0] >= 0.15f)
        assertTrue(heights.all { it in 0.15f..1f })
    }
}
