package com.umeonigiri.chargescreensaver.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.umeonigiri.chargescreensaver.data.LayoutDetailSettings
import com.umeonigiri.chargescreensaver.data.LyricsSizeTarget
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * v2.3.1: 歌詞の大きさの設定を、移設先のレイアウト編集 UI（[LayoutLyricsEditor]）で確かめる。
 *
 * v1.9.2 は設定トップの「歌詞」カテゴリーにスライダーと2行の見本を置いていたが、
 * v2.1.0〜2.1.16 で歌詞の設定はレイアウトごとの詳細設定（レイアウト編集の中）へ移った。
 * ここでは移設後の UI に対して、
 *
 *  - 大きさを変える範囲（両方／プレーヤー／通常画面）の選択とスライダーがある
 *  - 選んだ範囲が保存される（プレーヤー／通常画面）
 *  - 「両方」に戻すと2つの倍率がそろう
 * を確かめる。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-420dpi")
class LyricsSizeSettingsRenderTest {

    @get:Rule
    val rule = createComposeRule()

    private fun showLyrics(
        initial: LayoutDetailSettings = LayoutDetailSettings()
    ): () -> LayoutDetailSettings {
        var detail by mutableStateOf(initial)
        rule.setContent {
            MaterialTheme {
                Box(Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp)
                    ) {
                        LayoutLyricsEditor(
                            detail = detail,
                            enabled = true,
                            onChange = { transform -> detail = transform(detail) }
                        )
                    }
                }
            }
        }
        rule.waitForIdle()
        return { detail }
    }

    @Test
    fun `歌詞の大きさの範囲の選択とスライダーがある`() {
        showLyrics()
        rule.onNodeWithText("歌詞の大きさを変える範囲").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("歌詞の大きさ").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("両方").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("プレーヤー").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("通常画面").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `プレーヤーを選ぶと変える範囲がプレーヤーになる`() {
        val current = showLyrics()
        rule.onNodeWithText("プレーヤー").performScrollTo().performClick()
        rule.waitForIdle()
        assertEquals(LyricsSizeTarget.PLAYER, current().lyricsSizeTarget)
    }

    @Test
    fun `通常画面を選ぶと通常画面だけを変える`() {
        val current = showLyrics()
        rule.onNodeWithText("通常画面").performScrollTo().performClick()
        rule.waitForIdle()
        assertEquals(LyricsSizeTarget.MAIN, current().lyricsSizeTarget)
    }

    @Test
    fun `両方に戻すと2つの倍率がそろう`() {
        // プレーヤーだけ 120% にしている状態から「両方」を選ぶと、通常画面も 120% になる
        val current = showLyrics(
            LayoutDetailSettings(
                lyricsSizeTarget = LyricsSizeTarget.PLAYER,
                playerLyricsScalePercent = 120,
                mainLyricsScalePercent = 90
            )
        )
        rule.onNodeWithText("両方").performScrollTo().performClick()
        rule.waitForIdle()
        assertEquals(LyricsSizeTarget.BOTH, current().lyricsSizeTarget)
        assertEquals(120, current().playerLyricsScalePercent)
        assertEquals(120, current().mainLyricsScalePercent)
    }
}
