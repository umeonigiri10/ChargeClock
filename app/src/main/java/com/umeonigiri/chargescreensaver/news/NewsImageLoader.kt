package com.umeonigiri.chargescreensaver.news

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.umeonigiri.chargescreensaver.data.NewsUrl
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.util.Collections

/**
 * ニュースカードの記事画像を読み込む（v2.0.0）。
 *
 * - ネットワーク → デコードは IO スレッド。失敗しても例外は出さず null（カードは画像なし枠）。
 * - メモリに最大32枚だけ保持する（LruCache）。
 * - 1回失敗した URL はこのセッションでは再取得しない（失敗を繰り返さない）。
 *   ニュースを更新したときは [forgetFailures] で忘れる。
 * - 画像は最大 320px に縮小してデコードする（大きな画像でメモリを食わない）。
 * - v2.0.1: リダイレクト（http→https を含む）を最大5回まで手動で追従する。
 */
object NewsImageLoader {

    private const val MAX_IMAGE_BYTES = 3 * 1024 * 1024
    private const val MAX_DIMENSION_PX = 320
    private const val CONNECT_TIMEOUT_MS = 5_000
    private const val READ_TIMEOUT_MS = 6_000
    private const val MAX_REDIRECTS = 5

    private val cache = LruCache<String, Bitmap>(32)
    private val failed: MutableSet<String> = Collections.synchronizedSet(HashSet<String>())

    suspend fun load(url: String?): ImageBitmap? {
        val key = url?.trim().orEmpty()
        if (key.isEmpty() || !NewsUrl.isValidArticleUrl(key)) return null
        cache.get(key)?.let { return it.asImageBitmap() }
        if (failed.contains(key)) return null
        return withContext(Dispatchers.IO) {
            try {
                val bitmap = download(key)
                if (bitmap != null) {
                    cache.put(key, bitmap)
                    bitmap.asImageBitmap()
                } else {
                    markFailed(key)
                    null
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                markFailed(key)
                null
            }
        }
    }

    fun forgetFailures() {
        runCatching { failed.clear() }
    }

    private fun markFailed(key: String) {
        if (failed.size > 120) runCatching { failed.clear() }
        runCatching { failed.add(key) }
    }

    private fun download(url: String): Bitmap? {
        val bytes = fetchBytes(url) ?: return null
        return decodeScaled(bytes)
    }

    /** 画像のバイト列を取得する。リダイレクトはプロトコルをまたいでも手動で追う（v2.0.1）。 */
    private fun fetchBytes(url: String): ByteArray? {
        var current = url
        var redirects = 0
        while (redirects <= MAX_REDIRECTS) {
            var connection: HttpURLConnection? = null
            try {
                val conn = (URL(current).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    useCaches = false
                    instanceFollowRedirects = false
                    setRequestProperty("User-Agent", NewsHttpConfig.USER_AGENT)
                    setRequestProperty("Accept", "image/*,*/*;q=0.8")
                }
                connection = conn
                val status = conn.responseCode
                if (status in 300..399 && status != 304) {
                    val location = conn.getHeaderField("Location")?.trim()
                    runCatching { conn.errorStream?.close() }
                    runCatching { conn.inputStream?.close() }
                    if (location.isNullOrBlank()) return null
                    val next = RssParser.resolveUrl(current, location) ?: return null
                    if (next == current) return null
                    current = next
                    redirects++
                    continue
                }
                if (status !in 200..299) {
                    runCatching { conn.errorStream?.close() }
                    return null
                }
                return conn.inputStream.use { input ->
                    UrlConnectionRssHttp.readLimited(input, MAX_IMAGE_BYTES)
                }
            } catch (_: Throwable) {
                return null
            } finally {
                runCatching { connection?.disconnect() }
            }
        }
        return null
    }

    private fun decodeScaled(bytes: ByteArray): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            val w = bounds.outWidth
            val h = bounds.outHeight
            if (w <= 0 || h <= 0) return null
            var sample = 1
            while (w / (sample * 2) >= MAX_DIMENSION_PX && h / (sample * 2) >= MAX_DIMENSION_PX) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        } catch (_: OutOfMemoryError) {
            null
        } catch (_: Throwable) {
            null
        }
    }
}
