package com.umeonigiri.chargescreensaver.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class YrcParserTest {

    @Test
    fun `reads one line with word timings`() {
        val yrc = "[830,4980](830,380,0)光(1210,330,0)の(1540,200,0)う(1740,430,0)た"
        val line = YrcParser.parse(yrc).single()

        assertEquals(830L, line.timeMs)
        assertEquals(5_810L, line.endMs)
        assertEquals("光のうた", line.text)
        assertEquals(4, line.words.size)
        assertEquals(WordTiming(830L, 1_210L, "光"), line.words[0])
        assertEquals(WordTiming(1_740L, 2_170L, "た"), line.words[3])
        assertTrue(line.hasWordTiming)
    }

    @Test
    fun `keeps spaces that netease puts inside words`() {
        val yrc = "[0,276](0,276,0) 作词 : 山田音楽\n[6370,4890](6370,280,0)仮(6650,630,0)の歌詞"
        val lines = YrcParser.parse(yrc)
        assertEquals(2, lines.size)
        assertEquals("作词 : 山田音楽", lines[0].text)
        assertEquals("仮の歌詞", lines[1].text)
    }

    @Test
    fun `keeps lines without words as interludes`() {
        val yrc = "[1000,0]\n[2000,3000](2000,500,0)歌"
        val lines = YrcParser.parse(yrc)
        assertEquals(2, lines.size)
        assertTrue(lines[0].isInterlude)
        assertEquals(1_000L, lines[0].timeMs)
        assertEquals("歌", lines[1].text)
    }

    @Test
    fun `ignores broken lines and is empty for blank input`() {
        val broken = "[abc,1](0,0,0)あ\nただのテキスト\n[500,1000](500,200,0)い"
        val lines = YrcParser.parse(broken)
        assertEquals(1, lines.size)
        assertEquals("い", lines[0].text)

        assertTrue(YrcParser.parse(null).isEmpty())
        assertTrue(YrcParser.parse("").isEmpty())
        assertTrue(YrcParser.parse("[123,456]").size == 1) // 時刻だけの行も間奏として残す
    }

    @Test
    fun `sorts lines by time even if the source is unordered`() {
        val yrc = "[5000,500](5000,100,0)後\n[1000,500](1000,100,0)前"
        val lines = YrcParser.parse(yrc)
        assertEquals(listOf("前", "後"), lines.map { it.text })
    }
}
