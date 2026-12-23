package com.umeonigiri.chargescreensaver.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.6.7: 歌詞の取得状態から、画面に出す状態を決める判定。
 *
 * 依頼：「歌詞取得中は歌詞取得中と歌詞を表示する部分に表示し、歌詞がない場合は
 * Lyrics by 〜の部分は表示しないようにして」。
 *
 * 「歌詞取得中…」を出してよいのは、まだ結果が無い（これから取りに行く）ときだけ。
 * すでに「歌詞が無い」と分かっている曲では出さない（曲送りのたびに一瞬だけ出るのを防ぐ）。
 */
class LyricsLoadStateTest {

    private fun syncedSong(provider: LyricsProvider = LyricsProvider.LRCLIB) = LyricsSong(
        synced = listOf(
            LyricLine(1_000L, "最初の行"),
            LyricLine(5_000L, "次の行")
        ),
        plain = null,
        instrumental = false,
        trackName = "曲名",
        artistName = "アーティスト",
        durationSec = 240,
        provider = provider
    )

    @Test
    fun `まだ取りに行っていない曲は歌詞取得中`() {
        assertEquals(LyricsUiState.Loading, LyricsLoadState.of(null))
        assertTrue(LyricsLoadState.isLoading(LyricsUiState.Loading))
    }

    @Test
    fun `同期歌詞が取れたら歌詞を出す`() {
        val song = syncedSong(LyricsProvider.LRC_RED)
        val state = LyricsLoadState.of(LyricsLookup.Found(song))
        assertTrue(state is LyricsUiState.Ready)
        assertSame(song, (state as LyricsUiState.Ready).song)
        assertFalse(LyricsLoadState.isLoading(state))
    }

    @Test
    fun `見つからなかった曲は取りに行かない表示にしない`() {
        assertEquals(LyricsUiState.Hidden, LyricsLoadState.of(LyricsLookup.NotFound))
        assertFalse(LyricsLoadState.isLoading(LyricsUiState.Hidden))
    }

    @Test
    fun `通信できなかったときも取得中に戻さない`() {
        assertEquals(LyricsUiState.Hidden, LyricsLoadState.of(LyricsLookup.Unavailable))
    }

    @Test
    fun `インスト曲とプレーン歌詞だけの曲は歌詞なし`() {
        val instrumental = syncedSong().copy(synced = emptyList(), instrumental = true)
        assertEquals(
            LyricsUiState.Hidden,
            LyricsLoadState.of(LyricsLookup.Found(instrumental))
        )
        val plainOnly = syncedSong().copy(synced = emptyList(), plain = "歌詞の本文だけ")
        assertEquals(
            LyricsUiState.Hidden,
            LyricsLoadState.of(LyricsLookup.Found(plainOnly))
        )
    }

    @Test
    fun `間奏の行だけの曲は歌詞なし`() {
        // 本文が空のタイムスタンプ行しか無い LRC は「歌詞なし」として扱う（既存の hasSynced）。
        val interludeOnly = syncedSong().copy(synced = listOf(LyricLine(0L, "")))
        assertEquals(
            LyricsUiState.Hidden,
            LyricsLoadState.of(LyricsLookup.Found(interludeOnly))
        )
    }

    @Test
    fun `同じ曲を取り直すときは出ている歌詞をそのまま見せる`() {
        // 曲の長さが後から分かった・提供元の設定を変えた、などの取り直し。
        val ready = LyricsUiState.Ready(syncedSong())
        assertEquals(
            ready,
            LyricsLoadState.merge(ready, LyricsUiState.Loading, title = "曲名", artist = "アーティスト")
        )
    }

    @Test
    fun `別の曲に変わったときは歌詞取得中に戻す`() {
        val ready = LyricsUiState.Ready(syncedSong())
        assertEquals(
            LyricsUiState.Loading,
            LyricsLoadState.merge(ready, LyricsUiState.Loading, title = "次の曲", artist = "アーティスト")
        )
    }

    @Test
    fun `歌詞が出ていないときはそのまま新しい状態を使う`() {
        assertEquals(
            LyricsUiState.Loading,
            LyricsLoadState.merge(LyricsUiState.Hidden, LyricsUiState.Loading, "曲名", "アーティスト")
        )
        assertEquals(
            LyricsUiState.Hidden,
            LyricsLoadState.merge(
                LyricsUiState.Ready(syncedSong()),
                LyricsUiState.Hidden,
                "曲名",
                "アーティスト"
            )
        )
    }

    @Test
    fun `同じ曲かの判定は表記ゆれをならす`() {
        val song = syncedSong()
        assertTrue(LyricsLoadState.sameSong(song, "  曲名 ", "アーティスト"))
        assertTrue(LyricsLoadState.sameSong(song, "曲名", "アーティスト "))
        assertFalse(LyricsLoadState.sameSong(song, "曲名", "別のアーティスト"))
        assertFalse(LyricsLoadState.sameSong(song.copy(trackName = ""), "曲名", "アーティスト"))
    }
}
