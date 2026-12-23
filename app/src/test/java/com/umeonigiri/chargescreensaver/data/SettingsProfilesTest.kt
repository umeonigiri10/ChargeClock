package com.umeonigiri.chargescreensaver.data

import com.umeonigiri.chargescreensaver.notifications.NotificationIconColorMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** v1.4.8: 本番／疑似のプロファイル切替・初回引き継ぎ・コピーの純粋ロジック。 */
class SettingsProfilesTest {

    @Test
    fun `other switches between the two profiles`() {
        assertEquals(
            SettingsProfile.PSEUDO_SCREENSAVER,
            SettingsProfile.REAL_SCREENSAVER.other
        )
        assertEquals(
            SettingsProfile.REAL_SCREENSAVER,
            SettingsProfile.PSEUDO_SCREENSAVER.other
        )
        assertEquals(
            SettingsProfile.REAL_SCREENSAVER,
            SettingsProfile.REAL_SCREENSAVER.other.other
        )
    }

    @Test
    fun `labels describe where each profile applies`() {
        assertEquals("本当のスクリーンセーバー", SettingsProfile.REAL_SCREENSAVER.label)
        assertEquals("疑似スクリーンセーバー", SettingsProfile.PSEUDO_SCREENSAVER.label)
        assertEquals("本番", SettingsProfile.REAL_SCREENSAVER.shortLabel)
        assertEquals("疑似", SettingsProfile.PSEUDO_SCREENSAVER.shortLabel)
    }

    @Test
    fun `pseudo starts from the real settings when it was never saved`() {
        val real = AppSettings(brightness = 0.42f, showClock = false, showLyrics = false)
        assertEquals(real, SettingsProfiles.initialPseudo(real, saved = null))
    }

    @Test
    fun `pseudo keeps its own saved settings after the first save`() {
        val real = AppSettings(brightness = 0.42f)
        val saved = AppSettings(brightness = 0.9f, showMedia = false)
        assertEquals(saved, SettingsProfiles.initialPseudo(real, saved))
    }

    @Test
    fun `copy takes the whole source settings`() {
        val source = AppSettings(
            brightness = 0.2f,
            allowLandscape = true,
            notificationSelectedPackages = setOf("jp.naver.line.android")
        )
        assertEquals(source, SettingsProfiles.copiedValue(source))
    }

    @Test
    fun `notification admission accepts an app selected in either profile`() {
        val real = AppSettings(
            notificationDisplayEnabled = true,
            notificationSelectedPackages = setOf("com.instagram.android")
        )
        val pseudo = AppSettings(
            notificationDisplayEnabled = true,
            notificationSelectedPackages = setOf("jp.naver.line.android")
        )

        val admission = SettingsProfiles.notificationAdmission(real, pseudo)

        assertTrue(admission.enabled)
        assertTrue(admission.isPackageSelected("com.instagram.android"))
        assertTrue(admission.isPackageSelected("jp.naver.line.android"))
        assertFalse(admission.isPackageSelected("com.example.other"))
        assertEquals(2, admission.selectedPackages.size)
    }

    @Test
    fun `notification admission is off only when both profiles are off`() {
        val off = AppSettings(notificationDisplayEnabled = false)
        val on = AppSettings(notificationDisplayEnabled = true)

        assertFalse(SettingsProfiles.notificationAdmission(off, off).enabled)
        assertTrue(SettingsProfiles.notificationAdmission(off, on).enabled)
        assertTrue(SettingsProfiles.notificationAdmission(on, off).enabled)
        assertTrue(SettingsProfiles.notificationAdmission(on, on).enabled)
    }

    @Test
    fun `notification admission keeps the body when either profile shows it`() {
        val hides = AppSettings(notificationShowBody = false)
        val shows = AppSettings(notificationShowBody = true)

        assertTrue(SettingsProfiles.notificationAdmission(hides, shows).showBody)
        assertTrue(SettingsProfiles.notificationAdmission(shows, hides).showBody)
        assertFalse(SettingsProfiles.notificationAdmission(hides, hides).showBody)
    }

    @Test
    fun `notification admission allows all apps and icon color stays default`() {
        val real = AppSettings(notificationAllowAllApps = false)
        val pseudo = AppSettings(
            notificationAllowAllApps = true,
            notificationIconColorMode = NotificationIconColorMode.MONOCHROME
        )

        val admission = SettingsProfiles.notificationAdmission(real, pseudo)

        assertTrue(admission.allowAllApps)
        assertTrue(admission.isPackageSelected("com.example.unselected"))
        // アイコンの色は表示するときに画面の設定を使うので、取り込みでは既定のまま
        assertEquals(NotificationIconColorMode.ORIGINAL, admission.iconColorMode)
    }
}
