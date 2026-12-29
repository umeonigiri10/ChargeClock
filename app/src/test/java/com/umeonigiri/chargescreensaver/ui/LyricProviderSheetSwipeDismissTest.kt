package com.umeonigiri.chargescreensaver.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import com.umeonigiri.chargescreensaver.lyrics.LyricProviderAvailability
import com.umeonigiri.chargescreensaver.lyrics.LyricsProvider
import com.umeonigiri.chargescreensaver.lyrics.LyricsUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * v2.3.6: 歌詞の提供元シートを、上部のつまみ（ドラッグハンドル）から下にスワイプすると
 * 閉じる（onDismiss が呼ばれる）ことを確かめる。
 *
 *  - しきい値以上の距離を下に引いて離す → 下へスライドアウトして閉じる
 *  - 少しだけ下に引いて離す → 元の位置へ戻り、閉じない
 *  - 上にスワイプしても閉じない（下方向にだけ追従する）
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LyricProviderSheetSwipeDismissTest {

    @get:Rule
    val rule = createComposeRule()

    private fun showSheet(onDismiss: () -> Unit) {
        rule.setContent {
            MaterialTheme {
                LyricProviderSheet(
                    visible = true,
                    songTitle = "SampleSong",
                    songArtist = "Sample Artist",
                    autoProviders = listOf(LyricsProvider.LRC_RED, LyricsProvider.AMLL),
                    selectedProvider = null,
                    lyricsState = LyricsUiState.Loading,
                    availability = mapOf(
                        LyricsProvider.LRC_RED to LyricProviderAvailability.NOT_FOUND,
                        LyricsProvider.AMLL to LyricProviderAvailability.NOT_FOUND
                    ),
                    onSelect = {},
                    onDismiss = onDismiss
                )
            }
        }
        rule.waitForIdle()
    }

    @Test
    fun `swiping the handle down past the threshold dismisses the sheet`() {
        var dismissed = 0
        showSheet { dismissed++ }
        rule.onNodeWithTag("lyricProviderHandle").performTouchInput {
            swipeDown(startY = centerY, endY = centerY + 400f, durationMillis = 250)
        }
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(1_000)
        rule.waitForIdle()
        assertEquals(1, dismissed)
    }

    @Test
    fun `a small drag down springs back and does not dismiss`() {
        var dismissed = 0
        showSheet { dismissed++ }
        rule.onNodeWithTag("lyricProviderHandle").performTouchInput {
            swipeDown(startY = centerY, endY = centerY + 30f, durationMillis = 400)
        }
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(1_000)
        rule.waitForIdle()
        assertEquals(0, dismissed)
        // シートは閉じずに残っている
        rule.onNodeWithTag("lyricProviderSheet").assertExists()
    }

    @Test
    fun `swiping the handle up does not dismiss`() {
        var dismissed = 0
        showSheet { dismissed++ }
        rule.onNodeWithTag("lyricProviderHandle").performTouchInput {
            swipeUp(startY = centerY, endY = centerY - 400f, durationMillis = 200)
        }
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(1_000)
        rule.waitForIdle()
        assertEquals(0, dismissed)
    }

    // ---- v2.5.1: 本番の DreamService で閉じられなくなる問題への対策 ----

    @Test
    fun `the close button dismisses the sheet`() {
        var dismissed = 0
        showSheet { dismissed++ }
        rule.onNodeWithTag("lyricProviderClose").performClick()
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(500)
        rule.waitForIdle()
        assertEquals(1, dismissed)
    }

    @Test
    fun `tapping the scrim dismisses the sheet`() {
        var dismissed = 0
        showSheet { dismissed++ }
        // シートに覆われていない上端寄りの幕をタップする。
        rule.onNodeWithTag("lyricProviderScrim").performTouchInput {
            click(Offset(centerX, 16f))
        }
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(500)
        rule.waitForIdle()
        assertEquals(1, dismissed)
    }

    @Test
    fun `the sheet keeps a safe top gap so the handle stays out of the system gesture area`() {
        showSheet {}
        val root = rule.onRoot().fetchSemanticsNode().boundsInRoot
        val sheet = rule.onNodeWithTag("lyricProviderSheet").fetchSemanticsNode().boundsInRoot
        val topGap = sheet.top - root.top
        assertTrue("topGap=$topGap rootHeight=${root.height}", topGap >= root.height * 0.12f)
        assertTrue("sheetHeight=${sheet.height}", sheet.height <= root.height * 0.87f)
    }
}
