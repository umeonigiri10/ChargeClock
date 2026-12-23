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
 * v1.8.1: 「両方（自動反映）」の保存までを含めたテスト。
 *
 * 設定画面で「両方」を選んで項目を変えたとき、本番 `charge_clock_prefs` と
 * 疑似 `charge_clock_pseudo_prefs` の**両方のファイル**に保存され、アプリを開き直しても
 * 両方に残っていることを確かめる。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SettingsRepositoryUpdateBothTest {

    private val context: Context = RuntimeEnvironment.getApplication()

    @Test
    fun `updateBoth は両方へ保存し、変えていない違いは残す`() {
        val repository = SettingsRepository(context)
        // まず片方ずつ違う値にしておく（明るさ 0.4 / 0.9）
        repository.update(SettingsProfile.REAL_SCREENSAVER) { it.copy(brightness = 0.4f) }
        repository.update(SettingsProfile.PSEUDO_SCREENSAVER) { it.copy(brightness = 0.9f) }

        repository.updateBoth { it.copy(showClock = false) }

        val real = repository.realSettings.value
        val pseudo = repository.pseudoSettings.value
        assertFalse(real.showClock)
        assertFalse(pseudo.showClock)
        assertEquals(0.4f, real.brightness, 0.0001f)
        assertEquals(0.9f, pseudo.brightness, 0.0001f)
    }

    @Test
    fun `updateBoth の内容はアプリを開き直しても両方に残る`() {
        val first = SettingsRepository(context)
        first.updateBoth { it.copy(showDate = false, ambientAudioReactive = false) }

        // 同じ SharedPreferences を読み直す（アップデート後に開き直したのと同じ）
        val reopened = SettingsRepository(context)
        assertFalse(reopened.realSettings.value.showDate)
        assertFalse(reopened.pseudoSettings.value.showDate)
        assertFalse(reopened.realSettings.value.ambientAudioReactive)
        assertFalse(reopened.pseudoSettings.value.ambientAudioReactive)
        // 疑似側は「初期化済み」になっている（次回また本番からコピーし直さない）
        assertTrue(
            context.getSharedPreferences(SettingsRepository.PSEUDO_PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(SettingsRepository.KEY_PSEUDO_INITIALIZED, false)
        )
    }

    @Test
    fun `updateBoth は戻り値でも両方の新しい値を返す`() {
        val repository = SettingsRepository(context)
        val (real, pseudo) = repository.updateBoth { it.copy(brightness = 0.55f) }
        assertEquals(0.55f, real.brightness, 0.0001f)
        assertEquals(0.55f, pseudo.brightness, 0.0001f)
        assertEquals(real, repository.realSettings.value)
        assertEquals(pseudo, repository.pseudoSettings.value)
    }
}
