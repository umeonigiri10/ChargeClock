package com.umeonigiri.chargescreensaver.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * v2.5.8: 曲切替のときの「暗転して前の曲のアンビエントが一瞬戻る」現象の対策テスト。
 *
 *  - [ColorSourceArtHold]: 取得待ち・一瞬の再生停止のあいだは直前のジャケットを色ソースに保ち、
 *    新しいジャケットが届いたら直接差し替える（null を挟まない）。
 *  - [AmbientActivityHold]: 曲切替の一瞬の isActive=false でアンビエントを消さない。
 */
class AlbumColorSourceHoldTest {

    // ------------------------------------------------------------ ColorSourceArtHold

    @Test
    fun `新しいジャケットが届いたらそのまま差し替える`() {
        val hold = ColorSourceArtHold<String>()
        assertEquals("A", hold.resolve("A", pending = false, active = true, nowMs = 0L))
        assertEquals("B", hold.resolve("B", pending = false, active = true, nowMs = 100L))
    }

    @Test
    fun `取得待ちのあいだは直前のジャケットを保つ`() {
        val hold = ColorSourceArtHold<String>()
        hold.resolve("A", pending = false, active = true, nowMs = 0L)
        // 曲を飛ばした直後：新しいジャケットは取得待ち、albumArt は null
        assertEquals("A", hold.resolve(null, pending = true, active = true, nowMs = 100L))
        assertEquals("A", hold.resolve(null, pending = true, active = true, nowMs = 600L))
        // 届いたら B へ直接切り替わる（途中に null を挟まない）
        assertEquals("B", hold.resolve("B", pending = false, active = true, nowMs = 900L))
    }

    @Test
    fun `曲切替の一瞬の再生停止では猶予のあいだ直前のジャケットを保つ`() {
        val hold = ColorSourceArtHold<String>(inactiveGraceMs = 1_200L)
        hold.resolve("A", pending = false, active = true, nowMs = 0L)
        // 一瞬 isActive=false（曲名が空のメタデータが届いた等）
        assertEquals("A", hold.resolve(null, pending = false, active = false, nowMs = 100L))
        // 300ms 後に再生中へ戻り、旧曲のジャケットがもう一度見えても A のまま
        assertEquals("A", hold.resolve("A", pending = false, active = true, nowMs = 400L))
        // 新しい曲のジャケットが届いたら B へ
        assertEquals("B", hold.resolve("B", pending = false, active = true, nowMs = 700L))
    }

    @Test
    fun `再生停止が猶予より長く続いたら手放す`() {
        val hold = ColorSourceArtHold<String>(inactiveGraceMs = 1_200L)
        hold.resolve("A", pending = false, active = true, nowMs = 0L)
        assertEquals("A", hold.resolve(null, pending = false, active = false, nowMs = 100L))
        assertEquals("A", hold.resolve(null, pending = false, active = false, nowMs = 1_299L))
        // 猶予（1200ms）を過ぎた
        assertNull(hold.resolve(null, pending = false, active = false, nowMs = 1_300L))
        // 停止中に同じ評価が続いても null のまま（前の色を復活させない）
        assertNull(hold.resolve(null, pending = false, active = false, nowMs = 2_000L))
    }

    @Test
    fun `停止中に state へ古いジャケットが残っていても猶予後は手放す`() {
        val hold = ColorSourceArtHold<String>(inactiveGraceMs = 1_200L)
        hold.resolve("A", pending = false, active = true, nowMs = 0L)
        // MediaSessionHolder は停止時に albumArt を残すことがある
        assertEquals("A", hold.resolve("A", pending = false, active = false, nowMs = 100L))
        assertNull(hold.resolve("A", pending = false, active = false, nowMs = 1_300L))
        assertNull(hold.resolve("A", pending = false, active = false, nowMs = 3_000L))
    }

    @Test
    fun `再生中でジャケット無しが確定した曲では前の曲の色を引きずらない`() {
        val hold = ColorSourceArtHold<String>()
        hold.resolve("A", pending = false, active = true, nowMs = 0L)
        // 取得待ちでもなく、新しいジャケットも無い（ジャケット無しの曲）
        assertNull(hold.resolve(null, pending = false, active = true, nowMs = 100L))
        // そのあと導通で届いたら表示する
        assertEquals("C", hold.resolve("C", pending = false, active = true, nowMs = 500L))
    }

    @Test
    fun `一瞬の再生停止のあとそのまま停止すれば同じ猶予の起点から数えて手放す`() {
        val hold = ColorSourceArtHold<String>(inactiveGraceMs = 1_200L)
        hold.resolve("A", pending = false, active = true, nowMs = 0L)
        assertEquals("A", hold.resolve(null, pending = false, active = false, nowMs = 100L))
        assertEquals("A", hold.resolve(null, pending = false, active = false, nowMs = 700L))
        assertNull(hold.resolve(null, pending = false, active = false, nowMs = 1_300L))
    }

    @Test
    fun `再生へ戻ると停止の猶予タイマーはリセットされる`() {
        val hold = ColorSourceArtHold<String>(inactiveGraceMs = 1_200L)
        hold.resolve("A", pending = false, active = true, nowMs = 0L)
        assertEquals("A", hold.resolve(null, pending = false, active = false, nowMs = 100L))
        assertEquals("A", hold.resolve("A", pending = false, active = true, nowMs = 1_000L))
        // また一瞬止まっても、新しい停止の起点から猶予を数える
        assertEquals("A", hold.resolve(null, pending = false, active = false, nowMs = 1_100L))
        assertEquals("A", hold.resolve(null, pending = false, active = false, nowMs = 2_000L))
        assertNull(hold.resolve(null, pending = false, active = false, nowMs = 2_300L))
    }

    // ------------------------------------------------------------ AmbientActivityHold

    @Test
    fun `再生中でないと最初はfalse`() {
        val hold = AmbientActivityHold(graceMs = 1_200L)
        assertEquals(false, hold.update(false, 0L))
    }

    @Test
    fun `一瞬のfalseでは再生中を保つ`() {
        val hold = AmbientActivityHold(graceMs = 1_200L)
        assertEquals(true, hold.update(true, 0L))
        assertEquals(true, hold.update(false, 100L))
        assertEquals(true, hold.update(false, 1_299L))
        assertEquals(true, hold.update(true, 1_300L))
    }

    @Test
    fun `猶予より長く止まったらアンビエントを消す`() {
        val hold = AmbientActivityHold(graceMs = 1_200L)
        assertEquals(true, hold.update(true, 0L))
        assertEquals(true, hold.update(false, 100L))
        assertEquals(false, hold.update(false, 1_300L))
        // 止まったままなら false のまま
        assertEquals(false, hold.update(false, 5_000L))
        // 再生を始めたら true
        assertEquals(true, hold.update(true, 5_100L))
    }
}
