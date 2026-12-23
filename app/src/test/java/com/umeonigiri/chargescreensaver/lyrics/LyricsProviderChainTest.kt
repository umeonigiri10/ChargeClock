package com.umeonigiri.chargescreensaver.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsProviderChainTest {

    private fun song(provider: LyricsProvider, synced: Boolean): LyricsSong = LyricsSong(
        synced = if (synced) listOf(LyricLine(1_000L, "歌詞")) else emptyList(),
        plain = if (synced) null else "プレーン歌詞",
        instrumental = false,
        provider = provider
    )

    @Test
    fun `stops at the first provider that has synced lyrics`() {
        val tried = mutableListOf<LyricsProvider>()
        val result = LyricsProviderChain.resolve(LyricsProvider.DEFAULT_ORDER) { provider ->
            tried += provider
            LyricsLookup.Found(song(provider, synced = true))
        }
        assertEquals(listOf(LyricsProvider.LRC_RED), tried)
        assertEquals(LyricsProvider.LRC_RED, ((result as LyricsLookup.Found).song).provider)
    }

    @Test
    fun `falls through providers that do not know the song`() {
        val tried = mutableListOf<LyricsProvider>()
        val result = LyricsProviderChain.resolve(
            listOf(LyricsProvider.LRC_RED, LyricsProvider.NETEASE, LyricsProvider.LRCLIB)
        ) { provider ->
            tried += provider
            when (provider) {
                LyricsProvider.LRC_RED -> LyricsLookup.NotFound
                LyricsProvider.LOCAL -> LyricsLookup.NotFound
                LyricsProvider.AMLL -> LyricsLookup.NotFound
                LyricsProvider.UNISON -> LyricsLookup.NotFound
                LyricsProvider.NETEASE -> LyricsLookup.Found(song(provider, synced = false))
                LyricsProvider.LRCLIB -> LyricsLookup.Found(song(provider, synced = true))
                LyricsProvider.BETTER_LYRICS,
                LyricsProvider.QQ_MUSIC,
                LyricsProvider.KUGOU,
                LyricsProvider.LRCMUX -> LyricsLookup.NotFound
            }
        }
        // プレーン歌詞だけの提供元があっても、後ろの同期歌詞を採用する（画面は同期歌詞だけを出す）
        assertEquals(listOf(LyricsProvider.LRC_RED, LyricsProvider.NETEASE, LyricsProvider.LRCLIB), tried)
        assertEquals(LyricsProvider.LRCLIB, (result as LyricsLookup.Found).song.provider)
    }

    @Test
    fun `returns plain lyrics when nothing has synced lines`() {
        val result = LyricsProviderChain.resolve(
            listOf(LyricsProvider.NETEASE, LyricsProvider.LRCLIB)
        ) { provider ->
            if (provider == LyricsProvider.NETEASE) LyricsLookup.Found(song(provider, synced = false))
            else LyricsLookup.NotFound
        }
        assertEquals(LyricsProvider.NETEASE, (result as LyricsLookup.Found).song.provider)
    }

    @Test
    fun `treats a network failure as unavailable but a miss as not found`() {
        assertEquals(
            LyricsLookup.NotFound,
            LyricsProviderChain.resolve(listOf(LyricsProvider.LRCLIB)) { LyricsLookup.NotFound }
        )
        assertEquals(
            LyricsLookup.Unavailable,
            LyricsProviderChain.resolve(listOf(LyricsProvider.LRCLIB)) { LyricsLookup.Unavailable }
        )
        // どれかが通信できなかったなら、次に再生したとき取り直せるように Unavailable
        assertEquals(
            LyricsLookup.Unavailable,
            LyricsProviderChain.resolve(
                listOf(LyricsProvider.LRC_RED, LyricsProvider.NETEASE)
            ) { provider ->
                if (provider == LyricsProvider.LRC_RED) LyricsLookup.Unavailable else LyricsLookup.NotFound
            }
        )
    }

    @Test
    fun `all providers off means no lookup`() {
        var called = false
        val result = LyricsProviderChain.resolve(emptyList()) {
            called = true
            LyricsLookup.NotFound
        }
        assertEquals(LyricsLookup.NotFound, result)
        assertTrue(!called)
    }
}

