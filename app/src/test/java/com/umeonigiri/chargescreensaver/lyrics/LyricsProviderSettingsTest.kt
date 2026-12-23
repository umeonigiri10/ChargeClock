package com.umeonigiri.chargescreensaver.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsProviderSettingsTest {

    private val default = LyricsProvider.DEFAULT_ORDER

    @Test
    fun `default order is the six providers in priority order`() {
        // v2.2.10 で QQ Music / NetEase / KuGou を削除し、v2.2.5 の Better Lyrics・lrcmux を含む6提供元。
        assertEquals(
            listOf(
                LyricsProvider.LRC_RED,
                LyricsProvider.AMLL,
                LyricsProvider.BETTER_LYRICS,
                LyricsProvider.UNISON,
                LyricsProvider.LRCLIB,
                LyricsProvider.LRCMUX
            ),
            default
        )
        assertEquals(default, LyricsProviderSettings.parseOrder(null))
        assertEquals(default.toSet(), LyricsProviderSettings.parseEnabled(null))
    }

    @Test
    fun `restores a saved order and drops unknown names`() {
        // 保存順はそのまま、削除済みの NETEASE は無視し、足りない提供元は既定の位置に補われる
        assertEquals(
            listOf(
                LyricsProvider.LRCLIB,
                LyricsProvider.LRCMUX,
                LyricsProvider.LRC_RED,
                LyricsProvider.AMLL,
                LyricsProvider.BETTER_LYRICS,
                LyricsProvider.UNISON
            ),
            LyricsProviderSettings.parseOrder("LRCLIB,NETEASE,LRC_RED")
        )
        // 知らない名前は捨て、足りない提供元は既定の順番で補う
        assertEquals(
            listOf(
                LyricsProvider.LRC_RED,
                LyricsProvider.AMLL,
                LyricsProvider.BETTER_LYRICS,
                LyricsProvider.UNISON,
                LyricsProvider.LRCLIB,
                LyricsProvider.LRCMUX
            ),
            LyricsProviderSettings.parseOrder("netease,SPOTIFY")
        )
        // 小文字・重複・空白も許す（保存した並びは保たれる）
        val deduped = LyricsProviderSettings.parseOrder("netease, lrc_red,netease")
        assertEquals(LyricsProvider.DEFAULT_ORDER, deduped)
        assertEquals(LyricsProvider.DEFAULT_ORDER.toSet(), deduped.toSet())
    }

    @Test
    fun `v1_6_3 の保存値を読むと AMLL が LRC_RED の次に入る`() {
        // v1.6.3 までの標準の並び（LRC_RED,NETEASE,LRCLIB）。削除済みの NETEASE を無視すると
        // 新規インストールと同じ並び（ALL_ORDER）になる。
        assertEquals(
            LyricsProvider.ALL_ORDER,
            LyricsProviderSettings.parseOrder("LRC_RED,NETEASE,LRCLIB")
        )
        assertEquals(
            LyricsProvider.ALL_ORDER,
            LyricsProviderSettings.parseOrder("NETEASE,LRC_RED,LRCLIB")
        )
        // 並べ替えていた人の並びは壊さない（保存順の相対順はそのまま、AMLL は LRC_RED の直後）
        val reordered = LyricsProviderSettings.parseOrder("BETTER_LYRICS,NETEASE,LRC_RED,LRCLIB")
        assertEquals(LyricsProvider.ALL_ORDER.toSet(), reordered.toSet())
        assertEquals(
            listOf(LyricsProvider.BETTER_LYRICS, LyricsProvider.LRC_RED, LyricsProvider.LRCLIB),
            reordered.filter {
                it == LyricsProvider.BETTER_LYRICS || it == LyricsProvider.LRC_RED || it == LyricsProvider.LRCLIB
            }
        )
        assertTrue(
            "AMLL は LRC_RED の直後に入る: $reordered",
            reordered.indexOf(LyricsProvider.AMLL) == reordered.indexOf(LyricsProvider.LRC_RED) + 1
        )
    }

    @Test
    fun `empty string means every provider is off`() {
        assertTrue(LyricsProviderSettings.parseEnabled("").isEmpty())
        // 保存に無い提供元（新しく増えたもの）は既定でONになる。
        // 既知の並びにあった LRC_RED・AMLL は保存に無い＝OFFのまま。
        assertEquals(
            setOf(
                LyricsProvider.LRCLIB,
                LyricsProvider.BETTER_LYRICS,
                LyricsProvider.UNISON,
                LyricsProvider.LRCMUX
            ),
            LyricsProviderSettings.parseEnabled(
                "LRCLIB",
                knownRaw = "LRC_RED,AMLL,NETEASE,LRCLIB"
            )
        )
    }

    @Test
    fun `a provider added in this version is on by default after updating`() {
        // v1.6.3 の保存値（3つともON・優先順位つき）。当時は無かった提供元も既定でONになる。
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
                LyricsProvider.BETTER_LYRICS,
                LyricsProvider.UNISON,
                LyricsProvider.LRCMUX
            ),
            someOff
        )

        // 新しい提供元を自分でOFFにしたあとは、再びONにならない
        val amllOff = LyricsProviderSettings.parseEnabled(
            raw = "LRC_RED,NETEASE,LRCLIB",
            knownRaw = "LRC_RED,AMLL,BETTER_LYRICS,UNISON,LRCLIB,LRCMUX,NETEASE"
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
            restored.filter { it in order.toSet() }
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
            listOf(LyricsProvider.LRCLIB, LyricsProvider.LRC_RED),
            LyricsProviderSettings.parseOrder("NETEASE,LRCLIB,LRC_RED")
                .filter { it == LyricsProvider.LRCLIB || it == LyricsProvider.LRC_RED }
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
        // 保存に無い提供元（UNISON・LRCMUX）は既定の位置に補われてから並び替えられる。
        val order = listOf(
            LyricsProvider.BETTER_LYRICS,
            LyricsProvider.LRC_RED,
            LyricsProvider.AMLL,
            LyricsProvider.LRCLIB
        )
        assertEquals(
            listOf(
                LyricsProvider.BETTER_LYRICS,
                LyricsProvider.LRC_RED,
                LyricsProvider.UNISON,
                LyricsProvider.AMLL,
                LyricsProvider.LRCLIB,
                LyricsProvider.LRCMUX
            ),
            LyricsProviderSettings.move(order, LyricsProvider.LRC_RED, -1)
        )
        assertEquals(
            listOf(
                LyricsProvider.BETTER_LYRICS,
                LyricsProvider.UNISON,
                LyricsProvider.AMLL,
                LyricsProvider.LRC_RED,
                LyricsProvider.LRCLIB,
                LyricsProvider.LRCMUX
            ),
            LyricsProviderSettings.move(order, LyricsProvider.LRC_RED, +1)
        )
        // 一番上より上、一番下より下へは動かない
        val top = listOf(
            LyricsProvider.LRC_RED,
            LyricsProvider.AMLL,
            LyricsProvider.UNISON,
            LyricsProvider.BETTER_LYRICS,
            LyricsProvider.LRCLIB,
            LyricsProvider.LRCMUX
        )
        assertEquals(top, LyricsProviderSettings.move(top, LyricsProvider.LRC_RED, -1))
        val bottom = listOf(
            LyricsProvider.AMLL,
            LyricsProvider.UNISON,
            LyricsProvider.BETTER_LYRICS,
            LyricsProvider.LRCLIB,
            LyricsProvider.LRCMUX,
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
        // v2.1.6: 再生中のアーティストが分かるときは、アーティストが空の候補を別曲として捨てる。
        assertNull(
            LyricsCandidateChooser.choose(
                listOf(LyricsCandidate("1", "夜明けのテスト曲", "", 0)),
                "夜明けのテスト曲",
                "Aozora Band",
                0
            )
        )
        // 再生中のアーティストも空なら、曲名の完全一致だけで選ぶ。
        assertEquals(
            "1",
            LyricsCandidateChooser.choose(
                listOf(LyricsCandidate("1", "夜明けのテスト曲", "", 0)),
                "夜明けのテスト曲",
                "",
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

