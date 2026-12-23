package com.umeonigiri.chargescreensaver.ui

import com.umeonigiri.chargescreensaver.lyrics.LyricsProvider
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * v1.6.6 / v1.6.7: 歌詞の提供元を長押しドラッグで並び替えるときの判定。
 *
 * v1.6.7 で「ドラッグ中にリストを書き換える」方式をやめ、
 *  - 行き先（[ProviderDragReorder.targetIndex]）
 *  - ほかの行をどれだけずらして見せるか（[ProviderDragReorder.displacementY]）
 *  - 指を離したときの並び（[ProviderDragReorder.reorder]）
 * の3つを純粋な関数として確かめる。実機の動画で見つかったガクつき（入れ替えの瞬間に
 * 行が指の下でめり込む・ドラッグが途切れる）の原因をここで固定する。
 */
class ProviderDragReorderTest {

    private val order = listOf(
        LyricsProvider.LRC_RED,
        LyricsProvider.AMLL,
        LyricsProvider.BETTER_LYRICS,
        LyricsProvider.LRCLIB
    )

    private val equalHeights = listOf(100f, 100f, 100f, 100f)

    @Test
    fun `少し動かしただけでは行き先は変わらない`() {
        // 1行目（中心50px）を40px下へ。中心は90pxで、まだ1行目の帯（0〜100px）の中。
        assertEquals(
            0,
            ProviderDragReorder.targetIndex(
                draggingIndex = 0,
                dragOffset = 40f,
                heights = equalHeights
            )
        )
    }

    @Test
    fun `中心が次の行の帯に入ったら行き先が1つ下になる`() {
        // 中心が100pxに達した時点で2行目。
        assertEquals(
            1,
            ProviderDragReorder.targetIndex(0, 50f, equalHeights)
        )
    }

    @Test
    fun `上へ運ぶと行き先が1つ上になる`() {
        // 3行目（中心250px）を60px上へ → 中心190px で2行目の帯（100〜200px）。
        assertEquals(
            1,
            ProviderDragReorder.targetIndex(2, -60f, equalHeights)
        )
        // さらに上へ（中心90px）で1行目。
        assertEquals(0, ProviderDragReorder.targetIndex(2, -160f, equalHeights))
    }

    @Test
    fun `行の高さが違っても中心が入った帯で決まる`() {
        // 高さ 100 / 200 / 100。2行目の帯は 100〜300px。
        val heights = listOf(100f, 200f, 100f)
        assertEquals(0, ProviderDragReorder.targetIndex(0, 40f, heights))
        assertEquals(1, ProviderDragReorder.targetIndex(0, 60f, heights))
        assertEquals(2, ProviderDragReorder.targetIndex(0, 260f, heights))
    }

    @Test
    fun `区切り線の高さも行の帯に含める`() {
        // 区切り線が5pxあると、2行目の上端は105pxになる。
        assertEquals(
            0,
            ProviderDragReorder.targetIndex(0, 50f, equalHeights, dividerHeight = 5f)
        )
        assertEquals(
            1,
            ProviderDragReorder.targetIndex(0, 55f, equalHeights, dividerHeight = 5f)
        )
    }

    @Test
    fun `端を越えて動かしても端で止まる`() {
        assertEquals(0, ProviderDragReorder.targetIndex(0, -5_000f, equalHeights))
        assertEquals(3, ProviderDragReorder.targetIndex(3, 5_000f, equalHeights))
        assertEquals(3, ProviderDragReorder.targetIndex(0, 5_000f, equalHeights))
    }

    @Test
    fun `高さが未計測のときは動かさない`() {
        assertEquals(1, ProviderDragReorder.targetIndex(1, 500f, listOf(0f, 0f, 0f)))
        assertEquals(1, ProviderDragReorder.targetIndex(1, 500f, emptyList()))
    }

    @Test
    fun `下へ運ぶあいだ、あいだの行は上へずれる`() {
        // つかんだ行の高さ100px＋区切り線5px。
        assertEquals(
            0f,
            ProviderDragReorder.displacementY(0, 0, 2, 100f, 5f),
            0.001f
        )
        assertEquals(
            -105f,
            ProviderDragReorder.displacementY(1, 0, 2, 100f, 5f),
            0.001f
        )
        assertEquals(
            -105f,
            ProviderDragReorder.displacementY(2, 0, 2, 100f, 5f),
            0.001f
        )
        // 行き先より下の行は動かない。
        assertEquals(
            0f,
            ProviderDragReorder.displacementY(3, 0, 2, 100f, 5f),
            0.001f
        )
    }

    @Test
    fun `上へ運ぶあいだ、あいだの行は下へずれる`() {
        assertEquals(105f, ProviderDragReorder.displacementY(1, 3, 1, 100f, 5f), 0.001f)
        assertEquals(105f, ProviderDragReorder.displacementY(2, 3, 1, 100f, 5f), 0.001f)
        assertEquals(0f, ProviderDragReorder.displacementY(0, 3, 1, 100f, 5f), 0.001f)
    }

    @Test
    fun `行き先が変わっていないときやドラッグしていないときはずらさない`() {
        assertEquals(0f, ProviderDragReorder.displacementY(1, 0, 0, 100f, 5f), 0.001f)
        assertEquals(0f, ProviderDragReorder.displacementY(1, null, 0, 100f, 5f), 0.001f)
        assertEquals(0f, ProviderDragReorder.displacementY(1, 0, 2, 0f, 5f), 0.001f)
    }

    @Test
    fun `指を離すと行き先の位置へ移した並びになる`() {
        assertEquals(
            listOf(
                LyricsProvider.AMLL,
                LyricsProvider.BETTER_LYRICS,
                LyricsProvider.LRC_RED,
                LyricsProvider.LRCLIB
            ),
            ProviderDragReorder.reorder(order, from = 0, to = 2)
        )
        assertEquals(
            listOf(
                LyricsProvider.LRC_RED,
                LyricsProvider.AMLL,
                LyricsProvider.LRCLIB,
                LyricsProvider.BETTER_LYRICS
            ),
            ProviderDragReorder.reorder(order, from = 2, to = 3)
        )
    }

    @Test
    fun `同じ位置や範囲外でも並びは壊れない`() {
        assertEquals(order, ProviderDragReorder.reorder(order, from = 1, to = 1))
        assertEquals(
            listOf(
                LyricsProvider.AMLL,
                LyricsProvider.BETTER_LYRICS,
                LyricsProvider.LRCLIB,
                LyricsProvider.LRC_RED
            ),
            ProviderDragReorder.reorder(order, from = 0, to = 99)
        )
        assertEquals(emptyList<LyricsProvider>(), ProviderDragReorder.reorder(emptyList(), from = 0, to = 2))
    }

    @Test
    fun `並び替えても提供元の抜けや重複はない`() {
        val moved = ProviderDragReorder.reorder(order, from = 3, to = 0)
        assertEquals(order.size, moved.size)
        assertEquals(order.toSet(), moved.toSet())
        assertEquals(LyricsProvider.LRCLIB, moved.first())
    }
}
