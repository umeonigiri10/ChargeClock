package com.umeonigiri.chargescreensaver.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsProviderChainConsensusTest {

    private val request = LyricsRequest.of("Example Track", "Example Artist", 240_000L)

    private val sharedLyrics = listOf(
        "静かな川の流れを見つめながら遠くの山の形をゆっくり眺めている",
        "小さな風が木々の間を通り抜けて新しい季節の訪れを知らせてくれる",
        "昨日まで知らなかった道を歩きながら街の景色をひとつずつ覚えていく",
        "夜空に浮かぶ星の光を目印にして明日へ続く道を探している",
        "窓辺に差し込む朝の光を受けて今日も少しずつ前へ進んでいく"
    )

    private fun song(
        provider: LyricsProvider,
        artist: String = "Example Artist",
        lines: List<String> = sharedLyrics
    ): LyricsSong = LyricsSong(
        synced = lines.mapIndexed { index, text ->
            LyricLine(index * 5_000L, text)
        },
        plain = null,
        instrumental = false,
        trackName = "Example Track",
        artistName = artist,
        durationSec = 240,
        provider = provider
    )

    @Test
    fun `adopts the higher priority provider after two sources corroborate`() {
        val tried = mutableListOf<LyricsProvider>()
        val result = LyricsProviderChain.resolveConsensus(
            providers = listOf(LyricsProvider.LRC_RED, LyricsProvider.AMLL, LyricsProvider.BETTER_LYRICS),
            request = request
        ) { provider ->
            tried += provider
            LyricsLookup.Found(song(provider))
        }

        assertEquals(listOf(LyricsProvider.LRC_RED, LyricsProvider.AMLL), tried)
        assertEquals(
            LyricsProvider.LRC_RED,
            (result.lookup as LyricsLookup.Found).song.provider
        )
    }

    @Test
    fun `same wrong artist from two providers is still rejected`() {
        val tried = mutableListOf<LyricsProvider>()
        val result = LyricsProviderChain.resolveConsensus(
            providers = listOf(LyricsProvider.LRC_RED, LyricsProvider.AMLL),
            request = request
        ) { provider ->
            tried += provider
            // 本文は完全一致でも、アーティストが要求曲と異なる。
            LyricsLookup.Found(song(provider, artist = "Different Artist"))
        }

        assertEquals(listOf(LyricsProvider.LRC_RED, LyricsProvider.AMLL), tried)
        assertTrue(result.lookup is LyricsLookup.NotFound)
    }

    @Test
    fun `strong metadata allows a single source when no consensus exists`() {
        val differentLyrics = listOf(
            "海辺の小さな町を歩きながら遠くに見える灯台の光を探している",
            "古い地図に書かれた道をたどり知らない景色に出会っていく",
            "雨のあとに広がった空を見上げて新しい一日を迎えている",
            "静かな駅のホームで次に来る列車の音を待っている",
            "窓の向こうの街並みを眺めながらゆっくりと時間が過ぎていく"
        )
        val result = LyricsProviderChain.resolveConsensus(
            providers = listOf(LyricsProvider.LRC_RED, LyricsProvider.AMLL),
            request = request
        ) { provider ->
            LyricsLookup.Found(song(provider, lines = if (provider == LyricsProvider.LRC_RED) {
                sharedLyrics
            } else {
                differentLyrics
            }))
        }

        assertEquals(
            LyricsProvider.LRC_RED,
            (result.lookup as LyricsLookup.Found).song.provider
        )
    }

    @Test
    fun `a single short common phrase does not count as consensus`() {
        val a = listOf(
            "同じ短いフレーズ",
            "こちらには別の展開が続いていく青い景色を越えて遠くまで歩く",
            "静かな場所で新しい道を探している昨日とは違う風が頬をそっと通り過ぎる",
            "小さな灯りを目印にして先へ進んでいく窓の外には広い空が続いている"
        )
        val b = listOf(
            "同じ短いフレーズ",
            "こちらとは違う物語が始まっていく雨上がりの空を見上げて深呼吸する",
            "いつか見た景色を思い出している遠くの駅から新しい列車が走り出す",
            "窓の向こうに広がる街並みを眺めている静かな夜に星がひとつ灯る"
        )
        val result = LyricsProviderChain.resolveConsensus(
            providers = listOf(LyricsProvider.LRC_RED, LyricsProvider.AMLL),
            request = request
        ) { provider ->
            LyricsLookup.Found(
                song(
                    provider,
                    lines = if (provider == LyricsProvider.LRC_RED) a else b
                )
            )
        }

        // 合議は成立しない。メタデータが強い単独候補として LRC_RED を採用する。
        assertEquals(
            LyricsProvider.LRC_RED,
            (result.lookup as LyricsLookup.Found).song.provider
        )
        val notes = result.notes.values.flatten()
        assertTrue(notes.none { it.contains("歌詞が一致") })
        assertTrue(notes.any { it.contains("他提供元に一致なし（単独）") })
    }

    @Test
    fun `unavailable is preserved when no source finds a song`() {
        var call = 0
        val result = LyricsProviderChain.resolveConsensus(
            providers = listOf(LyricsProvider.LRC_RED, LyricsProvider.AMLL),
            request = request
        ) {
            call++
            if (call == 1) LyricsLookup.NotFound else LyricsLookup.Unavailable
        }

        assertTrue(result.lookup is LyricsLookup.Unavailable)
    }

    @Test
    fun `not found is returned when every source has no song`() {
        val result = LyricsProviderChain.resolveConsensus(
            providers = listOf(LyricsProvider.LRC_RED, LyricsProvider.AMLL),
            request = request
        ) { LyricsLookup.NotFound }

        assertTrue(result.lookup is LyricsLookup.NotFound)
    }
}
