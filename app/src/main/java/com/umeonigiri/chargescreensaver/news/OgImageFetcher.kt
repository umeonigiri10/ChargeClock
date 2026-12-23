package com.umeonigiri.chargescreensaver.news

import android.util.LruCache
import com.umeonigiri.chargescreensaver.data.NewsUrl
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.util.Locale
import java.util.zip.GZIPInputStream

/**
 * 記事ページの OGP 画像（og:image）を取得する（v2.0.1）。
 *
 * RSS に画像情報がないフィード（NHK・ITmedia・GIGAZINE・乗りものニュースなど）向けに、
 * 記事ページの `<head>` から `og:image` / `twitter:image` / `<link rel="image_src">` を拾う。
 *  - タイムアウト（接続4秒・読み取り4秒）と上限（HTML 400KB）つき。失敗したら null。
 *  - リダイレクト（http→https を含む）を最大5回まで手動で追う。
 *  - gzip 応答・相対 URL・HTML エンティティ付き URL に対応する。
 *  - 例外はすべて握って null を返す（記事タイトル・本文の表示には影響させない）。
 *  - 取得できた画像 URL はメモリに最大128件だけ覚えておく。
 */
object OgImageFetcher {

    private const val CONNECT_TIMEOUT_MS = 4_000
    private const val READ_TIMEOUT_MS = 4_000
    private const val MAX_HTML_BYTES = 400 * 1024
    private const val MAX_REDIRECTS = 5
    private const val CACHE_SIZE = 128

    private val cache = LruCache<String, String>(CACHE_SIZE)

    /**
     * 記事 URL から OGP 画像の URL を返す。見つからない・失敗したときは null。
     * ネットワークを使うので IO スレッドから呼ぶこと。
     */
    fun fetchImageUrl(
        articleUrl: String,
        userAgent: String = NewsHttpConfig.USER_AGENT
    ): String? {
        val key = articleUrl.trim()
        if (!NewsUrl.isValidArticleUrl(key)) return null
        cache.get(key)?.let { return it.ifBlank { null } }
        val found = runCatching { fetchInternal(key, userAgent) }.getOrNull()
        if (!found.isNullOrBlank()) cache.put(key, found)
        return found
    }

