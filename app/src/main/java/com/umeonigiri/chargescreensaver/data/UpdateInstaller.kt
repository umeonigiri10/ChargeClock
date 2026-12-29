package com.umeonigiri.chargescreensaver.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.security.MessageDigest

/**
 * アップデート APK の保存・インストール起動（v2.5.2）。
 *
 * 保存先はアプリ専用の外部領域 `Android/data/<pkg>/files/Download/updates/`（権限不要）。
 * 取れない端末では内部 `files/updates/`。どちらも `res/xml/file_paths.xml` で FileProvider に公開している。
 */
object UpdateInstaller {

    /** インストーラーに渡す MIME タイプ。 */
    const val APK_MIME = "application/vnd.android.package-archive"

    private const val UPDATE_DIR_NAME = "updates"

    /** アプリ内ダウンロードの接続タイムアウト。 */
    private const val CONNECT_TIMEOUT_MS = 10_000

    /** アプリ内ダウンロードの読み取りタイムアウト。 */
    private const val READ_TIMEOUT_MS = 15_000

    /** APK のファイル名（例: `ChargeClock-v2.5.2.apk`）。版名は安全な文字だけに直す。 */
    fun apkFileName(info: UpdateInfo): String {
        val safe = VersionOrder.normalize(info.versionName).replace(Regex("[^0-9A-Za-z._-]"), "_")
        return if (safe.isBlank()) "ChargeClock-update.apk" else "ChargeClock-v$safe.apk"
    }

    /** 保存先フォルダ（無ければ作る）。 */
    fun updateDirectory(context: Context): File {
        val external = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
        val base = external ?: context.filesDir
        return File(base, UPDATE_DIR_NAME).apply { if (!exists()) mkdirs() }
    }

    /** 「不明なアプリのインストール」が許可されているか（Android 8 以降）。 */
    fun canRequestPackageInstalls(context: Context): Boolean =
        context.packageManager.canRequestPackageInstalls()

    /**
     * 「不明なアプリのインストール」を許可する端末設定の画面。
     * `startActivityForResult` のランチャーからそのまま開くため、NEW_TASK は付けない。
     */
    fun unknownSourcesSettingsIntent(context: Context): Intent =
        Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        )

    /**
     * FileProvider 経由でインストーラー（ACTION_VIEW）を起動する。
     * 起動できなければ false（呼び出し側でブラウザを開くフォールバックへ）。
     */
    fun install(context: Context, apkFile: File): Boolean {
        return try {
            if (!apkFile.isFile || apkFile.length() <= 0L) return false
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, APK_MIME)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(intent)
            true
        } catch (_: Throwable) {
            false
        }
    }

    /** 直接インストールできないときのフォールバック: ダウンロード URL をブラウザで開く。 */
    fun openInBrowser(context: Context, url: String): Boolean {
        return try {
            if (url.isBlank()) return false
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Throwable) {
            false
        }
    }

    /** ファイルの SHA-256（小文字16進）。 */
    fun sha256Of(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(16 * 1024)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                digest.update(buffer, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    /**
     * APK をダウンロードして [target] に保存する。
     *
     *  - `.part` に書き、SHA-256（分かっていれば）と総バイト数を確かめてから本体へ改名する。
     *  - 失敗・キャンセル時は `.part` を消す。
     *  - 進捗は Main スレッドで [onProgress] に渡す（約100msごと）。
     */
    suspend fun download(
        info: UpdateInfo,
        target: File,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val temp = File(target.parentFile, target.name + ".part")
        var conn: HttpURLConnection? = null
        try {
            if (target.parentFile?.exists() == false) target.parentFile?.mkdirs()
            conn = UrlConnectionUpdateHttp().openStream(
                info.downloadUrl,
                CONNECT_TIMEOUT_MS,
                READ_TIMEOUT_MS
            ) ?: throw IOException("HTTP request failed")
            val declared = conn.contentLengthLong.takeIf { it > 0L }
            val total = declared ?: info.sizeBytes ?: -1L
            conn.inputStream.use { input ->
                FileOutputStream(temp).use { out ->
                    val buffer = ByteArray(16 * 1024)
                    var done = 0L
                    var lastReportNanos = 0L
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val n = input.read(buffer)
                        if (n < 0) break
                        out.write(buffer, 0, n)
                        done += n
                        val nowNanos = System.nanoTime()
                        if (nowNanos - lastReportNanos >= 100_000_000L) {
                            lastReportNanos = nowNanos
                            withContext(Dispatchers.Main.immediate) { onProgress(done, total) }
                        }
                    }
                    out.flush()
                    withContext(Dispatchers.Main.immediate) { onProgress(done, total) }
                    if (total > 0L && done != total) throw IOException("incomplete download")
                }
            }
            val expectedSha = info.sha256?.trim()?.lowercase()?.takeIf { it.length == 64 }
            if (expectedSha != null && sha256Of(temp).lowercase() != expectedSha) {
                temp.delete()
                return@withContext Result.failure(IOException("sha256 mismatch"))
            }
            if (target.exists()) target.delete()
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
            Result.success(target)
        } catch (e: CancellationException) {
            temp.delete()
            throw e
        } catch (e: Throwable) {
            temp.delete()
            Result.failure(e)
        } finally {
            runCatching { conn?.disconnect() }
        }
    }
}
