package com.umeonigiri.chargescreensaver.data

import org.json.JSONObject
import java.util.Locale

/**
 * 更新先から読み取った最新版の情報（v2.5.2）。
 *
 * GitHub Releases（[GitHubReleaseParser]）と Googleドライブ版カタログ（[CatalogJsonParser]）の
 * どちらから作っても同じ形にして、更新判定・ダウンロード・表示はこの型だけを見る。
 */
data class UpdateInfo(
    val versionName: String,
    val versionCode: Int? = null,
    val releaseNotes: String = "",
    val downloadUrl: String = "",
    val fileName: String? = null,
    val sizeBytes: Long? = null,
    val sha256: String? = null
) {
    /** 前回チェック結果のキャッシュ（SharedPreferences）にそのまま保存する JSON。 */
    fun toJson(): String = JSONObject().apply {
        put("versionName", versionName)
        versionCode?.let { put("versionCode", it) }
        put("releaseNotes", releaseNotes)
        put("downloadUrl", downloadUrl)
        fileName?.let { put("fileName", it) }
        sizeBytes?.let { put("sizeBytes", it) }
        sha256?.let { put("sha256", it) }
    }.toString()

    companion object {
        /** 壊れた・古い JSON なら null（例外は出さない）。 */
        fun fromJson(json: String): UpdateInfo? = runCatching {
            val o = JSONObject(json)
            val version = VersionOrder.normalize(o.optString("versionName", ""))
            if (version.isEmpty()) return null
            UpdateInfo(
                versionName = version,
                versionCode = if (o.has("versionCode")) o.optInt("versionCode", -1).takeIf { it > 0 } else null,
                releaseNotes = o.optString("releaseNotes", ""),
                downloadUrl = o.optString("downloadUrl", ""),
                fileName = o.optString("fileName", "").takeIf { it.isNotBlank() },
                sizeBytes = if (o.has("sizeBytes")) o.optLong("sizeBytes", -1L).takeIf { it > 0 } else null,
                sha256 = o.optString("sha256", "").takeIf { it.isNotBlank() }
            )
        }.getOrNull()
    }
}

/**
 * 版名の比較（v2.5.2）。数字だけのドット区切り（セマンティックバージョン）を数値として比べる。
 *
 *  - 先頭の `v` / `V`、ビルドメタデータ（`+...`）は無視する。
 *  - `-` 以降はプレリリース（`2.5.2-beta.1`）。同じ数字ならプレリリースは正式版より古い。
 *  - プレリリース同士は識別子ごとに比べ、数字は数値、文字は辞書順（数字が文字より古い）。
 *  - 解釈できない版名は「同じ」として扱う（更新ありとは判定しない側へ倒す）。
 */
object VersionOrder {

    private val LEADING_DIGITS = Regex("^\\d+")

    /** 先頭の v・前後の空白・ビルドメタデータを除いた版名。 */
    fun normalize(raw: String): String =
        raw.trim().removePrefix("v").removePrefix("V").substringBefore('+').trim()

    /** プレリリース（`-beta` など）か。安定版だけを更新として提示するためのガード。 */
    fun isPrerelease(raw: String): Boolean = normalize(raw).contains('-')

    /** 数字の本体と、あればプレリリースの識別子。数字が1つも無ければ null。 */
    fun parse(raw: String): Pair<List<Int>, List<String>?>? {
        val norm = normalize(raw)
        if (norm.isEmpty()) return null
        val main = norm.substringBefore('-')
        if (main.isBlank() || main.none { it.isDigit() }) return null
        val core = main.split('.').map { part ->
            LEADING_DIGITS.find(part)?.value?.toIntOrNull() ?: 0
        }
        val pre = norm.substringAfter('-', "").takeIf { norm.contains('-') && it.isNotBlank() }
            ?.split('.')
        return core to pre
    }

    /** a が b より新しければ正、古ければ負、同じなら 0。 */
    fun compare(a: String, b: String): Int {
        val pa = parse(a) ?: return 0
        val pb = parse(b) ?: return 0
        val digits = maxOf(pa.first.size, pb.first.size)
        for (i in 0 until digits) {
            val c = pa.first.getOrElse(i) { 0 }.compareTo(pb.first.getOrElse(i) { 0 })
            if (c != 0) return c
        }
        val preA = pa.second
        val preB = pb.second
        return when {
            preA == null && preB == null -> 0
            preA == null -> 1
            preB == null -> -1
            else -> comparePrerelease(preA, preB)
        }
    }

    private fun comparePrerelease(a: List<String>, b: List<String>): Int {
        val shared = minOf(a.size, b.size)
        for (i in 0 until shared) {
            val x = a[i]
            val y = b[i]
            val xn = x.toIntOrNull()
            val yn = y.toIntOrNull()
            val c = when {
                xn != null && yn != null -> xn.compareTo(yn)
                xn != null -> -1
                yn != null -> 1
                else -> x.compareTo(y)
            }
            if (c != 0) return c
        }
        return a.size.compareTo(b.size)
    }
}

