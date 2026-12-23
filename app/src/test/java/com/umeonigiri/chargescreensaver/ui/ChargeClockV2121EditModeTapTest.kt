package com.umeonigiri.chargescreensaver.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.umeonigiri.chargescreensaver.data.EffectiveWidget
import com.umeonigiri.chargescreensaver.data.WidgetConfig
import com.umeonigiri.chargescreensaver.data.WidgetId
import com.umeonigiri.chargescreensaver.data.WidgetStack
import com.umeonigiri.chargescreensaver.ui.widgets.FreeCanvasOrientation
import com.umeonigiri.chargescreensaver.ui.widgets.FreeWidgetCanvas
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * v2.1.21 の回帰テスト。
 *
 *  - 編集モード中は、単体カードでもスタック内のカードでも、カード内部の clickable
 *    （ニュースカードを開く等）が発火せず、代わりにタップで選択される。
 *  - 編集モードでないときは、カード内部の clickable は従来どおり発火する。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ChargeClockV2121EditModeTapTest {

    @get:Rule
    val rule = createComposeRule()

    private fun showCanvas(
        editMode: Boolean,
        stacks: List<WidgetStack> = emptyList(),
        onClick: () -> Unit
    ) {
        val widgets = listOf(
            EffectiveWidget(
                id = WidgetId.NEWS_CARDS,
                config = WidgetConfig.DEFAULT.copy(visible = true),
                visible = true
            ),
            EffectiveWidget(
                id = WidgetId.CLOCK,
                config = WidgetConfig.DEFAULT.copy(visible = true),
                visible = true
            )
        )
        rule.setContent {
            MaterialTheme {
                FreeWidgetCanvas(
                    widgets = widgets,
                    modifier = Modifier.fillMaxSize(),
                    editMode = editMode,
                    orientation = FreeCanvasOrientation.PORTRAIT,
                    snapEnabled = false,
                    stacks = stacks,
                    stackEnabled = stacks.isNotEmpty(),
                    onBeginEdit = {},
                    onMoveWidget = { _, _, _ -> },
                    onResizeWidget = { _, _, _, _ -> },
                    onUpdateWidget = { _, t -> t(WidgetConfig.DEFAULT) },
                    onBringToFront = {},
                    onSendToBack = {},
                    onMoveStack = { _, _, _ -> },
                    onMergeDrop = { _, _ -> },
                    onDetachFromStack = {},
                    content = { id, _ ->
                        Box(
                            modifier = Modifier
                                .size(width = 180.dp, height = 100.dp)
                                .background(Color(0xFF224466))
                                .testTag("tapTarget_${id.name}")
                                .clickable { onClick() }
                        )
                    }
                )
            }
        }
        rule.waitForIdle()
    }

    @Test
    fun `編集モードの単体カードでは内部のclickableが発火せずタップで選択される`() {
        var clicks by mutableIntStateOf(0)
        showCanvas(editMode = true) { clicks++ }

        rule.onNodeWithTag("tapTarget_NEWS_CARDS").performClick()
        rule.waitForIdle()

        assertEquals("編集モードでは内部のclickableが発火しない", 0, clicks)
        rule.onNodeWithTag("quickPanelExpanded", useUnmergedTree = true).assertExists()
    }

    @Test
    fun `編集モードのスタック内カードでは内部のclickableが発火せずタップで選択される`() {
        var clicks by mutableIntStateOf(0)
        val stacks = listOf(
            WidgetStack(
                id = "stack1",
                members = listOf(WidgetId.NEWS_CARDS, WidgetId.CLOCK),
                positionXPercent = 50,
                positionYPercent = 50
            )
        )
        showCanvas(editMode = true, stacks = stacks) { clicks++ }

        rule.onNodeWithTag("tapTarget_NEWS_CARDS").performClick()
        rule.waitForIdle()

        assertEquals("編集モードではスタック内でも内部のclickableが発火しない", 0, clicks)
        rule.onNodeWithTag("quickPanelExpanded", useUnmergedTree = true).assertExists()
    }

    @Test
    fun `編集モードでないときは内部のclickableが従来どおり発火する`() {
        var clicks by mutableIntStateOf(0)
        showCanvas(editMode = false) { clicks++ }

        rule.onNodeWithTag("tapTarget_NEWS_CARDS").performClick()
        rule.waitForIdle()

        assertEquals("通常表示では内部のclickableが発火する", 1, clicks)
    }
}