    private fun fetchInternal(articleUrl: String, userAgent: String): String? {
        var currentUrl = articleUrl
        var redirects = 0
        while (redirects <= MAX_REDIRECTS) {
            var connection: HttpURLConnection? = null
            try {
                val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    useCaches = false
                    instanceFollowRedirects = false
                    setRequestProperty("User-Agent", userAgent)
                    setRequestProperty(
                        "Accept",
                        "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8"
                    )
                    setRequestProperty("Accept-Language", "ja,en;q=0.7")
                }
                connection = conn
                val status = conn.responseCode
                if (status in 300..399 && status != 304) {
                    val location = conn.getHeaderField("Location")?.trim()
                    runCatching { conn.errorStream?.close() }
                    runCatching { conn.inputStream?.close() }
                    if (location.isNullOrBlank()) return null
                    val next = RssParser.resolveUrl(currentUrl, location) ?: return null
                    if (next == currentUrl) return null
                    currentUrl = next
                    redirects++
                    continue
                }
                if (status !in 200..299) {
                    runCatching { conn.errorStream?.close() }
                    return null
                }
                val contentTypeRaw = conn.contentType
                val contentType = contentTypeRaw.orEmpty().lowercase(Locale.US)
                if (contentType.startsWith("image/")) {
                    // 記事リンクが画像そのものだった場合は、その URL を画像として使う。
                    return currentUrl
                }
                if (contentType.isNotBlank() &&
                    !contentType.contains("html") &&
                    !contentType.contains("xml") &&
                    !contentType.contains("text")
                ) {
                    return null
                }
                val gzip = conn.contentEncoding?.lowercase(Locale.US)?.contains("gzip") == true
                val raw = runCatching {
                    conn.inputStream.use { input ->
                        val stream: InputStream = if (gzip) GZIPInputStream(input) else input
                        readHeadLimited(stream, MAX_HTML_BYTES)
                    }
                }.getOrNull() ?: return null
                val html = decodeHtml(raw, contentTypeRaw)
                if (html.isBlank()) return null
                return extractImageUrl(html, currentUrl)
            } catch (_: Throwable) {
                return null
            } finally {
                runCatching { connection?.disconnect() }
            }
        }
        return null
    }

    /** `<head>` の終わり付近か上限まで読む（ページ全体を読み込まない）。 */
    private fun readHeadLimited(input: InputStream, maxBytes: Int): ByteArray {
        val out = ByteArrayOutputStream(16 * 1024)
        val buffer = ByteArray(8 * 1024)
        var total = 0
        var tail = ""
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            total += count
            if (total > maxBytes) {
                val allowed = count - (total - maxBytes)
                if (allowed > 0) out.write(buffer, 0, allowed)
                break
            }
            out.write(buffer, 0, count)
            val chunk = String(buffer, 0, count, Charsets.ISO_8859_1).lowercase(Locale.US)
            val window = tail + chunk
            if (window.contains("</head")) break
            tail = window.takeLast(16)
        }
        return out.toByteArray()
    }

    /** 応答のバイト列を HTML 文字列へ（Content-Type の charset → meta charset → UTF-8）。 */
    private fun decodeHtml(bytes: ByteArray, contentType: String?): String {
        if (bytes.isEmpty()) return ""
        val head = String(bytes, 0, minOf(bytes.size, 2048), Charsets.ISO_8859_1)
        val fromHeader = Regex(
            """charset\s*=\s*["']?([A-Za-z0-9._\-]+)""",
            RegexOption.IGNORE_CASE
        ).find(contentType.orEmpty())?.groupValues?.getOrNull(1)
        val fromMeta = Regex(
            """<meta[^>]+charset\s*=\s*["']?([A-Za-z0-9._\-]+)""",
            RegexOption.IGNORE_CASE
        ).find(head)?.groupValues?.getOrNull(1)
            ?: Regex(
                """content\s*=\s*["'][^"']*charset=([A-Za-z0-9._\-]+)""",
                RegexOption.IGNORE_CASE
            ).find(head)?.groupValues?.getOrNull(1)
        val charset = runCatching { Charset.forName((fromHeader ?: fromMeta ?: "UTF-8").trim()) }
            .getOrDefault(Charsets.UTF_8)
        return runCatching {
            val decoder = charset.newDecoder()
                .onMalformedInput(CodingErrorAction.REPLACE)
                .onUnmappableCharacter(CodingErrorAction.REPLACE)
            decoder.decode(ByteBuffer.wrap(bytes)).toString().removePrefix("\uFEFF")
        }.getOrElse {
            String(bytes, Charsets.UTF_8).removePrefix("\uFEFF")
        }
    }

    /**
     * HTML の `<head>` から画像 URL を探す（v2.0.1）。
     * 優先順: og:image / og:image:url → og:image:secure_url → twitter:image / itemprop=image → link rel=image_src。
     */
    internal fun extractImageUrl(html: String, baseUrl: String): String? {
        val ogImages = ArrayList<String>(2)
        val ogSecure = ArrayList<String>(1)
        val twitterImages = ArrayList<String>(2)
        for (match in Regex("<meta\\b[^>]*>", RegexOption.IGNORE_CASE).findAll(html)) {
            val tag = match.value
            val key = (metaAttr(tag, "property") ?: metaAttr(tag, "name") ?: metaAttr(tag, "itemprop") ?: "")
                .trim()
                .lowercase(Locale.US)
            val content = metaAttr(tag, "content")?.trim().orEmpty()
            if (content.isEmpty()) continue
            when (key) {
                "og:image", "og:image:url" -> ogImages.add(content)
                "og:image:secure_url" -> ogSecure.add(content)
                "twitter:image", "twitter:image:src", "image" -> twitterImages.add(content)
            }
        }
        for (raw in ogImages + ogSecure + twitterImages) {
            resolveImage(baseUrl, raw)?.let { return it }
        }
        for (match in Regex("<link\\b[^>]*>", RegexOption.IGNORE_CASE).findAll(html)) {
            val tag = match.value
            val rel = metaAttr(tag, "rel")?.lowercase(Locale.US).orEmpty()
            if (rel.split(Regex("\\s+")).any { it == "image_src" }) {
                val href = metaAttr(tag, "href")?.trim().orEmpty()
                resolveImage(baseUrl, href)?.let { return it }
            }
        }
        return null
    }

    private fun resolveImage(baseUrl: String, raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        if (trimmed.startsWith("data:", ignoreCase = true)) return null
        val decoded = RssParser.unescapeHtmlEntities(trimmed)
        if (decoded.isEmpty() || decoded.startsWith("data:", ignoreCase = true)) return null
        return RssParser.resolveUrl(baseUrl, decoded)
    }

    private fun metaAttr(tag: String, nameLower: String): String? {
        val regex = Regex(
            "\\b" + Regex.escape(nameLower) + "\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)'|([^\\s>]+))",
            RegexOption.IGNORE_CASE
        )
        val match = regex.find(tag) ?: return null
        val value = match.groupValues[1].ifEmpty {
            match.groupValues[2].ifEmpty { match.groupValues[3] }
        }
        return value.takeIf { it.isNotBlank() }
    }
}
