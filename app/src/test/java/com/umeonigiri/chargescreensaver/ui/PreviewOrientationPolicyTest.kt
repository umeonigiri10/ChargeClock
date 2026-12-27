package com.umeonigiri.chargescreensaver.ui

import android.content.ComponentName
import android.content.pm.ActivityInfo
import com.umeonigiri.chargescreensaver.MainActivity
import com.umeonigiri.chargescreensaver.data.LayoutAppearance
import com.umeonigiri.chargescreensaver.data.LayoutConfig
import com.umeonigiri.chargescreensaver.data.LayoutDefinition
import com.umeonigiri.chargescreensaver.data.LayoutEntryKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * v2.4.2: 全画面プレビューの向き制御（[PreviewOrientationPolicy]）。
 *
 * 依頼：「ドラッグ配置編集から入ったら横向きにできるけど、編集画面からは全画面にしたら
 * そのときは横向きにできない」。
 *
 *  - 経路A（ドラッグ配置編集＝MainActivity 側のプレビュー）は従来どおり横向き可否に従う。
 *  - 経路B（編集画面・レイアウト一覧からの全画面プレビュー＝SettingsScreen 側）も
 *    映しているレイアウトの「横向きを許可する」に従う。
 *  - 閉じているときは常に縦固定（PORTRAIT）。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PreviewOrientationPolicyTest {

    private fun definition(allowLandscape: Boolean): LayoutDefinition = LayoutDefinition(
        id = "saved:test",
        name = "テスト",
        kind = LayoutEntryKind.SAVED,
        config = LayoutConfig(),
        appearance = LayoutAppearance(allowLandscape = allowLandscape)
    )

    @Test
    fun `ドラッグ配置編集で横向き許可なら端末の向きに従う`() {
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR,
            PreviewOrientationPolicy.requestedOrientation(
                previewOverlayActive = true,
                previewAllowLandscape = true,
                fullPreviewActive = false,
                fullPreviewAllowLandscape = false
            )
        )
    }

    @Test
    fun `ドラッグ配置編集で横向き不許可なら縦固定`() {
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
            PreviewOrientationPolicy.requestedOrientation(
                previewOverlayActive = true,
                previewAllowLandscape = false,
                fullPreviewActive = false,
                fullPreviewAllowLandscape = false
            )
        )
    }

    @Test
    fun `編集画面からの全画面プレビューでも横向き許可なら端末の向きに従う`() {
        // v2.4.2 の修正: v2.4.1 までは経路B で常に PORTRAIT になっていた。
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR,
            PreviewOrientationPolicy.requestedOrientation(
                previewOverlayActive = false,
                previewAllowLandscape = false,
                fullPreviewActive = true,
                fullPreviewAllowLandscape = true
            )
        )
    }

    @Test
    fun `編集画面からの全画面プレビューで横向き不許可なら縦固定`() {
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
            PreviewOrientationPolicy.requestedOrientation(
                previewOverlayActive = false,
                previewAllowLandscape = false,
                fullPreviewActive = true,
                fullPreviewAllowLandscape = false
            )
        )
    }

    @Test
    fun `全画面を閉じたら縦固定へ戻る`() {
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
            PreviewOrientationPolicy.requestedOrientation(
                previewOverlayActive = false,
                previewAllowLandscape = false,
                fullPreviewActive = false,
                fullPreviewAllowLandscape = false
            )
        )
    }

    @Test
    fun `両方が表示中のときは MainActivity 側のプレビューを優先する`() {
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
            PreviewOrientationPolicy.requestedOrientation(
                previewOverlayActive = true,
                previewAllowLandscape = false,
                fullPreviewActive = true,
                fullPreviewAllowLandscape = true
            )
        )
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR,
            PreviewOrientationPolicy.requestedOrientation(
                previewOverlayActive = true,
                previewAllowLandscape = true,
                fullPreviewActive = true,
                fullPreviewAllowLandscape = false
            )
        )
    }

    @Test
    fun `全画面プレビューの横向き可否は映しているレイアウトの設定から決まる`() {
        assertTrue(PreviewOrientationPolicy.fullPreviewAllowsLandscape(true, definition(true)))
        assertFalse(PreviewOrientationPolicy.fullPreviewAllowsLandscape(true, definition(false)))
        // 閉じている・対象のレイアウトが無いときは許可しない
        assertFalse(PreviewOrientationPolicy.fullPreviewAllowsLandscape(false, definition(true)))
        assertFalse(PreviewOrientationPolicy.fullPreviewAllowsLandscape(true, null))
    }

    @Test
    fun `MainActivity は画面回転で作り直さず構成変更を自分で受け取る`() {
        // 回転で Activity が作り直されると、編集中の下書き（remember）と全画面プレビューの対象が
        // 消えて、回転した瞬間に編集画面へ戻ってしまう。v2.4.2 では configChanges で状態を保つ。
        val app = RuntimeEnvironment.getApplication()
        val info = app.packageManager.getActivityInfo(
            ComponentName(app, MainActivity::class.java),
            0
        )
        val required = ActivityInfo.CONFIG_ORIENTATION or
            ActivityInfo.CONFIG_SCREEN_SIZE or
            ActivityInfo.CONFIG_SCREEN_LAYOUT or
            ActivityInfo.CONFIG_SMALLEST_SCREEN_SIZE
        assertTrue(
            "MainActivity の configChanges が不足しています: ${info.configChanges}",
            info.configChanges and required == required
        )
    }
}
