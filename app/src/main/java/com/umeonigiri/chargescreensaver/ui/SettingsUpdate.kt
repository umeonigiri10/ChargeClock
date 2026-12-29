@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.umeonigiri.chargescreensaver.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.umeonigiri.chargescreensaver.data.UpdateCheckResult
import com.umeonigiri.chargescreensaver.data.UpdateFormat
import com.umeonigiri.chargescreensaver.data.UpdateInfo
import com.umeonigiri.chargescreensaver.data.UpdateInstaller
import com.umeonigiri.chargescreensaver.data.UpdateSourceConfig
import com.umeonigiri.chargescreensaver.data.UpdateUiState
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.File

/**
 * v2.5.2: 設定トップ上部の「アップデートあり」カード。
 * 新しい版があるときだけ出す（最新のときは何も出さない）。タップで詳細ダイアログ。
 */
@Composable
internal fun UpdateBannerCard(
    info: UpdateInfo,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        color = colorScheme.primaryContainer,
        contentColor = colorScheme.onPrimaryContainer,
        shape = RoundedCornerShape(CcRadius.Medium),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(CcRadius.Medium))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = CcSpace.L, vertical = CcSpace.M),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = AppIcons.SystemUpdate,
                contentDescription = null,
                modifier = Modifier.size(CcSpace.XXL)
            )
            Spacer(modifier = Modifier.width(CcSpace.M))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "アップデートあり",
                    fontSize = CcType.RowTitle.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "v${info.versionName}",
                    fontSize = CcType.Caption.sp
                )
            }
            Icon(
                imageVector = AppIcons.ChevronRight,
                contentDescription = null,
                modifier = Modifier.size(CcSpace.XL)
            )
        }
    }
}

/**
 * v2.5.2: 設定トップ「サポート」内の「更新を確認」行。現在バージョンと直近の確認結果を小さく併記する。
 */
@Composable
internal fun UpdateCheckRow(
    currentVersion: String,
    updateState: UpdateUiState,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val status = when {
        updateState.checking -> "確認中…"
        updateState.lastResult == UpdateCheckResult.UPDATE_AVAILABLE ->
            "アップデートあり v${updateState.available?.versionName.orEmpty()}".trim()
        updateState.lastResult == UpdateCheckResult.UP_TO_DATE -> "最新です"
        updateState.lastResult == UpdateCheckResult.FAILED -> "確認できませんでした"
        else -> ""
    }
    val checkedAt = if (updateState.lastCheckedAtMs > 0L) {
        java.text.SimpleDateFormat("M/d HH:mm", java.util.Locale.JAPAN)
            .format(java.util.Date(updateState.lastCheckedAtMs))
    } else {
        null
    }
    val base = if (status.isBlank()) "現在 v$currentVersion" else "現在 v$currentVersion・$status"
    // v2.5.9: 最後にいつ確認したか（バックグラウンドの定期チェックも含む）を出して、
    //   「12時間待ちなのか・通知が来ていないのか」を判断できるようにする。
    val summary = if (checkedAt != null) "$base・最終確認 $checkedAt" else "$base・まだ確認していません"
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(CcRadius.Medium))
            .clickable(enabled = !updateState.checking, onClick = onClick)
            .padding(horizontal = CcSpace.XS, vertical = CcSpace.RowVertical),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            color = colorScheme.primaryContainer,
            shape = CircleShape,
            modifier = Modifier.size(36.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = AppIcons.Refresh,
                    contentDescription = null,
                    tint = colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(CcSpace.XL)
                )
            }
        }
        Spacer(modifier = Modifier.width(CcSpace.M))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "更新を確認",
                color = colorScheme.onSurface,
                fontSize = CcType.RowTitle.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = summary,
                color = colorScheme.onSurfaceVariant,
                fontSize = CcType.Caption.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = AppIcons.ChevronRight,
            contentDescription = null,
            tint = colorScheme.onSurfaceVariant,
            modifier = Modifier.size(CcSpace.XL)
        )
    }
}

/**
 * v2.5.5: 設定トップ「サポート」内の「更新の通知」行。
 * ON のときに新しい版が見つかると Android の通知で知らせる。タップ／スイッチで ON/OFF。
 * Android 13+ で通知が未許可のときは、ON にしたタイミングで許可を求める。
 */
@Composable
internal fun UpdateNotifyRow(
    enabled: Boolean,
    permissionGranted: Boolean,
    onToggle: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val status = when {
        !enabled -> "OFF"
        !permissionGranted -> "通知が許可されていません"
        else -> "ON"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(CcRadius.Medium))
            .clickable(onClick = onToggle)
            .padding(horizontal = CcSpace.XS, vertical = CcSpace.RowVertical),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            color = colorScheme.primaryContainer,
            shape = CircleShape,
            modifier = Modifier.size(36.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = AppIcons.Notifications,
                    contentDescription = null,
                    tint = colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(CcSpace.XL)
                )
            }
        }
        Spacer(modifier = Modifier.width(CcSpace.M))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "更新の通知",
                color = colorScheme.onSurface,
                fontSize = CcType.RowTitle.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = status,
                color = colorScheme.onSurfaceVariant,
                fontSize = CcType.Caption.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Switch(
            checked = enabled,
            onCheckedChange = { onToggle() }
        )
    }
}

private enum class UpdatePhase { READY, DOWNLOADING }

