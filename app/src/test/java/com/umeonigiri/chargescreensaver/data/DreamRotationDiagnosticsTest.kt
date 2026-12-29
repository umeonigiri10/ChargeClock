package com.umeonigiri.chargescreensaver.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v2.5.9: 本番スクリーンセーバーの傾き自動回転の診断記録（[DreamRotationSnapshot.summary]）のテスト。
 */
class DreamRotationDiagnosticsTest {

    @Test
    fun `未記録ならその旨を出す`() {
        val snapshot = DreamRotationSnapshot()
        assertFalse(snapshot.hasRecord)
        assertEquals("まだ本番スクリーンセーバーの記録がありません", snapshot.summary())
    }

    @Test
    fun `センサー購読に失敗した記録はセンサーなしと分かる`() {
        val snapshot = DreamRotationSnapshot(
            updatedAtMs = 1_000L,
            sensorRegistered = false,
            callbacks = 0
        )
        assertTrue(snapshot.hasRecord)
        val text = snapshot.summary()
        assertTrue(text.contains("センサー購読: 失敗"))
        assertTrue(text.contains("未受信"))
    }

    @Test
    fun `受信できた記録はセンサー名と回数と角度と適用角を出す`() {
        val snapshot = DreamRotationSnapshot(
            updatedAtMs = 1_000L,
            allowLandscape = true,
            sensorRegistered = true,
            sensorName = "LIS2DW12 Accelerometer",
            callbacks = 42,
            lastAngle = 90,
            rotationDegrees = -90,
            windowWidthPx = 1080,
            windowHeightPx = 2400,
            appliedDegrees = -90
        )
        val text = snapshot.summary()
        assertTrue(text.contains("LIS2DW12 Accelerometer"))
        assertTrue(text.contains("受信: 42回"))
        assertTrue(text.contains("最後の角度: 90°"))
        assertTrue(text.contains("横向き許可: ON"))
        assertTrue(text.contains("1080×2400px"))
        assertTrue(text.contains("判定: -90° → 適用: -90°"))
    }

    @Test
    fun `横向き許可OFFで適用が0度でも判定角は残る`() {
        val snapshot = DreamRotationSnapshot(
            updatedAtMs = 2_000L,
            allowLandscape = false,
            sensorRegistered = true,
            callbacks = 5,
            lastAngle = 270,
            rotationDegrees = 90,
            windowWidthPx = 0,
            windowHeightPx = 0,
            appliedDegrees = 0
        )
        val text = snapshot.summary()
        assertTrue(text.contains("横向き許可: OFF"))
        assertTrue(text.contains("未計測"))
        assertTrue(text.contains("判定: 90° → 適用: 0°"))
    }
}
