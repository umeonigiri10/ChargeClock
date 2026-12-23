package com.umeonigiri.chargescreensaver.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.umeonigiri.chargescreensaver.data.AppSettings
import com.umeonigiri.chargescreensaver.data.SettingsProfile
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * v1.9.0: 設定「横向きを許可する」が「時計・表示」カテゴリーに出て、押すと保存されること。
 *
 * 依頼：「設定に横向きを許可するボタンを追加しとこう」。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-420dpi")
class SettingsOrientationRenderTest {

    @get:Rule
    val rule = createComposeRule()

    private fun showClockCategory(
        settings: AppSettings = AppSettings(),
        onTransform: ((AppSettings) -> AppSettings) -> Unit = {}
    ) {
        rule.setContent {
            SettingsScreen(
                settings = settings,
                profile = SettingsProfile.REAL_SCREENSAVER,
                hasNotificationAccess = true,
                onSelectProfile = {},
                onCopyProfileSettings = {},
                onUpdate = onTransform,
                onStartPreview = {},
                onOpenDreamSettings = {},
                onOpenNotificationAccessSettings = {},
                onPreviewNotification = {},
                onPreviewLiveNotification = {}
            )
        }
        rule.waitForIdle()
        rule.onNodeWithText("時計・表示").performScrollTo().performClick()
        rule.waitForIdle()
    }

    @Test
    fun `時計と表示のカテゴリーに横向きを許可するスイッチがある`() {
        showClockCategory()
        rule.onNodeWithText("横向きを許可する").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("画面の向き").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `スイッチを押すと横向きを許可するがONになる`() {
        var captured: ((AppSettings) -> AppSettings)? = null
        showClockCategory { transform -> captured = transform }

        val label = "横向きを許可する"
        rule.onNodeWithText(label).performScrollTo()
        val bounds = rule.onNodeWithText(label).fetchSemanticsNode().boundsInRoot
        val index = rule.onAllNodes(isToggleable()).fetchSemanticsNodes().indexOfFirst {
            it.boundsInRoot.center.y in bounds.top..bounds.bottom
        }
        assertTrue("スイッチが見つかる", index >= 0)
        rule.onAllNodes(isToggleable())[index].performClick()
        rule.waitForIdle()

        assertTrue("押すと設定の変更が届く", captured != null)
        assertTrue("横向きを許可するがON", captured!!(AppSettings()).allowLandscape)
    }

    @Test
    fun `ONのときはスイッチが入った状態で出る`() {
        showClockCategory(settings = AppSettings(allowLandscape = true))
        val label = "横向きを許可する"
        rule.onNodeWithText(label).performScrollTo()
        val bounds = rule.onNodeWithText(label).fetchSemanticsNode().boundsInRoot
        val index = rule.onAllNodes(isToggleable()).fetchSemanticsNodes().indexOfFirst {
            it.boundsInRoot.center.y in bounds.top..bounds.bottom
        }
        assertTrue("スイッチがある", index >= 0)
        rule.onAllNodes(isToggleable())[index].assertIsOn()
    }
}