/**
 * v2.5.2: 更新の詳細ダイアログ（単一の AlertDialog。入れ子のモーダルは使わない）。
 *
 * 流れ: 「ダウンロードして更新」→（未許可なら端末の「不明なアプリのインストール」設定を開く）
 * → アプリ内で APK を `ChargeClock-vX.Y.Z.apk` として保存（進捗バー・バイト数）
 * → FileProvider 経由でインストーラーを起動。起動できないときはブラウザでダウンロード URL を開く。
 */
@Composable
internal fun UpdateDialog(
    info: UpdateInfo,
    currentVersion: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val haptics = currentSettingHaptics()
    val scope = rememberCoroutineScope()
    var phase by remember { mutableStateOf(UpdatePhase.READY) }
    var downloadedBytes by remember { mutableLongStateOf(0L) }
    var totalBytes by remember { mutableLongStateOf(info.sizeBytes ?: -1L) }
    var message by remember { mutableStateOf<String?>(null) }
    var downloadJob by remember { mutableStateOf<Job?>(null) }
    var awaitingPermission by remember { mutableStateOf(false) }

    fun startDownload() {
        if (phase == UpdatePhase.DOWNLOADING) return
        phase = UpdatePhase.DOWNLOADING
        message = null
        downloadedBytes = 0L
        totalBytes = info.sizeBytes ?: -1L
        downloadJob = scope.launch {
            val target = File(UpdateInstaller.updateDirectory(context), UpdateInstaller.apkFileName(info))
            val result = UpdateInstaller.download(info, target) { done, total ->
                downloadedBytes = done
                if (total > 0L) totalBytes = total
            }
            downloadJob = null
            result.onSuccess { apk ->
                if (UpdateInstaller.install(context, apk)) {
                    onDismiss()
                } else if (UpdateInstaller.openInBrowser(context, UpdateSourceConfig.fallbackUrl(info))) {
                    phase = UpdatePhase.READY
                    message = "インストーラーを開けませんでした。ブラウザで開きました"
                } else {
                    phase = UpdatePhase.READY
                    message = "インストールを起動できませんでした"
                }
            }.onFailure {
                phase = UpdatePhase.READY
                message = "ダウンロードできませんでした"
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        if (!awaitingPermission) return@rememberLauncherForActivityResult
        awaitingPermission = false
        if (UpdateInstaller.canRequestPackageInstalls(context)) {
            startDownload()
        } else {
            message = "インストールが許可されていません"
        }
    }

    fun onDownloadClick() {
        haptics.click()
        if (UpdateInstaller.canRequestPackageInstalls(context)) {
            startDownload()
            return
        }
        awaitingPermission = true
        val launched = runCatching {
            permissionLauncher.launch(UpdateInstaller.unknownSourcesSettingsIntent(context))
        }.isSuccess
        if (launched) return
        awaitingPermission = false
        if (UpdateInstaller.openInBrowser(context, UpdateSourceConfig.fallbackUrl(info))) {
            message = "設定を開けませんでした。ブラウザで開きました"
        } else {
            message = "設定を開けませんでした"
        }
    }

    val downloading = phase == UpdatePhase.DOWNLOADING
    AlertDialog(
        onDismissRequest = {
            if (!downloading) {
                haptics.click()
                onDismiss()
            }
        },
        title = {
            Text(
                text = "アップデート v${info.versionName}",
                fontSize = CcType.SheetTitle.sp,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column {
                Text(
                    text = "現在 v$currentVersion",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = CcType.Caption.sp
                )
                if (info.releaseNotes.isNotBlank()) {
                    Spacer(modifier = Modifier.height(CcSpace.S))
                    Text(
                        text = info.releaseNotes.trim(),
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = CcType.Body.sp,
                        lineHeight = 18.sp,
                        modifier = Modifier
                            .heightIn(max = 200.dp)
                            .verticalScroll(rememberScrollState())
                    )
                }
                if (downloading) {
                    Spacer(modifier = Modifier.height(CcSpace.M))
                    val fraction = if (totalBytes > 0L) {
                        (downloadedBytes.toFloat() / totalBytes).coerceIn(0f, 1f)
                    } else {
                        null
                    }
                    if (fraction != null) {
                        LinearProgressIndicator(
                            progress = { fraction },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    Spacer(modifier = Modifier.height(CcSpace.XS))
                    Text(
                        text = UpdateFormat.progressLabel(downloadedBytes, totalBytes),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = CcType.Caption.sp
                    )
                }
                message?.let { text ->
                    Spacer(modifier = Modifier.height(CcSpace.S))
                    Text(
                        text = text,
                        color = MaterialTheme.colorScheme.error,
                        fontSize = CcType.Caption.sp,
                        lineHeight = 16.sp
                    )
                }
            }
        },
        confirmButton = {
            if (downloading) {
                TextButton(
                    onClick = {
                        haptics.click()
                        downloadJob?.cancel()
                        downloadJob = null
                        phase = UpdatePhase.READY
                        message = null
                    },
                    shapes = ButtonDefaults.shapes()
                ) { Text("キャンセル") }
            } else {
                TextButton(
                    onClick = { onDownloadClick() },
                    shapes = ButtonDefaults.shapes()
                ) {
                    Icon(
                        imageVector = AppIcons.Download,
                        contentDescription = null,
                        modifier = Modifier.size(CcSpace.XL)
                    )
                    Spacer(modifier = Modifier.width(CcSpace.XS))
                    Text("ダウンロードして更新")
                }
            }
        },
        dismissButton = {
            if (!downloading) {
                TextButton(
                    onClick = {
                        haptics.click()
                        onDismiss()
                    },
                    shapes = ButtonDefaults.shapes()
                ) { Text("後で") }
            }
        }
    )
}
