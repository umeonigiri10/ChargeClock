package com.umeonigiri.chargescreensaver.data

import com.umeonigiri.chargescreensaver.service.MediaOperationDiagnostics
import com.umeonigiri.chargescreensaver.service.MediaOperationDiagnostics.CustomActionRow
import com.umeonigiri.chargescreensaver.service.MediaOperationDiagnostics.ModeIntentStatus
import com.umeonigiri.chargescreensaver.service.MediaOperationDiagnostics.NotificationActionRow
import com.umeonigiri.chargescreensaver.service.MediaOperationDiagnostics.NotificationRow
import com.umeonigiri.chargescreensaver.service.MediaOperationDiagnostics.SessionRow
import com.umeonigiri.chargescreensaver.service.MediaOperationDiagnostics.Snapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.0.0: お問い合わせ時にコピーする診断情報（[SupportDiagnostics]）。
 *
 * 設定「診断 → メディア操作（シャッフル・リピート）診断」の「内容をコピー」と
 * 同じ文字列になることと、記録が空でも組み立てられることを確かめる。
 */
class SupportDiagnosticsTest {

    @Test
    fun `診断テキストは既存の内容をコピーと同じ文字列になる`() {
        val snapshot = Snapshot(
            capturedAtText = "2026-12-31 15:00:00",
            activePackage = "com.apple.android.music",
            sessions = listOf(
                SessionRow(
                    packageName = "com.apple.android.music",
                    stateCode = 3,
                    actions = (1L shl 21) or (1L shl 18) or (1L shl 8),
                    customActions = listOf(
                        CustomActionRow(
                            action = "android.support.v4.media.session.action.SET_SHUFFLE_MODE",
                            name = "シャッフル",
                            extrasKeys = listOf("android.support.v4.media.session.action.ARGUMENT_SHUFFLE_MODE"),
                            iconId = 0x7F0806F0,
                            iconName = "shuffle_on"
                        )
                    ),
                    controllerExtrasKeys = listOf("android.media.session.BASE", "shuffle_enabled"),
                    playbackExtrasKeys = listOf("playback_key"),
                    shuffleRepeatExtras = listOf("controller.extras.shuffle_enabled = true"),
                    fromToken = true,
                    isActive = true
                )
            )
        )
        val notifications = listOf(
            NotificationRow(
                packageName = "com.apple.android.music",
                actions = listOf(
                    NotificationActionRow(
                        title = "Shuffle",
                        hasActionIntent = true,
                        iconId = 0x7F0806F0,
                        iconName = "shuffle_on"
                    )
                )
            )
        )
        val log = listOf(
            "シャッフル オン(mode=1) → com.apple.android.music / ルート=通知 / 結果=送信済み / 判定前の実状態=OFF（shuffle_off）"
        )
        val intents = listOf(
            ModeIntentStatus(
                packageName = "com.apple.android.music",
                shuffleKind = "Broadcast",
                repeatKind = null,
                shuffleCapturedAtMs = 0L
            )
        )

        val expected = MediaOperationDiagnostics.formatReport(snapshot, notifications, log, intents)
        val actual = SupportDiagnostics.buildText(snapshot, notifications, log, intents)

        assertEquals(expected, actual)
        assertTrue(actual.startsWith("== ChargeClock メディア操作（シャッフル・リピート）診断 =="))
        assertTrue(actual.contains("再生中アプリ: com.apple.android.music"))
        assertTrue(actual.contains("com.apple.android.music"))
        assertTrue(actual.contains("通知（MediaStyle）のアクション: 1パッケージ"))
        assertTrue(actual.contains("title=Shuffle"))
    }

    @Test
    fun `記録が空でも診断テキストは組み立てられる`() {
        val snapshot = Snapshot()
        val text = SupportDiagnostics.buildText(snapshot, emptyList(), emptyList(), emptyList())

        assertEquals(
            MediaOperationDiagnostics.formatReport(snapshot, emptyList(), emptyList(), emptyList()),
            text
        )
        assertTrue(text.contains("セッション: なし"))
        assertTrue(text.contains("通知（MediaStyle）のアクション: 0パッケージ"))
        assertTrue(text.contains("プレーヤー左端ボタンの直近ログ: 0件"))
    }

    @Test
    fun `クリップボードのラベルは固定で空ではない`() {
        assertEquals("ChargeClock 診断情報", SupportDiagnostics.CLIPBOARD_LABEL)
        assertFalse(SupportDiagnostics.CLIPBOARD_LABEL.isBlank())
    }
}
