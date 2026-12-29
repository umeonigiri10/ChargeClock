package com.umeonigiri.chargescreensaver.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v2.5.9: ジャケット左右スワイプ時のアンビエントの薄さ（[AmbientDragFade]）のテスト。
 *
 * 曲送りのスワイプでは `AnimatedContent` の入れ替えで古いジャケットと新しいジャケットが
 * 一時的に同時に存在する。抜けていく古いジャケットの遅れた書き込みで、新しい曲が始まってから
 * もう一度暗くならない（＝前の曲のアンビエントが残って見えない）ことを確かめる。
 */
class AmbientDragFadeTest {

    @Test
    fun `最初は触っていない濃さ（0）`() {
        assertEquals(0f, AmbientDragFade().ratio.floatValue, 0.0001f)
    }

    @Test
    fun `持ち主はスライド量を書き込める`() {
        val fade = AmbientDragFade()
        val oldCard = Any()
        fade.takeOver(oldCard)
        fade.report(oldCard, -1.2f)
        assertEquals(-1.2f, fade.ratio.floatValue, 0.0001f)
        // 薄さ 0.18 倍（暗く）まで落ちていることを dragFade とあわせて確認
        assertEquals(PlayerAmbient.DRAG_MIN_FADE, PlayerAmbient.dragFade(fade.ratio.floatValue), 0.0001f)
    }

    @Test
    fun `新しいジャケットが持ち主になると薄さは0に戻り古いカードの書き込みは無視される`() {
        val fade = AmbientDragFade()
        val oldCard = Any()
        val newCard = Any()
        fade.takeOver(oldCard)
        fade.report(oldCard, 1.8f)

        // 曲が替わって新しいジャケットが入る
        fade.takeOver(newCard)
        assertEquals(0f, fade.ratio.floatValue, 0.0001f)
        assertFalse(fade.isOwner(oldCard))
        assertTrue(fade.isOwner(newCard))

        // 抜けていく古いカードの遅れた書き込み（returnToCenter・fade の戻し等）は効かない
        fade.report(oldCard, 2.5f)
        assertEquals("古いカードの書き込みで再び暗くならない", 0f, fade.ratio.floatValue, 0.0001f)
        fade.report(oldCard, 0f)
        assertEquals(0f, fade.ratio.floatValue, 0.0001f)

        // 新しいカードのスライドはそのまま反映される
        fade.report(newCard, 0.5f)
        assertEquals(0.5f, fade.ratio.floatValue, 0.0001f)
    }

    @Test
    fun `古いカードが消えても新しいカードの薄さは消さない`() {
        val fade = AmbientDragFade()
        val oldCard = Any()
        val newCard = Any()
        fade.takeOver(oldCard)
        fade.takeOver(newCard)
        fade.report(newCard, 0.4f)

        // 古いカードの DisposableEffect
        fade.releaseOwnership(oldCard)
        assertEquals(0.4f, fade.ratio.floatValue, 0.0001f)
        assertTrue(fade.isOwner(newCard))

        // 新しいカードが消えるときは 0 に戻して手放す
        fade.releaseOwnership(newCard)
        assertEquals(0f, fade.ratio.floatValue, 0.0001f)
        assertFalse(fade.isOwner(newCard))
    }

    @Test
    fun `持ち主でないカードの takeOver 済みの値は同じ持ち主の再takeOverで消えない`() {
        val fade = AmbientDragFade()
        val card = Any()
        fade.takeOver(card)
        fade.report(card, 0.7f)
        // 同じ持ち主で takeOver を呼び直しても（再コンポーズ等）値は保たれる
        fade.takeOver(card)
        assertEquals(0.7f, fade.ratio.floatValue, 0.0001f)
    }

    @Test
    fun `持ち主がいないときの書き込みは無視される`() {
        val fade = AmbientDragFade()
        fade.report(Any(), 1.5f)
        assertEquals(0f, fade.ratio.floatValue, 0.0001f)
    }

    @Test
    fun `送り出し後の戻しは持ち主の間だけ有効で新しい曲に引き継がれない`() {
        val fade = AmbientDragFade()
        val card = Any()
        fade.takeOver(card)
        fade.report(card, 1.12f * 6f) // 送り出し中（遠くまで動かした）
        assertEquals(PlayerAmbient.DRAG_MIN_FADE, PlayerAmbient.dragFade(fade.ratio.floatValue), 0.0001f)

        // 送り出し完了 → 薄さを 0 へ戻すアニメ（途中）
        fade.report(card, 0.5f)
        assertEquals(0.5f, fade.ratio.floatValue, 0.0001f)
        fade.report(card, 0f)
        assertEquals(1f, PlayerAmbient.dragFade(fade.ratio.floatValue), 0.0001f)
    }

