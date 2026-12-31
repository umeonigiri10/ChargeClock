package com.umeonigiri.chargescreensaver.data

import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * 更新 APK のダウンロードを外部ブラウザで開く（公開版 v1.0.0）。
 *
 * アプリ内ではダウンロードもインストールもしない（`REQUEST_INSTALL_PACKAGES` 権限も持たない）。
 * 新バージョンのアセットの `browser_download_url` を `ACTION_VIEW` で開くだけで、
 * GitHub のダウンロード数（download_count）もそのまま集計される。
 * ブラウザを開けない・URL が不正なときはクラッシュせず false を返す。
 */
object UpdateBrowser {

    /** 外部ブラウザで開いてよいつまり http/https の URL だけを通す。それ以外は null。 */
    fun safeUrl(url: String?): String? {
        val trimmed = url?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        val lower = trimmed.lowercase()
        if (!lower.startsWith("https://") && !lower.startsWith("http://")) return null
        return trimmed
    }

    /** URL を外部ブラウザ（`ACTION_VIEW`）で開く。開けなければ false。 */
    fun open(context: Context, url: String?): Boolean {
        val target = safeUrl(url) ?: return false
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(target)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Throwable) {
            false
        }
    }
}
