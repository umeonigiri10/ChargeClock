package com.umeonigiri.chargescreensaver.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** v1.4.9: オーディオビジュアライザーの設定が既定ONで、本番／疑似のコピーにも乗ること。 */
class AudioVisualizerSettingsTest {

    @Test
    fun `visualizer is on by default`() {
        assertTrue(AppSettings().showAudioVisualizer)
    }

    @Test
    fun `turning it off only changes that one setting`() {
        val settings = AppSettings()
        val updated = settings.copy(showAudioVisualizer = false)
        assertFalse(updated.showAudioVisualizer)
        assertEquals(settings.showLyrics, updated.showLyrics)
        assertEquals(settings.showAlbumArt, updated.showAlbumArt)
        assertEquals(settings.brightness, updated.brightness, 0.0001f)
    }

    @Test
    fun `copying a profile carries the visualizer setting`() {
        val source = AppSettings(showAudioVisualizer = false, showLyrics = false)
        val copied = SettingsProfiles.copiedValue(source)
        assertFalse(copied.showAudioVisualizer)
        assertFalse(copied.showLyrics)
    }

    @Test
    fun `the pseudo profile inherits the visualizer setting on first launch`() {
        val real = AppSettings(showAudioVisualizer = false)
        assertFalse(SettingsProfiles.initialPseudo(real, saved = null).showAudioVisualizer)

        val saved = AppSettings(showAudioVisualizer = true)
        assertTrue(SettingsProfiles.initialPseudo(real, saved = saved).showAudioVisualizer)
    }

    @Test
    fun `real and pseudo keep their own visualizer setting`() {
        val real = AppSettings(showAudioVisualizer = true)
        val pseudo = AppSettings(showAudioVisualizer = false)
        val restored = SettingsProfiles.initialPseudo(real, saved = pseudo)
        assertEquals(pseudo, restored)
        assertFalse(restored.showAudioVisualizer)
    }
}
