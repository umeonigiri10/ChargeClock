package com.umeonigiri.chargescreensaver.ui

import com.umeonigiri.chargescreensaver.lyrics.LyricLine
import com.umeonigiri.chargescreensaver.lyrics.LyricsProvider
import com.umeonigiri.chargescreensaver.lyrics.LyricsSong
import com.umeonigiri.chargescreensaver.lyrics.LyricsUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 歌詞パネルの出入り（高さ＋フェード）と、閉じるときに描く中身のテスト。
 *
 * v1.4.4: 依頼「歌詞がない曲からある曲、歌詞がある曲からない曲に移る時に通知がガクガクする」。
 *  - 縮むあいだも直前の行が残る（中身が空になって一瞬で 0dp にならない）
 *  - 出す／消す時間がアプリ共通の0.75倍仕様を通っている
 *  - 高さのアニメーションがフェードより長く、透明なのに高さが残らない
 *
 * v1.6.8: 依頼「歌詞がない曲の場合、歌詞を取得したあとに前取得した歌詞が一瞬表示されてるから
 * そこを修正して」。
 *  - 歌詞なしの曲へ切り替えたとき、取得が終わったあとに前の曲の歌詞を描かない
 *  - 閉じるアニメーションには「実際に最後まで出ていた中身」を使う（取得中の行 or 歌詞）
 */
class LyricsRevealTest {

    private val oldLines = listOf(
        LyricLine(1_000L, "古い曲の歌詞"),
        LyricLine(5_000L, "古い曲の2行目")
    )
    private val newLines = listOf(
        LyricLine(2_000L, "新しい曲の歌詞"),
        LyricLine(6_000L, "新しい曲の2行目")
    )

    private fun song(lines: List<LyricLine>) = LyricsSong(
        synced = lines,
        plain = null,
        instrumental = false,
        provider = LyricsProvider.LRCLIB
    )

    private val readyOld = LyricsUiState.Ready(song(oldLines))
    private val readyNew = LyricsUiState.Ready(song(newLines))
    private val readyEmpty = LyricsUiState.Ready(song(emptyList()))

    /** 画面と同じ順番で「直前まで出していた中身」を更新しながら、その時点で描く中身を返す。 */
    private class Panel {
        var held: LyricsPanelContent = LyricsPanelContent.None
            private set

        fun frame(live: LyricsPanelContent): LyricsPanelContent {
            if (live != LyricsPanelContent.None) held = live
            return LyricsReveal.closingContent(live = live, held = held)
        }
    }

    // ------------------------------------------------- いま出す中身（contentFor）

    @Test
    fun `歌詞の表示がOFFなら何も出さない`() {
        assertEquals(LyricsPanelContent.None, LyricsReveal.contentFor(false, readyNew))
        assertEquals(LyricsPanelContent.None, LyricsReveal.contentFor(false, LyricsUiState.Loading))
    }

    @Test
    fun `取りに行っているあいだは歌詞取得中を出す`() {
        assertEquals(
            LyricsPanelContent.Loading,
            LyricsReveal.contentFor(true, LyricsUiState.Loading)
        )
    }

    @Test
    fun `同期歌詞があればその行を出す`() {
        assertEquals(
            LyricsPanelContent.Lines(newLines),
            LyricsReveal.contentFor(true, readyNew)
        )
    }

    @Test
    fun `歌詞なしと分かっている曲では何も出さない`() {
        assertEquals(LyricsPanelContent.None, LyricsReveal.contentFor(true, LyricsUiState.Hidden))
        // 同期歌詞が空の Ready も同じ（インスト曲・プレーン歌詞だけの曲）
        assertEquals(LyricsPanelContent.None, LyricsReveal.contentFor(true, readyEmpty))
    }

    @Test
    fun `前の曲の行は中身の決定に混ざらない`() {
        // v1.6.8 の要点。状態だけを見るので、どれだけ前の曲の歌詞があっても
        // 「歌詞なし」の曲では何も出ない。
        assertEquals(LyricsPanelContent.None, LyricsReveal.contentFor(true, LyricsUiState.Hidden))
        assertNotEquals(
            LyricsPanelContent.Lines(oldLines),
            LyricsReveal.contentFor(true, LyricsUiState.Hidden)
        )
    }

    // --------------------------------------------- 閉じるときの中身（closingContent）

    @Test
    fun `出しているあいだは今の中身をそのまま描く`() {
        val panel = Panel()
        assertEquals(LyricsPanelContent.Lines(oldLines), panel.frame(LyricsPanelContent.Lines(oldLines)))
        // 曲が変わって取得中になっても、前の曲の歌詞ではなく取得中の表示にする。
        assertEquals(LyricsPanelContent.Loading, panel.frame(LyricsPanelContent.Loading))
    }

