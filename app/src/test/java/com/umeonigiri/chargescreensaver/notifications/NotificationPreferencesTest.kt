package com.umeonigiri.chargescreensaver.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationPreferencesTest {

    @Test
    fun `defaults show nothing and keep body visible`() {
        val defaults = NotificationPreferences()
        assertTrue(defaults.enabled)
        assertEquals(emptySet<String>(), defaults.selectedPackages)
        assertTrue(defaults.showBody)
        assertEquals(0, defaults.selectedCount)
    }

    @Test
    fun `read uses defaults when nothing is stored`() {
        val preferences = NotificationPreferencesStorage.read(
            getBoolean = { null },
            getStringSet = { null }
        )
        assertEquals(NotificationPreferences(), preferences)
    }

    @Test
    fun `read restores stored values`() {
        val store = mapOf(
            NotificationPreferencesStorage.KEY_ENABLED to false,
            NotificationPreferencesStorage.KEY_SHOW_BODY to false
        )
        val packages = setOf("jp.naver.line.android", "com.instagram.android")

        val preferences = NotificationPreferencesStorage.read(
            getBoolean = { key -> store[key] },
            getStringSet = { key ->
                if (key == NotificationPreferencesStorage.KEY_SELECTED_APPS) packages else null
            }
        )

        assertFalse(preferences.enabled)
        assertFalse(preferences.showBody)
        assertEquals(packages, preferences.selectedPackages)
        assertEquals(2, preferences.selectedCount)
    }

    @Test
    fun `read ignores blank package names`() {
        val preferences = NotificationPreferencesStorage.read(
            getBoolean = { null },
            getStringSet = { setOf("jp.naver.line.android", "", "  ") }
        )
        assertEquals(setOf("jp.naver.line.android"), preferences.selectedPackages)
    }

    @Test
    fun `write produces keys used by read`() {
        val original = NotificationPreferences(
            enabled = false,
            selectedPackages = setOf("com.instagram.android", " ", "jp.naver.line.android"),
            showBody = false
        )
        val booleans = NotificationPreferencesStorage.writeBooleans(original)
        val packages = NotificationPreferencesStorage.writeSelectedPackages(original)

        val restored = NotificationPreferencesStorage.read(
            getBoolean = { key -> booleans[key] },
            getStringSet = { key ->
                if (key == NotificationPreferencesStorage.KEY_SELECTED_APPS) packages else null
            }
        )

        assertEquals(original.enabled, restored.enabled)
        assertEquals(original.showBody, restored.showBody)
        assertEquals(setOf("com.instagram.android", "jp.naver.line.android"), restored.selectedPackages)
    }

    @Test
    fun `selected package check is null and blank safe`() {
        val preferences = NotificationPreferences(selectedPackages = setOf("jp.naver.line.android"))
        assertFalse(preferences.isPackageSelected(null))
        assertFalse(preferences.isPackageSelected(""))
        assertFalse(preferences.isPackageSelected("com.instagram.android"))
        assertTrue(preferences.isPackageSelected("jp.naver.line.android"))
    }

    @Test
    fun `app settings map to notification preferences`() {
        val settings = com.umeonigiri.chargescreensaver.data.AppSettings(
            notificationDisplayEnabled = true,
            notificationSelectedPackages = setOf("com.google.android.gm"),
            notificationShowBody = false
        )
        val preferences = settings.toNotificationPreferences()
        assertTrue(preferences.enabled)
        assertEquals(setOf("com.google.android.gm"), preferences.selectedPackages)
        assertFalse(preferences.showBody)
    }

    @Test
    fun `app settings default has no selected app`() {
        val settings = com.umeonigiri.chargescreensaver.data.AppSettings()
        assertEquals(emptySet<String>(), settings.notificationSelectedPackages)
        assertTrue(settings.notificationDisplayEnabled)
        assertTrue(settings.notificationShowBody)
        assertFalse(settings.notificationAllowAllApps)
        assertEquals(NotificationIconColorMode.ORIGINAL, settings.notificationIconColorMode)
    }

    // ------------------------------------------------ v1.4.7 全アプリ・アイコン色

    @Test
    fun `すべてのアプリがONなら選んでいないアプリの通知も通す`() {
        val preferences = NotificationPreferences(
            selectedPackages = setOf("jp.naver.line.android"),
            allowAllApps = true
        )
        assertTrue(preferences.isPackageSelected("jp.naver.line.android"))
        assertTrue(preferences.isPackageSelected("com.instagram.android"))
        assertTrue(preferences.isAllAppsSelected)
        // パッケージ名が無い通知は、全アプリ許可でも対象外
        assertFalse(preferences.isPackageSelected(null))
        assertFalse(preferences.isPackageSelected(""))
        assertFalse(preferences.isPackageSelected("  "))
    }

    @Test
    fun `すべてのアプリがOFFなら従来どおり選択したアプリだけ`() {
        val preferences = NotificationPreferences(
            selectedPackages = setOf("jp.naver.line.android"),
            allowAllApps = false
        )
        assertTrue(preferences.isPackageSelected("jp.naver.line.android"))
        assertFalse(preferences.isPackageSelected("com.instagram.android"))
        assertFalse(preferences.isAllAppsSelected)
    }

    @Test
    fun `全アプリとアイコン色は保存と読み込みで往復する`() {
        val original = NotificationPreferences(
            enabled = true,
            selectedPackages = setOf("jp.naver.line.android"),
            showBody = false,
            allowAllApps = true,
            iconColorMode = NotificationIconColorMode.MONOCHROME
        )
        val booleans = NotificationPreferencesStorage.writeBooleans(original)
        val strings = NotificationPreferencesStorage.writeStrings(original)
        val restored = NotificationPreferencesStorage.read(
            getBoolean = { key -> booleans[key] },
            getStringSet = { setOf("jp.naver.line.android") },
            getString = { key -> strings[key] }
        )
        assertTrue(restored.allowAllApps)
        assertEquals(NotificationIconColorMode.MONOCHROME, restored.iconColorMode)
        assertFalse(restored.showBody)
        assertTrue(restored.isPackageSelected("com.instagram.android"))
    }

    @Test
    fun `全アプリが未保存ならOFF、壊れたアイコン色はオリジナル`() {
        val preferences = NotificationPreferencesStorage.read(
            getBoolean = { null },
            getStringSet = { null },
            getString = { "SOMETHING_ELSE" }
        )
        assertFalse(preferences.allowAllApps)
        assertEquals(NotificationIconColorMode.ORIGINAL, preferences.iconColorMode)
    }

    @Test
    fun `AppSettingsから通知設定への変換で全アプリとアイコン色が残る`() {
        val settings = com.umeonigiri.chargescreensaver.data.AppSettings(
            notificationAllowAllApps = true,
            notificationIconColorMode = NotificationIconColorMode.MATERIAL_YOU
        )
        val preferences = settings.toNotificationPreferences()
        assertTrue(preferences.allowAllApps)
        assertEquals(NotificationIconColorMode.MATERIAL_YOU, preferences.iconColorMode)
        assertTrue(preferences.isPackageSelected("com.google.android.gm"))
    }

    @Test
    fun `アイコン色の選択肢は3つでラベルが空でない`() {
        assertEquals(3, NotificationIconColorMode.entries.size)
        assertEquals(
            listOf("オリジナル", "Material You", "モノクロ"),
            NotificationIconColorMode.entries.map { it.label }
        )
        NotificationIconColorMode.entries.forEach { assertTrue(it.description.isNotBlank()) }
    }
}
