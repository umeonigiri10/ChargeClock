package com.umeonigiri.chargescreensaver.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TtmlParserTest {

    @Test
    fun `reads seconds minutes and hours in every form lrc_red uses`() {
        assertEquals(19_764L, TtmlTime.parse("19.764"))
        assertEquals(60_998L, TtmlTime.parse("1:00.998"))
        assertEquals(62_345L, TtmlTime.parse("00:01:02.345"))
        assertEquals(3_600_000L, TtmlTime.parse("1h"))
        assertEquals(120_000L, TtmlTime.parse("2m"))
        assertEquals(1_500L, TtmlTime.parse("1.5s"))
        assertEquals(1_234L, TtmlTime.parse("1234ms"))
        assertEquals(0L, TtmlTime.parse("0"))
        assertNull(TtmlTime.parse(null))
        assertNull(TtmlTime.parse(""))
        assertNull(TtmlTime.parse("abc"))
    }

    @Test
    fun `keeps japanese syllables joined without spaces`() {
        // lrc.red の日本語はこう返る（span の間に空白が無い＝音節が連結する）
        val ttml = """
            <tt><body><div>
              <p begin="0.789" end="5.392"><span begin="0.789" end="1.254">光</span><span begin="1.254" end="1.690">の</span><span begin="1.690" end="2.430">しずく</span><span begin="2.430" end="3.136">きらめき</span></p>
            </div></body></tt>
        """.trimIndent()

        val lines = TtmlParser.parse(ttml)
        assertEquals(1, lines.size)
        assertEquals(789L, lines[0].timeMs)
        assertEquals(5_392L, lines[0].endMs)
        assertEquals("光のしずくきらめき", lines[0].text)
        assertEquals(4, lines[0].words.size)
        assertEquals(WordTiming(789L, 1_254L, "光"), lines[0].words[0])
        assertEquals(WordTiming(2_430L, 3_136L, "きらめき"), lines[0].words[3])
    }

    @Test
    fun `keeps spaces between english words`() {
        val ttml = """
            <tt><body><div>
              <p begin="33.642" end="35.909"><span begin="33.642" end="33.958">Sing</span> <span begin="33.958" end="34.278">to</span> <span begin="34.278" end="34.577">the</span> <span begin="34.577" end="35.909">moon</span></p>
            </div></body></tt>
        """.trimIndent()

        val line = TtmlParser.parse(ttml).single()
        assertEquals("Sing to the moon", line.text)
        assertEquals(4, line.words.size)
        assertEquals("Sing ", line.words[0].text)
        assertEquals("to ", line.words[1].text)
        assertEquals("moon", line.words[3].text)
    }

    @Test
    fun `joins syllables that belong to one english word`() {
        // `<span>be</span><span>fore</span>` は1つの単語として連結する
        val ttml = """
            <tt><body><div>
              <p begin="1.000" end="3.000"><span begin="1.000" end="1.500">be</span><span begin="1.500" end="2.000">fore</span> <span begin="2.000" end="3.000">now</span></p>
            </div></body></tt>
        """.trimIndent()

        val line = TtmlParser.parse(ttml).single()
        assertEquals("before now", line.text)
        assertEquals(3, line.words.size)
    }

    @Test
    fun `moves lrc_red background vocal spans out of the main line`() {
        // lrc.red の実際の形（v1.9.12 で確認）: メインの行の中に、
        // `<span ttm:role="x-bg">` が入れ子の単語（タイミング付き）を抱えて入っている。
        val ttml = """
            <tt xmlns:ttm="http://www.w3.org/ns/ttml#metadata"><body><div>
              <p begin="49.000" end="52.886" lrc:key="L5"><span begin="49.265" end="50.135">we</span> <span begin="50.135" end="50.967">bring</span> <span begin="50.967" end="52.886">light</span><span ttm:role="x-bg"><span begin="50.784" end="51.000">(We</span> <span begin="51.000" end="51.301">bring</span> <span begin="51.301" end="52.683">the light)</span></span></p>
            </div></body></tt>
        """.trimIndent()

        val line = TtmlParser.parse(ttml).single()
        // メインの歌詞に背景ボーカルの文字は混ざらない。
        assertEquals("we bring light", line.text)
        assertEquals(3, line.words.size)
        // 背景ボーカルは別の区間として、自分のタイミングを持つ。
        assertEquals(1, line.background.size)
        val bg = line.background.single()
        assertEquals(LyricRole.BACKGROUND, bg.role)
        assertEquals("(We bring the light)", bg.text)
        assertEquals(50_784L, bg.timeMs)
        assertEquals(52_683L, bg.endMs)
        assertEquals(3, bg.words.size)
        assertEquals(50_784L, bg.words[0].startMs)
        // メインの行と時間が重なっている（同時に歌われる）。
        assertTrue(bg.timeMs >= line.timeMs && bg.endMs <= line.endMs)
    }

    @Test
    fun `keeps several background segments in one line`() {
        val ttml = """
            <tt><body><div>
              <p begin="10.000" end="20.000"><span begin="10.000" end="12.000">メイン</span><span ttm:role="x-bg"><span begin="10.500" end="11.000">ハモリ1</span></span><span ttm:role="x-bg"><span begin="15.000" end="16.000">ハモリ2</span></span></p>
            </div></body></tt>
        """.trimIndent()

        val line = TtmlParser.parse(ttml).single()
        assertEquals("メイン", line.text)
        assertEquals(2, line.background.size)
        assertEquals("ハモリ1", line.background[0].text)
        assertEquals("ハモリ2", line.background[1].text)
        assertEquals(10_500L, line.background[0].timeMs)
        assertEquals(15_000L, line.background[1].timeMs)
    }

    @Test
    fun `does not guess a background vocal without the role`() {
        // role が無い・知らない値のものは、今までどおりメインの歌詞として読む。
        val ttml = """
            <tt><body><div>
              <p begin="1.000" end="4.000"><span begin="1.000" end="2.000">普通</span><span begin="2.000" end="3.000">の</span><span begin="3.000" end="4.000" ttm:role="x-bg-like">歌詞</span></p>
            </div></body></tt>
        """.trimIndent()

        val line = TtmlParser.parse(ttml).single()
        assertEquals("普通の歌詞", line.text)
        assertEquals(3, line.words.size)
        assertTrue(line.background.isEmpty())
    }

    @Test
    fun `reads a background-only paragraph and attaches it to the main line it overlaps`() {
        // 行そのものに x-bg が付く形（Apple Music 系の TTML）。重なるメインの行の下に出す。
        val ttml = """
            <tt><body><div>
              <p begin="0.000" end="3.000"><span begin="0.000" end="3.000">前の行</span></p>
              <p begin="5.000" end="9.000"><span begin="5.000" end="9.000">メインの行</span></p>
              <p begin="5.500" end="8.500" ttm:role="x-bg"><span begin="5.500" end="8.500">(コーラス)</span></p>
            </div></body></tt>
        """.trimIndent()

        val lines = TtmlParser.parse(ttml)
        assertEquals(2, lines.size)
        assertEquals("メインの行", lines[1].text)
        assertEquals(1, lines[1].background.size)
        assertEquals("(コーラス)", lines[1].background.single().text)
        assertTrue(lines[0].background.isEmpty())
    }

    @Test
    fun `background vocal with its own timing but no nested spans`() {
        val ttml = """
            <tt><body><div>
              <p begin="1.000" end="5.000"><span begin="1.000" end="3.000">メイン</span><span ttm:role="x-bg" begin="2.000" end="4.500">（ハモリ）</span></p>
            </div></body></tt>
        """.trimIndent()

        val line = TtmlParser.parse(ttml).single()
        assertEquals("メイン", line.text)
        assertEquals(1, line.background.size)
        val bg = line.background.single()
        assertEquals("（ハモリ）", bg.text)
        assertEquals(2_000L, bg.timeMs)
        assertEquals(4_500L, bg.endMs)
    }

    @Test
    fun `decodes xml entities`() {
        val ttml = """
            <tt><body><div>
              <p begin="1" end="2"><span begin="1" end="2">Tom &amp; Jerry &#39;90</span></p>
            </div></body></tt>
        """.trimIndent()

        assertEquals("Tom & Jerry '90", TtmlParser.parse(ttml).single().text)
    }

    @Test
    fun `fills missing end times from the next word and the line end`() {
        val ttml = """
            <tt><body><div>
              <p begin="5.000" end="9.000"><span begin="5.000">まだ</span><span begin="6.000" end="">終わり</span><span>ない</span></p>
            </div></body></tt>
        """.trimIndent()

        val words = TtmlParser.parse(ttml).single().words
        assertEquals(5_000L, words[0].startMs)
        assertEquals(6_000L, words[0].endMs)
        assertEquals(6_000L, words[1].startMs)
        assertEquals(9_000L, words[2].endMs)
        assertTrue(words[2].startMs <= words[2].endMs)
    }

    @Test
    fun `keeps interlude paragraphs and sorts by time`() {
        val ttml = """
            <tt><body>
              <div begin="8.000"><p begin="8.000" end="9.000"><span begin="8.000" end="9.000">後</span></p></div>
              <div begin="1.000"><p begin="1.000" end="2.000"><span begin="1.000" end="2.000">前</span></p></div>
              <div begin="3.000"><p begin="3.000" end="7.000"></p></div>
            </body></tt>
        """.trimIndent()

        val lines = TtmlParser.parse(ttml)
        assertEquals(3, lines.size)
        assertEquals("前", lines[0].text)
        assertTrue(lines[1].isInterlude)
        assertEquals(3_000L, lines[1].timeMs)
        assertEquals("後", lines[2].text)
    }

    @Test
    fun `returns empty for broken or empty documents`() {
        assertTrue(TtmlParser.parse(null).isEmpty())
        assertTrue(TtmlParser.parse("").isEmpty())
        assertTrue(TtmlParser.parse("<tt><body>no paragraphs</body></tt>").isEmpty())
    }

    // ------------------------------------------- v1.6.4 AMLL の訳詞・よみ

    @Test
    fun `skips translation and romanization spans but keeps background vocals`() {
        // AMLL の TTML は `<p>` の中に訳詞（x-translation）とよみ（x-roman）を並べて返す。
        val ttml = """
            <tt xmlns:ttm="http://www.w3.org/ns/ttml#metadata"><body><div>
              <p begin="00:01.737" end="00:06.722"><span begin="00:01.737" end="00:02.175">光</span><span begin="00:02.175" end="00:02.592">の</span><span begin="00:02.592" end="00:06.722">しずく</span><span ttm:role="x-translation" xml:lang="zh-CN">就像光点一般</span><span ttm:role="x-roman">hi ka ri no shi zu ku</span></p>
              <p begin="00:09.142" end="00:15.002"><span begin="00:09.142" end="00:09.961">夜風</span><span begin="00:09.961" end="00:10.272">が</span><span ttm:role="x-bg" begin="00:10.272" end="00:15.002">歌う</span><span ttm:role="x-translation" xml:lang="zh-CN">安静的夜晚</span></p>
            </div></body></tt>
        """.trimIndent()

        val lines = TtmlParser.parse(ttml)
        assertEquals(2, lines.size)
        assertEquals("光のしずく", lines[0].text)
        assertEquals(3, lines[0].words.size)
        assertEquals(1_737L, lines[0].timeMs)
        // バックボーカル（x-bg）は v1.9.12 からメインの歌詞と分けて持つ（下に小さく出す）。
        assertEquals("夜風が", lines[1].text)
        assertEquals(2, lines[1].words.size)
        assertEquals(1, lines[1].background.size)
        assertEquals("歌う", lines[1].background.single().text)
        assertEquals(10_272L, lines[1].background.single().timeMs)
    }

    @Test
    fun `a translation-only span does not become a word`() {
        val ttml = """
            <tt><body><div>
              <p begin="1.000" end="2.000"><span ttm:role="x-translation">translated</span></p>
            </div></body></tt>
        """.trimIndent()
        val line = TtmlParser.parse(ttml).single()
        assertEquals("", line.text)
        assertTrue(line.words.isEmpty())
        assertTrue(line.isInterlude)
    }
}
