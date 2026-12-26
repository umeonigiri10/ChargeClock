package com.umeonigiri.chargescreensaver.ui

import androidx.compose.ui.unit.dp
import com.umeonigiri.chargescreensaver.data.LyricsFontSize
import com.umeonigiri.chargescreensaver.lyrics.LyricLine
import com.umeonigiri.chargescreensaver.lyrics.LyricsProvider
import com.umeonigiri.chargescreensaver.lyrics.LyricsSong
import com.umeonigiri.chargescreensaver.lyrics.LyricsUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.6.7: 「歌詞取得中…」を出す条件と、歌詞が無いときに提供元クレジットを出さないこと。
 *
 * 依頼：「歌詞取得中は歌詞取得中と歌詞を表示する部分に表示し、歌詞がない場合は
 * Lyrics by 〜の部分は表示しないようにして」。
 */
class LyricsLoadingTest {

    private val song = LyricsSong(
        synced = listOf(LyricLine(1_000L, "歌詞の行")),
        plain = null,
        instrumental = false,
        provider = LyricsProvider.LRC_RED
    )
    private val ready = LyricsUiState.Ready(song)

    @Test
    fun `取得中だけ歌詞の位置に文言を出す`() {
        assertTrue(LyricsLoading.isVisible(showLyrics = true, state = LyricsUiState.Loading))
    }

    @Test
    fun `歌詞の表示がOFFなら取得中でも出さない`() {
        assertFalse(LyricsLoading.isVisible(showLyrics = false, state = LyricsUiState.Loading))
    }

    @Test
    fun `歌詞が出ているときや歌詞なしのときは文言を出さない`() {
        assertFalse(LyricsLoading.isVisible(showLyrics = true, state = ready))
        assertFalse(LyricsLoading.isVisible(showLyrics = true, state = LyricsUiState.Hidden))
    }

    @Test
    fun `文言は未唱の行と同じ大きさで、現在行と同じ高さを確保する`() {
        LyricsFontSize.entries.forEach { size ->
            assertEquals(LyricsMetrics.neighborFontSizeSp(size), LyricsLoading.fontSizeSp(size), 0.001f)
            assertEquals(LyricsMetrics.neighborLineHeightSp(size), LyricsLoading.lineHeightSp(size), 0.001f)
            assertEquals(LyricsMetrics.currentRowMinHeight(size), LyricsLoading.rowMinHeight(size))
        }
        assertEquals(24.dp, LyricsLoading.rowMinHeight(LyricsFontSize.MEDIUM))
        assertEquals("歌詞取得中…", LyricsLoading.LABEL)
    }

    @Test
    fun `クレジットは歌詞を出しているときだけ`() {
        // lrc.red はクレジット必須だが、歌詞が無い（取得中・歌詞なし）ときは出さない。
        assertTrue(
            LyricsAttribution.isVisibleFor(
                provider = LyricsProvider.LRC_RED,
                showLyrics = true,
                showAttribution = false,
                hasLyrics = true
            )
        )
        assertFalse(
            LyricsAttribution.isVisibleFor(
                provider = LyricsProvider.LRC_RED,
                showLyrics = true,
                showAttribution = false,
                hasLyrics = false
            )
        )
        assertFalse(
            LyricsAttribution.isVisibleFor(
                provider = LyricsProvider.LRC_RED,
                showLyrics = true,
                showAttribution = true,
                hasLyrics = false
            )
        )
    }

    @Test
    fun `v2_3_17_ほかの提供元も歌詞を出しているときは常にクレジットを出す`() {
        assertTrue(
            LyricsAttribution.isVisibleFor(
                provider = LyricsProvider.LRCLIB,
                showLyrics = true,
                showAttribution = true,
                hasLyrics = true
            )
        )
        // v2.3.17: 提供元表記は必須表示のため、古い設定が OFF でも歌詞を出していれば常に出す。
        assertTrue(
            LyricsAttribution.isVisibleFor(
                provider = LyricsProvider.LRCLIB,
                showLyrics = true,
                showAttribution = false,
                hasLyrics = true
            )
        )
        // 歌詞の表示そのものがOFFなら、設定にかかわらず出さない。
        assertFalse(
            LyricsAttribution.isVisibleFor(
                provider = LyricsProvider.LRCLIB,
                showLyrics = false,
                showAttribution = true,
                hasLyrics = true
            )
        )
    }
}
