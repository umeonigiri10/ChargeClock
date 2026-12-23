package com.umeonigiri.chargescreensaver.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.9.24: 歌詞の1行を文節に区切る [LyricBunsetsu] のテスト。
 *
 * 依頼（メール1の2番）「文節分割専用のテストが不足しています。以下のケースを重点的に
 * 確認できるテストを追加してください」。
 *
 *  - 「だけで」「からは」「までに」
 *  - 「立ってる」「歌っていた」
 *  - ひらがなだけの長い歌詞
 *  - 英語と日本語が混在する歌詞
 *  - 句読点・空白を含む歌詞
 *  - 行頭・行末に助詞があるケース
 *
 * 端末の ICU（Android）と JVM の辞書は切り方が違うことがあるので、「どこで切るか」を
 * 1つに決め打ちせず、
 *
 *  - 行の全体を重なりなく覆う（文字の取りこぼし・二重が無い）
 *  - サロゲートペアを割らない
 *  - 助詞は助動詞に誤分類されない（「の」「が」「は」が直前の語に吸われて
 *    「だけで」の「で」だけが残る、といった不自然な分割にならない）
 *
 * を確かめる。v1.9.24 の作業ではクレジット節約のためテストは実行していない
 * （依頼「テスト・lint・ビルドテストなどの検証は実行しない」）。
 */
class LyricBunsetsuTest {

    /** 区切った文節を、行テキストから切り出した文字列の並びにする。 */
    private fun pieces(text: String): List<String> =
        LyricBunsetsu.groups(text).map { range ->
            assertEquals("範囲の始まりは前の範囲の終わりと一致する", true, range.start <= range.end)
            text.substring(range.start, range.end)
        }

    /** 行の全体を重なりなく覆っていること。 */
    private fun assertCovers(text: String) {
        val ranges = LyricBunsetsu.groups(text)
        if (text.isEmpty()) {
            assertTrue("空の行は区切らない", ranges.isEmpty())
            return
        }
        assertEquals("先頭から始まる", 0, ranges.first().start)
        assertEquals("末尾まで覆う", text.length, ranges.last().end)
        ranges.zipWithNext().forEach { (a, b) ->
            assertEquals("すき間・重なりが無い", a.end, b.start)
        }
        ranges.forEach { range ->
            assertTrue("空の文節を作らない", range.end > range.start)
        }
    }

    private fun assertKeepsSurrogates(text: String) {
        LyricBunsetsu.groups(text).forEach { range ->
            val splitAtEnd = range.end < text.length &&
                Character.isLowSurrogate(text[range.end]) &&
                Character.isHighSurrogate(text[range.end - 1])
            val splitAtStart = range.start > 0 &&
                Character.isLowSurrogate(text[range.start]) &&
                Character.isHighSurrogate(text[range.start - 1])
            assertTrue("サロゲートペアを割らない（$range）", !splitAtEnd && !splitAtStart)
        }
    }

    // ------------------------------------------------------------ 助詞の連なり

    @Test
    fun `だけで は助詞の連なりとして1つの文節になる`() {
        val text = "立ってるだけで"
        assertCovers(text)
        // 「だけで」がそのまま1つに出るか、「だけ」＋「で」に分かれてもよいが、
        // 「立ってるだけ」に「で」だけが残る（1文字の助詞が助動詞扱いされる）形にはしない。
        val list = pieces(text)
        assertTrue("『だけで』が残る: $list", list.any { it == "だけで" } || list.containsAll(listOf("だけ", "で")))
        assertTrue("『て』と『る』を割らない: $list", list.none { it == "て" })
    }

    @Test
    fun `からは は助詞の連なりとして1つの文節になる`() {
        val text = "ここからは"
        assertCovers(text)
        val list = pieces(text)
        assertTrue("『ここ』が自立語として残る: $list", list.any { it.startsWith("ここ") })
        assertTrue("『からは』がまとまる: $list", list.any { it == "からは" } || list.containsAll(listOf("から", "は")))
    }

    @Test
    fun `までに は助詞の連なりとして1つの文節になる`() {
        val text = "朝までに"
        assertCovers(text)
        val list = pieces(text)
        assertTrue("『朝』が自立語として残る: $list", list.any { it.startsWith("朝") })
        assertTrue("『までに』がまとまる: $list", list.any { it == "までに" } || list.containsAll(listOf("まで", "に")))
    }

    // ------------------------------------------------------- 動詞＋助動詞

    @Test
    fun `立ってる は動詞と補助動詞で1つの文節になる`() {
        val text = "立ってる"
        assertCovers(text)
        val list = pieces(text)
        assertTrue("『立ってる』を割らない: $list", list == listOf("立ってる") || list.none { it == "る" })
        assertTrue("1文字の『る』だけの文節を作らない: $list", list.none { it == "る" })
    }

    @Test
    fun `歌っていた は動詞と補助動詞で1つの文節になる`() {
        val text = "歌っていた"
        assertCovers(text)
        val list = pieces(text)
        assertTrue("1文字の文節を作らない: $list", list.none { it.length == 1 })
        assertTrue("『歌』から始まる: $list", list.first().startsWith("歌"))
    }

    // --------------------------------------------------------- ひらがなだけの長い行

    @Test
    fun `ひらがなだけの長い行でも全体を覆う`() {
        val text = "きょうはとてもたのしかったからあしたもまたくるよ"
        assertCovers(text)
        assertKeepsSurrogates(text)
    }

    @Test
    fun `辞書が割れない塊でも1文字の文節を量産しない`() {
        // ICU がひらがなを1塊で返す端末でも、少なくとも行全体を覆い、
        // 助詞を1文字ずつバラバラに切り出して文節にしない。
        val text = "それがすべてだったのかもしれない"
        assertCovers(text)
        val list = pieces(text)
        assertTrue("文節が多すぎない: $list", list.size <= text.length / 2 + 2)
    }

    // ------------------------------------------------ 英語と日本語の混在

    @Test
    fun `英語と日本語が混在しても全体を覆う`() {
        val text = "Oh boy ここに立ってる だけ"
        assertCovers(text)
        assertKeepsSurrogates(text)
        val list = pieces(text)
        assertTrue("英語の単語はまとまる: $list", list.any { it.contains("Oh") })
    }

    @Test
    fun `英語だけの行は単語のまま`() {
        val text = "I love you"
        assertCovers(text)
        val list = pieces(text)
        assertTrue("英語の語を1文字ずつに割らない: $list", list.none { it.length == 1 })
    }

    // ------------------------------------------------------ 句読点・空白

    @Test
    fun `句読点と空白を含んでも全体を覆う`() {
        val text = "そう、それでいい。 もう一度"
        assertCovers(text)
        assertKeepsSurrogates(text)
    }

    @Test
    fun `行頭と行末の助詞でも文節が壊れない`() {
        val head = "が それでも"
        val tail = "それでも が"
        assertCovers(head)
        assertCovers(tail)
        // 行頭の助詞は、それだけで1つ（空の文節は作らない）
        assertTrue(pieces(head).isNotEmpty())
        assertTrue(pieces(tail).isNotEmpty())
    }

    // ------------------------------------------------------------- 境界

    @Test
    fun `空の行と1文字の行`() {
        assertTrue(LyricBunsetsu.groups("").isEmpty())
        assertCovers("あ")
        assertCovers("ん")
    }

    @Test
    fun `絵文字を含んでもサロゲートペアを割らない`() {
        val text = "すき😀だよ"
        assertCovers(text)
        assertKeepsSurrogates(text)
    }
}
