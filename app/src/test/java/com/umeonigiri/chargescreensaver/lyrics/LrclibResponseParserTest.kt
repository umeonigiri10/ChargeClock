package com.umeonigiri.chargescreensaver.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LrclibResponseParserTest {

    @Test
    fun `reads a synced track response`() {
        val body = """
            {
              "id": 123,
              "trackName": "夜明けのテスト曲",
              "artistName": "Aozora Band",
              "duration": 261.0,
              "instrumental": false,
              "plainLyrics": "光のしずくほどけてゆくように",
              "syncedLyrics": "[00:10.00]光のしずく\n[00:15.50]ほどけてゆくように"
            }
        """.trimIndent()

        val song = LrclibResponseParser.parseTrack(body)
        assertNotNull(song)
        song!!
        assertTrue(song.hasSynced)
        assertEquals(2, song.synced.size)
        assertEquals(10_000L, song.synced[0].timeMs)
        assertEquals("ほどけてゆくように", song.synced[1].text)
        assertEquals("夜明けのテスト曲", song.trackName)
        assertEquals("Aozora Band", song.artistName)
        assertEquals(261, song.durationSec)
        assertFalse(song.instrumental)
    }

    @Test
    fun `a synced lyric made only of interludes does not count as lyrics`() {
        // タイムスタンプだけの LRC は「・・・」しか出せないので、歌詞なしとして扱う（v1.3.2）
        val body = """
            {"trackName":"Intro","artistName":"Band","duration":42.0,
             "instrumental":false,"plainLyrics":null,"syncedLyrics":"[00:05.00]\n[00:20.00]"}
        """.trimIndent()
        val song = LrclibResponseParser.parseTrack(body)
        assertNotNull(song)
        assertEquals(2, song!!.synced.size)
        assertFalse(song.hasSynced)
    }

    @Test
    fun `reads an instrumental track as found without lyrics`() {
        val body = """
            {"trackName":"Intro","artistName":"Band","duration":42.0,
             "instrumental":true,"plainLyrics":null,"syncedLyrics":null}
        """.trimIndent()
        val song = LrclibResponseParser.parseTrack(body)
        assertNotNull(song)
        song!!
        assertTrue(song.instrumental)
        assertFalse(song.hasSynced)
        assertTrue(song.plain == null)
    }

    @Test
    fun `returns null when the response has no lyrics at all`() {
        val body = """
            {"trackName":"X","artistName":"Y","duration":100.0,
             "instrumental":false,"plainLyrics":null,"syncedLyrics":null}
        """.trimIndent()
        assertNull(LrclibResponseParser.parseTrack(body))
    }

    @Test
    fun `returns null for broken json`() {
        assertNull(LrclibResponseParser.parseTrack("<html>not json</html>"))
        assertNull(LrclibResponseParser.parseTrack(""))
        assertNull(LrclibResponseParser.parseTrack(null))
    }

    @Test
    fun `search prefers synced lyrics closest in duration`() {
        val body = """
            [
              {"trackName":"夜明けのテスト曲","artistName":"Aozora Band","duration":261.0,
               "instrumental":false,"plainLyrics":null,"syncedLyrics":null},
              {"trackName":"夜明けのテスト曲","artistName":"Aozora Band","duration":262.0,
               "instrumental":false,"plainLyrics":null,"syncedLyrics":"[00:01.00]A"},
              {"trackName":"夜明けのテスト曲","artistName":"Aozora Band","duration":300.0,
               "instrumental":false,"plainLyrics":null,"syncedLyrics":"[00:01.00]B"}
            ]
        """.trimIndent()
        val song = LrclibResponseParser.parseSearch(body, durationMs = 261_000L)
        assertNotNull(song)
        assertEquals("A", song!!.synced[0].text)
    }

    @Test
    fun `search falls back to plain lyrics when no synced lyrics exist`() {
        val body = """
            [
              {"trackName":"A","artistName":"B","duration":200.0,
               "instrumental":false,"plainLyrics":"だけの歌詞","syncedLyrics":null}
            ]
        """.trimIndent()
        val song = LrclibResponseParser.parseSearch(body, 200_000L)
        assertNotNull(song)
        assertFalse(song!!.hasSynced)
        assertEquals("だけの歌詞", song.plain)
    }

    @Test
    fun `search returns instrumental match when that is all there is`() {
        val body = """
            [
              {"trackName":"A","artistName":"B","duration":50.0,
               "instrumental":true,"plainLyrics":null,"syncedLyrics":null}
            ]
        """.trimIndent()
        val song = LrclibResponseParser.parseSearch(body, 50_000L)
        assertNotNull(song)
        assertTrue(song!!.instrumental)
    }

    @Test
    fun `search returns null for empty array`() {
        assertNull(LrclibResponseParser.parseSearch("[]", 100_000L))
        assertNull(LrclibResponseParser.parseSearch("{}", 100_000L))
    }
}
