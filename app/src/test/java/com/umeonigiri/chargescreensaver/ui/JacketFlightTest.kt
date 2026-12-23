package com.umeonigiri.chargescreensaver.ui

import androidx.compose.ui.geometry.Rect
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.9.6: 通常画面⇄音楽プレーヤーモードのジャケットの1枚移動（計算部分）。
 *
 * 依頼：「2重に表示されず、1枚のまま滑らかに移動・拡大縮小する」アニメーション。
 * ここでは実際の端末サイズに近い矩形で、
 *  - 開始と終了のあいだを連続的に通り、途中で飛ばない
 *  - どのフレームでも画面の外へ出ない
 *  - 到着側のジャケットが計測できていないときは、飛ばさずフェードに任せる
 * を固定する。
 */
class JacketFlightTest {

    /** 縦向き（411×891dp / 420dpi ≒ 1080×2340px）の画面。 */
    private val screenW = 1080f
    private val screenH = 2340f

    /** 通常画面のサムネジャケット（84dp・10dp 角丸）。 */
    private fun clockSite(): JacketSite = JacketSite(
        rect = Rect(left = 60f, top = 1760f, right = 60f + 220f, bottom = 1760f + 220f),
        cornerRatio = AlbumArtZoom.THUMB_CORNER_RADIUS_DP / MediaBandStyle.ART_SIZE_DP
    )

    /** プレーヤーモードの大ジャケット（中央・大きい・18dp 角丸）。 */
    private fun playerSite(): JacketSite = JacketSite(
        rect = Rect(left = 90f, top = 520f, right = 990f, bottom = 1420f),
        cornerRatio = PlayerModeStyle.ART_CORNER_DP / 300f
    )

    @Test
    fun `始まりと終わりは記録した位置そのもの`() {
        val from = clockSite().rect
        val to = playerSite().rect
        val start = JacketFlightMotion.lerpRect(from, to, 0f)
        val end = JacketFlightMotion.lerpRect(from, to, 1f)
        assertEquals(from.left, start.left, 0.01f)
        assertEquals(from.bottom, start.bottom, 0.01f)
        assertEquals(to.left, end.left, 0.01f)
        assertEquals(to.bottom, end.bottom, 0.01f)
    }

    @Test
    fun `途中は開始と終了のあいだを連続的に通り、飛ばない`() {
        val from = clockSite().rect
        val to = playerSite().rect
        var previous = from
        for (step in 0..100) {
            val t = step / 100f
            val rect = JacketFlightMotion.lerpRect(from, to, t)
            // 中心・四辺とも単調に動く（途中で行ったり来たりしない）
            assertTrue("$t: 中心Xが戻った", rect.center.x >= previous.center.x - 0.01f)
            assertTrue("$t: 中心Yが戻った", rect.center.y <= previous.center.y + 0.01f)
            assertTrue("$t: 幅が縮んだ", rect.width >= previous.width - 0.01f)
            assertTrue("$t: 高さが縮んだ", rect.height >= previous.height - 0.01f)
            // 1ステップで画面の1/4以上飛ばない（＝滑らか）
            assertTrue(
                "$t: 1フレームで飛びすぎ ($previous → $rect)",
                kotlin.math.abs(rect.center.y - previous.center.y) < screenH / 4f
            )
            previous = rect
        }
    }

    @Test
    fun `移動のどのフレームでもジャケットは画面の外へ出ない`() {
        val from = clockSite().rect
        val to = playerSite().rect
        for (step in 0..100) {
            val rect = JacketFlightMotion.lerpRect(from, to, step / 100f)
            assertTrue(
                "${step / 100f}: 画面の外へ出た $rect",
                JacketFlightMotion.isInsideScreen(rect, screenW, screenH)
            )
        }
    }

