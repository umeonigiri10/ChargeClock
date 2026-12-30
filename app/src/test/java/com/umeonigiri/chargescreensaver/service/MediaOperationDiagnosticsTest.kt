package com.umeonigiri.chargescreensaver.service

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v2.5.19: 設定「診断」の「メディア操作（シャッフル・リピート）診断」。
 *
 * 再生中アプリの `PlaybackState.actions` / `customActions` / extras の読み取りと、
 * 画面・「内容をコピー」に使うテキストの組み立てを確かめる。
 */
class MediaOperationDiagnosticsTest {

    @After
    fun tearDown() {
        MediaOperationDiagnostics.clearNotifications()
        MediaOperationDiagnostics.clearLeftButtonLog()
        MediaOperationDiagnostics.updateSnapshot(MediaOperationDiagnostics.Snapshot())
    }

    @Test
    fun `対応ビットを16進数と名前で解釈する`() {
        val actions = (1L shl 1) or (1L shl 2) or (1L shl 4) or (1L shl 5) or (1L shl 8) or
            (1L shl 18) or (1L shl 19) or (1L shl 21)
        val names = MediaOperationDiagnostics.actionFlagNames(actions)
        assertEquals(
            listOf(
                "ACTION_PAUSE",
                "ACTION_PLAY",
                "ACTION_SKIP_TO_PREVIOUS",
                "ACTION_SKIP_TO_NEXT",
                "ACTION_SEEK_TO",
                "ACTION_SET_REPEAT_MODE",
                "ACTION_SET_SHUFFLE_MODE_ENABLED",
                "ACTION_SET_SHUFFLE_MODE"
            ),
            names
        )
        assertTrue(names.contains("ACTION_SEEK_TO"))
        assertTrue(names.contains("ACTION_SKIP_TO_NEXT"))
        assertTrue(names.contains("ACTION_SKIP_TO_PREVIOUS"))
        assertEquals("0x2C0136", MediaOperationDiagnostics.hexActions(actions))
        assertEquals(0L, MediaOperationDiagnostics.unknownActionBits(actions))

        // 知らないビットだけが「未定義ビット」として残る
        assertEquals(1L shl 30, MediaOperationDiagnostics.unknownActionBits((1L shl 30) or (1L shl 21)))
        assertEquals(0L, MediaOperationDiagnostics.unknownActionBits(0L))
        assertEquals("0xAB", MediaOperationDiagnostics.hexActions(0xABL))
        assertTrue(MediaOperationDiagnostics.actionFlagNames(0L).isEmpty())
    }

    @Test
    fun `再生状態は定数名つきで分かる`() {
        assertEquals("STATE_PLAYING（再生中）", MediaOperationDiagnostics.stateName(3))
        assertEquals("STATE_PAUSED（一時停止）", MediaOperationDiagnostics.stateName(2))
        assertEquals("STATE_BUFFERING（読み込み中）", MediaOperationDiagnostics.stateName(6))
        assertEquals("STATE_SKIPPING_TO_NEXT（次へ移動中）", MediaOperationDiagnostics.stateName(10))
        assertEquals("読めず", MediaOperationDiagnostics.stateName(-1))
        assertTrue(MediaOperationDiagnostics.stateName(99).contains("99"))
    }

