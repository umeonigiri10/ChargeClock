package com.umeonigiri.chargescreensaver.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.8.1: 「両方（自動反映）」の純粋なロジック。
 *
 * 依頼：「疑似、本番共に設定を変更するボタンを追加(押したら変更が自動的に両方に反映される)」。
 *
 * 大事なのは、両方に反映しても **変えていない項目の違いは壊さない** こと。
 */
class SettingsSyncTest {

    // ------------------------------------------------------------------ 当てはめ

    @Test
    fun `変えた項目だけが両方に反映され、変えていない違いは残る`() {
        val real = AppSettings(brightness = 0.5f, showLyrics = true)
        val pseudo = AppSettings(brightness = 0.8f, showLyrics = true)

        val (nextReal, nextPseudo) = SettingsSync.applyToBoth(real, pseudo) {
            it.copy(showLyrics = false)
        }

        // 歌詞は両方OFF
        assertFalse(nextReal.showLyrics)
        assertFalse(nextPseudo.showLyrics)
        // 明るさの違いは壊さない
        assertEquals(0.5f, nextReal.brightness, 0.0001f)
        assertEquals(0.8f, nextPseudo.brightness, 0.0001f)
    }

    @Test
    fun `両方で同じ項目を変えると両方が同じ値になる`() {
        val real = AppSettings(ambientStrength = AmbientStrength.SUBTLE)
        val pseudo = AppSettings(ambientStrength = AmbientStrength.STRONG)

        val (nextReal, nextPseudo) = SettingsSync.applyToBoth(real, pseudo) {
            it.copy(ambientAudioReactive = false, ambientStrength = AmbientStrength.STANDARD)
        }

        assertEquals(AmbientStrength.STANDARD, nextReal.ambientStrength)
        assertEquals(AmbientStrength.STANDARD, nextPseudo.ambientStrength)
        assertFalse(nextReal.ambientAudioReactive)
        assertFalse(nextPseudo.ambientAudioReactive)
    }

    @Test
    fun `一覧の設定（通知アプリ・提供元の順番）も両方に同じ形で入る`() {
        val real = AppSettings(
            notificationSelectedPackages = setOf("jp.naver.line.android"),
            notificationAllowAllApps = false
        )
        val pseudo = AppSettings(
            notificationSelectedPackages = setOf("com.instagram.android"),
            notificationAllowAllApps = false
        )

        val (nextReal, nextPseudo) = SettingsSync.applyToBoth(real, pseudo) { current ->
            current.copy(
                notificationSelectedPackages =
                    current.notificationSelectedPackages + "com.google.android.gm"
            )
        }

        assertTrue(nextReal.notificationSelectedPackages.contains("com.google.android.gm"))
        assertTrue(nextPseudo.notificationSelectedPackages.contains("com.google.android.gm"))
        // それぞれが持っていたアプリは残る（置き換えない）
        assertTrue(nextReal.notificationSelectedPackages.contains("jp.naver.line.android"))
        assertTrue(nextPseudo.notificationSelectedPackages.contains("com.instagram.android"))
    }

    @Test
    fun `同じ設定かどうかの判定`() {
        val settings = AppSettings()
        assertTrue(SettingsSync.isSame(settings, settings.copy()))
        assertFalse(SettingsSync.isSame(settings, settings.copy(brightness = 0.3f)))
    }
}