    @Test
    fun `閉じるときも逆向きに同じ道を通り、画面の外へ出ない`() {
        val from = playerSite().rect
        val to = clockSite().rect
        for (step in 0..100) {
            val rect = JacketFlightMotion.lerpRect(from, to, step / 100f)
            assertTrue(
                "閉じる途中 ${step / 100f}: 画面の外へ出た $rect",
                JacketFlightMotion.isInsideScreen(rect, screenW, screenH)
            )
        }
        // 開く動きの裏返しになっている
        val openMid = JacketFlightMotion.lerpRect(clockSite().rect, playerSite().rect, 0.5f)
        val closeMid = JacketFlightMotion.lerpRect(playerSite().rect, clockSite().rect, 0.5f)
        assertEquals(openMid.center.x, closeMid.center.x, 1f)
        assertEquals(openMid.center.y, closeMid.center.y, 1f)
    }

    @Test
    fun `横向きでも画面の外へ出ない`() {
        // 横向き（891×411dp ≒ 2340×1080px）: 通常画面は右ペイン、プレーヤーは左ペイン。
        val wideW = 2340f
        val wideH = 1080f
        val from = Rect(1500f, 700f, 1700f, 900f)
        val to = Rect(300f, 200f, 1000f, 900f)
        for (step in 0..100) {
            val rect = JacketFlightMotion.lerpRect(from, to, step / 100f)
            assertTrue(
                "横向き ${step / 100f}: 画面の外へ出た $rect",
                JacketFlightMotion.isInsideScreen(rect, wideW, wideH)
            )
        }
    }

    @Test
    fun `角丸は大きさに比例して変わる`() {
        val small = JacketFlightMotion.cornerRadiusPx(10f / 84f, 18f / 300f, 0f, width = 220f)
        val large = JacketFlightMotion.cornerRadiusPx(10f / 84f, 18f / 300f, 1f, width = 900f)
        assertTrue("始まりの角丸が大きすぎる: $small", small < 30f)
        assertTrue("到着の角丸が小さすぎる: $large", large > 45f)
        val mid = JacketFlightMotion.cornerRadiusPx(10f / 84f, 18f / 300f, 0.5f, width = 560f)
        assertTrue("途中の角丸が範囲外: $mid", mid in 20f..70f)
    }

    @Test
    fun `角丸の比が異常でも暴れない`() {
        val radius = JacketFlightMotion.cornerRadiusPx(5f, -3f, 0.5f, width = 200f)
        assertTrue("異常な比で角丸が暴れた: $radius", radius in 0f..200f * 0.35f)
    }

    @Test
    fun `一時停止中の0_94倍も到着の矩形に掛かる`() {
        val layout = Rect(100f, 100f, 500f, 500f)
        val drawn = JacketFlightMotion.scaleAboutCenter(layout, PlayerModeStyle.SCALE_PAUSED)
        assertEquals(300f, drawn.center.x, 0.01f)
        assertEquals(400f * PlayerModeStyle.SCALE_PAUSED, drawn.width, 0.01f)
    }

    @Test
    fun `ジャケットの切り取りは中央Crop`() {
        // 正方形の画像を横長（2:1）に描く → 上下を均等に切る
        val wide = JacketFlightMotion.centerCrop(100, 100, 2f)
        assertEquals(100f, wide.width, 0.01f)
        assertEquals(50f, wide.height, 0.01f)
        assertEquals(25f, wide.top, 0.01f)
        // 縦長に描く → 左右を均等に切る
        val tall = JacketFlightMotion.centerCrop(100, 100, 0.5f)
        assertEquals(50f, tall.width, 0.01f)
        assertEquals(100f, tall.height, 0.01f)
        assertEquals(25f, tall.left, 0.01f)
    }

    @Test
    fun `画面からはみ出したジャケットは外とみなす`() {
        assertTrue(JacketFlightMotion.isInsideScreen(Rect(0f, 0f, 100f, 100f), 1080f, 2340f))
        assertFalse(JacketFlightMotion.isInsideScreen(Rect(-30f, 0f, 100f, 100f), 1080f, 2340f))
        assertFalse(JacketFlightMotion.isInsideScreen(Rect(0f, 0f, 1400f, 100f), 1080f, 2340f))
    }

    // ------------------------------------------------ 計測と状態

    @Test
    fun `到着側が計測できないときは動かさずフェードに任せる`() = runBlocking {
        val flight = JacketFlightState()
        flight.record(JacketSiteRole.CLOCK, clockSite())
        var frames = 0
        val started = runJacketFlight(flight, open = true, awaitFrame = { frames++ })
        assertFalse("到着側が無いのに移動を始めた", started)
        assertFalse(flight.flying)
        assertTrue("待ちが短すぎる: $frames", frames >= JacketFlightSpec.WAIT_FRAMES)
    }

