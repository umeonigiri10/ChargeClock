package com.umeonigiri.chargescreensaver.ui.widgets

import android.content.Context
import com.umeonigiri.chargescreensaver.data.WidgetId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * v2.1.14: クイックパネル位置の保存（カード × 画面方向ごと）と、旧共通位置の移行フォールバック、
 * 位置リセット後のデフォルト配置を確かめる。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class QuickPanelPositionStoreTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences(QuickPanelPositionStore.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @Test
    fun `クイックパネル位置はカードと画面方向ごとに独立して保存復元される`() {
        QuickPanelPositionStore.save(context, WidgetId.CLOCK, isLandscape = false, 0.2f, 0.3f)
        QuickPanelPositionStore.save(context, WidgetId.CLOCK, isLandscape = true, 0.7f, 0.8f)
        QuickPanelPositionStore.save(context, WidgetId.BATTERY, isLandscape = false, 0.55f, 0.65f)

        assertEquals(0.2f to 0.3f, QuickPanelPositionStore.load(context, WidgetId.CLOCK, false))
        assertEquals(0.7f to 0.8f, QuickPanelPositionStore.load(context, WidgetId.CLOCK, true))
        assertEquals(0.55f to 0.65f, QuickPanelPositionStore.load(context, WidgetId.BATTERY, false))
        // 保存していない組み合わせは未保存（null）
        assertNull(QuickPanelPositionStore.load(context, WidgetId.BATTERY, true))
        assertNull(QuickPanelPositionStore.load(context, WidgetId.MUSIC, false))

        // キー名は widgetId × orientation
        val prefs = context.getSharedPreferences(QuickPanelPositionStore.PREFS_NAME, Context.MODE_PRIVATE)
        assertTrue(prefs.contains("quick_panel_position_CLOCK_portrait"))
        assertTrue(prefs.contains("quick_panel_position_CLOCK_landscape"))
        assertTrue(prefs.contains("quick_panel_position_BATTERY_portrait"))
        assertFalse(prefs.contains("quick_panel_position_BATTERY_landscape"))
    }

    @Test
    fun `旧共通位置の保存値は初回読み込みで各カードへ引き継がれる`() {
        // v2.1.13 以前の旧共通キー（縦画面 0.25, 0.40 / 横画面 0.60, 0.70）を直接書き込む。
        val prefs = context.getSharedPreferences(QuickPanelPositionStore.PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putFloat("center_x_portrait", 0.25f)
            .putFloat("center_y_portrait", 0.40f)
            .putFloat("center_x_landscape", 0.60f)
            .putFloat("center_y_landscape", 0.70f)
            .commit()

        // 旧共通位置を初期値フォールバックとして、どのカードでも同じ位置が読める。
        assertEquals(0.25f to 0.40f, QuickPanelPositionStore.load(context, WidgetId.CLOCK, false))
        assertEquals(0.25f to 0.40f, QuickPanelPositionStore.load(context, WidgetId.BATTERY, false))
        assertEquals(0.60f to 0.70f, QuickPanelPositionStore.load(context, WidgetId.CLOCK, true))

        // 引き継ぎ後は旧キーが消えている（リセット後に旧位置が復活しない）。
        assertFalse(prefs.contains("center_x_portrait"))
        assertFalse(prefs.contains("center_y_portrait"))
        assertFalse(prefs.contains("center_x_landscape"))
        assertFalse(prefs.contains("center_y_landscape"))

        // 1枚を動かしても、他のカードの引き継いだ位置はそのまま。
        QuickPanelPositionStore.save(context, WidgetId.CLOCK, isLandscape = false, 0.1f, 0.2f)
        assertEquals(0.1f to 0.2f, QuickPanelPositionStore.load(context, WidgetId.CLOCK, false))
        assertEquals(0.25f to 0.40f, QuickPanelPositionStore.load(context, WidgetId.BATTERY, false))
    }

    @Test
    fun `resetPositionは指定カードと画面方向の位置だけを消す`() {
        QuickPanelPositionStore.save(context, WidgetId.CLOCK, isLandscape = false, 0.2f, 0.3f)
        QuickPanelPositionStore.save(context, WidgetId.CLOCK, isLandscape = true, 0.7f, 0.8f)
        QuickPanelPositionStore.save(context, WidgetId.BATTERY, isLandscape = false, 0.55f, 0.65f)

        QuickPanelPositionStore.resetPosition(context, WidgetId.CLOCK, isLandscape = false)

        assertNull(QuickPanelPositionStore.load(context, WidgetId.CLOCK, false))
        assertEquals(0.7f to 0.8f, QuickPanelPositionStore.load(context, WidgetId.CLOCK, true))
        assertEquals(0.55f to 0.65f, QuickPanelPositionStore.load(context, WidgetId.BATTERY, false))
    }

    @Test
    fun `位置リセット後はデフォルト位置（下部中央）へ戻る`() {
        QuickPanelPositionStore.save(context, WidgetId.CLOCK, isLandscape = false, 0.9f, 0.1f)
        assertNotNull(QuickPanelPositionStore.load(context, WidgetId.CLOCK, false))

        QuickPanelPositionStore.resetPosition(context, WidgetId.CLOCK, isLandscape = false)
        val loaded = QuickPanelPositionStore.load(context, WidgetId.CLOCK, false)
        assertNull(loaded)

        // 800x1200 の画面、パネル 300x100、選択中カードは上部（下端 300）なので重ならない。
        val placement = resolveQuickPanelPlacement(
            width = 800f,
            height = 1200f,
            panelWidth = 300f,
            panelHeight = 100f,
            fraction = loaded,
            widgetLeft = 100f,
            widgetTop = 100f,
            widgetWidth = 600f,
            widgetHeight = 200f,
            gap = 8f,
            edgePad = 4f,
            bottomPad = 6f
        )
        assertEquals("横は画面中央", (800f - 300f) / 2f, placement.left, 0.01f)
        assertEquals("縦は下端から bottomPad の位置", 1200f - 100f - 6f, placement.top, 0.01f)
        assertFalse(placement.avoidedOverlap)
    }

    @Test
    fun `未保存の既定位置は選択中カードと重なるとき上へ退避する`() {
        // カードが画面下半分（下端 1100）にあるので、下部中央の既定位置（上端 1094）と重なる。
        val placement = resolveQuickPanelPlacement(
            width = 800f,
            height = 1200f,
            panelWidth = 300f,
            panelHeight = 100f,
            fraction = null,
            widgetLeft = 0f,
            widgetTop = 600f,
            widgetWidth = 800f,
            widgetHeight = 500f,
            gap = 8f,
            edgePad = 4f,
            bottomPad = 6f
        )
        assertEquals("カードの上へ退避", 600f - 100f - 8f, placement.top, 0.01f)
        assertEquals((800f - 300f) / 2f, placement.left, 0.01f)
    }

    @Test
    fun `カード切替時に保存位置が重なるときは自動退避しドラッグ直後は位置を尊重する`() {
        // カードが下部（下端 1100）。パネル中心 (0.5, 0.8) = 保存位置はカードと重なる。
        val saved = 0.5f to 0.8f
        val avoided = resolveQuickPanelPlacement(
            width = 800f,
            height = 1200f,
            panelWidth = 300f,
            panelHeight = 100f,
            fraction = saved,
            widgetLeft = 0f,
            widgetTop = 600f,
            widgetWidth = 800f,
            widgetHeight = 500f,
            gap = 8f,
            edgePad = 4f,
            bottomPad = 6f,
            avoidOverlap = true
        )
        assertTrue("カード切替・初期配置では重なりを避ける", avoided.avoidedOverlap)
        assertEquals(600f - 100f - 8f, avoided.top, 0.01f)

        // ドラッグで置いた直後（avoidOverlap = false）は、重なっていても保存した位置のまま。
        val respected = resolveQuickPanelPlacement(
            width = 800f,
            height = 1200f,
            panelWidth = 300f,
            panelHeight = 100f,
            fraction = saved,
            widgetLeft = 0f,
            widgetTop = 600f,
            widgetWidth = 800f,
            widgetHeight = 500f,
            gap = 8f,
            edgePad = 4f,
            bottomPad = 6f,
            avoidOverlap = false
        )
        assertFalse(respected.avoidedOverlap)
        assertEquals(0.5f * 800f - 150f, respected.left, 0.01f)
        assertEquals(0.8f * 1200f - 50f, respected.top, 0.01f)
    }
}
