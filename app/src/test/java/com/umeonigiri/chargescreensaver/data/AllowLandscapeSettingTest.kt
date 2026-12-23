package com.umeonigiri.chargescreensaver.data

import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * v1.9.0: 設定「横向きを許可する」（[AppSettings.allowLandscape]）の保存と引き継ぎ。
 *
 * 依頼：「設定に横向きを許可するボタンを追加しとこう」。
 *
 *  - 既定は OFF（これまでどおり縦画面で固定）
 *  - 本番・疑似それぞれに保存され、開き直しても残る
 *  - アップデート前に「縦画面を維持」を OFF にしていた場合は、横向きを許可した状態を引き継ぐ
 *  - 旧キー `keepPortrait` も逆の値で一緒に更新される（古い版に戻しても矛盾しない）
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AllowLandscapeSettingTest {

    private val context: Context = RuntimeEnvironment.getApplication()

    @Test
    fun `既定では横向きを許可しない`() {
        val repository = SettingsRepository(context)
        assertFalse(repository.realSettings.value.allowLandscape)
        assertFalse(repository.pseudoSettings.value.allowLandscape)
    }

    @Test
    fun `本番に保存すると開き直しても残る`() {
        val first = SettingsRepository(context)
        first.update(SettingsProfile.REAL_SCREENSAVER) { it.copy(allowLandscape = true) }

        val reopened = SettingsRepository(context)
        assertTrue(reopened.realSettings.value.allowLandscape)
        // 触っていない疑似側は既定のまま
        assertFalse(reopened.pseudoSettings.value.allowLandscape)
    }

    @Test
    fun `疑似と本番の両方へ当てられる`() {
        val repository = SettingsRepository(context)
        repository.updateBoth { it.copy(allowLandscape = true) }
        assertTrue(repository.realSettings.value.allowLandscape)
        assertTrue(repository.pseudoSettings.value.allowLandscape)

        val reopened = SettingsRepository(context)
        assertTrue(reopened.realSettings.value.allowLandscape)
        assertTrue(reopened.pseudoSettings.value.allowLandscape)
    }

    @Test
    fun `旧キー縦画面を維持も逆の値で一緒に保存する`() {
        val repository = SettingsRepository(context)
        repository.update(SettingsProfile.REAL_SCREENSAVER) { it.copy(allowLandscape = true) }

        val prefs = context.getSharedPreferences(SettingsRepository.PREFS_NAME, Context.MODE_PRIVATE)
        assertTrue(prefs.getBoolean(SettingsRepository.KEY_ALLOW_LANDSCAPE, false))
        assertFalse(prefs.getBoolean(SettingsRepository.KEY_KEEP_PORTRAIT, true))
    }

    @Test
    fun `旧版で縦画面を維持を切っていたら横向きを許可した状態を引き継ぐ`() {
        // v1.8.6 まで：「縦画面を維持」があった（新キーは無い）
        val prefs = context.getSharedPreferences(SettingsRepository.PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putBoolean(SettingsRepository.KEY_KEEP_PORTRAIT, false)
            .remove(SettingsRepository.KEY_ALLOW_LANDSCAPE)
            .commit()

        val repository = SettingsRepository(context)
        assertTrue(repository.realSettings.value.allowLandscape)
    }

    @Test
    fun `旧版で縦画面を維持のままなら縦固定を引き継ぐ`() {
        val prefs = context.getSharedPreferences(SettingsRepository.PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putBoolean(SettingsRepository.KEY_KEEP_PORTRAIT, true)
            .remove(SettingsRepository.KEY_ALLOW_LANDSCAPE)
            .commit()

        val repository = SettingsRepository(context)
        assertFalse(repository.realSettings.value.allowLandscape)
    }

    @Test
    fun `横向きの設定もコピーで移る`() {
        val repository = SettingsRepository(context)
        repository.update(SettingsProfile.REAL_SCREENSAVER) { it.copy(allowLandscape = true) }
        repository.copySettings(SettingsProfile.REAL_SCREENSAVER, SettingsProfile.PSEUDO_SCREENSAVER)
        assertEquals(
            repository.realSettings.value.allowLandscape,
            repository.pseudoSettings.value.allowLandscape
        )
    }
}