    @Test
    fun `動かす前のジャケットが無いときは待たずに諦める`() = runBlocking {
        val flight = JacketFlightState()
        // 閉じる向き（プレーヤー → 通常画面）だが、プレーヤー側のジャケットはまだ計測できていない。
        flight.record(JacketSiteRole.CLOCK, clockSite())
        var frames = 0
        val started = runJacketFlight(flight, open = false, awaitFrame = { frames++ })
        assertFalse(started)
        assertEquals("動かす前が無いのに待った", 0, frames)
    }

    @Test
    fun `到着側が計測できれば1枚移動を始め、到着先の更新についてくる`() = runBlocking {
        val flight = JacketFlightState()
        flight.record(JacketSiteRole.CLOCK, clockSite())
        var frames = 0
        val started = runJacketFlight(
            flight,
            open = true,
            awaitFrame = {
                frames++
                // 1フレーム目で到着側が置かれる
                flight.record(JacketSiteRole.PLAYER, playerSite())
            }
        )
        assertTrue("遷移が始まらなかった", started)
        assertTrue(flight.flying)
        assertEquals("到着側の計測を1フレームで拾えていない", 1, frames)
        assertEquals(clockSite().rect, flight.from(FlightPart.ART)?.rect)
        assertEquals(playerSite().rect, flight.to(FlightPart.ART)?.rect)

        // 到着側のレイアウトが少し動いたら、移動先もその位置へ
        val moved = playerSite().copy(rect = playerSite().rect.translate(0f, -40f))
        flight.record(JacketSiteRole.PLAYER, moved)
        assertEquals(moved.rect, flight.to(FlightPart.ART)?.rect)
        // 逆向き（渡していない側）の更新では動かない
        flight.record(JacketSiteRole.CLOCK, clockSite().copy(rect = Rect(0f, 0f, 10f, 10f)))
        assertEquals(moved.rect, flight.to(FlightPart.ART)?.rect)
    }

    @Test
    fun `ジャケットが消えたら記録を忘れる`() {
        val flight = JacketFlightState()
        flight.register(JacketSiteRole.PLAYER)
        flight.register(JacketSiteRole.PLAYER)
        flight.record(JacketSiteRole.PLAYER, playerSite())
        flight.unregister(JacketSiteRole.PLAYER)
        assertEquals("まだ1枚残っているのに忘れた", playerSite().rect, flight.siteOf(JacketSiteRole.PLAYER)?.rect)
        flight.unregister(JacketSiteRole.PLAYER)
        assertNull("消えたのに場所が残っている", flight.siteOf(JacketSiteRole.PLAYER))
    }

    @Test
    fun `移動を終えるとオーバーレイを外す`() {
        val flight = JacketFlightState()
        flight.record(JacketSiteRole.CLOCK, clockSite())
        flight.record(JacketSiteRole.PLAYER, playerSite())
        flight.begin(JacketSiteRole.CLOCK, JacketSiteRole.PLAYER, setOf(FlightPart.ART))
        assertTrue(flight.flying)
        flight.finish()
        assertFalse("移動が終わったのにオーバーレイが残る", flight.flying)
        assertTrue("移動が終わったのに部品が残る", flight.parts.isEmpty())
    }

    @Test
    fun `大きさの無いジャケットは記録しない`() {
        val flight = JacketFlightState()
        flight.record(JacketSiteRole.CLOCK, JacketSite(Rect(0f, 0f, 0f, 0f), 0.1f))
        assertNull(flight.siteOf(JacketSiteRole.CLOCK))
    }

    // --------------------------------- v1.9.7: 曲名・歌手名と操作バーも一緒に運ぶ

    /** 通常画面の曲名（ジャケットの右となりの細い箱）。 */
    private fun clockInfo() = JacketSite(Rect(300f, 1_770f, 1_020f, 1_830f), 0f)

