package com.umeonigiri.chargescreensaver.ui

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.umeonigiri.chargescreensaver.data.AppSettings
import com.umeonigiri.chargescreensaver.data.BatteryState
import com.umeonigiri.chargescreensaver.data.EffectiveWidget
import com.umeonigiri.chargescreensaver.data.LayoutConfig
import com.umeonigiri.chargescreensaver.data.LayoutDefinition
import com.umeonigiri.chargescreensaver.data.LayoutEntryKind
import com.umeonigiri.chargescreensaver.data.LayoutPreset
import com.umeonigiri.chargescreensaver.data.LayoutVisibility
import com.umeonigiri.chargescreensaver.data.WidgetConfig
import com.umeonigiri.chargescreensaver.data.WidgetId
import com.umeonigiri.chargescreensaver.service.MediaInfoState
import com.umeonigiri.chargescreensaver.ui.widgets.FreeCanvasOrientation
import com.umeonigiri.chargescreensaver.ui.widgets.FreeWidgetCanvas
import com.umeonigiri.chargescreensaver.ui.widgets.QuickPanelPositionStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * v2.1.14 の回帰テスト。
 *
 *  - 設定シート表示中に対象カードを非表示にすると、シートと scrim が両方閉じる
 *  - カード本体のタップで設定が開き、カード左右の余白タップでは開かない
 *  - 折りたたみ／展開を短時間に連続操作しても、表示状態とアニメーション状態が食い違わない
 *
 * クイックパネル位置の保存／復元・リセットは QuickPanelPositionStoreTest で確かめる。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ChargeClockV2114RegressionTest {

    @get:Rule
    val rule = createComposeRule()

    @Before
    fun clearPanelPositionPrefs() {
        val context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences(QuickPanelPositionStore.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    // ------------------------------------------------------------ 共通のキャンバス

    private fun showEditableCanvas() {
        val initial = listOf(
            EffectiveWidget(
                id = WidgetId.CLOCK,
                config = WidgetConfig.DEFAULT.copy(visible = true),
                visible = true
            )
        )
        rule.setContent {
            var widgets by remember { mutableStateOf(initial) }
            MaterialTheme {
                FreeWidgetCanvas(
                    // ScreensaverScreen と同じく「表示中のカードだけ」を渡す。
                    widgets = widgets.filter { it.visible },
                    modifier = Modifier.fillMaxSize(),
                    editMode = true,
                    orientation = FreeCanvasOrientation.PORTRAIT,
                    snapEnabled = false,
                    onBeginEdit = {},
                    onMoveWidget = { _, _, _ -> },
                    onResizeWidget = { _, _, _, _ -> },
                    onUpdateWidget = { id, transform ->
                        widgets = widgets.map { widget ->
                            if (widget.id == id) {
                                val nextConfig = transform(widget.config)
                                // 本番（WidgetLayoutEngine.resolve）と同じく、表示 ON/OFF を
                                //   EffectiveWidget.visible にも反映する（非表示カードは表示対象から外れる）。
                                widget.copy(config = nextConfig, visible = nextConfig.visible)
                            } else {
                                widget
                            }
                        }
                    },
                    onBringToFront = {},
                    onSendToBack = {},
                    content = { _, _ ->
                        Box(
                            modifier = Modifier
                                .size(width = 180.dp, height = 100.dp)
                                .background(Color(0xFF224466))
                        )
                    }
                )
            }
        }
        rule.waitForIdle()
    }

    private fun selectClockCard() {
        // 編集モードでカードをタップ → 選択（クイックパネルが出る）
        rule.onNodeWithTag("freeCanvasWidget_CLOCK").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("quickPanelExpanded", useUnmergedTree = true).assertExists()
    }

    /**
     * v2.1.22: 時計を止めた状態で、指定のテキストが現れるまでフレームを進める。
     * 折りたたみ／展開は AnimatedContent の遷移中だけ反対側のチップも表示されるので、
     * 「現れたらすぐ押す」で遷移途中の連続操作を再現する（固定 ms 待ちだと環境差で
     * 1 フレーム足りず不安定だった）。
     */
    private fun advanceFramesUntilTextAppears(text: String, maxFrames: Int = 20) {
        var frames = 0
        while (rule.onAllNodesWithText(text).fetchSemanticsNodes().isEmpty() && frames < maxFrames) {
            rule.mainClock.advanceTimeByFrame()
            frames++
        }
    }

    // ---------------------------------------------- 1. 非表示でシートと scrim が閉じる

    @Test
    fun `設定シート表示中に対象カードを非表示にするとシートとscrimが両方閉じる`() {
        showEditableCanvas()
        selectClockCard()

        // クイックパネルの「カード設定」から設定シートを開く。
        rule.onNodeWithText("カード設定").performClick()
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(400)
        rule.waitForIdle()
        rule.onNodeWithTag("widgetSettingsSheet").assertExists()
        rule.onNodeWithTag("widgetSettingsScrim").assertExists()

        // シート内の「隠す」を押す（v2.1.17 でラベルが「このウィジェットを隠す」から「隠す」へ短くなった。
        //   クイックパネル側にも「隠す」があるので、設定シートの中の方を選ぶ）。
        rule.onNode(hasText("隠す") and hasAnyAncestor(hasTestTag("widgetSettingsSheet"))).performClick()
        rule.mainClock.advanceTimeBy(800)
        rule.waitForIdle()

        // シート本体だけでなく暗幕（scrim）も残らない。
        rule.onNodeWithTag("widgetSettingsSheet").assertDoesNotExist()
        rule.onNodeWithTag("widgetSettingsScrim").assertDoesNotExist()
        assertTrue(
            "非表示にしたカードは表示対象リストから消える",
            rule.onAllNodesWithTag("freeCanvasWidget_CLOCK").fetchSemanticsNodes().isEmpty()
        )
    }

    // ------------------------------------- 2. 通常レイアウトのタップ範囲は実カードだけ

    @Test
    fun `カード本体のタップで設定が開き左右の余白タップでは開かない`() {
        val taps = mutableListOf<WidgetId>()
        val clockWidthPercent = 50f
        val widgets = WidgetId.ACTIVE.associateWith { id ->
            WidgetConfig.DEFAULT.copy(
                visible = id == WidgetId.CLOCK,
                widthPercent = if (id == WidgetId.CLOCK) clockWidthPercent else WidgetConfig.DEFAULT_WIDTH
            )
        }
        val layout = LayoutDefinition(
            id = "test-v2114",
            name = "Test",
            kind = LayoutEntryKind.SAVED,
            config = LayoutConfig(
                preset = LayoutPreset.CUSTOM,
                freePlacement = false,
                customOrder = listOf(WidgetId.CLOCK),
                widgets = widgets
            ),
            visibility = LayoutVisibility(
                showClock = true,
                showDate = true,
                showBattery = false,
                showChargeEstimate = false,
                showTemperature = false,
                showPowerWatt = false,
                showVoltage = false,
                showChargeSpeed = false,
                showMedia = false,
                showAlbumArt = false,
                showAudioVisualizer = false,
                showLyrics = false,
                showNewsCards = false,
                showNewsTicker = false,
                showNotification = false
            )
        )
        rule.setContent {
            MaterialTheme {
                Box(Modifier.fillMaxSize()) {
                    ScreensaverScreen(
                        initialSettings = AppSettings(
                            showLyrics = false,
                            notificationDisplayEnabled = false,
                            burnInProtectionEnabled = false
                        ),
                        battery = BatteryState(
                            levelPercent = 82,
                            isCharging = true,
                            minutesTo100 = 24,
                            minutesTo80 = 5
                        ),
                        media = MediaInfoState(),
                        notifications = emptyList(),
                        isPreview = true,
                        onPreviousTrack = {},
                        onTogglePlayPause = {},
                        onNextTrack = {},
                        onSeekTo = {},
                        onOpenSettings = {},
                        onDismissNotification = {},
                        onClose = {},
                        onWidgetTap = { id -> taps.add(id) },
                        previewLayoutOverride = layout
                    )
                }
            }
        }
        rule.waitForIdle()

        val row = rule.onNodeWithTag("widgetRow_CLOCK")
        // 左右の余白（行の左端・右端付近）をタップしても開かない。
        row.performTouchInput { click(Offset(3f, center.y)) }
        rule.waitForIdle()
        row.performTouchInput { click(Offset(center.x * 2f - 3f, center.y)) }
        rule.waitForIdle()
        assertEquals("カード左右の余白タップでは設定が開かない", 0, taps.size)

        // 実際に描画されているカード本体（幅50%）の中央タップで開く。
        rule.onNodeWithTag("widgetCard_CLOCK").performTouchInput { click(center) }
        rule.waitForIdle()
        assertEquals(listOf(WidgetId.CLOCK), taps)
    }

    // ------------------------------------------- 3. 連続した折りたたみ／展開操作

    @Test
    fun `折りたたみと展開を短時間に連続操作しても表示状態とアニメーション状態が食い違わない`() {
        showEditableCanvas()
        selectClockCard()

        rule.mainClock.autoAdvance = false

        // 折りたたむ → 途中で展開 → さらに途中で折りたたむ、と素早く切り替える。
        rule.onNodeWithText("折りたたむ ▼").performClick()
        rule.mainClock.advanceTimeByFrame()
        advanceFramesUntilTextAppears("展開 ▲")
        rule.onAllNodesWithText("展開 ▲")[0].performClick()
        rule.mainClock.advanceTimeByFrame()
        advanceFramesUntilTextAppears("折りたたむ ▼")
        rule.onAllNodesWithText("折りたたむ ▼")[0].performClick()
        rule.mainClock.advanceTimeByFrame()

        // アニメーションが落ち着いたら、最後の操作（折りたたみ）どおりの表示になり、
        // 反対側の内容は残っていない。
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(1_000)
        rule.waitForIdle()
        rule.onNodeWithTag("quickPanelMinimizedBar", useUnmergedTree = true).assertExists()
        rule.onNodeWithTag("quickPanelExpanded", useUnmergedTree = true).assertDoesNotExist()

        // 今度は展開へ戻す途中で折りたたみへ戻し、最後に展開する。
        rule.mainClock.autoAdvance = false
        rule.onNodeWithText("展開 ▲").performClick()
        rule.mainClock.advanceTimeByFrame()
        advanceFramesUntilTextAppears("折りたたむ ▼")
        rule.onAllNodesWithText("折りたたむ ▼")[0].performClick()
        rule.mainClock.advanceTimeByFrame()
        rule.onAllNodesWithText("展開 ▲")[0].performClick()
        rule.mainClock.advanceTimeByFrame()

        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(1_000)
        rule.waitForIdle()
        rule.onNodeWithTag("quickPanelExpanded", useUnmergedTree = true).assertExists()
        rule.onNodeWithTag("quickPanelMinimizedBar", useUnmergedTree = true).assertDoesNotExist()
    }
}
