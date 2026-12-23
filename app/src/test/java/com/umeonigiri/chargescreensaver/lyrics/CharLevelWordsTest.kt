package com.umeonigiri.chargescreensaver.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 日本語のトークンを1文字ずつに割る処理（v1.6.3）のテスト。
 *
 * lrc.red の TTML は「静かに」「明るく」のような文節単位でしか時刻を持たないため、
 * その区間を文字数で均等に分けて、1文字ずつカラオケのように塗りつぶす。
 * 英単語は割らない・空白だけの独立トークンを作らない、が守るべき条件。
 */
class CharLevelWordsTest {

    private fun texts(words: List<WordTiming>) = words.map { it.text }

    private fun starts(words: List<WordTiming>) = words.map { it.startMs }

    private fun ends(words: List<WordTiming>) = words.map { it.endMs }

    @Test
    fun `japanese phrase is split into one character per token`() {
        val words = listOf(WordTiming(startMs = 1_000L, endMs = 2_000L, text = "光のしずく"))
        val split = WordHighlight.charLevelWords(words)

        assertEquals(listOf("光", "の", "し", "ず", "く"), texts(split))
        // 5文字を 1000ms で均等に割る（1文字 200ms）
        assertEquals(listOf(1_000L, 1_200L, 1_400L, 1_600L, 1_800L), starts(split))
        assertEquals(listOf(1_200L, 1_400L, 1_600L, 1_800L, 2_000L), ends(split))
        // 元の行の文字列は変わらない
        assertEquals(WordHighlight.joinedText(words), WordHighlight.joinedText(split))
    }

    @Test
    fun `split times are even and never go backwards`() {
        val words = listOf(WordTiming(startMs = 48_577L, endMs = 49_537L, text = "静かに"))
        val split = WordHighlight.charLevelWords(words)

        assertEquals(3, split.size)
        assertEquals(48_577L, split.first().startMs)
        assertEquals(49_537L, split.last().endMs)
        for (i in 1 until split.size) {
            assertTrue("gap before $i", split[i].startMs == split[i - 1].endMs)
            assertTrue("negative length at $i", split[i].endMs >= split[i].startMs)
        }
        // 合計の長さは元のトークンと同じ
        val total = split.sumOf { it.endMs - it.startMs }
        assertEquals(49_537L - 48_577L, total)
    }

    @Test
    fun `trailing space stays on the last character instead of becoming its own token`() {
        val words = listOf(WordTiming(startMs = 0L, endMs = 300L, text = "とも "))
        val split = WordHighlight.charLevelWords(words)

        assertEquals(listOf("と", "も "), texts(split))
        assertEquals(listOf(0L, 150L), starts(split))
        assertEquals(listOf(150L, 300L), ends(split))
        // 空白だけのトークンは作らない
        assertTrue(split.none { it.text.isBlank() })
    }

    @Test
    fun `english word is not split`() {
        val words = listOf(WordTiming(startMs = 1_000L, endMs = 1_500L, text = "beautiful "))
        val split = WordHighlight.charLevelWords(words)

        assertEquals(1, split.size)
        assertSame(words[0], split[0])
        assertEquals("beautiful ", split[0].text)
    }

    @Test
    fun `mixed token keeps the english run and splits only the japanese`() {
        val words = listOf(WordTiming(startMs = 0L, endMs = 900L, text = "YouTubeで"))
        val split = WordHighlight.charLevelWords(words)

        assertEquals(listOf("YouTube", "で"), texts(split))
        assertEquals(listOf(0L, 450L), starts(split))
        assertEquals(listOf(450L, 900L), ends(split))
    }

    @Test
    fun `apostrophe and hyphen stay inside the english word`() {
        val words = listOf(WordTiming(startMs = 0L, endMs = 600L, text = "don't-stop"))
        val split = WordHighlight.charLevelWords(words)

        assertEquals(1, split.size)
        assertEquals("don't-stop", split[0].text)
    }

    @Test
    fun `empty and single character tokens are left untouched`() {
        val empty = listOf(WordTiming(startMs = 0L, endMs = 100L, text = ""))
        assertSame(empty, WordHighlight.charLevelWords(empty))

        val single = listOf(WordTiming(startMs = 0L, endMs = 500L, text = "光"))
        assertSame(single, WordHighlight.charLevelWords(single))

        // 空の並びもそのまま
        assertEquals(emptyList<WordTiming>(), WordHighlight.charLevelWords(emptyList()))
    }

    @Test
    fun `zero length japanese token does not create negative durations`() {
        val instant = listOf(WordTiming(startMs = 5_000L, endMs = 5_000L, text = "あい"))
        val split = WordHighlight.charLevelWords(instant)

        assertEquals(listOf("あ", "い"), texts(split))
        assertTrue(split.all { it.endMs >= it.startMs })
        assertTrue(split.all { it.startMs == 5_000L })
    }

    @Test
    fun `punctuation is split as its own character`() {
        val words = listOf(WordTiming(startMs = 0L, endMs = 400L, text = "散ろう、"))
        val split = WordHighlight.charLevelWords(words)

        assertEquals(listOf("散", "ろ", "う", "、"), texts(split))
    }

    @Test
    fun `multiple tokens are split together and keep their text`() {
        val words = listOf(
            WordTiming(startMs = 1_000L, endMs = 1_600L, text = "何も "),
            WordTiming(startMs = 1_600L, endMs = 2_400L, text = "迷わない")
        )
        val split = WordHighlight.charLevelWords(words)

        assertEquals(listOf("何", "も ", "迷", "わ", "な", "い"), texts(split))
        assertEquals(1_000L, split.first().startMs)
        assertEquals(2_400L, split.last().endMs)
        assertEquals(WordHighlight.joinedText(words), WordHighlight.joinedText(split))
        // 進行率も1文字ごとに 0→1 を刻む（塊で一気に変わらない）
        assertEquals(0f, WordHighlight.progressAt(split[0], 1_000L), 0.001f)
        assertEquals(0.5f, WordHighlight.progressAt(split[0], 1_150L), 0.001f)
        assertEquals(1f, WordHighlight.progressAt(split[0], 1_300L), 0.001f)
    }

    @Test
    fun `numbers and latin text without japanese are left alone`() {
        val words = listOf(WordTiming(startMs = 0L, endMs = 300L, text = "2026 "))
        assertSame(words, WordHighlight.charLevelWords(words))
    }

    @Test
    fun `cjk detection covers kana kanji and full width punctuation`() {
        assertTrue(WordHighlight.isCjkCodePoint('あ'.code))
        assertTrue(WordHighlight.isCjkCodePoint('ア'.code))
        assertTrue(WordHighlight.isCjkCodePoint('漢'.code))
        assertTrue(WordHighlight.isCjkCodePoint('、'.code))
        assertTrue(WordHighlight.isCjkCodePoint('！'.code))
        assertTrue(WordHighlight.isCjkCodePoint('ー'.code))
        assertTrue(!WordHighlight.isCjkCodePoint('A'.code))
        assertTrue(!WordHighlight.isCjkCodePoint(' '.code))
        assertTrue(!WordHighlight.isCjkCodePoint('!'.code))
    }
}