    /** プレーヤーの曲名（全幅・大きい）。 */
    private fun playerInfo() = JacketSite(Rect(60f, 1_300f, 1_020f, 1_460f), 0f)

    @Test
    fun `曲名とボタンは両側に計測があるときだけ一緒に運ぶ`() = runBlocking {
        val flight = JacketFlightState()
        flight.record(JacketSiteRole.CLOCK, clockSite())
        flight.record(JacketSiteRole.PLAYER, playerSite())
        // 通常画面側にだけ曲名がある（プレーヤー側はまだ計測できていない）
        flight.record(JacketSiteRole.CLOCK, clockInfo(), FlightPart.INFO)
        val started = runJacketFlight(flight, open = true, awaitFrame = {})
        assertTrue("移動が始まらなかった", started)
        assertEquals("ジャケットだけを運ぶはず", setOf(FlightPart.ART), flight.parts)
        assertFalse("片側しか無い曲名を隠してしまった", flight.isHidden(FlightPart.INFO))
    }

    @Test
    fun `両側にそろった部品は全部運び、移動中だけ実物を隠す`() = runBlocking {
        val flight = JacketFlightState()
        flight.record(JacketSiteRole.CLOCK, clockSite())
        flight.record(JacketSiteRole.PLAYER, playerSite())
        FlightPart.OPTIONAL.forEach { part ->
            flight.record(JacketSiteRole.CLOCK, clockInfo(), part)
            flight.record(JacketSiteRole.PLAYER, playerInfo(), part)
        }
        val started = runJacketFlight(flight, open = true, awaitFrame = {})
        assertTrue(started)
        assertEquals(
            "曲名と3ボタンが一緒に運ばれていない",
            FlightPart.entries.toSet(),
            flight.parts
        )
        FlightPart.entries.forEach { part ->
            assertTrue("$part の実物が隠れていない", flight.isHidden(part))
        }
        assertEquals("開始位置は通常画面の曲名", clockInfo().rect, flight.from(FlightPart.INFO)?.rect)
        assertEquals("到着位置はプレーヤーの曲名", playerInfo().rect, flight.to(FlightPart.INFO)?.rect)

        flight.finish()
        FlightPart.entries.forEach { part ->
            assertFalse("$part を隠したまま", flight.isHidden(part))
        }
    }

    @Test
    fun `移動のあいだに出どころの画面が消えても、開始位置を手放さない`() {
        val flight = JacketFlightState()
        flight.record(JacketSiteRole.CLOCK, clockSite())
        flight.record(JacketSiteRole.PLAYER, playerSite())
        flight.record(JacketSiteRole.CLOCK, clockInfo(), FlightPart.INFO)
        flight.record(JacketSiteRole.PLAYER, playerInfo(), FlightPart.INFO)
        flight.begin(JacketSiteRole.CLOCK, JacketSiteRole.PLAYER, setOf(FlightPart.ART, FlightPart.INFO))
        // 通常画面がフェードで消え、計測が外れる
        flight.unregister(JacketSiteRole.CLOCK, FlightPart.INFO)
        flight.unregister(JacketSiteRole.CLOCK, FlightPart.ART)
        assertEquals("開始位置を失った", clockInfo().rect, flight.from(FlightPart.INFO)?.rect)
        assertEquals(clockSite().rect, flight.from(FlightPart.ART)?.rect)
    }

    @Test
    fun `曲名の位置も開始から到着へ連続的に動く`() {
        val from = clockInfo().rect
        val to = playerInfo().rect
        var previous = from
        for (step in 1..50) {
            val rect = JacketFlightMotion.lerpRect(from, to, step / 50f)
            assertTrue("曲名が上へ動かない: ${step / 50f}", rect.top <= previous.top + 0.01f)
            assertTrue("曲名が広がらない: ${step / 50f}", rect.width >= previous.width - 0.01f)
            previous = rect
        }
        assertEquals(to.left, previous.left, 0.01f)
    }

    @Test
    fun `運ぶ部品にジャケット以外の4つが含まれる`() {
        assertEquals(
            listOf(FlightPart.INFO, FlightPart.PREV, FlightPart.PLAY, FlightPart.NEXT),
            FlightPart.OPTIONAL
        )
    }
}
