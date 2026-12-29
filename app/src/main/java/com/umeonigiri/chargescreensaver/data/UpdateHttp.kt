package com.umeonigiri.chargescreensaver.data

import com.umeonigiri.chargescreensaver.BuildConfig
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

/** 更新チェックの HTTP 応答（200 のときだけ返す）。 */
data class UpdateHttpResponse(
    val status: Int,
    val body: String,
    val finalUrl: String
)

/** 更新チェックの通信。テストで差し替えられるようにしてある。 */
interface UpdateHttp {
    /** 200 で読めた本文、または失敗（通信エラー・200以外・サイズ超過）は null。 */
    fun getText(url: String, maxBytes: Int = DEFAULT_MAX_BYTES): UpdateHttpResponse?

    companion object {
        /** カタログ JSON は約370KB。余裕を見て 2MB まで読む。 */
        const val DEFAULT_MAX_BYTES = 2 * 1024 * 1024
    }
}

/** リダイレクト先の URL を安全に解決する（v2.5.2）。 */
object UpdateHttpRedirect {

    /** 追うリダイレクトの上限。 */
    const val MAX_REDIRECTS = 5

    /**
     * [baseUrl] からの相対・絶対の `Location` を http/https の絶対 URL にする。
     * 他のスキーム（file: など）や壊れた値は null。
     */
    fun resolve(baseUrl: String, location: String): String? {
        val trimmed = location.trim()
        if (trimmed.isEmpty()) return null
        val target = runCatching { URL(URL(baseUrl), trimmed).toString() }.getOrNull() ?: return null
        val lower = target.lowercase()
        return if (lower.startsWith("https://") || lower.startsWith("http://")) target else null
    }
}

/**
 * 標準の [HttpURLConnection] だけで更新先を読む（新しいライブラリは足さない）。
 *
 *  - リダイレクト（GitHub Release アセットの 302 など）は [UpdateHttpRedirect.MAX_REDIRECTS] 回まで
 *    手動で追う。http ⇄ https のまたぎも追えるよう、自動追跡（同スキームのみ）は使わない。
 *  - 接続・読み取りのタイムアウトで静かに null を返す（アプリは落とさない）。
 */
class UrlConnectionUpdateHttp(
    private val connectTimeoutMs: Int = CONNECT_TIMEOUT_MS,
    private val readTimeoutMs: Int = READ_TIMEOUT_MS
) : UpdateHttp {

    override fun getText(url: String, maxBytes: Int): UpdateHttpResponse? {
        var connection: HttpURLConnection? = null
        return try {
            val conn = openFollowingRedirects(url) ?: return null
            connection = conn
            val bytes = readLimitedBody(conn.inputStream, conn.contentLengthLong, maxBytes) ?: return null
            UpdateHttpResponse(200, String(bytes, Charsets.UTF_8), conn.url.toString())
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            null
        } finally {
            runCatching { connection?.disconnect() }
        }
    }

    /**
     * リダイレクトを追って 200 の接続を返す。失敗（200 以外・リダイレクト過多・http/https 以外）は null。
     * 返した接続の入力ストリームは呼び出し側が読む（ダウンロードでも使う）。
     */
    fun openFollowingRedirects(url: String): HttpURLConnection? =
        openFollowingRedirects(url, connectTimeoutMs, readTimeoutMs)

    /** ダウンロードにも使う接続（タイムアウトはダウンロード用に長めに渡す）。 */
    fun openStream(url: String, connectTimeoutMs: Int, readTimeoutMs: Int): HttpURLConnection? =
        openFollowingRedirects(url, connectTimeoutMs, readTimeoutMs)

    private fun openFollowingRedirects(
        url: String,
        connectTimeoutMs: Int,
        readTimeoutMs: Int
    ): HttpURLConnection? {
        var current = url
        for (hop in 0..UpdateHttpRedirect.MAX_REDIRECTS) {
            val conn = (URL(current).openConnection() as? HttpURLConnection) ?: return null
            conn.requestMethod = "GET"
            conn.connectTimeout = connectTimeoutMs
            conn.readTimeout = readTimeoutMs
            conn.useCaches = false
            conn.instanceFollowRedirects = false
            conn.setRequestProperty("User-Agent", USER_AGENT)
            conn.setRequestProperty(
                "Accept",
                if (current.contains("api.github.com")) "application/vnd.github+json" else "*/*"
            )
            val status = conn.responseCode
            if (status == HttpURLConnection.HTTP_OK) return conn
            if (status in 300..399 && status != HttpURLConnection.HTTP_NOT_MODIFIED) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                current = UpdateHttpRedirect.resolve(current, location.orEmpty()) ?: return null
                continue
            }
            conn.disconnect()
            return null
        }
        return null
    }

    companion object {
        const val CONNECT_TIMEOUT_MS = 5_000
        const val READ_TIMEOUT_MS = 5_000

        /** 更新チェックの User-Agent（何のアプリかの版が分かるように）。 */
        val USER_AGENT: String = "ChargeClock/${BuildConfig.VERSION_NAME} (Android)"

        /**
         * 本文を [maxBytes] まで読む。`Content-Length` が上限を超えていれば読み始めずに null、
         * 実際に読んだ合計が超えても null（それ以上は読まない）。
         */
        fun readLimitedBody(input: InputStream, declaredLength: Long, maxBytes: Int): ByteArray? {
            if (measuredLength(declaredLength, maxBytes)) return null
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

        /** `Content-Length` が上限を超えているか（-1 = 不明は超えていない扱い）。 */
        fun measuredLength(declaredLength: Long, maxBytes: Int): Boolean =
            declaredLength > maxBytes
    }
}
