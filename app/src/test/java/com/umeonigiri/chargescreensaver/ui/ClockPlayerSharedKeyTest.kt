package com.umeonigiri.chargescreensaver.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.9.4: 通常画面⇄プレーヤーモードの移動アニメーションの不具合（曲名・歌手名が
 * 引き伸ばされて2重に重なる／移動位置がズレる）の原因だった「1つの部品に sharedBounds を
 * 2つ重ね掛けしている」構造を、キーの統合で無くしたことを確かめる。
 *
 *  - プレーヤー側のキー（[PlayerSharedKeys]）と通常画面側のキー（[ClockPlayerKeys]）が同じ
 *    → 1つの `sharedBounds` で、タブ切り替えにも通常画面⇄プレーヤーにも参加できる
 *  - ジャケット・曲情報・操作バーの3つは互いに別のキー（取り違えない）
 */
class ClockPlayerSharedKeyTest {

    @Test
    fun `通常画面とプレーヤーは同じキーで部品をつなぐ`() {
        assertEquals(ClockPlayerKeys.ART, PlayerSharedKeys.ART)
        assertEquals(ClockPlayerKeys.INFO, PlayerSharedKeys.INFO)
        assertEquals(ClockPlayerKeys.TRANSPORT, PlayerSharedKeys.TRANSPORT)
    }

    @Test
    fun `3つの部品のキーは互いに別`() {
        val keys = listOf(ClockPlayerKeys.ART, ClockPlayerKeys.INFO, ClockPlayerKeys.TRANSPORT)
        assertEquals("キーが重複している: $keys", keys.size, keys.toSet().size)
        assertTrue(keys.all { it.isNotBlank() })
    }
}