    @Test
    fun `歌詞なしの曲では取得が終わっても前の曲の歌詞を描かない`() {
        // 曲A（歌詞あり）→ 曲B（歌詞なし）の流れを1フレームずつ。
        val panel = Panel()
        assertEquals(
            LyricsPanelContent.Lines(oldLines),
            panel.frame(LyricsReveal.contentFor(true, readyOld))
        )
        // 曲Bの取得開始（キャッシュに無いので「歌詞取得中…」）
        assertEquals(
            LyricsPanelContent.Loading,
            panel.frame(LyricsReveal.contentFor(true, LyricsUiState.Loading))
        )
        // 取得の結果、歌詞なし。ここで前の曲の歌詞に戻してはいけない（一瞬ちらつく原因）。
        assertEquals(
            LyricsPanelContent.Loading,
            panel.frame(LyricsReveal.contentFor(true, LyricsUiState.Hidden))
        )
        // さらに別の歌詞なしの曲へ移っても、やはり古い行は出ない。
        assertEquals(
            LyricsPanelContent.Loading,
            panel.frame(LyricsReveal.contentFor(true, readyEmpty))
        )
        assertNotEquals(LyricsPanelContent.Lines(oldLines), panel.held)
    }

    @Test
    fun `歌詞のある曲から歌詞なしの曲へ直接切り替わるときは直前の歌詞を残して縮める`() {
        // キャッシュに「歌詞なし」がある曲へは、取得中の表示を挟まずに切り替わる。
        // このときは v1.4.4 どおり直前の歌詞をフェードアウトさせ、通知カードのガクつきを防ぐ。
        val panel = Panel()
        panel.frame(LyricsReveal.contentFor(true, readyOld))
        assertEquals(
            LyricsPanelContent.Lines(oldLines),
            panel.frame(LyricsReveal.contentFor(true, LyricsUiState.Hidden))
        )
    }

    @Test
    fun `何も出ていないときは何も描かない`() {
        val panel = Panel()
        assertEquals(LyricsPanelContent.None, panel.frame(LyricsPanelContent.None))
    }

    @Test
    fun `新しい曲の歌詞が来たらすぐ新しい行に切り替わる`() {
        val panel = Panel()
        panel.frame(LyricsReveal.contentFor(true, readyOld))
        panel.frame(LyricsReveal.contentFor(true, LyricsUiState.Loading))
        assertEquals(
            LyricsPanelContent.Lines(newLines),
            panel.frame(LyricsReveal.contentFor(true, readyNew))
        )
    }

    // -------------------------------------------------------------- 出す条件

    @Test
    fun `歌詞が来ていない曲では設定がONでもパネルを出さない`() {
        assertFalse(LyricsReveal.isVisible(showLyrics = true, hasReadyLyrics = false, lines = oldLines))
    }

    @Test
    fun `歌詞OFFのときは行が残っていても出さない`() {
        assertFalse(LyricsReveal.isVisible(showLyrics = false, hasReadyLyrics = true, lines = oldLines))
    }

    @Test
    fun `描く行がなければ出さない`() {
        assertFalse(LyricsReveal.isVisible(showLyrics = true, hasReadyLyrics = true, lines = emptyList()))
    }

    @Test
    fun `歌詞のある曲では出す`() {
        assertTrue(LyricsReveal.isVisible(showLyrics = true, hasReadyLyrics = true, lines = newLines))
    }

    // ------------------------------------------------------------ アニメーション

    @Test
    fun `出すときは高さのアニメーションがフェードより長い`() {
        assertTrue(LyricsReveal.expandMillis() > LyricsReveal.fadeInMillis())
    }

    @Test
    fun `消すときは高さのアニメーションがフェードより長い`() {
        // 透明になってから高さが残ると、見えないのに下の通知カードがまだ動き続ける。
        assertTrue(LyricsReveal.shrinkMillis() > LyricsReveal.fadeOutMillis())
    }

    @Test
    fun `所要時間は0点75倍仕様を通っている`() {
        assertEquals(420.motionMillis(), LyricsReveal.expandMillis())
        assertEquals(320.motionMillis(), LyricsReveal.fadeInMillis())
        assertEquals(360.motionMillis(), LyricsReveal.shrinkMillis())
        assertEquals(260.motionMillis(), LyricsReveal.fadeOutMillis())
        // 1.0倍より遅くなっている（4/3倍）
        assertTrue(LyricsReveal.expandMillis() > LyricsReveal.EXPAND_DURATION_BASE_MS)
        assertTrue(LyricsReveal.shrinkMillis() > LyricsReveal.SHRINK_DURATION_BASE_MS)
    }

    @Test
    fun `出入りの長さは歌詞の行切り替えよりゆっくりでない`() {
        // 行の切り替え（AnimatedContent の 320/360ms 基準）より極端に長いと、
        // 曲が変わってからパネルが出きるまで待たされる感じになるため、目安として上限を置く。
        assertTrue(LyricsReveal.expandMillis() <= 640)
        assertTrue(LyricsReveal.shrinkMillis() <= 560)
    }
}