/**
 * 更新があるかどうかの判定（v2.5.2）。
 *
 *  - プレリリースや版名の無いものは提示しない（安定版だけ）。
 *  - versionCode が取れていて現在と違うなら、それが大きいときだけ更新（下げない）。
 *  - versionCode が同じ（または更新先に無い）なら、版名の比較で新しいときだけ更新。
 */
fun isUpdateAvailable(
    currentVersionName: String,
    currentVersionCode: Int,
    remote: UpdateInfo?
): Boolean {
    if (remote == null) return false
    val remoteName = VersionOrder.normalize(remote.versionName)
    if (remoteName.isEmpty()) return false
    if (VersionOrder.isPrerelease(remoteName)) return false
    val remoteCode = remote.versionCode
    if (remoteCode != null && remoteCode != currentVersionCode) return remoteCode > currentVersionCode
    return VersionOrder.compare(remoteName, currentVersionName) > 0
}

/**
 * キャッシュに残った更新結果を、いま動いているアプリの版と突き合わせる（v2.5.5）。
 *
 * アプリを更新した直後は、更新前に保存した「v2.5.4 が更新あり」のキャッシュが6時間残るため、
 * 通信せずにそのまま「更新してください」のカード・ダイアログを出し続けていた。
 * 現在の版と同じか古い更新先しか無いキャッシュは「最新（UP_TO_DATE）」として扱い、
 * 更新先情報を破棄（null）する。
 */
object UpdateCacheReconciler {

    data class Reconciled(val result: UpdateCheckResult?, val available: UpdateInfo?)

    fun reconcile(
        currentVersionName: String,
        currentVersionCode: Int,
        result: UpdateCheckResult?,
        info: UpdateInfo?
    ): Reconciled {
        if (info != null) {
            return if (isUpdateAvailable(currentVersionName, currentVersionCode, info)) {
                Reconciled(UpdateCheckResult.UPDATE_AVAILABLE, info)
            } else {
                Reconciled(UpdateCheckResult.UP_TO_DATE, null)
            }
        }
        if (result == UpdateCheckResult.UPDATE_AVAILABLE) {
            return Reconciled(UpdateCheckResult.UP_TO_DATE, null)
        }
        return Reconciled(result, null)
    }
}

/** GitHub Releases API `releases/latest` の JSON を [UpdateInfo] にする。 */
object GitHubReleaseParser {

    fun parse(json: String): UpdateInfo? = runCatching {
        val root = JSONObject(json)
        if (root.optBoolean("draft", false)) return null
        if (root.optBoolean("prerelease", false)) return null
        val tag = root.optString("tag_name", "").ifBlank { root.optString("name", "") }
        val version = VersionOrder.normalize(tag)
        if (version.isEmpty()) return null
        val assets = root.optJSONArray("assets") ?: return null
        var apk: JSONObject? = null
        for (i in 0 until assets.length()) {
            val asset = assets.optJSONObject(i) ?: continue
            val name = asset.optString("name", "")
            if (name.endsWith(".apk", ignoreCase = true)) {
                apk = asset
                break
            }
        }
        val asset = apk ?: return null
        val downloadUrl = asset.optString("browser_download_url", "")
        if (downloadUrl.isBlank()) return null
        val digest = asset.optString("digest", "").removePrefix("sha256:").trim()
            .takeIf { it.length == 64 }
            ?.lowercase()
        UpdateInfo(
            versionName = version,
            versionCode = null,
            releaseNotes = root.optString("body", "").trim(),
            downloadUrl = downloadUrl,
            fileName = asset.optString("name", "").takeIf { it.isNotBlank() },
            sizeBytes = asset.optLong("size", -1L).takeIf { it > 0 },
            sha256 = digest
        )
    }.getOrNull()
}

/** Googleドライブ版公開カタログ `catalog.json` の対象アプリのエントリを [UpdateInfo] にする。 */
object CatalogJsonParser {

