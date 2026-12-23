package com.umeonigiri.chargescreensaver.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** v1.4.10: ビジュアライザーが動かない理由の記録と、利用者向けのヒント。 */
class VisualizerDiagnosticsTest {

    @Test
    fun `an exception becomes a one line reason`() {
        assertEquals(
            "RuntimeException: Cannot initialize Visualizer engine, error: -3",
            VisualizerDiagnostics.describe(RuntimeException("Cannot initialize Visualizer engine, error: -3"))
        )
        assertEquals(
            "IllegalStateException: unknown",
            VisualizerDiagnostics.describe(IllegalStateException())
        )
        assertEquals(
            "NoClassDefFoundError: android/media/audiofx/Visualizer",
            VisualizerDiagnostics.describe(NoClassDefFoundError("android/media/audiofx/Visualizer"))
        )
    }

    @Test
    fun `return codes are readable`() {
        assertEquals("SUCCESS", VisualizerDiagnostics.codeName(0))
        assertEquals("ALREADY_EXISTS", VisualizerDiagnostics.codeName(-2))
        assertEquals("INVALID_OPERATION", VisualizerDiagnostics.codeName(-3))
        assertEquals("DEAD_OBJECT", VisualizerDiagnostics.codeName(-7))
        assertEquals("UNKNOWN", VisualizerDiagnostics.codeName(7))
        assertEquals("setEnabled=ALREADY_EXISTS(-2)", VisualizerDiagnostics.describe(-2, "setEnabled"))
    }

    @Test
    fun `the last failure is shared and cleared`() {
        VisualizerDiagnostics.record("RuntimeException: boom")
        assertEquals("RuntimeException: boom", VisualizerDiagnostics.lastFailure.value)
        VisualizerDiagnostics.record(null)
        assertNull(VisualizerDiagnostics.lastFailure.value)
    }

    @Test
    fun `a conflict with another app is explained in plain words`() {
        val hint = VisualizerDiagnostics.hint("RuntimeException: Cannot initialize Visualizer engine, error: -2")
        assertTrue(hint!!.contains("ほかのアプリ"))
        assertTrue(VisualizerDiagnostics.hint("setEnabled=ALREADY_EXISTS(-2)")!!.contains("ほかのアプリ"))
    }

    @Test
    fun `stalled frames and unsupported devices get their own hints`() {
        assertTrue(VisualizerDiagnostics.hint("no-fft-frames (4000ms)")!!.contains("音のデータ"))
        assertTrue(VisualizerDiagnostics.hint("NoClassDefFoundError: android/media/audiofx/Visualizer")!!.contains("対応していない"))
        assertTrue(VisualizerDiagnostics.hint("SecurityException: permission")!!.contains("マイク"))
    }

    @Test
    fun `unknown or empty reasons fall back gracefully`() {
        assertNull(VisualizerDiagnostics.hint(null))
        assertNull(VisualizerDiagnostics.hint("  "))
        val hint = VisualizerDiagnostics.hint("RuntimeException: something else")
        assertTrue(hint!!.contains("音声出力"))
    }
}
