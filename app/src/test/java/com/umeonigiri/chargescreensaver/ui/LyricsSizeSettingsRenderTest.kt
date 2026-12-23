package com.umeonigiri.chargescreensaver.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.umeonigiri.chargescreensaver.data.AppSettings
import com.umeonigiri.chargescreensaver.data.LyricsSizeTarget
import com.umeonigiri.chargescreensaver.data.SettingsProfile
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * v1.9.2: 設定「歌詞」タブの「歌詞の大きさ」を、実際に描いて押して確かめる。
 *
 * 依頼：「歌詞の大きさを調整できるように」「両方に設定できるように（片方だけの設定も置いといて）」
 * 「その場で歌詞の大きさの変化をリアルタイムにプレビューできる枠を置いて」。
 *
 *  - 範囲の選択（両方／プレーヤー／通常画面）とスライダーがある
 *  - すぐ下にプレーヤーと通常画面の2行の見本が出る
 *  - 「両方」を選ぶと2つの倍率がそろう
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-420dpi")
class LyricsSizeSettingsRenderTest {

    @get:Rule
    val rule = createComposeRule()

    private fun showLyrics(
        initial: AppSettings = AppSettings()
    ): () -> AppSettings {
        var settings by mutableStateOf(initial)
        rule.setContent {
            SettingsScreen(
                settings = settings,
                profile = SettingsProfile.REAL_SCREENSAVER,
                hasNotificationAccess = true,
                onSelectProfile = {},
                onCopyProfileSettings = {},
                onUpdate = { transform -> settings = transform(settings) },
                onStartPreview = {},
                onOpenDreamSettings = {},
                onOpenNotificationAccessSettings = {},
                onPreviewNotification = {},
                onPreviewLiveNotification = {},
                syncBoth = true,
                onSetSyncBoth = {}
            )
        }
        rule.waitForIdle()
        // トップのカテゴリー「歌詞」から詳細画面へ入る
        rule.onNodeWithText("歌詞").performScrollTo().performClick()
        rule.waitForIdle()
        return { settings }
    }

    @Test
    fun `歌詞タブに大きさのスライダーとその場の見本がある`() {
        showLyrics()
        rule.onNodeWithText("大きさを変える範囲").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("歌詞の大きさ").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("プレーヤーモードの歌詞").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("通常画面の歌詞").performScrollTo().assertIsDisplayed()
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
            AppSettings(
                lyricsSizeTarget = LyricsSizeTarget.PLAYER,
                playerLyricsScalePercent = 120,
                mainLyricsScalePercent = 90
            )
        )
        // 「両方」は上部のプロファイル同期のピルにもあるので、下の「大きさを変える範囲」の
        //   チップ（あとに並ぶ方）を押す。
        rule.onAllNodesWithText("両方")[1].performScrollTo().performClick()
        rule.waitForIdle()
        assertEquals(LyricsSizeTarget.BOTH, current().lyricsSizeTarget)
        assertEquals(120, current().playerLyricsScalePercent)
        assertEquals(120, current().mainLyricsScalePercent)
    }
}
