package com.umeonigiri.chargescreensaver.news

import com.umeonigiri.chargescreensaver.BuildConfig
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.GZIPInputStream

/**
 * RSS 取得の通信結果（v2.0.0）。
 * 例外は投げず、失敗理由を [Failure.reason] に載せる。
 */
sealed class RssHttpResult {
    data class Success(
        val status: Int,
        val bytes: ByteArray,
        val contentType: String?,
        val finalUrl: String
    ) : RssHttpResult()

    data class Failure(val reason: String) : RssHttpResult()
}

interface RssHttp {
    fun get(url: String): RssHttpResult
}

object NewsHttpConfig {
    const val PROJECT_URL = "https://github.com/umeonigiri10/ChargeClock"
    val USER_AGENT: String = "ChargeClock/${BuildConfig.VERSION_NAME} ($PROJECT_URL; RSS Reader)"
    const val MAX_FEED_BYTES = 2 * 1024 * 1024
    const val CONNECT_TIMEOUT_MS = 7_000
    const val READ_TIMEOUT_MS = 8_000
}

/**
 * 標準の HttpURLConnection だけで RSS を取得する（新しいライブラリは足さない）。
 *
 * - タイムアウトを必ず付け、応答本文は 2MB までしか読まない（巨大な本文でメモリを食わない）。
 * - リダイレクトに追従し、最終的な URL を返す（相対リンク・画像 URL の解決に使う）。
 * - gzip で返ってきた場合は展開する（展開後も上限を超えたら失敗）。
 * - 失敗は IOException / SecurityException などすべて [RssHttpResult.Failure] にまとめる。
 */
class UrlConnectionRssHttp(
    private val userAgent: String = NewsHttpConfig.USER_AGENT
) : RssHttp {

    override fun get(url: String): RssHttpResult {
        var connection: HttpURLConnection? = null
        return try {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = NewsHttpConfig.CONNECT_TIMEOUT_MS
                readTimeout = NewsHttpConfig.READ_TIMEOUT_MS
                useCaches = false
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", userAgent)
                setRequestProperty(
                    "Accept",
                    "application/rss+xml, application/atom+xml, application/rdf+xml, " +
                        "application/xml, text/xml, */*;q=0.8"
                )
                setRequestProperty("Accept-Language", "ja,en;q=0.7")
            }
            connection = conn
            val status = conn.responseCode
            if (status !in 200..299) {
                runCatching { conn.errorStream?.close() }
                return RssHttpResult.Failure("HTTP $status")
            }
            val contentType = conn.contentType
            val raw = conn.inputStream.use { readLimited(it, NewsHttpConfig.MAX_FEED_BYTES) }
                ?: return RssHttpResult.Failure("ResponseTooLarge")
            val looksGzip = raw.size >= 2 &&
                raw[0] == 0x1F.toByte() && raw[1] == 0x8B.toByte()
            val contentEncoding = conn.contentEncoding?.lowercase().orEmpty()
            val bytes = if (looksGzip || contentEncoding.contains("gzip")) {
                gunzipLimited(raw, NewsHttpConfig.MAX_FEED_BYTES)
                    ?: return RssHttpResult.Failure("ResponseTooLarge")
            } else {
                raw
            }
            RssHttpResult.Success(
                status = status,
                bytes = bytes,
                contentType = contentType,
                finalUrl = conn.url?.toString() ?: url
            )
        } catch (e: Exception) {
            RssHttpResult.Failure(e.javaClass.simpleName.ifBlank { "Error" })
        } catch (e: OutOfMemoryError) {
            RssHttpResult.Failure("OutOfMemory")
        } finally {
            runCatching { connection?.disconnect() }
        }
    }

    companion object {
        /** 本文を [maxBytes] まで読む。上限を超えたら null。 */
        fun readLimited(input: InputStream, maxBytes: Int): ByteArray? {
            val output = ByteArrayOutputStream(minOf(maxBytes, 64 * 1024))
            val buffer = ByteArray(8 * 1024)
            var total = 0
            input.use { stream ->
                while (true) {
                    val count = stream.read(buffer)
                    if (count < 0) break
                    total += count
                    if (total > maxBytes) return null
                    output.write(buffer, 0, count)
                }
            }
            return output.toByteArray()
        }

        /** gzip を展開する。展開後が [maxBytes] を超えたら null。 */
        fun gunzipLimited(bytes: ByteArray, maxBytes: Int): ByteArray? = try {
            GZIPInputStream(ByteArrayInputStream(bytes)).use { gz ->
                readLimited(gz, maxBytes)
            }
        } catch (_: Exception) {
            null
        }
    }
}
