package com.umeonigiri.chargescreensaver.notifications

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import java.text.Collator
import java.util.Locale

/**
 * 設定画面のアプリ選択に出す 1 行分。
 *
 * v1.0.10: アイコン（Drawable→ImageBitmap 変換）はここでは持たない。
 * 一覧を開いた瞬間に全アプリ分のアイコンを変換するとメモリと時間を大きく食うため、
 * 実際に見えている行だけ [AppIconCache] から遅延読み込みする。
 */
data class InstalledAppInfo(
    val packageName: String,
    val label: String
)

/**
 * ランチャーに並ぶインストール済みアプリを取得する。
 * Android 11 以降は <queries> の宣言がないと他アプリが見えないため、
 * AndroidManifest.xml に MAIN / LAUNCHER の intent を宣言している。
 *
 * 取得結果はメモリにキャッシュし、ダイアログを開き直したときに再取得しない。
 * 呼び出しは必ず Dispatchers.IO などのバックグラウンドから行うこと。
 */
object InstalledAppsLoader {

    /** アプリ一覧のキャッシュ（インストール・アンインストールを拾えるよう10分で捨てる）。 */
    private const val CACHE_TTL_MS = 10 * 60_000L

    private var cached: List<InstalledAppInfo>? = null
    private var cachedAtMs = 0L

    fun load(context: Context, excludeSelf: Boolean = true): List<InstalledAppInfo> {
        val nowMs = System.currentTimeMillis()
        cached?.let { list ->
            if (nowMs - cachedAtMs < CACHE_TTL_MS) return list
        }
        val loaded = query(context, excludeSelf)
        cached = loaded
        cachedAtMs = nowMs
        return loaded
    }

    private fun query(context: Context, excludeSelf: Boolean): List<InstalledAppInfo> {
        val packageManager = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = runCatching { packageManager.queryIntentActivities(intent, 0) }
            .getOrDefault(emptyList())

        val collator = Collator.getInstance(Locale.JAPAN)
        return resolved.asSequence()
            .mapNotNull { it.activityInfo?.applicationInfo }
            .filter { !excludeSelf || it.packageName != context.packageName }
            .distinctBy { it.packageName }
            .map { info -> InstalledAppInfo(info.packageName, labelOf(packageManager, info)) }
            .sortedWith { a, b -> collator.compare(a.label, b.label) }
            .toList()
    }

    private fun labelOf(packageManager: PackageManager, info: ApplicationInfo): String =
        runCatching { packageManager.getApplicationLabel(info).toString() }
            .getOrDefault(info.packageName)

    /**
     * 通知カードや一覧に出すアプリ名。取れなければパッケージ名。
     * 通知が来るたびに PackageManager へ問い合わせないよう、結果はメモリに残す。
     */
    fun applicationLabel(packageManager: PackageManager, packageName: String): String {
        AppLabelCache.get(packageName)?.let { return it }
        val label = runCatching {
            val info = packageManager.getApplicationInfo(packageName, 0)
            packageManager.getApplicationLabel(info).toString()
        }.getOrDefault(packageName)
        AppLabelCache.put(packageName, label)
        return label
    }
}

/**
 * アプリ名の小さなキャッシュ。
 * NotificationListenerService は通知のたびに呼ばれるので、
 * 同じパッケージで何度も PackageManager（IPC）を叩かないようにする。
 */
object AppLabelCache {
    private const val MAX_ENTRIES = 64

    private val entries = object : LinkedHashMap<String, String>(MAX_ENTRIES, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>): Boolean =
            size > MAX_ENTRIES
    }

    fun get(packageName: String): String? = synchronized(entries) { entries[packageName] }

    fun put(packageName: String, label: String) {
        synchronized(entries) { entries[packageName] = label }
    }

    fun clear() {
        synchronized(entries) { entries.clear() }
    }
}

/**
 * アプリアイコンの遅延読み込みキャッシュ。
 * 96px の ImageBitmap を全アプリ分（200個前後＝約9MB）抱えるのをやめ、
 * 画面に見えている行だけを 64px で読み、上限 [MAX_ENTRIES] 件で古いものから捨てる。
 */
object AppIconCache {
    private const val MAX_ENTRIES = 96
    private const val ICON_PX = 64

    private val entries = object : LinkedHashMap<String, ImageBitmap>(MAX_ENTRIES, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageBitmap>): Boolean =
            size > MAX_ENTRIES
    }

    fun cached(packageName: String): ImageBitmap? = synchronized(entries) { entries[packageName] }

    /** バックグラウンドから呼ぶ。読み込み済みならそのまま返す。 */
    fun load(context: Context, packageName: String): ImageBitmap? {
        cached(packageName)?.let { return it }
        val packageManager = context.packageManager
        val bitmap = runCatching {
            val info = packageManager.getApplicationInfo(packageName, 0)
            info.loadIcon(packageManager)?.toBitmap(ICON_PX, ICON_PX)?.asImageBitmap()
        }.getOrNull() ?: return null
        synchronized(entries) { entries[packageName] = bitmap }
        return bitmap
    }

    fun clear() {
        synchronized(entries) { entries.clear() }
    }
}
