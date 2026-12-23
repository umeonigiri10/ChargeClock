package com.umeonigiri.chargescreensaver.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.8.5: 「曲」タブの1行歌詞プレビュー枠が、歌詞のある曲 ⇄ ない曲で
 * 現れたり消えたりするときの見せ方（[PlayerPreviewReveal]）を、描画なしで確かめる。
 *
 * 依頼：「歌詞がある曲とない曲で移り変わる時、空いたスペースを埋める動きがガクガクだから
 * そこにアニメーション追加して」。
 *
 *  - 枠を出す／消すのは「歌詞・間奏の3点・歌詞取得中」のどれかがあるときだけ
 *  - 出るときは高さ（expand）と濃さ（fadeIn）を同時に、消えるときも shrink＋fadeOut
 *  - 高さのアニメーションを濃さより長くして、透明になってから帯だけ残る時間を作らない
 *  - 閉じるあいだは「直前まで出ていた中身」を描く（空の帯が縮んで見えないように）
 */
class PlayerPreviewRevealTest {

    @Test
    fun `歌詞も間奏も取得中も無いときは枠を出さない`() {
        assertFalse(
            PlayerPreviewReveal.isVisible(previewDots = false, previewText = false, loading = false)
        )
    }

    @Test
    fun `歌詞があれば枠を出す`() {
        assertTrue(
            PlayerPreviewReveal.isVisible(previewDots = false, previewText = true, loading = false)
        )
    }

    @Test
    fun `間奏の3点だけでも枠を出す`() {
        assertTrue(
            PlayerPreviewReveal.isVisible(previewDots = true, previewText = false, loading = false)
        )
    }

    @Test
    fun `歌詞を取りに行っているあいだも枠を出す`() {
        assertTrue(
            PlayerPreviewReveal.isVisible(previewDots = false, previewText = false, loading = true)
        )
    }

    @Test
    fun `中身は歌詞と取得中で決まり、どちらも無ければnull`() {
        assertEquals(
            PlayerPreviewKind.LYRICS,
            PlayerPreviewReveal.liveKind(previewDots = false, previewText = true, loading = false)
        )
        assertEquals(
            PlayerPreviewKind.LYRICS,
            PlayerPreviewReveal.liveKind(previewDots = true, previewText = false, loading = false)
        )
        assertEquals(
            PlayerPreviewKind.LOADING,
            PlayerPreviewReveal.liveKind(previewDots = false, previewText = false, loading = true)
        )
        assertNull(
            PlayerPreviewReveal.liveKind(previewDots = false, previewText = false, loading = false)
        )
    }

    @Test
    fun `行がありながら取得中でも、出せる歌詞のほうを出す`() {
        assertEquals(
            PlayerPreviewKind.LYRICS,
            PlayerPreviewReveal.liveKind(previewDots = false, previewText = true, loading = true)
        )
    }

    @Test
    fun `閉じるあいだは直前まで出ていた中身のまま縮める`() {
        assertEquals(
            PlayerPreviewKind.LOADING,
            PlayerPreviewReveal.closingKind(live = null, held = PlayerPreviewKind.LOADING)
        )
        assertEquals(
            PlayerPreviewKind.LYRICS,
            PlayerPreviewReveal.closingKind(live = null, held = PlayerPreviewKind.LYRICS)
        )
        // 出しているあいだは、いまの中身に切り替わる（閉じる記憶に引っぱられない）。
        assertEquals(
            PlayerPreviewKind.LYRICS,
            PlayerPreviewReveal.closingKind(
                live = PlayerPreviewKind.LYRICS,
                held = PlayerPreviewKind.LOADING
            )
        )
    }

    @Test
    fun `高さのアニメーションを濃さより長くする`() {
        // 透明になってから帯だけ残って下の段が動く、という時間を作らない。
        assertTrue(
            "出るとき: ${PlayerPreviewReveal.expandMillis()} > ${PlayerPreviewReveal.fadeInMillis()}",
            PlayerPreviewReveal.expandMillis() >= PlayerPreviewReveal.fadeInMillis()
        )
        assertTrue(
            "消えるとき: ${PlayerPreviewReveal.shrinkMillis()} > ${PlayerPreviewReveal.fadeOutMillis()}",
            PlayerPreviewReveal.shrinkMillis() >= PlayerPreviewReveal.fadeOutMillis()
        )
    }

    @Test
    fun `0_75倍速が掛かっている`() {
        // 0.75倍速＝所要時間は 4/3 倍（300ms → 400ms）。
        assertEquals(400, PlayerPreviewReveal.expandMillis())
        assertEquals(320, PlayerPreviewReveal.fadeInMillis())
        assertEquals(347, PlayerPreviewReveal.shrinkMillis())
        assertEquals(267, PlayerPreviewReveal.fadeOutMillis())
        assertEquals(293, PlayerPreviewReveal.kindFadeMillis())
    }

    @Test
    fun `伸縮する高さは余白と1行分`() {
        // 枠そのもの（42dp）に、曲情報とのあいだの余白（14dp）を足した帯が伸び縮みする。
        assertEquals(
            PlayerModeStyle.PREVIEW_HEIGHT_DP + PlayerModeStyle.INFO_TO_PREVIEW_GAP_DP,
            PlayerPreviewReveal.panelHeightDp(),
            0.01f
        )
        assertEquals(56f, PlayerPreviewReveal.panelHeightDp(), 0.01f)
    }
}