    @Test
    fun `1セッションの表示行にcustomActionsとextrasとビットが入る`() {
        val row = MediaOperationDiagnostics.SessionRow(
            packageName = "com.apple.android.music",
            stateCode = 3,
            actions = (1L shl 21) or (1L shl 18) or (1L shl 8),
            customActions = listOf(
                MediaOperationDiagnostics.CustomActionRow(
                    action = "android.support.v4.media.session.action.SET_SHUFFLE_MODE",
                    name = "シャッフル",
                    extrasKeys = listOf("android.support.v4.media.session.action.ARGUMENT_SHUFFLE_MODE")
                )
            ),
            controllerExtrasKeys = listOf("android.media.session.BASE", "shuffle_enabled"),
            playbackExtrasKeys = listOf("playback_key"),
            shuffleRepeatExtras = listOf("controller.extras.shuffle_enabled = true"),
            fromToken = false,
            isActive = true
        )
        val text = MediaOperationDiagnostics.sessionReportLines(row).joinToString("\n")
        assertTrue(text.contains("■ セッション: com.apple.android.music [アクティブ]"))
        assertFalse(text.contains("[通知由来]"))
        assertTrue(text.contains("状態: STATE_PLAYING（再生中）"))
        assertTrue(text.contains("actions: 0x240100"))
        assertTrue(text.contains("ビット: ACTION_SEEK_TO・ACTION_SET_REPEAT_MODE・ACTION_SET_SHUFFLE_MODE"))
        assertTrue(text.contains("customActions: 1件"))
        assertTrue(text.contains("action=android.support.v4.media.session.action.SET_SHUFFLE_MODE"))
        assertTrue(text.contains("name=シャッフル"))
        assertTrue(text.contains("extras=android.support.v4.media.session.action.ARGUMENT_SHUFFLE_MODE"))
        assertTrue(text.contains("MediaController.extras のキー: android.media.session.BASE, shuffle_enabled"))
        assertTrue(text.contains("PlaybackState.extras のキー: playback_key"))
        assertTrue(text.contains("controller.extras.shuffle_enabled = true"))
    }

    @Test
    fun `customActionsやextrasが空でも落ちずにその旨を出す`() {
        val row = MediaOperationDiagnostics.SessionRow(
            packageName = "com.example.player",
            stateCode = 2,
            actions = 0L,
            customActions = emptyList(),
            controllerExtrasKeys = emptyList(),
            playbackExtrasKeys = emptyList(),
            shuffleRepeatExtras = emptyList(),
            fromToken = true,
            isActive = false,
            readError = "SecurityException: denied"
        )
        val text = MediaOperationDiagnostics.sessionReportLines(row).joinToString("\n")
        assertTrue(text.contains("[通知由来]"))
        assertFalse(text.contains("[アクティブ]"))
        assertTrue(text.contains("読み取りエラー: SecurityException: denied"))
        assertTrue(text.contains("ビット: 該当なし"))
        assertTrue(text.contains("customActions: 0件"))
        assertTrue(text.contains("・なし"))
        assertTrue(text.contains("MediaController.extras のキー: （なし）"))
        assertTrue(text.contains("PlaybackState.extras のキー: （なし）"))
        assertTrue(text.contains("shuffle/repeat を含む extras: なし"))
    }

    @Test
    fun `コピー用テキストに全セクションと例外メッセージが入る`() {
        val snapshot = MediaOperationDiagnostics.Snapshot(
            capturedAtText = "2026-12-30 09:30:00",
            activePackage = "com.apple.android.music",
            sessions = listOf(
                MediaOperationDiagnostics.SessionRow(
                    packageName = "com.apple.android.music",
                    stateCode = 3,
                    actions = 1L shl 21,
                    customActions = emptyList(),
                    controllerExtrasKeys = listOf("shuffle_enabled"),
                    playbackExtrasKeys = emptyList(),
                    shuffleRepeatExtras = listOf("controller.extras.shuffle_enabled = true"),
                    fromToken = false,
                    isActive = true
                )
            )
        )
        val notifications = listOf(
            MediaOperationDiagnostics.NotificationRow(
                packageName = "com.apple.android.music",
                actions = listOf(
                    MediaOperationDiagnostics.NotificationActionRow(title = "一時停止", hasActionIntent = true),
                    MediaOperationDiagnostics.NotificationActionRow(title = "", hasActionIntent = false)
                )
            )
        )
        val log = listOf(
            "シャッフル オン(mode=1) → com.apple.android.music / " +
                "action=android.support.v4.media.session.action.SET_SHUFFLE_MODE / 結果=例外 SecurityException: denied"
        )
        val report = MediaOperationDiagnostics.formatReport(snapshot, notifications, log)
        assertTrue(report.startsWith("== ChargeClock Dev メディア操作（シャッフル・リピート）診断 =="))
        assertTrue(report.contains("取得時刻: 2026-12-30 09:30:00"))
        assertTrue(report.contains("再生中アプリ: com.apple.android.music"))
        assertTrue(report.contains("■ セッション: com.apple.android.music [アクティブ]"))
        assertTrue(report.contains("■ 通知（MediaStyle）のアクション: 1パッケージ"))
        assertTrue(report.contains("title=一時停止 / actionIntent=あり"))
        assertTrue(report.contains("title=（タイトルなし） / actionIntent=なし"))
        assertTrue(report.contains("■ プレーヤー左端ボタンの直近ログ: 1件"))
        assertTrue(report.contains("例外 SecurityException: denied"))
    }

