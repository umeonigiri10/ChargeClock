package com.umeonigiri.chargescreensaver.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v2.5.27: at Music の名前・デザイン刷新で足した純粋ロジックのテスト。
 *
 *  - ヘッダーの短い期間ラベル（2026/12・2026年）
 *  - フッターのカウント基準の注記（実装 = 50% と一致）
 *  - 広告セッションの除外（Spotify の Advertisement 等）
 *  - 詳細画面の検索フィルタと「再生中」行の強調判定
 */
class AtMusicV2527LogicTest {

    // ---------------------------------------------------------- 文言

    @Test
    fun `ヘッダーの期間ラベルは月をスラッシュ区切り年は年表記`() {
        assertEquals("2026/12", AtMusicText.shortPeriodText(AtMusicPeriod.Month("2026-12")))
        assertEquals("2026/01", AtMusicText.shortPeriodText(AtMusicPeriod.Month("2026-01")))
        assertEquals("2026年", AtMusicText.shortPeriodText(AtMusicPeriod.Year(2026)))
    }

    @Test
    fun `カウント基準の注記は現行の50パーセント基準と一致する`() {
        assertTrue(AtMusicText.COUNTING_NOTE.contains("50%"))
        assertTrue(AtMusicText.COUNTING_NOTE.contains("1回"))
        assertEquals(50L, AtMusicTracker.PLAY_THRESHOLD_PERCENT)
        // 曲名が分からないときは回数を数えない実装と、注記の文言が食い違わないこと。
        assertEquals(null, AtMusicTracker.playThresholdSeconds(0L))
    }

    // ---------------------------------------------------------- 広告の除外

    @Test
    fun `広告セッションはタイトルやアーティストの広告ラベルで除外する`() {
        assertTrue(AtMusicAdFilter.isAd("Advertisement", "Spotify"))
        assertTrue(AtMusicAdFilter.isAd("Advertisement", ""))
        assertTrue(AtMusicAdFilter.isAd("広告", "Spotify"))
        assertTrue(AtMusicAdFilter.isAd("スポンサー", ""))
        assertTrue(AtMusicAdFilter.isAd("Spotify", "Advertisement"))
        assertTrue(AtMusicAdFilter.isAd("Publicité", "Spotify"))
        assertTrue(AtMusicAdFilter.isAd("广告", ""))
    }

    @Test
    fun `mediaIdがspotifyの広告なら除外する`() {
        assertTrue(AtMusicAdFilter.isAd("Sunshine", "ワンリパブリック", mediaId = "spotify:ad:123456"))
        assertTrue(AtMusicAdFilter.isAd("Sunshine", "ワンリパブリック", mediaId = "SPOTIFY:AD:abc"))
    }

    @Test
    fun `普通の曲は広告として除外しない`() {
        assertFalse(AtMusicAdFilter.isAd("Sunshine", "ワンリパブリック"))
        assertFalse(AtMusicAdFilter.isAd("碧天伴走", "MyGO!!!!!"))
        assertFalse(AtMusicAdFilter.isAd("The Nights", "アヴィーチー", mediaId = "spotify:track:abc"))
        // 短い "ad" を単語として拾わない（曲名に ad を含む曲は多い）。
        assertFalse(AtMusicAdFilter.isAd("Radioactive", "Imagine Dragons"))
        assertFalse(AtMusicAdFilter.isAd("Adventure", "YOASOBI"))
    }

    // ---------------------------------------------------------- 検索

    private val songs = listOf(
        AtMusicSong("Sunshine", "ワンリパブリック", 22, 4000L),
        AtMusicSong("碧天伴走", "MyGO!!!!!", 18, 3400L),
        AtMusicSong("The Nights", "アヴィーチー", 16, 3000L)
    )

    private val artists = listOf(
        AtMusicArtist("MyGO!!!!!", 96, 12800L),
        AtMusicArtist("NTE10AM", 70, 8800L),
        AtMusicArtist("トゲナシトゲアリ", 67, 10200L)
    )

    @Test
    fun `検索は空文字なら全件そのまま返す`() {
        assertEquals(songs, AtMusicQuery.filterSongs(songs, ""))
        assertEquals(songs, AtMusicQuery.filterSongs(songs, "   "))
        assertEquals(artists, AtMusicQuery.filterArtists(artists, ""))
    }

    @Test
    fun `検索は曲名とアーティスト名の部分一致で絞る`() {
        assertEquals(listOf("Sunshine"), AtMusicQuery.filterSongs(songs, "sun").map { it.title })
        assertEquals(listOf("Sunshine"), AtMusicQuery.filterSongs(songs, "ワンリ").map { it.title })
        assertEquals(listOf("碧天伴走"), AtMusicQuery.filterSongs(songs, "mygo").map { it.title })
        assertEquals(emptyList<AtMusicSong>(), AtMusicQuery.filterSongs(songs, "存在しない曲"))
    }

    @Test
    fun `アーティスト検索はアーティスト名の部分一致`() {
        assertEquals(listOf("MyGO!!!!!"), AtMusicQuery.filterArtists(artists, "mygo").map { it.artist })
        assertEquals(listOf("トゲナシトゲアリ"), AtMusicQuery.filterArtists(artists, "トゲ").map { it.artist })
    }

    // ---------------------------------------------------------- 再生中の強調

    @Test
    fun `再生中の曲は曲名の一致で強調し大文字小文字は無視する`() {
        assertTrue(AtMusicHighlight.isPlayingSong(songs[0], "sunshine"))
        assertFalse(AtMusicHighlight.isPlayingSong(songs[1], "sunshine"))
        assertFalse(AtMusicHighlight.isPlayingSong(songs[0], null))
        assertFalse(AtMusicHighlight.isPlayingSong(songs[0], "  "))
    }

    @Test
    fun `再生中のアーティストは名前の一致で強調する`() {
        assertTrue(AtMusicHighlight.isPlayingArtist(artists[0], "MyGO!!!!!"))
        assertTrue(AtMusicHighlight.isPlayingArtist(artists[1], "nte10am"))
        assertFalse(AtMusicHighlight.isPlayingArtist(artists[2], "MyGO!!!!!"))
        assertFalse(AtMusicHighlight.isPlayingArtist(artists[0], ""))
    }
}
