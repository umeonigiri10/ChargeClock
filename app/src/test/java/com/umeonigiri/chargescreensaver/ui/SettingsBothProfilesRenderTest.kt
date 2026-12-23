package com.umeonigiri.chargescreensaver.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.umeonigiri.chargescreensaver.data.AppSettings
import com.umeonigiri.chargescreensaver.data.SettingsProfile
import com.umeonigiri.chargescreensaver.data.SettingsSync
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * v1.8.1: 設定画面の「両方（自動反映）」を、実際に描いて押して確かめる。
 *
 * 依頼：「疑似、本番共に設定を変更するボタンを追加(押したら変更が自動的に両方に反映される)」。
 *
 *  - 「両方」を押すとバッジが「編集中 · 本番＋疑似」になり、保存先の説明も「両方」になる
 *  - もう一度押すと、直前まで選んでいた側の単独編集に戻る
 *  - 「両方」のあいだに切り替えた設定は、本番と疑似の両方へ同じように入る
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-420dpi")
class SettingsBothProfilesRenderTest {

    @get:Rule
    val rule = createComposeRule()

    private fun showSettings(
        initialSyncBoth: Boolean = false,
        onTransform: ((AppSettings) -> AppSettings) -> Unit = {}
    ): () -> Boolean {
        var syncBoth by mutableStateOf(initialSyncBoth)
        rule.setContent {
            SettingsScreen(
                settings = AppSettings(),
                profile = SettingsProfile.REAL_SCREENSAVER,
                hasNotificationAccess = true,
                onSelectProfile = {},
                onCopyProfileSettings = {},
                onUpdate = onTransform,
                onStartPreview = {},
                onOpenDreamSettings = {},
                onOpenNotificationAccessSettings = {},
                onPreviewNotification = {},
                onPreviewLiveNotification = {},
                syncBoth = syncBoth,
                onSetSyncBoth = { syncBoth = it }
            )
        }
        return { syncBoth }
    }

    @Test
    fun `両方を押すと本番と疑似の同時編集になる`() {
        val syncBoth = showSettings()

        rule.waitForIdle()
        rule.onNodeWithText("本番と疑似（同時に変更）").assertDoesNotExist()

        rule.onNodeWithText("両方").performScrollTo().performClick()
        rule.waitForIdle()

        assertTrue("押すと両方ON", syncBoth())
        rule.onNodeWithText("本番と疑似（同時に変更）").assertIsDisplayed()
        rule.onNodeWithText("編集中 · 本番＋疑似").assertIsDisplayed()
        rule.onNodeWithText("この下の設定は「本番」と「疑似」の両方に保存されます").assertIsDisplayed()
    }

    @Test
    fun `もう一度押すと片方だけの編集に戻る`() {
        val syncBoth = showSettings(initialSyncBoth = true)
        rule.waitForIdle()
        rule.onNodeWithText("編集中 · 本番＋疑似").assertIsDisplayed()

        rule.onNodeWithText("両方").performScrollTo().performClick()
        rule.waitForIdle()

        assertFalse(syncBoth())
        rule.onNodeWithText("編集中 · 本番").assertIsDisplayed()
        rule.onNodeWithText("この下の設定は「本番」だけに保存されます").assertIsDisplayed()
    }

    @Test
    fun `本番を押すと両方の同時編集は解除される`() {
        val syncBoth = showSettings(initialSyncBoth = true)
        rule.waitForIdle()

        rule.onNodeWithText("本番").performScrollTo().performClick()
        rule.waitForIdle()

        assertFalse(syncBoth())
    }

    @Test
    fun `両方のあいだの変更は両方の設定へ同じように入る`() {
        // MainActivity と同じく、両方ONのときは updateBoth（両方へ当てる）を通す
        val real = AppSettings(brightness = 0.4f, showLyrics = true)
        val pseudo = AppSettings(brightness = 0.9f, showLyrics = true)
        var captured: ((AppSettings) -> AppSettings)? = null

        showSettings(initialSyncBoth = true) { transform ->
            captured = transform
            SettingsSync.applyToBoth(real, pseudo, transform)
        }
        rule.waitForIdle()

        // デザインカテゴリーを開いて「音に合わせて動かす」を切り替える
        rule.onNodeWithText("デザイン").performScrollTo().performClick()
        rule.waitForIdle()
        // トグルのラベルは押せない（押せるのはスイッチ本体）ので、同じ行のスイッチを探して押す
        val labelText = "音に合わせて動かす（オーディオ連動）"
        rule.onNodeWithText(labelText).performScrollTo()
        val labelBottom = rule.onNodeWithText(labelText).fetchSemanticsNode().boundsInRoot
        val switches = rule.onAllNodes(isToggleable()).fetchSemanticsNodes()
        val index = switches.indexOfFirst {
            it.boundsInRoot.center.y in labelBottom.top..labelBottom.bottom
        }
        assertTrue("トグルのスイッチが見つかる", index >= 0)
        rule.onAllNodes(isToggleable())[index].performClick()
        rule.waitForIdle()

        assertTrue("設定の変更が届く", captured != null)
        val (nextReal, nextPseudo) = SettingsSync.applyToBoth(real, pseudo, captured!!)
        // 切り替えた項目は両方に同じく入る
        assertEquals(nextReal.ambientAudioReactive, nextPseudo.ambientAudioReactive)
        assertFalse(nextReal.ambientAudioReactive)
        // 元から違う明るさは壊さない
        assertEquals(0.4f, nextReal.brightness, 0.0001f)
        assertEquals(0.9f, nextPseudo.brightness, 0.0001f)
    }
}