    @Test
    fun `空のときはなしと表示する`() {
        val report = MediaOperationDiagnostics.formatReport(
            MediaOperationDiagnostics.Snapshot(),
            emptyList(),
            emptyList()
        )
        assertTrue(report.contains("再生中アプリ: なし"))
        assertTrue(report.contains("セッション: なし"))
        assertTrue(report.contains("まだ記録がありません"))
        assertTrue(report.contains("まだ押されていません"))
    }

    @Test
    fun `v2521 通知PendingIntentの控え状態をありなしと種別と取得時刻で出す`() {
        val emptyLines = MediaOperationDiagnostics.notificationIntentReportLines(emptyList())
        assertEquals("■ 通知 PendingIntent の控え（シャッフル・リピート）: 0パッケージ", emptyLines[0])
        assertTrue(emptyLines[1].contains("なし"))

        val at = 1_800_000_000_000L
        val rows = listOf(
            MediaOperationDiagnostics.ModeIntentStatus(
                packageName = "com.apple.android.music",
                shuffleKind = "Service",
                repeatKind = null,
                shuffleCapturedAtMs = at
            ),
            MediaOperationDiagnostics.ModeIntentStatus(
                packageName = "com.spotify.music",
                shuffleKind = "Broadcast",
                repeatKind = "Activity",
                shuffleCapturedAtMs = at,
                repeatCapturedAtMs = at
            )
        )
        val lines = MediaOperationDiagnostics.notificationIntentReportLines(rows)
        assertEquals("■ 通知 PendingIntent の控え（シャッフル・リピート）: 2パッケージ", lines[0])
        val time = MediaOperationDiagnostics.formatCapturedTime(at)
        assertEquals(8, time.length)
        assertTrue(lines[1].startsWith("  com.apple.android.music: シャッフル=あり(Service・"))
        assertTrue(lines[1].contains("リピート=なし"))
        assertTrue(lines[2].contains("シャッフル=あり(Broadcast・$time)"))
        assertTrue(lines[2].contains("リピート=あり(Activity・$time)"))
        assertEquals("時刻不明", MediaOperationDiagnostics.formatCapturedTime(0L))
    }

