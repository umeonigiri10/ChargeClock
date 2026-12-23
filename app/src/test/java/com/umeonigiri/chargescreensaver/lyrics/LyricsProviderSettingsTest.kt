package com.umeonigiri.chargescreensaver.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsProviderSettingsTest {

    private val default = LyricsProvider.DEFAULT_ORDER

    @Test
    fun `default order is lrc_red then amll then unison then netease then lrclib`() {
        assertEquals(
            listOf(
                LyricsProvider.LRC_RED,
                LyricsProvider.AMLL,
                LyricsProvider.UNISON,
                LyricsProvider.BETTER_LYRICS,
                LyricsProvider.LRCLIB
            ),
            default
        )
        assertEquals(default, LyricsProviderSettings.parseOrder(null))
        assertEquals(default.toSet(), LyricsProviderSettings.parseEnabled(null))
    }

    @Test
    fun `restores a saved order and drops unknown names`() {
        // 保存順はそのまま、足りない AMLL が既定の位置（LRC_RED の直後）に入る
        assertEquals(
            listOf(
                LyricsProvider.LRCLIB,
                LyricsProvider.BETTER_LYRICS,
                LyricsProvider.LRC_RED,
                LyricsProvider.AMLL,
                LyricsProvider.UNISON
            ),
            LyricsProviderSettings.parseOrder("LRCLIB,NETEASE,LRC_RED")
        )
        // 知らない名前は捨て、足りない提供元は既定の順番で補う
        assertEquals(
            listOf(
                LyricsProvider.LRC_RED,
                LyricsProvider.AMLL,
                LyricsProvider.UNISON,
                LyricsProvider.BETTER_LYRICS,
                LyricsProvider.LRCLIB
            ),
            LyricsProviderSettings.parseOrder("netease,SPOTIFY")
        )
        // 小文字・重複・空白も許す（保存した並びは保たれる）
        val deduped = LyricsProviderSettings.parseOrder("netease, lrc_red,netease")
        assertEquals(
            listOf(LyricsProvider.BETTER_LYRICS, LyricsProvider.LRC_RED),
            deduped.filter {
                it != LyricsProvider.AMLL && it != LyricsProvider.UNISON && it != LyricsProvider.LRCLIB
            }
        )
        assertEquals(LyricsProvider.DEFAULT_ORDER.toSet(), deduped.toSet())
    }

    @Test
    fun `v1_6_3 の保存値を読むと AMLL が LRC_RED の次に入る`() {
        // v1.6.3 までの標準の並び。更新後は新規インストールと同じ並びになる。
        assertEquals(
            listOf(
                LyricsProvider.LRC_RED,
                LyricsProvider.AMLL,
                LyricsProvider.UNISON,
                LyricsProvider.BETTER_LYRICS,
                LyricsProvider.LRCLIB
            ),
            LyricsProviderSettings.parseOrder("LRC_RED,NETEASE,LRCLIB")
        )
        // 並べ替えていた人の並びは壊さない（保存順はそのまま・AMLL は LRC_RED の直後）
        assertEquals(
            listOf(
                LyricsProvider.BETTER_LYRICS,
                LyricsProvider.LRC_RED,
                LyricsProvider.AMLL,
                LyricsProvider.UNISON,
                LyricsProvider.LRCLIB
            ),
            LyricsProviderSettings.parseOrder("NETEASE,LRC_RED,LRCLIB")
        )
    }

    @Test
    fun `empty string means every provider is off`() {
        assertTrue(LyricsProviderSettings.parseEnabled("").isEmpty())
        // UNISON はこの保存に無い＝新しく増えた提供元なので、既定でONになる
        assertEquals(
            setOf(LyricsProvider.LRCLIB, LyricsProvider.UNISON),
            LyricsProviderSettings.parseEnabled(
                "LRCLIB",
                knownRaw = "LRC_RED,AMLL,NETEASE,LRCLIB"
            )
        )
    }

    @Test
    fun `a provider added in this version is on by default after updating`() {
        // v1.6.3 の保存値（3つともON・優先順位つき）。AMLL はまだ存在しなかった。
        val enabled = LyricsProviderSettings.parseEnabled(
            raw = "LRC_RED,NETEASE,LRCLIB",
            knownRaw = "LRC_RED,NETEASE,LRCLIB"
        )
        assertEquals(LyricsProvider.DEFAULT_ORDER.toSet(), enabled)
        assertTrue(LyricsProvider.AMLL in enabled)

        // OFFにしていた提供元はそのままOFF（LRC.RED と LRCLIB だけを使っていた人）
        val someOff = LyricsProviderSettings.parseEnabled(
            raw = "LRC_RED,LRCLIB",
            knownRaw = "LRC_RED,NETEASE,LRCLIB"
        )
        assertEquals(
            setOf(
                LyricsProvider.LRC_RED,
                LyricsProvider.LRCLIB,
                LyricsProvider.AMLL,
                LyricsProvider.UNISON
            ),
            someOff
        )

        // 新しい提供元を自分でOFFにしたあとは、再びONにならない
        val amllOff = LyricsProviderSettings.parseEnabled(
            raw = "LRC_RED,NETEASE,LRCLIB",
            knownRaw = "LRC_RED,AMLL,NETEASE,LRCLIB"
        )
        assertTrue(LyricsProvider.AMLL !in amllOff)

        // 保存に優先順位が無い（v1.6.0 より前から上げた）ときも AMLL はON
        assertTrue(
            LyricsProvider.AMLL in LyricsProviderSettings.parseEnabled("LRCLIB")
        )
    }

    @Test
    fun `encoding and parsing round trips`() {
        val order = listOf(LyricsProvider.BETTER_LYRICS, LyricsProvider.LRCLIB, LyricsProvider.LRC_RED)
        val enabled = setOf(LyricsProvider.BETTER_LYRICS, LyricsProvider.LRC_RED, LyricsProvider.AMLL)

        // 保存した並びの相対順は保たれ、足りないものは既定の位置に補われる
        val restored = LyricsProviderSettings.parseOrder(LyricsProviderSettings.encodeOrder(order))
        assertEquals(LyricsProvider.DEFAULT_ORDER.toSet(), restored.toSet())
        assertEquals(
            order,
            restored.filter { it != LyricsProvider.AMLL && it != LyricsProvider.UNISON }
        )
        assertEquals(
            enabled,
            LyricsProviderSettings.parseEnabled(
                LyricsProviderSettings.encodeEnabled(enabled),
                knownRaw = LyricsProviderSettings.encodeOrder(order)
            )
        )
        // ON/OFF を全OFFにしても、優先順位は失われない
        assertEquals("", LyricsProviderSettings.encodeEnabled(emptySet()))
        assertEquals(
            order,
            LyricsProviderSettings.parseOrder("NETEASE,LRCLIB,LRC_RED")
                .filter { it != LyricsProvider.AMLL && it != LyricsProvider.UNISON }
        )
    }

    @Test
    fun `active keeps only enabled providers in priority order`() {
        val order = listOf(LyricsProvider.BETTER_LYRICS, LyricsProvider.LRC_RED, LyricsProvider.LRCLIB)
        assertEquals(
            listOf(LyricsProvider.BETTER_LYRICS, LyricsProvider.LRCLIB),
            LyricsProviderSettings.active(order, setOf(LyricsProvider.BETTER_LYRICS, LyricsProvider.LRCLIB))
        )
        assertTrue(
            LyricsProviderSettings.active(order, emptySet()).isEmpty()
        )
    }

    @Test
    fun `move swaps neighbours and stops at the ends`() {
        val order = listOf(
            LyricsProvider.BETTER_LYRICS,
            LyricsProvider.LRC_RED,
            LyricsProvider.AMLL,
            LyricsProvider.LRCLIB
        )
        assertEquals(
            listOf(
                LyricsProvider.LRC_RED,
                LyricsProvider.BETTER_LYRICS,
                LyricsProvider.AMLL,
                LyricsProvider.UNISON,
                LyricsProvider.LRCLIB
            ),
            LyricsProviderSettings.move(order, LyricsProvider.LRC_RED, -1)
        )
        assertEquals(
            listOf(
                LyricsProvider.BETTER_LYRICS,
                LyricsProvider.AMLL,
                LyricsProvider.LRC_RED,
                LyricsProvider.UNISON,
                LyricsProvider.LRCLIB
            ),
            LyricsProviderSettings.move(order, LyricsProvider.LRC_RED, +1)
        )
        // 一番上より上、一番下より下へは動かない
        val top = listOf(
            LyricsProvider.LRC_RED,
            LyricsProvider.AMLL,
            LyricsProvider.UNISON,
            LyricsProvider.BETTER_LYRICS,
            LyricsProvider.LRCLIB
        )
        assertEquals(top, LyricsProviderSettings.move(top, LyricsProvider.LRC_RED, -1))
        // UNISON は保存に無いので、既定の位置（AMLL の直後）に補われてから比較される
        val bottom = listOf(
            LyricsProvider.AMLL,
            LyricsProvider.UNISON,
            LyricsProvider.BETTER_LYRICS,
            LyricsProvider.LRCLIB,
            LyricsProvider.LRC_RED
        )
        assertEquals(bottom, LyricsProviderSettings.move(bottom, LyricsProvider.LRC_RED, +1))
    }

    @Test
    fun `parseProvider falls back when the cache has an unknown name`() {
        assertEquals(LyricsProvider.LRCLIB, LyricsProviderSettings.parseProvider("NETEASE"))
        assertNull(LyricsProviderSettings.parseProviderOrNull("NETEASE"))
        assertEquals(LyricsProvider.LRCLIB, LyricsProviderSettings.parseProvider("SPOTIFY"))
        assertEquals(LyricsProvider.LRCLIB, LyricsProviderSettings.parseProvider(null))
    }

    @Test
    fun `lrc_red and unison require the credit`() {
        assertTrue(LyricsProvider.LRC_RED.attributionRequired)
        assertEquals("Lyrics by lrc.red", LyricsProvider.LRC_RED.attributionLabel)
        assertEquals("Lyrics by Better Lyrics", LyricsProvider.BETTER_LYRICS.attributionLabel)
        assertEquals("Lyrics by LRCLIB", LyricsProvider.LRCLIB.attributionLabel)
        assertEquals("Lyrics by AMLL", LyricsProvider.AMLL.attributionLabel)
        assertEquals("https://amll.dev", LyricsProvider.AMLL.siteUrl)
        assertEquals("Lyrics from Unison", LyricsProvider.UNISON.attributionLabel)
        assertEquals("https://unison.betterlyrics.org/song/", LyricsProvider.UNISON.siteUrl)
        // Unison も利用条件上クレジット必須（2027-02-07 猶予つき）
        assertTrue(LyricsProvider.UNISON.attributionRequired)
        // AMLL には必須のクレジット義務は無い（lrc.red だけが必須）
        assertTrue(!LyricsProvider.AMLL.attributionRequired)
        assertEquals("https://lrc.red", LyricsProvider.LRC_RED.siteUrl)
    }

    @Test
    fun `chooser prefers the exact title over a versioned one`() {
        val candidates = listOf(
            LyricsCandidate("JPU902304046", "夜明けのテスト曲 - Demo Version", "Aozora Band", 248),
            LyricsCandidate("JPP301900716", "夜明けのテスト曲", "Aozora Band", 261)
        )
        val chosen = LyricsCandidateChooser.choose(candidates, "夜明けのテスト曲", "Aozora Band", 261)
        assertEquals("JPP301900716", chosen?.id)
    }

    @Test
    fun `chooser rejects a different song and far off durations`() {
        assertNull(
            LyricsCandidateChooser.choose(
                listOf(LyricsCandidate("1", "全然ちがう曲", "だれか", 200)),
                "夜明けのテスト曲",
                "Aozora Band",
                261
            )
        )
        assertNull(
            LyricsCandidateChooser.choose(
                listOf(LyricsCandidate("1", "夜明けのテスト曲", "Aozora Band", 600)),
                "夜明けのテスト曲",
                "Aozora Band",
                261
            )
        )
        // 長さが分からない曲でも、曲名が合っていれば選ぶ
        assertEquals(
            "1",
            LyricsCandidateChooser.choose(
                listOf(LyricsCandidate("1", "夜明けのテスト曲", "", 0)),
                "夜明けのテスト曲",
                "Aozora Band",
                0
            )?.id
        )
    }

    @Test
    fun `chooser understands featuring and small duration differences`() {
        val candidates = listOf(
            LyricsCandidate("a", "Demo Song", "山田音楽", 256),
            LyricsCandidate("b", "Demo Song", "KBShinya", 254)
        )
        assertEquals("a", LyricsCandidateChooser.choose(candidates, "Demo Song", "山田音楽", 256)?.id)
        assertEquals("b", LyricsCandidateChooser.choose(candidates, "Demo Song", "KBShinya", 254)?.id)
    }

    @Test
    fun `word highlight dims words not sung yet and lights them as they pass`() {
        val word = WordTiming(1_000L, 2_000L, "光")
        assertEquals(WordHighlight.DIM_ALPHA, WordHighlight.alphaAt(word, 500L), 0.001f)
        assertEquals(WordHighlight.DIM_ALPHA, WordHighlight.alphaAt(word, 1_000L), 0.001f)
        assertEquals(1f, WordHighlight.alphaAt(word, 2_000L), 0.001f)
        assertEquals(1f, WordHighlight.alphaAt(word, 5_000L), 0.001f)
        // 歌っている最中は進行率に応じて明るくなる
        val half = WordHighlight.alphaAt(word, 1_500L)
        assertTrue(half > WordHighlight.DIM_ALPHA && half < 1f)
        assertEquals(WordHighlight.DIM_ALPHA + (1f - WordHighlight.DIM_ALPHA) * 0.5f, half, 0.01f)
    }

    @Test
    fun `joined text keeps inner spaces and trims the edges`() {
        assertEquals(
            "Sing to the moon",
            WordHighlight.joinedText(
                listOf(
                    WordTiming(0, 1, " Sing "),
                    WordTiming(1, 2, "to "),
                    WordTiming(2, 3, "the "),
                    WordTiming(3, 4, "moon ")
                )
            )
        )
    }
}

