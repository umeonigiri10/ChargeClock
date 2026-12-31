package com.umeonigiri.chargescreensaver.ui

import com.umeonigiri.chargescreensaver.data.AtMusicArtist
import com.umeonigiri.chargescreensaver.data.AtMusicPeriod
import com.umeonigiri.chargescreensaver.data.AtMusicSnapshot
import com.umeonigiri.chargescreensaver.data.AtMusicSong
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v2.5.28: 本家『Music Widget』v4.0.2 の at Music UI コードを取り込んだときの
 * 純粋ロジック（シェイプ・背景配置・シード・共有カードのレイアウト・文言）のテスト。
 */
class AtMusicV2528DesignTest {

    // ---------------------------------------------------------- シェイプバッジ

    @Test
    fun `順位バッジのシェイプは25種類で重複なし`() {
        assertEquals(25, RankBadgeShapes.IDS.size)
        assertEquals(25, RankBadgeShapes.IDS.toSet().size)
    }

    @Test
    fun `同じシードならシェイプの並びは同じで別シードなら変わる`() {
        val a = RankBadgeShapes.shuffled(1234L)
        val b = RankBadgeShapes.shuffled(1234L)
        assertEquals(a, b)
        assertEquals(RankBadgeShapes.IDS.toSet(), a.toSet())
        assertNotEquals(a, RankBadgeShapes.shuffled(5678L))
    }

    @Test
    fun `1から3位だけ図形バッジを使い4位以降は数字だけ`() {
        assertTrue(isShapeBadgeRank(1))
        assertTrue(isShapeBadgeRank(2))
        assertTrue(isShapeBadgeRank(3))
        assertFalse(isShapeBadgeRank(4))
        assertFalse(isShapeBadgeRank(170))
    }

    // ---------------------------------------------------------- 背景とシード

    @Test
    fun `背景の図形は16個で同じシードなら同じ配置になる`() {
        val a = AtMusicShapes.backdrop(42L)
        val b = AtMusicShapes.backdrop(42L)
        assertEquals(16, a.size)
        assertEquals(a, b)
        for (s in a) {
            assertTrue(s.id in RankBadgeShapes.IDS)
            assertTrue(s.sizeFrac in 0.30f..0.76f)
            assertTrue(s.alpha in 0.55f..1.0f)
        }
        assertNotEquals(a, AtMusicShapes.backdrop(43L))
    }

    @Test
    fun `期間ごとのシードは同じ期間なら同じで別の期間なら変わる`() {
        val session = 987654321L
        assertEquals(atMusicShapeSeed(session, "M:2026-12"), atMusicShapeSeed(session, "M:2026-12"))
        assertNotEquals(atMusicShapeSeed(session, "M:2026-12"), atMusicShapeSeed(session, "M:2026-11"))
        assertNotEquals(atMusicShapeSeed(session, "M:2026-12"), atMusicShapeSeed(session, "Y:2026"))
    }

    // ---------------------------------------------------------- 共有カード

    private val snapshot = AtMusicSnapshot(
        period = AtMusicPeriod.Month("2026-12"),
        totalSeconds = 53 * 3600L + 55 * 60L,
        totalPlays = 1234,
        songs = listOf(
            AtMusicSong("Sunshine", "ワンリパブリック", 24, 4000L),
            AtMusicSong("碧天伴走", "MyGO!!!!!", 20, 3400L),
            AtMusicSong("The Nights", "アヴィーチー", 15, 3000L)
        ),
        artists = listOf(
            AtMusicArtist("騒音のない世界", 174, 9660L),
            AtMusicArtist("MyGO!!!!!", 115, 12600L),
            AtMusicArtist("NTE10AM", 91, 8700L)
        )
    )

    @Test
    fun `共有カードは9対16の1080x1920が基本`() {
        val layout = AtMusicShareCard.computeLayout(3, 3) { 600f }
        assertEquals(1080, layout.width)
        assertEquals(1920, layout.height)
        assertEquals(1f, layout.heroScale)
        assertTrue(layout.footerBaseline < layout.height)
    }

    @Test
    fun `ヒーローが横幅を超えるときは縮小して収める`() {
        val wide = AtMusicShareCard.computeLayout(3, 3) { 5000f }
        assertTrue(wide.heroScale < 1f)
        assertTrue(wide.heroRight <= 1080f - 64f - 4f)
    }

    @Test
    fun `共有カードの文言はat Musicと実際の期間表記`() {
        val labels = AtMusicShareCard.labels(snapshot)
        assertEquals("2026/12", labels.period)
        assertEquals("53時間55分", labels.duration)
        assertEquals("よく聴いた曲", labels.songsTitle)
        assertEquals("よく聴いたアーティスト", labels.artistsTitle)
        assertTrue(labels.footer.contains("at Music"))
        assertTrue(labels.songLines.first().contains("Sunshine"))
    }
}
