package com.umeonigiri.chargescreensaver.news

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.umeonigiri.chargescreensaver.data.NewsUrl

/**
 * ニュース記事のリンクをブラウザで開く（v2.0.0）。
 *
 * http / https のリンクだけを開く。ブラウザが無い端末・起動できない場合でも
 * 例外で落ちずに false を返す（短いメッセージだけ出す）。
 */
object NewsLinkOpener {

    fun open(context: Context, link: String?): Boolean {
        val url = link?.trim().orEmpty()
        if (!NewsUrl.isValidArticleUrl(url)) return false
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                // DreamService など Activity 以外からも開けるように常に NEW_TASK を付ける。
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            toast(context, "この端末にブラウザが見つかりませんでした")
            false
        } catch (_: Throwable) {
            toast(context, "リンクを開けませんでした")
            false
        }
    }

    private fun toast(context: Context, message: String) {
        runCatching {
            Toast.makeText(context.applicationContext ?: context, message, Toast.LENGTH_SHORT).show()
        }
    }
}
