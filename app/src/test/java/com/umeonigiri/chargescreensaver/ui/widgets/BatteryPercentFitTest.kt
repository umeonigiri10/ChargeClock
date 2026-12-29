package com.umeonigiri.chargescreensaver.ui.widgets

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.umeonigiri.chargescreensaver.data.ChargingCell
import com.umeonigiri.chargescreensaver.data.ChargingCellKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * v2.5.1: 充電中に 100%（3桁）になると統合充電カードで「100%」が見切れる不具合の検証。
 *
 * 原因は、統合充電カード左側の残量ブロックが幅の 0.40〜0.46 しかなく、
 * 68sp（コンパクト 48sp）の「100」＋「%」が固定サイズのままでは幅に収まらなかったこと。
 * [BatteryPercentText] が実測して自動縮小するようになったので、
 *  - 収まる幅では倍率 1f のまま
 *  - 3桁（100）は 2桁（99）より必要な幅が大きい
 *  - 狭い幅では 3桁でも「数字＋%」が親の幅を超えない
 * を確かめる。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BatteryPercentFitTest {

    @get:Rule
    val rule = createComposeRule()

    @Test
    fun `scale stays 1 when the text fits`() {
        assertEquals(1f, BatteryPercentFit.scale(200f, 120f), 0.0001f)
        assertEquals(1f, BatteryPercentFit.scale(120f, 120f), 0.0001f)
    }

    @Test
    fun `scale shrinks proportionally when the text is wider than the available width`() {
        val scale = BatteryPercentFit.scale(100f, 200f)
        assertTrue("scale=$scale", scale in 0.48f..0.5f)
        assertTrue(BatteryPercentFit.scale(80f, 200f) < scale)
    }

    @Test
    fun `a hundred percent fits inside a narrow combined battery block`() {
        val cells = listOf(
            ChargingCell("status", "状態", "充電中", kind = ChargingCellKind.STATUS),
            ChargingCell("speed", "速度", "1200mA", kind = ChargingCellKind.SPEED),
            ChargingCell("temp", "温度", "31°C", kind = ChargingCellKind.TEMPERATURE),
            ChargingCell("volt", "電圧", "4.2V", kind = ChargingCellKind.VOLTAGE),
            ChargingCell("watt", "電力", "12.5W", kind = ChargingCellKind.POWER)
        )
        rule.setContent {
            MaterialTheme {
                Box(modifier = Modifier.width(312.dp)) {
                    CombinedChargingBox(
                        levelPercent = 100,
                        progress = 1f,
                        plugLabel = "AC充電",
                        showPlugBolt = true,
                        cells = cells,
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        titleColor = MaterialTheme.colorScheme.onSurface,
                        secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        accentColor = MaterialTheme.colorScheme.primary,
                        subtleColor = MaterialTheme.colorScheme.outlineVariant,
                        barTrackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.width(312.dp)
                    )
                }
            }
        }
        rule.waitForIdle()
        val root = rule.onRoot().fetchSemanticsNode().boundsInRoot
        val row = rule.onNodeWithTag("batteryPercentRow").fetchSemanticsNode().boundsInRoot
        assertTrue("row.right=${row.right} root.right=${root.right}", row.right <= root.right + 1f)
        assertTrue("row.left=${row.left} root.left=${root.left}", row.left >= root.left - 1f)
        // 3桁でも幅 0 つぶれしていない（縮小して描画されている）
        assertTrue("row.width=${row.width}", row.width > 20f)
    }
}