    @Test
    fun `v2521 コピー用テキストに通知PendingIntentの控えとcustomActionのiconが出る`() {
        val snapshot = MediaOperationDiagnostics.Snapshot(
            capturedAtText = "2026-12-30 19:40:00",
            activePackage = "com.apple.android.music",
            sessions = listOf(
                MediaOperationDiagnostics.SessionRow(
                    packageName = "com.apple.android.music",
                    stateCode = 3,
                    actions = 0L,
                    customActions = listOf(
                        MediaOperationDiagnostics.CustomActionRow(
                            action = "com.apple.android.music.playback.action.SHUFFLE",
                            name = "シャッフル",
                            extrasKeys = emptyList(),
                            iconId = 0x7F0A0123
                        )
                    ),
                    controllerExtrasKeys = emptyList(),
                    playbackExtrasKeys = emptyList(),
                    shuffleRepeatExtras = emptyList(),
                    fromToken = false,
                    isActive = true
                )
            )
        )
        val intents = listOf(
            MediaOperationDiagnostics.ModeIntentStatus(
                packageName = "com.apple.android.music",
                shuffleKind = "Service",
                repeatKind = "Service",
                shuffleCapturedAtMs = 1_800_000_000_000L,
                repeatCapturedAtMs = 1_800_000_000_000L
            )
        )
        val report = MediaOperationDiagnostics.formatReport(snapshot, emptyList(), emptyList(), intents)
        assertTrue(report.contains("icon=0x7F0A0123"))
        assertTrue(report.contains("■ 通知 PendingIntent の控え（シャッフル・リピート）: 1パッケージ"))
        assertTrue(report.contains("シャッフル=あり(Service・"))
        assertTrue(report.contains("リピート=あり(Service・"))
        // 既定では空の控えとして同じ見出しを出す
        val without = MediaOperationDiagnostics.formatReport(snapshot, emptyList(), emptyList())
        assertTrue(without.contains("■ 通知 PendingIntent の控え（シャッフル・リピート）: 0パッケージ"))
    }

    @Test
    fun `通知アクションは同じパッケージを上書きし最大4件だけ残す`() {
        MediaOperationDiagnostics.clearNotifications()
        for (index in 0 until 5) {
            MediaOperationDiagnostics.rememberNotification(
                packageName = "pkg$index",
                actions = listOf(MediaOperationDiagnostics.NotificationActionRow("再生", true))
            )
        }
        var rows = MediaOperationDiagnostics.notifications.value
        assertEquals(4, rows.size)
        assertEquals(listOf("pkg1", "pkg2", "pkg3", "pkg4"), rows.map { it.packageName })

        MediaOperationDiagnostics.rememberNotification(
            packageName = "pkg3",
            actions = listOf(
                MediaOperationDiagnostics.NotificationActionRow("次へ", true),
                MediaOperationDiagnostics.NotificationActionRow("シャッフル", false)
            )
        )
        rows = MediaOperationDiagnostics.notifications.value
        assertEquals(4, rows.size)
        assertEquals(listOf("pkg1", "pkg2", "pkg4", "pkg3"), rows.map { it.packageName })
        assertEquals(2, rows.last().actions.size)
        assertEquals("次へ", rows.last().actions.first().title)

        // 空のパッケージ名は無視する
        MediaOperationDiagnostics.rememberNotification("", emptyList())
        assertEquals(4, MediaOperationDiagnostics.notifications.value.size)
    }

    @Test
    fun `左端ボタンのログは新しい順で最大12件`() {
        MediaOperationDiagnostics.clearLeftButtonLog()
        for (index in 0 until 15) {
            MediaOperationDiagnostics.recordLeftButton("押下 $index")
        }
        val entries = MediaOperationDiagnostics.leftButtonLog.value
        assertEquals(MediaOperationDiagnostics.MAX_LOG_ENTRIES, entries.size)
        assertEquals("押下 14", entries.first())
        assertEquals("押下 3", entries.last())

        MediaOperationDiagnostics.clearLeftButtonLog()
        assertTrue(MediaOperationDiagnostics.leftButtonLog.value.isEmpty())
    }

    // ---- v2.5.22: リソース名と実状態判定の表示 ----