    // ---- v2.5.17: 送り出し後は新曲の色が揃うまで暗転を保つ ----

    @Test
    fun `送り出し確定で暗転を保持し新しいジャケットが持ち主になっても薄いまま`() {
        val fade = AmbientDragFade()
        val oldCard = Any()
        val newCard = Any()
        fade.takeOver(oldCard)
        // 送り出しアニメの終わり（遠くまで動かした）
        fade.holdAfterCommit(oldCard, 5f)
        assertTrue(fade.holding)
        assertEquals(PlayerAmbient.DRAG_MIN_FADE, PlayerAmbient.dragFade(fade.ratio.floatValue), 0.0001f)

        // 曲が変わって新しいジャケットが持ち主になる——ここで薄さを 0 に戻さない（前曲の色を復活させない）
        fade.takeOver(newCard)
        assertTrue("暗転を保ったまま", fade.holding)
        assertEquals(PlayerAmbient.DRAG_MIN_FADE, PlayerAmbient.dragFade(fade.ratio.floatValue), 0.0001f)
        assertTrue(fade.isOwner(newCard))
    }

    @Test
    fun `送り出し時に薄さが足りなくても最低限の薄さ（しきい値分）まで暗くして保つ`() {
        val fade = AmbientDragFade()
        val card = Any()
        fade.takeOver(card)
        fade.holdAfterCommit(card, 0.2f)
        assertTrue(fade.holding)
        assertEquals(PlayerAmbient.DRAG_MIN_FADE, PlayerAmbient.dragFade(fade.ratio.floatValue), 0.0001f)
    }

    @Test
    fun `保持中は解放アニメの書き込みが効かず解除後だけ薄さが戻る`() {
        val fade = AmbientDragFade()
        val card = Any()
        fade.takeOver(card)
        fade.holdAfterCommit(card, 5f)
        val epoch = fade.reportEpoch
        // まだ保持中なので、解放アニメの書き込みは無視される
        fade.writeRelease(epoch, 0.3f)
        assertEquals(5f, fade.ratio.floatValue, 0.0001f)

        // 新曲の色が揃った → 保持を終えて、薄さを戻す
        fade.endHolding()
        assertFalse(fade.holding)
        fade.writeRelease(epoch, 0.5f)
        assertEquals(0.5f, fade.ratio.floatValue, 0.0001f)
        fade.writeRelease(epoch, 0f)
        assertEquals(1f, PlayerAmbient.dragFade(fade.ratio.floatValue), 0.0001f)
    }

    @Test
    fun `解放アニメ中に新しいドラッグが始まったら解放アニメは値を書かない`() {
        val fade = AmbientDragFade()
        val card = Any()
        fade.takeOver(card)
        fade.holdAfterCommit(card, 5f)
        val epoch = fade.reportEpoch
        fade.endHolding()
        // 新しいドラッグ（持ち主の report）
        fade.report(card, -0.4f)
        assertEquals(-0.4f, fade.ratio.floatValue, 0.0001f)
        assertFalse("ドラッグ開始で保持は終わる", fade.holding)
        // 古い解放アニメからの書き込みは無視される
        fade.writeRelease(epoch, 0.2f)
        assertEquals(-0.4f, fade.ratio.floatValue, 0.0001f)
    }

    @Test
    fun `持ち主の書き込みで暗転の保持は終わる`() {
        val fade = AmbientDragFade()
        val card = Any()
        fade.takeOver(card)
        fade.holdAfterCommit(card, 5f)
        assertTrue(fade.holding)
        fade.report(card, 0.6f)
        assertFalse(fade.holding)
        assertEquals(0.6f, fade.ratio.floatValue, 0.0001f)
    }

    @Test
    fun `持ち主でないカードのholdAfterCommitは効かない`() {
        val fade = AmbientDragFade()
        val card = Any()
        fade.takeOver(card)
        fade.holdAfterCommit(Any(), 5f)
        assertFalse(fade.holding)
        assertEquals(0f, fade.ratio.floatValue, 0.0001f)
    }

    @Test
    fun `新曲の色ソースに切り替わったときだけ暗転を解いてよい`() {
        val oldArt = Any()
        val newArt = Any()
        // 取得待ちで前のジャケットを保っているあいだは同じもの（切り替わっていない）
        assertFalse(PlayerAmbient.colorSourceSwitched(oldArt, oldArt))
        // 新しいジャケットに切り替わった
        assertTrue(PlayerAmbient.colorSourceSwitched(oldArt, newArt))
        // ジャケット無しの曲へ切り替わった（null になる）
        assertTrue(PlayerAmbient.colorSourceSwitched(oldArt, null))
    }
}
