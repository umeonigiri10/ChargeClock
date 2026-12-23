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
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.umeonigiri.chargescreensaver.data.LayoutAppearance
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * v2.3.1: 「横向きを許可する」のスイッチを、移設先のレイアウト編集 UI
 * （[LayoutAppearanceEditor]）で確かめる。
 *
 * v1.9.0 は設定「時計・表示」カテゴリーにあったが、v2.1.2 でレイアウトごとの
 * 「画面・デザイン・自動化」設定（画面の向き）へ移った。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-420dpi")
class SettingsOrientationRenderTest {

    @get:Rule
    val rule = createComposeRule()

    private fun showAppearance(
        initial: LayoutAppearance = LayoutAppearance()
    ): () -> LayoutAppearance {
        var appearance by mutableStateOf(initial)
        rule.setContent {
            MaterialTheme {
                Box(Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp)
                    ) {
                        LayoutAppearanceEditor(
                            appearance = appearance,
                            onChange = { transform -> appearance = transform(appearance) }
                        )
                    }
                }
            }
        }
        rule.waitForIdle()
        return { appearance }
    }

    /** 「横向きを許可する」の行にあるスイッチ（Toggleable）の番号。 */
    private fun landscapeSwitchIndex(): Int {
        val label = "横向きを許可する"
        rule.onNodeWithText(label).performScrollTo()
        val bounds = rule.onNodeWithText(label).fetchSemanticsNode().boundsInRoot
        return rule.onAllNodes(isToggleable()).fetchSemanticsNodes().indexOfFirst {
            it.boundsInRoot.center.y in bounds.top..bounds.bottom
        }
    }

    @Test
    fun `画面の向きの設定に横向きを許可するスイッチがある`() {
        showAppearance()
        rule.onNodeWithText("画面の向き").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("横向きを許可する").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `スイッチを押すと横向きを許可するがONになる`() {
        val current = showAppearance()
        val index = landscapeSwitchIndex()
        assertTrue("スイッチが見つかる", index >= 0)
        rule.onAllNodes(isToggleable())[index].performClick()
        rule.waitForIdle()

        assertTrue("押すと横向きを許可するがON", current().allowLandscape)
    }

    @Test
    fun `ONのときはスイッチが入った状態で出る`() {
        showAppearance(initial = LayoutAppearance(allowLandscape = true))
        val index = landscapeSwitchIndex()
        assertTrue("スイッチがある", index >= 0)
        rule.onAllNodes(isToggleable())[index].assertIsOn()
    }
}
