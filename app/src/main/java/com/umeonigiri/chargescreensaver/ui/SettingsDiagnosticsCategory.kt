@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.umeonigiri.chargescreensaver.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import android.widget.Toast
import com.umeonigiri.chargescreensaver.audio.AudioVisualizerPermission
import com.umeonigiri.chargescreensaver.audio.VisualizerDiagnostics
import com.umeonigiri.chargescreensaver.data.BatteryMonitor
import com.umeonigiri.chargescreensaver.data.DreamRotationDiagnostics
import com.umeonigiri.chargescreensaver.data.DreamRotationSnapshot
import com.umeonigiri.chargescreensaver.data.UpdateCheckResult
import com.umeonigiri.chargescreensaver.data.UpdateCheckScheduler
import com.umeonigiri.chargescreensaver.data.UpdateDiagnostics
import com.umeonigiri.chargescreensaver.data.UpdateNotification
import com.umeonigiri.chargescreensaver.data.UpdateRepository
import com.umeonigiri.chargescreensaver.lyrics.LyricsCacheFiles
import com.umeonigiri.chargescreensaver.lyrics.LyricsDiagnostics
import com.umeonigiri.chargescreensaver.service.MediaControlDiagnostics
import com.umeonigiri.chargescreensaver.service.MediaControlLog
import com.umeonigiri.chargescreensaver.service.MediaNotificationActions
import com.umeonigiri.chargescreensaver.service.MediaOperationDiagnostics
import com.umeonigiri.chargescreensaver.service.MediaSessionHolder
import com.umeonigiri.chargescreensaver.service.describeMediaActions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * v2.1.2: 「振動」から分離した独立カテゴリー「診断」。
 *
 * アプリ内のすべての診断機能をここへ集約する:
 *  - 通知へのアクセス（音楽連携）の状態と設定への導線
 *  - スクリーンセーバー（DreamService）の登録状態
 *  - メディア操作の診断（セッション・通知ボタン・操作ログ）
 *  - 歌詞取得の診断（提供元ごとのどこまで進んだか）
 *  - オーディオビジュアライザー診断（マイク権限・最後の失敗理由）
 *  - 充電・バッテリー診断（残量・充電状態・温度・電圧・電流・電力・ペース）
 */
@Composable
internal fun DiagnosticsCategory(
    hasNotificationAccess: Boolean,
    onOpenNotificationAccessSettings: () -> Unit,
    onOpenDreamSettings: () -> Unit,
    /** v2.5.9: いまアクティブな本番レイアウトの「横向きを許可する」。 */
    realAllowLandscape: Boolean = false
) {
    NotificationAccessDiagnosticsCard(
        hasNotificationAccess = hasNotificationAccess,
        onOpenNotificationAccessSettings = onOpenNotificationAccessSettings
    )

    Spacer(modifier = Modifier.height(16.dp))
    DreamServiceDiagnosticsCard(onOpenDreamSettings = onOpenDreamSettings)

    Spacer(modifier = Modifier.height(16.dp))
    DreamRotationDiagnosticsCard(realAllowLandscape = realAllowLandscape)

    // v2.5.11: 更新チェック（JobScheduler）と更新通知の診断＋通知テスト。
    Spacer(modifier = Modifier.height(16.dp))
    UpdateCheckDiagnosticsCard()

    Spacer(modifier = Modifier.height(16.dp))
    MediaDiagnosticsCard()

    // v2.5.19: シャッフル・リピートが効くかの切り分け用（PlaybackState の対応アクション・
    //   customActions・extras・通知アクション・左端ボタンの押下ログ）。
    Spacer(modifier = Modifier.height(16.dp))
    MediaOperationDiagnosticsCard()

    Spacer(modifier = Modifier.height(16.dp))
    LyricsDiagnosticsCard()

    Spacer(modifier = Modifier.height(16.dp))
    LyricsCacheManagementCard()

    Spacer(modifier = Modifier.height(16.dp))
    VisualizerDiagnosticsCard()

    Spacer(modifier = Modifier.height(16.dp))
    BatteryDiagnosticsCard()
}

@Composable
private fun DiagnosticsDivider() {
    HorizontalDivider(
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
        thickness = 1.dp,
        modifier = Modifier.padding(vertical = 2.dp)
    )
}