    @Test
    fun `v2522 customActionのiconにリソース名と実状態判定を出す`() {
        val entries = listOf(
            MediaModeControl.ModeActionEntry(
                action = "com.apple.android.music.playback.action.SHUFFLE",
                name = "シャッフル",
                iconId = 0x7F0806EF,
                iconName = "shuffle_off"
            )
        )
        val shuffleVerdict = MediaModeControl.resolveShuffleState(entries, "com.apple.android.music")
        val repeatVerdict = MediaModeControl.resolveRepeatState(entries, "com.apple.android.music")
        assertEquals(ShuffleActualState.OFF, shuffleVerdict.state)
        assertEquals("リソース名 shuffle_off", shuffleVerdict.evidence)
        assertEquals(RepeatActualState.UNKNOWN, repeatVerdict.state)

        val row = MediaOperationDiagnostics.SessionRow(
            packageName = "com.apple.android.music",
            stateCode = 3,
            actions = 0L,
            customActions = listOf(
                MediaOperationDiagnostics.CustomActionRow(
                    action = "com.apple.android.music.playback.action.SHUFFLE",
                    name = "シャッフル",
                    extrasKeys = emptyList(),
                    iconId = 0x7F0806EF,
                    iconName = "shuffle_off"
                )
            ),
            controllerExtrasKeys = emptyList(),
            playbackExtrasKeys = emptyList(),
            shuffleRepeatExtras = emptyList(),
            fromToken = false,
            isActive = true,
            shuffleVerdict = shuffleVerdict.state,
            shuffleEvidence = shuffleVerdict.evidence,
            repeatVerdict = repeatVerdict.state,
            repeatEvidence = repeatVerdict.evidence
        )
        val text = MediaOperationDiagnostics.sessionReportLines(row).joinToString("\n")
        assertTrue(text.contains("icon=0x7F0806EF (name=shuffle_off)"))
        assertTrue(text.contains("シャッフル実状態判定: OFF（根拠: リソース名 shuffle_off）"))
        assertTrue(text.contains("リピート実状態判定: 不明（根拠: 対象の customAction なし）"))

        // 根拠が空なら括弧を付けず、名前が取れない icon は ID だけを出す。
        val bare = row.copy(
            customActions = listOf(
                MediaOperationDiagnostics.CustomActionRow(
                    action = "com.apple.android.music.playback.action.SHUFFLE",
                    name = "シャッフル",
                    extrasKeys = emptyList(),
                    iconId = 0x7F0806F0
                )
            ),
            shuffleVerdict = ShuffleActualState.ON,
            shuffleEvidence = "",
            repeatVerdict = RepeatActualState.UNKNOWN,
            repeatEvidence = ""
        )
        val bareText = MediaOperationDiagnostics.sessionReportLines(bare).joinToString("\n")
        assertTrue(bareText.contains("icon=0x7F0806F0\n"))
        assertTrue(bareText.contains("シャッフル実状態判定: ON\n"))
        assertTrue(bareText.contains("リピート実状態判定: 不明\n"))
    }

    @Test
    fun `v2522 通知アクションのiconのリソースIDと名前を出す`() {
        val report = MediaOperationDiagnostics.notificationReportLines(
            listOf(
                MediaOperationDiagnostics.NotificationRow(
                    packageName = "com.apple.android.music",
                    actions = listOf(
                        MediaOperationDiagnostics.NotificationActionRow(
                            title = "シャッフル",
                            hasActionIntent = true,
                            iconId = 0x7F0806E0,
                            iconName = "ic_shuffle_on"
                        ),
                        MediaOperationDiagnostics.NotificationActionRow(
                            title = "",
                            hasActionIntent = true,
                            iconId = 0x7F0806E1
                        ),
                        MediaOperationDiagnostics.NotificationActionRow(
                            title = "一時停止",
                            hasActionIntent = true
                        )
                    )
                )
            )
        ).joinToString("\n")
        assertTrue(report.contains("title=シャッフル / actionIntent=あり / icon=0x7F0806E0 (name=ic_shuffle_on)"))
        assertTrue(report.contains("title=（タイトルなし） / actionIntent=あり / icon=0x7F0806E1"))
        assertTrue(report.endsWith("title=一時停止 / actionIntent=あり"))
    }
}
