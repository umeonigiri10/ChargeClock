package com.umeonigiri.chargescreensaver.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import com.umeonigiri.chargescreensaver.lyrics.LyricProviderAvailability
import com.umeonigiri.chargescreensaver.lyrics.LyricsProvider
import com.umeonigiri.chargescreensaver.lyrics.LyricsUiState
import org.junit.Assert.assertEquals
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
}
