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
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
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
 * v2.1.22 の回帰テスト。
 *
 *  - インライン／閲覧プレビュー（editMode = false, onWidgetTap != null）で、
 *    単体カード・スタック内カードのどちらも、タップするとカード内部の clickable は
 *    発火せず onWidgetTap が呼ばれる。
 *  - スタックでは縦スワイプのページ切り替えを邪魔しない。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ChargeClockV2122PreviewTapTest {

    @get:Rule
    val rule = createComposeRule()

    private fun showPreviewCanvas(
        stacks: List<WidgetStack> = emptyList(),
        onInnerClick: () -> Unit,
        onWidgetTap: (WidgetId) -> Unit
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
                    editMode = false,
                    orientation = FreeCanvasOrientation.PORTRAIT,
                    snapEnabled = false,
                    stacks = stacks,
                    stackEnabled = stacks.isNotEmpty(),
                    onWidgetTap = onWidgetTap,
                    content = { id, _ ->
                        Box(
                            modifier = Modifier
                                .size(width = 180.dp, height = 100.dp)
                                .background(Color(0xFF224466))
                                .testTag("tapTarget_${id.name}")
                                .clickable { onInnerClick() }
                        )
                    }
                )
            }
        }
        rule.waitForIdle()
    }

    @Test
    fun `プレビューの単体カードは内部clickableを発火せずonWidgetTapを呼ぶ`() {
        var innerClicks by mutableIntStateOf(0)
        val taps = mutableListOf<WidgetId>()
        showPreviewCanvas(onInnerClick = { innerClicks++ }, onWidgetTap = { taps.add(it) })

        rule.onNodeWithTag("freeCanvasWidget_NEWS_CARDS").performClick()
        rule.waitForIdle()

        assertEquals("プレビューでは内部 clickable が発火しない", 0, innerClicks)
        assertEquals("カードのタップで onWidgetTap にカード ID が届く", listOf(WidgetId.NEWS_CARDS), taps)
    }

    @Test
    fun `プレビューのスタック内カードは内部clickableを発火せずonWidgetTapを呼ぶ`() {
        var innerClicks by mutableIntStateOf(0)
        val taps = mutableListOf<WidgetId>()
        val stacks = listOf(
            WidgetStack(
                id = "stack1",
                members = listOf(WidgetId.NEWS_CARDS, WidgetId.CLOCK),
                positionXPercent = 50,
                positionYPercent = 50
            )
        )
        showPreviewCanvas(stacks = stacks, onInnerClick = { innerClicks++ }, onWidgetTap = { taps.add(it) })

        rule.onNodeWithTag("freeCanvasStackTapLayer_NEWS_CARDS").performClick()
        rule.waitForIdle()

        assertEquals("プレビューのスタックでも内部 clickable が発火しない", 0, innerClicks)
        assertEquals("表示中ページのカード ID が onWidgetTap に届く", listOf(WidgetId.NEWS_CARDS), taps)
    }

    @Test
    fun `プレビューのスタックは縦スワイプでページを切り替えられる`() {
        var innerClicks by mutableIntStateOf(0)
        val taps = mutableListOf<WidgetId>()
        val stacks = listOf(
            WidgetStack(
                id = "stack1",
                members = listOf(WidgetId.NEWS_CARDS, WidgetId.CLOCK),
                positionXPercent = 50,
                positionYPercent = 50
            )
        )
        showPreviewCanvas(stacks = stacks, onInnerClick = { innerClicks++ }, onWidgetTap = { taps.add(it) })

        rule.onNodeWithTag("freeCanvasStackTapLayer_NEWS_CARDS").performTouchInput { swipeUp() }
        rule.mainClock.advanceTimeBy(800)
        rule.waitForIdle()

        assertEquals("スワイプでは onWidgetTap を呼ばない", 0, taps.size)
        rule.onNodeWithTag("freeCanvasStackTapLayer_CLOCK").performClick()
        rule.waitForIdle()

        assertEquals("次のページのカード ID が onWidgetTap に届く", listOf(WidgetId.CLOCK), taps)
        assertEquals("スワイプ後も内部 clickable は発火しない", 0, innerClicks)
    }
}
