@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.umeonigiri.chargescreensaver.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.umeonigiri.chargescreensaver.data.SupportDiagnostics
import com.umeonigiri.chargescreensaver.service.MediaSessionHolder

/** お問い合わせを開く前の確認ダイアログの文言。 */
internal object SupportContactDialogText {
    const val TITLE = "お問い合わせを開く"
    const val BODY =
        "Google フォームを外部ブラウザで開きます。端末・OS とアプリ版は自動で入力されます。\n\n" +
            "診断情報（再生中アプリのパッケージ名・対応操作・通知ボタン名・操作ログなど。" +
            "曲名や通知の本文は含みません）をコピーしてから開くこともできます。"
    const val COPY_AND_OPEN = "診断内容をコピーして開く"
    const val OPEN_WITHOUT_COPY = "コピーせずに開く"
    const val COPIED_TOAST = "診断情報をコピーしました。フォームに貼り付けてください"
    const val COPY_FAILED_TOAST = "診断情報をコピーできませんでした"
}

/**
 * 診断情報（設定「診断 → メディア操作（シャッフル・リピート）診断」の「内容をコピー」と同じ内容）を
 * クリップボードへコピーする。コピーできたら true。
 */
internal fun copySupportDiagnostics(context: Context): Boolean {
    // 押した瞬間の状態で取り直してから、テキストにしてクリップボードへ入れる。
    runCatching { MediaSessionHolder.captureDiagnostics() }
    val text = runCatching { SupportDiagnostics.currentText() }.getOrNull() ?: return false
    return runCatching {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            ?: return@runCatching false
        clipboard.setPrimaryClip(ClipData.newPlainText(SupportDiagnostics.CLIPBOARD_LABEL, text))
        true
    }.getOrDefault(false)
}

/**
 * v1.0.0: お問い合わせボタンを押したときのダイアログ。
 *  - 「診断内容をコピーして開く」: 診断情報をコピー → Toast → フォームを外部ブラウザで開く
 *  - 「コピーせずに開く」: コピーせずそのままフォームを外部ブラウザで開く
 *  - ダイアログ外タップ／戻るキー: 何もせず閉じる
 */
@Composable
internal fun SupportContactDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val haptics = currentSettingHaptics()

    AlertDialog(
        onDismissRequest = {
            haptics.click()
            onDismiss()
        },
        title = {
            Text(
                text = SupportContactDialogText.TITLE,
                fontSize = CcType.SheetTitle.sp,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Text(
                text = SupportContactDialogText.BODY,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = CcType.Body.sp,
                lineHeight = 18.sp
            )
        },
        confirmButton = {
            FilledTonalButton(
                onClick = {
                    haptics.click()
                    val copied = copySupportDiagnostics(context)
                    Toast.makeText(
                        context.applicationContext ?: context,
                        if (copied) SupportContactDialogText.COPIED_TOAST
                        else SupportContactDialogText.COPY_FAILED_TOAST,
                        Toast.LENGTH_LONG
                    ).show()
                    onDismiss()
                    openSupportContactForm(context)
                },
                shapes = ButtonDefaults.shapes()
            ) {
                Text(SupportContactDialogText.COPY_AND_OPEN)
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    haptics.click()
                    onDismiss()
                    openSupportContactForm(context)
                },
                shapes = ButtonDefaults.shapes()
            ) {
                Text(SupportContactDialogText.OPEN_WITHOUT_COPY)
            }
        }
    )
}
