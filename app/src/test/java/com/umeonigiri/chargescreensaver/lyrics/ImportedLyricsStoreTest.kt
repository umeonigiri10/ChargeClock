package com.umeonigiri.chargescreensaver.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * ユーザー自身の歌詞ファイルの取り込みストア（v1.8.6）。
 *
 * 壊れた・大きすぎるファイルをきれいに弾くこと、曲の長さで別バージョンを
 * 区別すること、取り込み済みを消せることを固定する。
 */
class ImportedLyricsStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    private fun store() = ImportedLyricsStore(folder.newFolder())

    private val lrc = "[00:32.02]これはテストの歌です\n[00:35.05]それが正解です"
    private val ttml = "<tt xmlns=\"http://www.w3.org/ns/ttml\"><body><div><p begin=\"00:30.000\" end=\"00:35.000\">君と</p></div></body></tt>"

    @Test
    fun `import and find round trip for lrc and ttml`() {
        val store = store()
        val lyric = store.import("a|b|100", "曲A", "アーティスト", 100, "song.lrc", lrc)
        assertEquals("lrc", lyric?.format)

        val (found, text) = store.find("a|b|100")!!
        assertEquals("song.lrc", found.originalName)
        assertEquals(lrc, text)
        val lines = store.parse(found.format, text)
        assertEquals(2, lines.size)
        assertEquals("これはテストの歌です", lines[0].text)

        val ttmlStore = store()
        ttmlStore.import("c|d|200", "曲B", "", 200, "song.ttml", ttml)
        val (tFound, tText) = ttmlStore.find("c|d|200")!!
        assertEquals("ttml", tFound.format)
        assertTrue(ttmlStore.parse(tFound.format, tText).isNotEmpty())
    }

    @Test
    fun `malformed and oversized files are rejected`() {
        val store = store()
        // 歌詞の入っていないテキスト
        assertNull(store.import("a|b|100", "曲A", "", 100, "song.lrc", "hello world"))
        // 空
        assertNull(store.import("a|b|100", "曲A", "", 100, "song.lrc", ""))
        // 大きすぎる
        val huge = "[00:01.00]" + "あ".repeat(ImportedLyricsStore.MAX_CHARS)
        assertNull(store.import("a|b|100", "曲A", "", 100, "song.lrc", huge))
        // 曲名が無い
        assertNull(store.import("a|b|100", "", "", 100, "song.lrc", lrc))
        // 弾いたあとに残っていない
        assertTrue(store.list().isEmpty())
    }

    @Test
    fun `extension is sniffed from content when missing`() {
        val store = store()
        assertEquals("lrc", store.import("a|b|100", "曲A", "", 100, "lyrics", lrc)?.format)
        assertEquals("ttml", store.import("c|d|200", "曲B", "", 200, "lyrics", ttml)?.format)
    }

    @Test
    fun `same title with different durations stays separate`() {
        val store = store()
        store.import("曲|歌手|100", "曲", "歌手", 100, "studio.lrc", lrc)
        store.import("曲|歌手|200", "曲", "歌手", 200, "live.lrc", lrc.replace("君と", "LIVE 君と"))
        assertEquals("studio.lrc", store.find("曲|歌手|100")!!.first.originalName)
        assertEquals("live.lrc", store.find("曲|歌手|200")!!.first.originalName)
        // 知らない長さのバージョンには出ない
        assertNull(store.find("曲|歌手|300"))
    }

    @Test
    fun `import again replaces and remove deletes`() {
        val store = store()
        store.import("a|b|100", "曲A", "", 100, "old.lrc", lrc)
        store.import("a|b|100", "曲A", "", 100, "new.lrc", lrc.replace("君と", "新しい 君と"))
        assertEquals(1, store.list().size)
        assertEquals("new.lrc", store.find("a|b|100")!!.first.originalName)

        store.remove("a|b|100")
        assertNull(store.find("a|b|100"))
        assertTrue(store.list().isEmpty())
    }
}