    fun parse(
        json: String,
        appId: String = UpdateSourceConfig.CATALOG_APP_ID,
        packageName: String = UpdateSourceConfig.CATALOG_PACKAGE_NAME
    ): UpdateInfo? = runCatching {
        val root = JSONObject(json)
        val apps = root.optJSONArray("apps") ?: return null
        var entry: JSONObject? = null
        for (i in 0 until apps.length()) {
            val candidate = apps.optJSONObject(i) ?: continue
            if (candidate.optString("id", "") == appId || candidate.optString("packageName", "") == packageName) {
                entry = candidate
                break
            }
        }
        val app = entry ?: return null
        val latest = app.optJSONArray("versions")?.optJSONObject(0)
        val rawVersion = app.optString("latestVersionName", "")
            .ifBlank { app.optString("versionName", "") }
            .ifBlank { latest?.optString("versionName", "").orEmpty() }
        val version = VersionOrder.normalize(rawVersion)
        if (version.isEmpty()) return null
        val code = when {
            app.has("latestVersionCode") -> app.optInt("latestVersionCode", -1)
            app.has("versionCode") -> app.optInt("versionCode", -1)
            latest?.has("versionCode") == true -> latest.optInt("versionCode", -1)
            else -> -1
        }.takeIf { it > 0 }
        val downloadUrl = app.optString("downloadUrl", "")
            .ifBlank { latest?.optString("downloadUrl", "").orEmpty() }
        if (downloadUrl.isBlank()) return null
        val notes = app.optString("releaseNotes", "")
            .ifBlank { latest?.optString("releaseNotes", "").orEmpty() }
            .trim()
        val fileName = app.optString("fileName", "")
            .ifBlank { latest?.optString("fileName", "").orEmpty() }
            .takeIf { it.isNotBlank() }
        val size = (if (app.has("sizeBytes")) app.optLong("sizeBytes", -1L) else -1L)
            .takeIf { it > 0 }
            ?: latest?.optLong("sizeBytes", -1L)?.takeIf { it > 0 }
        val sha = app.optString("sha256", "")
            .ifBlank { latest?.optString("sha256", "").orEmpty() }
            .trim()
            .takeIf { it.length == 64 }
            ?.lowercase()
        UpdateInfo(
            versionName = version,
            versionCode = code,
            releaseNotes = notes,
            downloadUrl = downloadUrl,
            fileName = fileName,
            sizeBytes = size,
            sha256 = sha
        )
    }.getOrNull()
}

/**
 * 設定トップを開いたとき・アプリへ戻ったときの自動更新確認のスロットル。
 *
 * v2.5.11: それまでは 6時間キャッシュ（[AUTO_CHECK_INTERVAL_MS] = 6時間）で、新しい版が出ていても
 * 「更新を確認」ボタンを押すまで設定トップに更新カードが出なかった（依頼「最新版が出ててもボタンおして
 * 読み込まないと最新版が表示されない」）。そこで、開いたとき・戻ったときの自動確認は
 * **2分の短いスロットル**にして、新着があればボタンなしで即座に更新カードを出す。
 * 手動の「更新を確認」（[UpdateRepository.checkNow]）はこれまでどおりスロットルを無視して即時確認する。
 */
object UpdateCachePolicy {

    /** 開いたとき・戻ったときに自動でカタログを取りに行く最短間隔（v2.5.11: 6時間 → 2分）。 */
    const val AUTO_CHECK_INTERVAL_MS = 2L * 60L * 1000L

    /**
     * 自動チェックしてよいか。未チェック（0以下）・時計が戻ったときは true、
     * 前回から [intervalMs] 未満なら false（キャッシュを使う）。
     */
    fun shouldAutoCheck(
        lastCheckedAtMs: Long,
        nowMs: Long,
        intervalMs: Long = AUTO_CHECK_INTERVAL_MS
    ): Boolean {
        if (lastCheckedAtMs <= 0L) return true
        if (nowMs < lastCheckedAtMs) return true
        return nowMs - lastCheckedAtMs >= intervalMs
    }

    /**
     * v2.5.11: 最後に確認できた時刻（[lastCheckedAtMs]）と最後に確認を試みた時刻（[lastAttemptAtMs]）の
     * うち新しい方から [intervalMs] 経っていれば true。失敗が続くときも試行のたびに間隔が空き、
     * 復帰のたびに通信し続けない。
     */
    fun shouldAutoRefresh(
        lastCheckedAtMs: Long,
        lastAttemptAtMs: Long,
        nowMs: Long,
        intervalMs: Long = AUTO_CHECK_INTERVAL_MS
    ): Boolean {
        val anchor = maxOf(lastCheckedAtMs, lastAttemptAtMs)
        if (anchor <= 0L) return true
        if (nowMs < anchor) return true
        return nowMs - anchor >= intervalMs
    }
}

/** ダウンロード進捗の表示用文字列（v2.5.2）。 */
object UpdateFormat {

    /** 例: `1.2 MB / 2.5 MB`（全長が分からなければ `1.2 MB`）。 */
    fun progressLabel(downloadedBytes: Long, totalBytes: Long): String {
        val done = mb(downloadedBytes)
        return if (totalBytes > 0L) "$done / ${mb(totalBytes)}" else done
    }

    private fun mb(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L)
        return String.format(Locale.US, "%.1f MB", safe / (1024.0 * 1024.0))
    }
}