@Composable
private fun NotificationAccessDiagnosticsCard(
    hasNotificationAccess: Boolean,
    onOpenNotificationAccessSettings: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val haptics = currentSettingHaptics()
    SettingsGroupCard(title = "通知アクセス・音楽連携診断") {
        SettingInfoRow(
            title = if (hasNotificationAccess) {
                "通知へのアクセス: 許可済み"
            } else {
                "通知へのアクセス: 未許可"
            },
            subtitle = if (hasNotificationAccess) null else "許可されていないとメディア情報・歌詞・通知カード・再生統計が動きません。"
        )
        Column(modifier = Modifier.padding(vertical = 4.dp)) {
            FilledTonalButton(
                onClick = {
                    haptics.click()
                    onOpenNotificationAccessSettings()
                },
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
            ) {
                Text(
                    text = if (hasNotificationAccess) "通知へのアクセス設定を開く" else "通知へのアクセスを許可する",
                    color = colorScheme.onSecondaryContainer,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun DreamServiceDiagnosticsCard(onOpenDreamSettings: () -> Unit) {
    val colorScheme = MaterialTheme.colorScheme
    val haptics = currentSettingHaptics()
    val context = LocalContext.current
    var screensaverEnabled by remember { mutableStateOf<Boolean?>(null) }
    var screensaverComponents by remember { mutableStateOf<String?>(null) }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner, context) {
        fun readState() {
            screensaverEnabled = runCatching {
                android.provider.Settings.Secure.getInt(context.contentResolver, "screensaver_enabled")
            }.getOrNull()?.let { it != 0 }
            screensaverComponents = runCatching {
                android.provider.Settings.Secure.getString(context.contentResolver, "screensaver_components")
            }.getOrNull()
        }
        readState()
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) readState()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val selected = screensaverComponents?.contains(context.packageName) == true
    val enabledText = when (screensaverEnabled) {
        true -> "有効"
        false -> "無効"
        null -> "取得できません"
    }

    SettingsGroupCard(title = "スクリーンセーバー（DreamService）診断") {
        Text(
            text = "端末のスクリーンセーバー: $enabledText",
            color = colorScheme.onSurface,
            fontSize = 13.sp,
            lineHeight = 18.sp
        )
        Text(
            text = if (selected) {
                "ChargeClock Dev スクリーンセーバー: 選択されています"
            } else {
                "ChargeClock Dev スクリーンセーバー: 選択されていません"
            },
            color = if (selected) colorScheme.primary else colorScheme.onSurface,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            lineHeight = 18.sp
        )
        val components = screensaverComponents
        if (!components.isNullOrBlank()) {
            Text(
                text = "登録: $components",
                color = colorScheme.onSurfaceVariant,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                lineHeight = 14.sp,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
        DiagnosticsDivider()
        Column(modifier = Modifier.padding(vertical = 4.dp)) {
            FilledTonalButton(
                onClick = {
                    haptics.click()
                    onOpenDreamSettings()
                },
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
            ) {
                Text("端末のセーバー設定を開く", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/**
 * v1.3.3: メディア操作の診断。
 * 「再生／一時停止・シークが反応しない」と言われたときに、logcat を見ずに
 * どこまで届いているかを確かめるための表示。
 */
@Composable
private fun MediaDiagnosticsCard() {
    val colorScheme = MaterialTheme.colorScheme
    val media by MediaSessionHolder.state.collectAsState()
    val log by MediaControlLog.entries.collectAsState()
    val sessions by MediaControlDiagnostics.sessions.collectAsState()
    val buttons by MediaControlDiagnostics.notificationButtons.collectAsState()

    // 画面を開いたときと、操作のあとにセッション一覧を取り直す。
    LaunchedEffect(media.packageName, media.isPlaying, log.size) {
        runCatching { MediaSessionHolder.captureDiagnostics() }
    }

    val sessionLine = when {
        !media.hasPermission -> "通知アクセス: なし"
        !media.isActive -> "再生中のメディア: なし"
        else -> "${media.packageName.ifBlank { "不明" }} ・ ${if (media.isPlaying) "再生中" else "停止中"}"
    }

    SettingsGroupCard(title = "メディア操作の診断") {
        Text(
            text = sessionLine,
            color = colorScheme.onSurface,
            fontSize = 13.sp,
            lineHeight = 18.sp
        )
        if (media.isActive) {
            Text(
                text = "操作の宣言: ${describeMediaActions(media.actions)}",
                color = colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                lineHeight = 17.sp
            )
        }
        DiagnosticsDivider()
        // v1.3.4: 見えているセッションと、通知から控えたボタンを出す。
        // 「なぜ効かないか」をスクショ1枚で確かめられるようにするため。
        Text(
            text = "セッション: ${sessions.size}件",
            color = colorScheme.onSurface,
            fontSize = 12.sp,
            lineHeight = 17.sp
        )
        Column(modifier = Modifier.padding(top = 2.dp, bottom = 2.dp)) {
            if (sessions.isEmpty()) {
                Text(
                    text = "・なし",
                    color = colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
            } else {
                sessions.forEach { row ->
                    Text(
                        text = "・${row.packageName} [${row.stateName}]${if (row.fromToken) "・通知由来" else ""}\n" +
                            "   ${row.actions}",
                        color = colorScheme.onSurfaceVariant,
                        fontSize = 11.sp,
                        lineHeight = 16.sp
                    )
                }
            }
        }
        Text(
            text = "通知のボタン:",
            color = colorScheme.onSurface,
            fontSize = 12.sp,
            lineHeight = 17.sp
        )
        Column(modifier = Modifier.padding(top = 2.dp)) {
            if (buttons.isEmpty()) {
                Text(
                    text = "・まだ控えていません",
                    color = colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
            } else {
                buttons.forEach { line ->
                    Text(
                        text = "・$line",
                        color = colorScheme.onSurfaceVariant,
                        fontSize = 11.sp,
                        lineHeight = 16.sp
                    )
                }
            }
        }
        DiagnosticsDivider()
        if (log.isEmpty()) {
            Text(
                text = "まだ操作の記録はありません",
                color = colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                modifier = Modifier.padding(vertical = 6.dp)
            )
        } else {
            Column(modifier = Modifier.padding(vertical = 6.dp)) {
                log.forEach { line ->
                    Text(
                        text = "・$line",
                        color = colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                }
            }
        }
        DiagnosticsDivider()
        Column(modifier = Modifier.padding(vertical = 4.dp)) {
            FilledTonalButton(
                onClick = { MediaControlLog.clear() },
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
            ) {
                Text("記録を消す", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/**
 * v2.5.19: メディア操作（シャッフル・リピート）診断。
 *
 * プレーヤー左端のシャッフル・リピートが効かないときに、再生中アプリが
 * `PlaybackState` でどんな対応アクション・カスタムアクションを公開しているかを確かめる。
 *「内容をコピー」で画面の内容をそのままテキストとして貼り付けられる。
 */
@Composable
private fun MediaOperationDiagnosticsCard() {
    val colorScheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    val haptics = currentSettingHaptics()
    val media by MediaSessionHolder.state.collectAsState()
    val log by MediaControlLog.entries.collectAsState()
    val snapshot by MediaOperationDiagnostics.snapshot.collectAsState()
    val notifications by MediaOperationDiagnostics.notifications.collectAsState()
    val leftButtonLog by MediaOperationDiagnostics.leftButtonLog.collectAsState()
    // v2.5.22: シャッフル・リピートの実状態（アイコン判定）が変わったときも診断を取り直す。
    val playerModes by MediaSessionHolder.playerModes.collectAsState()

    // 画面を開いたときと、曲・再生状態・ログ・実状態が変わったあとに取り直す。
    LaunchedEffect(media.packageName, media.isPlaying, log.size, leftButtonLog.size, playerModes) {
        runCatching { MediaSessionHolder.captureDiagnostics() }
    }

    SettingsGroupCard(title = "メディア操作（シャッフル・リピート）診断") {
        Text(
            text = "再生中アプリ: ${snapshot.activePackage.ifBlank { "なし" }}",
            color = colorScheme.onSurface,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            lineHeight = 18.sp
        )
        if (snapshot.capturedAtText.isNotBlank()) {
            Text(
                text = "取得: ${snapshot.capturedAtText}",
                color = colorScheme.onSurfaceVariant,
                fontSize = 10.sp,
                lineHeight = 14.sp
            )
        }
        DiagnosticsDivider()
        if (snapshot.sessions.isEmpty()) {
            Text(
                text = "■ セッション: なし（再生中のアプリが見つかりません）",
                color = colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
                lineHeight = 16.sp,
                modifier = Modifier.padding(vertical = 6.dp)
            )
        } else {
            snapshot.sessions.forEach { row ->
                DiagnosticSectionLines(
                    lines = MediaOperationDiagnostics.sessionReportLines(row),
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            }
        }
        DiagnosticsDivider()
        DiagnosticSectionLines(
            lines = MediaOperationDiagnostics.notificationReportLines(notifications),
            modifier = Modifier.padding(vertical = 4.dp)
        )
        DiagnosticsDivider()
        // v2.5.21: 通知の PendingIntent の控え状態（シャッフル／リピート＝あり・なし／種別／取得時刻）。
        DiagnosticSectionLines(
            lines = MediaOperationDiagnostics.notificationIntentReportLines(
                MediaNotificationActions.modeIntentStatuses()
            ),
            modifier = Modifier.padding(vertical = 4.dp)
        )
        DiagnosticsDivider()
        DiagnosticSectionLines(
            lines = MediaOperationDiagnostics.leftButtonLogReportLines(leftButtonLog),
            modifier = Modifier.padding(vertical = 4.dp)
        )
        DiagnosticsDivider()
        Column(modifier = Modifier.padding(vertical = 4.dp)) {
            FilledTonalButton(
                onClick = {
                    haptics.click()
                    // 押した瞬間の状態で取り直してから、テキストにしてクリップボードへ入れる。
                    runCatching { MediaSessionHolder.captureDiagnostics() }
                    val copied = runCatching {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            ?: return@runCatching false
                        clipboard.setPrimaryClip(
                            ClipData.newPlainText(
                                "ChargeClock Dev メディア操作診断",
                                MediaOperationDiagnostics.report(MediaNotificationActions.modeIntentStatuses())
                            )
                        )
                        true
                    }.getOrDefault(false)
                    Toast.makeText(
                        context,
                        if (copied) "診断内容をコピーしました" else "コピーできませんでした",
                        Toast.LENGTH_SHORT
                    ).show()
                },
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
            ) {
                Text("内容をコピー", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/** 診断カードの中の、見出し1行＋等幅の詳細行を並べる。 */
@Composable
private fun DiagnosticSectionLines(lines: List<String>, modifier: Modifier = Modifier) {
    val colorScheme = MaterialTheme.colorScheme
    Column(modifier = modifier) {
        lines.forEachIndexed { index, line ->
            val heading = index == 0
            Text(
                text = line,
                color = if (heading) colorScheme.onSurface else colorScheme.onSurfaceVariant,
                fontSize = if (heading) 12.sp else 11.sp,
                fontWeight = if (heading) FontWeight.SemiBold else FontWeight.Normal,
                fontFamily = if (heading) FontFamily.Default else FontFamily.Monospace,
                lineHeight = 16.sp
            )
        }
    }
}

/**
 * v1.6.1: 「歌詞取得の診断」（v2.1.2 で「診断」カテゴリーへ移動）。
 * どの提供元のどこ（検索・候補選び・歌詞本体・通信）で止まったかを確かめるための表示。
 */
@Composable
private fun LyricsDiagnosticsCard() {
    val colorScheme = MaterialTheme.colorScheme
    val entries by LyricsDiagnostics.entries.collectAsState()

    SettingsGroupCard(title = "歌詞取得の診断") {
        if (entries.isEmpty()) {
            Text(
                text = "まだ歌詞の検索履歴はありません",
                color = colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                modifier = Modifier.padding(vertical = 6.dp)
            )
            return@SettingsGroupCard
        }

        val latest = entries.first()
        Column(modifier = Modifier.padding(top = 6.dp)) {
            Text(
                text = "最後に検索: ${latest.songLine}",
                color = colorScheme.onSurface,
                fontSize = 12.sp,
                lineHeight = 17.sp
            )
            Text(
                text = "${latest.timeLine} ・ ${if (latest.fromCache) "キャッシュから表示" else "新規に通信"}",
                color = colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
                lineHeight = 16.sp
            )
            Text(
                text = "結果: ${latest.summary}",
                color = colorScheme.onSurface,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 17.sp
            )
        }

        DiagnosticsDivider()

        Column(modifier = Modifier.padding(vertical = 2.dp)) {
            latest.rows().forEach { (provider, detail) ->
                Text(
                    text = provider.displayName,
                    color = colorScheme.onSurface,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 15.sp,
                    modifier = Modifier.padding(top = 2.dp)
                )
                Text(
                    text = latest.elapsedLine(provider)?.let { "$detail（$it）" } ?: detail,
                    color = colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    lineHeight = 15.sp
                )
            }
        }

        if (entries.size > 1) {
            DiagnosticsDivider()
            Text(
                text = "履歴（新しい順）",
                color = colorScheme.onSurface,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 16.sp
            )
            Column(modifier = Modifier.padding(vertical = 2.dp)) {
                entries.drop(1).forEach { entry ->
                    Text(
                        text = "・${entry.oneLine}",
                        color = colorScheme.onSurfaceVariant,
                        fontSize = 11.sp,
                        lineHeight = 16.sp
                    )
                }
            }
        }

        DiagnosticsDivider()
        Column(modifier = Modifier.padding(vertical = 4.dp)) {
            FilledTonalButton(
                onClick = { LyricsDiagnostics.clear() },
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
            ) {
                Text("記録を消す", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/**
 * v2.2.9: 歌詞キャッシュの削除（診断カテゴリー）。
 *
 * 端末内の歌詞キャッシュ（`cacheDir/lyrics` の曲ごとの JSON と提供元の確認状態）を
 * 確認ダイアログのあとで削除し、消した件数をトーストで知らせる。
 * 取り込み済みの「自分のファイル」（`filesDir/imported_lyrics`）は消さない。
 */
@Composable
private fun LyricsCacheManagementCard() {
    val colorScheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    val haptics = currentSettingHaptics()
    val scope = rememberCoroutineScope()
    var cacheCount by remember { mutableStateOf(LyricsCacheFiles.count(context)) }
    var confirmOpen by remember { mutableStateOf(false) }

    SettingsGroupCard(title = "歌詞キャッシュ") {
        Text(
            text = "歌詞キャッシュ ${cacheCount} 件",
            color = colorScheme.onSurfaceVariant,
            fontSize = 13.sp,
            lineHeight = 18.sp
        )
        Column(modifier = Modifier.padding(vertical = 6.dp)) {
            FilledTonalButton(
                onClick = {
                    haptics.click()
                    confirmOpen = true
                },
                enabled = cacheCount > 0,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
            ) {
                Text("歌詞キャッシュを削除", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }

    if (confirmOpen) {
        AlertDialog(
            onDismissRequest = { confirmOpen = false },
            title = { Text("歌詞キャッシュを削除しますか？") },
            text = {
                Text(
                    "歌詞キャッシュ ${cacheCount} 件を削除します。" +
                        "「自分のファイル」の歌詞は残ります。"
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmOpen = false
                        haptics.click()
                        scope.launch {
                            val deleted = withContext(Dispatchers.IO) { LyricsCacheFiles.clear(context) }
                            cacheCount = withContext(Dispatchers.IO) { LyricsCacheFiles.count(context) }
                            Toast.makeText(
                                context,
                                "歌詞キャッシュを削除しました（${deleted}件）",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                ) { Text("削除") }
            },
            dismissButton = {
                TextButton(onClick = { confirmOpen = false }) { Text("キャンセル") }
            }
        )
    }
}

/** v2.1.2: オーディオビジュアライザーの権限と、最後に記録された失敗理由。 */
@Composable
private fun VisualizerDiagnosticsCard() {
    val colorScheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    val haptics = currentSettingHaptics()
    var hasAudioPermission by remember {
        mutableStateOf(AudioVisualizerPermission.hasPermission(context))
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasAudioPermission = AudioVisualizerPermission.hasPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val audioPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasAudioPermission = granted }
    val lastFailure by VisualizerDiagnostics.lastFailure.collectAsState()
    val failureHint = VisualizerDiagnostics.hint(lastFailure)

    SettingsGroupCard(title = "オーディオビジュアライザー診断") {
        SettingInfoRow(
            title = if (hasAudioPermission) {
                "音声を解析する権限（マイク）: 許可済み"
            } else {
                "音声を解析する権限（マイク）: 未許可"
            },
            subtitle = if (hasAudioPermission) null else "未許可のときはビジュアライザーが動きません。"
        )
        if (!hasAudioPermission) {
            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                FilledTonalButton(
                    onClick = {
                        haptics.click()
                        hasAudioPermission = AudioVisualizerPermission.hasPermission(context)
                        if (!hasAudioPermission) {
                            audioPermissionLauncher.launch(AudioVisualizerPermission.PERMISSION)
                        }
                    },
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                ) {
                    Text("マイクの権限を許可する", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        DiagnosticsDivider()
        if (lastFailure.isNullOrBlank()) {
            Text(
                text = "最後の失敗記録: なし",
                color = colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                modifier = Modifier.padding(vertical = 6.dp)
            )
        } else {
            Column(modifier = Modifier.padding(vertical = 6.dp)) {
                Text(
                    text = "最後の失敗記録: $lastFailure",
                    color = colorScheme.onSurface,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    lineHeight = 17.sp
                )
                if (failureHint != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "ヒント: $failureHint",
                        color = colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                }
            }
        }
    }
}

/** v2.1.2: 充電・バッテリーの取得状態（実際に画面へ渡している BatteryMonitor の値）。 */
@Composable
private fun BatteryDiagnosticsCard() {
    val colorScheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    val monitor = remember { BatteryMonitor(context) }
    val state by monitor.state.collectAsState()
    DisposableEffect(monitor) {
        monitor.start()
        monitor.refresh()
        onDispose { monitor.stop() }
    }

    val statusLine = when {
        state.isCharging -> "充電中（${state.plugType.label}）"
        state.isFull -> "満充電"
        state.isBypassPower -> "給電のみ（${state.plugType.label}）"
        state.isOnBattery -> "バッテリー駆動"
        else -> state.plugType.label
    }

    SettingsGroupCard(title = "充電・バッテリー診断") {
        Text(
            text = "バッテリー残量: ${state.levelPercent}% ・ $statusLine",
            color = colorScheme.onSurface,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            lineHeight = 18.sp
        )
        Column(modifier = Modifier.padding(top = 4.dp, bottom = 4.dp)) {
            if (state.temperatureC != 0f) {
                Text(
                    text = "温度: ${String.format(Locale.US, "%.1f", state.temperatureC)}°C",
                    color = colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
            }
            if (state.voltageMv > 0) {
                Text(
                    text = "電圧: ${String.format(Locale.US, "%.2f", state.voltageMv / 1000f)} V（${state.voltageMv} mV）",
                    color = colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
            }
            val currentMa = state.currentMa
            if (currentMa != null) {
                Text(
                    text = "電流: ${currentMa}mA",
                    color = colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
            }
            state.powerWatts?.let { watts ->
                Text(
                    text = "充電電力: ${String.format(Locale.US, "%.1f", watts)} W",
                    color = colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
            }
            if (state.isCharging) {
                state.chargeRatePercentPerHour?.let { rate ->
                    Text(
                        text = "充電ペース: ${String.format(Locale.US, "%.1f", rate)} %/h",
                        color = colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                }
            }
            if (state.isOnBattery) {
                state.drainRatePercentPerHour?.let { rate ->
                    Text(
                        text = "放電ペース: ${String.format(Locale.US, "%.1f", rate)} %/h",
                        color = colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                }
            }
        }
    }
}

/**
 * v2.5.9: 本番スクリーンセーバーの傾き自動回転の診断。
 *
 * 実機で「回らない」ときに、センサーがそもそも読めているのか・設定で弾かれているのかを
 * その場で確かめられるようにする:
 *  - 本番レイアウトの「横向きを許可する」が ON か
 *  - 前回の本番スクリーンセーバー（夢）の間に、センサー購読に成功し何回・どの角度を受信し、
 *    何度回転を適用したか（[DreamRotationDiagnostics] に残した記録）
 *  - この画面を開いている間のライブ受信（センサー名・受信回数・生の角度・判定した回転角）
 */
@Composable
private fun DreamRotationDiagnosticsCard(realAllowLandscape: Boolean) {
    val colorScheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    var snapshot by remember { mutableStateOf(DreamRotationSnapshot()) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context) {
        snapshot = DreamRotationDiagnostics.load(context)
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                snapshot = DreamRotationDiagnostics.load(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // ライブの傾きセンサー受信（このカードを表示している間だけ購読する）。
    var sensorName by remember { mutableStateOf<String?>(null) }
    var sensorRegistered by remember { mutableStateOf<Boolean?>(null) }
    var liveCallbacks by remember { mutableIntStateOf(0) }
    var liveAngle by remember { mutableIntStateOf(-2) }
    var liveRotation by remember { mutableIntStateOf(0) }
    val liveDecider = remember { DreamAutoRotationDecider() }
    DisposableEffect(context) {
        val manager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = manager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            ?: manager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val v = event.values
                val angle = DreamAutoRotation.angleFromAcceleration(v[0], v[1], v[2])
                liveCallbacks += 1
                liveAngle = angle
                liveRotation = liveDecider.onOrientationChanged(angle, SystemClock.elapsedRealtime())
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        sensorRegistered = if (manager != null && sensor != null) {
            runCatching {
                manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
            }.getOrDefault(false)
        } else {
            false
        }
        sensorName = sensor?.name
        onDispose {
            runCatching { manager?.unregisterListener(listener) }
        }
    }

    val liveAngleText = if (liveAngle == -2) {
        "未受信"
    } else if (liveAngle < 0) {
        "判定不能（端末がほぼ平ら）"
    } else {
        "${liveAngle}°"
    }

    SettingsGroupCard(title = "本番SSの自動回転（傾きセンサー）診断") {
        Text(
            text = "本番レイアウトの「横向きを許可する」: ${if (realAllowLandscape) "ON" else "OFF（縦固定）"}",
            color = if (realAllowLandscape) colorScheme.onSurface else colorScheme.error,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            lineHeight = 18.sp
        )
        Text(
            text = "本番SSの自動回転は、この設定が ON のときだけ有効です（OFF なら常に縦のまま）。",
            color = colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
            lineHeight = 17.sp
        )
        DiagnosticsDivider()
        Text(
            text = "■ ライブ受信（この画面を開いている間）",
            color = colorScheme.onSurface,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            lineHeight = 18.sp
        )
        Text(
            text = "センサー: ${when (sensorRegistered) { true -> "購読OK（${sensorName ?: "不明"}）"; false -> "なし／購読不可"; null -> "確認中" }}",
            color = colorScheme.onSurface,
            fontSize = 12.sp,
            lineHeight = 17.sp
        )
        Text(
            text = "受信: ${liveCallbacks}回・生の角度: $liveAngleText・判定: ${liveRotation}°",
            color = colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
            lineHeight = 17.sp
        )
        Text(
            text = "端末を縦に構えて左右に倒すと数値が変わります（平らに置くと角度は出ません）。",
            color = colorScheme.onSurfaceVariant,
            fontSize = 11.sp,
            lineHeight = 15.sp
        )
        DiagnosticsDivider()
        Text(
            text = "■ 前回の本番スクリーンセーバーの記録",
            color = colorScheme.onSurface,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            lineHeight = 18.sp
        )
        val snap = snapshot
        if (snap.hasRecord) {
            val time = remember(snap.updatedAtMs) {
                java.text.SimpleDateFormat("M/d HH:mm:ss", Locale.JAPAN).format(java.util.Date(snap.updatedAtMs))
            }
            Text(
                text = "記録: $time",
                color = colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
                lineHeight = 15.sp
            )
        }
        Text(
            text = snap.summary(),
            color = colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
            lineHeight = 17.sp,
            fontFamily = FontFamily.Monospace
        )
    }
}

/**
 * v2.5.11: 更新チェック（バックグラウンドの JobScheduler）と更新通知の診断。
 *
 * 新しい版が出ても通知が来ないとき・更新カードが出ないときに、実機のスクリーンショットだけで
 * 原因を切り分けられるようにする:
 *  - ジョブの予約状態（未予約 / 予約済み・間隔・再起動後も継続・ネット条件）と直近の予約結果
 *  - 最終バックグラウンド実行時刻と結果（新着あり / 新着なし / エラー / 権限拒否 / 通知OFF / 通知済み）
 *  - 通知の設定（アプリ内 ON/OFF・POST_NOTIFICATIONS・端末の通知・チャンネル重要度）
 *  - 通知済みの versionCode
 *  - 「通知テスト」ボタン（本物と同じ `updates` チャンネルでテスト通知を1件出す）
 *  - 「通知を許可する」「端末の通知設定を開く」ボタン
 */
@Composable
private fun UpdateCheckDiagnosticsCard() {
    val colorScheme = MaterialTheme.colorScheme
    val haptics = currentSettingHaptics()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val updateState by UpdateRepository.state.collectAsState()

    var runtimePermission by remember { mutableStateOf(UpdateNotification.hasRuntimePermission(context)) }
    var osEnabled by remember { mutableStateOf(UpdateNotification.areNotificationsEnabled(context)) }
    var notifyEnabled by remember { mutableStateOf(UpdateNotification.isEnabled(context)) }
    var jobStatus by remember { mutableStateOf(UpdateCheckScheduler.pendingStatus(context)) }
    var diag by remember { mutableStateOf(UpdateDiagnostics.snapshot(context)) }
    var notifiedCode by remember { mutableIntStateOf(UpdateNotification.lastNotifiedVersionCode(context)) }
    var notifiedName by remember { mutableStateOf(UpdateNotification.lastNotifiedVersionName(context)) }
    // v2.5.14: 最後に更新通知を実際に発行できた時刻（診断用）。
    var notifiedAtMs by remember { mutableLongStateOf(UpdateNotification.lastNotifiedAtMs(context)) }
    // v2.5.14: 端末側の制限（バックグラウンド制限・電池の最適化）も予約失敗の切り分けに出す。
    var backgroundRestricted by remember { mutableStateOf<Boolean?>(null) }
    var batteryOptimizationExempt by remember { mutableStateOf<Boolean?>(null) }
    var channelImportance by remember { mutableStateOf(UpdateNotification.channelImportance(context)) }
    var testMessage by remember { mutableStateOf<String?>(null) }

    fun refresh() {
        runCatching {
            runtimePermission = UpdateNotification.hasRuntimePermission(context)
            osEnabled = UpdateNotification.areNotificationsEnabled(context)
            notifyEnabled = UpdateNotification.isEnabled(context)
            jobStatus = UpdateCheckScheduler.pendingStatus(context)
            diag = UpdateDiagnostics.snapshot(context)
            notifiedCode = UpdateNotification.lastNotifiedVersionCode(context)
            notifiedName = UpdateNotification.lastNotifiedVersionName(context)
            notifiedAtMs = UpdateNotification.lastNotifiedAtMs(context)
            channelImportance = UpdateNotification.channelImportance(context)
            backgroundRestricted = runCatching {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager
                    am.isBackgroundRestricted
                } else {
                    null
                }
            }.getOrNull()
            batteryOptimizationExempt = runCatching {
                val pm = context.getSystemService(Context.POWER_SERVICE) as android.os.PowerManager
                pm.isIgnoringBatteryOptimizations(context.packageName)
            }.getOrNull()
        }
    }

    DisposableEffect(lifecycleOwner) {
        refresh()
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refresh()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun postTest() {
        val posted = UpdateNotification.notifyTest(context)
        refresh()
        testMessage = if (posted) {
            "テスト通知を送りました。通知シェード（画面上端から引き下げ）に出ていれば OS 側は正常です"
        } else {
            "通知を送れませんでした。端末設定 → アプリ → ChargeClock Dev → 通知 を確認してください"
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        refresh()
        if (granted) {
            postTest()
        } else {
            testMessage = "通知が許可されませんでした。端末設定 → アプリ → ChargeClock Dev → 通知 から許可してください"
        }
    }

    fun sendTestNotification() {
        haptics.click()
        refresh()
        if (!UpdateNotification.hasRuntimePermission(context)) {
            testMessage = null
            runCatching { permissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS) }
            return
        }
        postTest()
    }

    val lastRunText = if (diag.lastRunAtMs > 0L) formatUpdateDiagTime(diag.lastRunAtMs) else "まだありません"
    val foundVersion = diag.lastFoundVersionName?.let { name ->
        val code = diag.lastFoundVersionCode
        if (code != null) "v$name ($code)" else "v$name"
    }
    val notifyStateText = when {
        !notifyEnabled -> "OFF"
        !runtimePermission -> "ON・通知の許可なし"
        !osEnabled -> "ON・端末で通知OFF"
        else -> "ON・許可済み"
    }
    val channelText = channelImportance?.let { importance ->
        when (importance) {
            android.app.NotificationManager.IMPORTANCE_NONE -> "なし（ブロック中）"
            android.app.NotificationManager.IMPORTANCE_MIN -> "最小"
            android.app.NotificationManager.IMPORTANCE_LOW -> "低"
            android.app.NotificationManager.IMPORTANCE_DEFAULT -> "既定"
            android.app.NotificationManager.IMPORTANCE_HIGH -> "高"
            else -> "重要度 $importance"
        }
    } ?: "未作成（最初の通知・通知テストで作成）"
    val notifiedText = if (!notifiedName.isNullOrBlank() || notifiedCode > 0) {
        "v${notifiedName.orEmpty()} (${notifiedCode})"
    } else {
        "まだ通知していません"
    }
    val inAppResultText = when (updateState.lastResult) {
        UpdateCheckResult.UPDATE_AVAILABLE ->
            "アップデートあり v${updateState.available?.versionName.orEmpty()}".trim()
        UpdateCheckResult.UP_TO_DATE -> "最新です"
        UpdateCheckResult.FAILED -> "確認できませんでした（通信・解析エラー）"
        null -> "まだ確認していません"
    }
    // ---- v2.5.14: 予約失敗の詳細と、アプリ内／バックグラウンドそれぞれの通知結果 ----
    val scheduleTimeText = if (diag.lastScheduleAtMs > 0L) {
        formatUpdateDiagTime(diag.lastScheduleAtMs) +
            (diag.lastScheduleTrigger?.let { "・$it" } ?: "")
    } else {
        ""
    }
    val persistedDetailText = diag.lastSchedulePersistedDetail ?: "未記録（試行なし）"
    val fallbackDetailText = diag.lastScheduleFallbackDetail ?: "未記録（試行なし）"
    val alreadyScheduled =
        diag.lastScheduleResult == UpdateCheckScheduler.ScheduleResult.ALREADY_SCHEDULED.name
    val inAppFoundVersion = diag.lastInAppVersionName?.let { name ->
        val code = diag.lastInAppVersionCode
        if (code != null) "v$name ($code)" else "v$name"
    }
    val inAppAtText = if (diag.lastInAppAtMs > 0L) formatUpdateDiagTime(diag.lastInAppAtMs) else "まだありません"
    val notifiedAtText = if (notifiedAtMs > 0L) formatUpdateDiagTime(notifiedAtMs) else "まだありません"
    val backgroundRestrictionText = when (backgroundRestricted) {
        true -> "あり（端末でバックグラウンド制限）"
        false -> "なし"
        null -> "不明"
    }
    val batteryOptimizationText = when (batteryOptimizationExempt) {
        true -> "対象外（制限なし）"
        false -> "最適化の対象（既定）"
        null -> "不明"
    }

    SettingsGroupCard(title = "更新チェック・通知診断") {
        SettingInfoRow(
            title = "ジョブ予約: ${UpdateCheckScheduler.describeStatus(jobStatus)}",
            subtitle = "直近の予約結果: ${UpdateDiagnostics.scheduleResultLabel(diag.lastScheduleResult)}" +
                (if (scheduleTimeText.isNotEmpty()) "（$scheduleTimeText）" else "") +
                "\n・persisted=true: $persistedDetailText" +
                "\n・persisted=false: $fallbackDetailText" +
                (if (alreadyScheduled) "\n（予約済みのため今回は登録を試みていません）" else "") +
                "\n端末の制限: バックグラウンド制限 ${backgroundRestrictionText}・電池の最適化 ${batteryOptimizationText}"
        )
        DiagnosticsDivider()
        SettingInfoRow(
            title = "バックグラウンドチェックの通知: ${UpdateDiagnostics.outcomeLabel(diag.lastOutcome)}" +
                (foundVersion?.let { "（$it）" } ?: ""),
            subtitle = "最終実行: $lastRunText"
        )
        DiagnosticsDivider()
        SettingInfoRow(
            title = "アプリ内チェックの通知: ${UpdateDiagnostics.outcomeLabel(diag.lastInAppOutcome)}" +
                (inAppFoundVersion?.let { "（$it）" } ?: ""),
            subtitle = "最終確認: $inAppAtText（自動確認・「更新を確認」の両方を含む）"
        )
        DiagnosticsDivider()
        SettingInfoRow(
            title = "通知済みの版: $notifiedText",
            subtitle = "最後に通知を発行した時刻: $notifiedAtText" +
                "\n同じ版（または古い版）は二度通知しません。"
        )
        DiagnosticsDivider()
        SettingInfoRow(
            title = "更新の通知: $notifyStateText",
            subtitle = "通知チャンネル「アプリの更新」: $channelText"
        )
        DiagnosticsDivider()
        SettingInfoRow(
            title = "アプリ内の最終確認: " +
                if (updateState.lastCheckedAtMs > 0L) {
                    formatUpdateDiagTime(updateState.lastCheckedAtMs)
                } else {
                    "まだありません"
                },
            subtitle = "結果: $inAppResultText"
        )
        DiagnosticsDivider()
        Column(modifier = Modifier.padding(vertical = 4.dp)) {
            FilledTonalButton(
                onClick = { sendTestNotification() },
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
            ) {
                Text("通知テスト", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            if (!runtimePermission) {
                Spacer(modifier = Modifier.height(6.dp))
                FilledTonalButton(
                    onClick = {
                        haptics.click()
                        runCatching {
                            permissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                ) {
                    Text("通知を許可する", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            if (!osEnabled) {
                Spacer(modifier = Modifier.height(6.dp))
                FilledTonalButton(
                    onClick = {
                        haptics.click()
                        runCatching {
                            val intent = android.content.Intent(
                                android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS
                            ).apply {
                                putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)
                                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)
                        }
                    },
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                ) {
                    Text("端末の通知設定を開く", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            testMessage?.let { message ->
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = message,
                    color = colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
            }
        }
        Text(
            text = "通知が来ないとき: ①ジョブ予約が「未予約」なら、persisted=true / persisted=false の行に" +
                "失敗の戻り値か例外（クラス名・メッセージ）が出ます。アプリを開き直すと再登録し、復帰のたびにも再試行します。" +
                "②最終実行が古いままなら端末の省電力で止まっています（端末設定 → アプリ → ChargeClock Dev → 電池 → 制限なし）。" +
                "③「通知の許可なし」「端末で通知OFF」なら通知テストで OS 側かどうかを確認できます。",
            color = colorScheme.onSurfaceVariant,
            fontSize = 11.sp,
            lineHeight = 16.sp,
            modifier = Modifier.padding(vertical = 4.dp)
        )
    }
}

private fun formatUpdateDiagTime(ms: Long): String =
    java.text.SimpleDateFormat("M/d HH:mm", Locale.JAPAN).format(java.util.Date(ms))
