package com.umeonigiri.chargescreensaver.news

import android.text.Html
import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.net.URI
import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.TimeZone

/**
 * RSS 2.0 / RSS 1.0（RDF）/ Atom のパーサー（v2.0.0）。
 *
 * Android 標準の XmlPullParser（`android.util.Xml`）だけを使う。
 * - 壊れた XML・空の応答・未知の形式・文字コード不明でも例外を投げず [RssParseResult] で返す。
 * - 外部エンティティは解決しない（XXE の心配がない XmlPullParser の挙動に任せる）。
 * - 記事はタイトルとリンクが http/https で解決できるものだけ採用する。
 * - 画像は enclosure / media:content / media:thumbnail / 本文中の img から拾う。
 * - 日時は RFC 822 / ISO 8601 を解釈し、読めなければ 0（不明）にする。
 */
object RssParser {

    private const val MAX_ITEMS_PER_PARSE = 60
    private const val MAX_TITLE_LENGTH = 180
    private const val MAX_SUMMARY_LENGTH = 160
    private const val MAX_RAW_TEXT = 8000
    private const val MIN_TIMESTAMP_MS = 946_684_800_000L // 2000-01-01
    private const val MAX_TIMESTAMP_MS = 4_102_444_800_000L // 2100-01-01

    fun parse(
        bytes: ByteArray,
        contentType: String?,
        baseUrl: String,
        fallbackSource: String
    ): RssParseResult {
        if (bytes.isEmpty()) return RssParseResult(null, "空の応答")
        return try {
            val xml = decodeXml(bytes, contentType)
            if (xml.isBlank()) return RssParseResult(null, "本文が空です")
            val parser = Xml.newPullParser()
            try {
                parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            } catch (_: Exception) {
                // 端末によっては未対応でも、名前空間なしで読めればよい。
            }
            parser.setInput(StringReader(xml))
            var event = parser.eventType
            while (event != XmlPullParser.START_TAG && event != XmlPullParser.END_DOCUMENT) {
                event = parser.next()
            }
            if (event != XmlPullParser.START_TAG) {
                return RssParseResult(null, "XMLを解釈できません")
            }
            val root = localName(parser.name)
            when {
                root == "rss" || root == "rdf" -> parseFeed(
                    parser = parser,
                    isAtom = false,
                    baseUrl = baseUrl,
                    fallbackSource = fallbackSource
                )
                root == "feed" -> parseFeed(
                    parser = parser,
                    isAtom = true,
                    baseUrl = baseUrl,
                    fallbackSource = fallbackSource
                )
                else -> RssParseResult(null, "RSS/Atom形式ではありません")
            }
        } catch (e: Exception) {
            RssParseResult(null, e.javaClass.simpleName.ifBlank { "ParseError" })
        } catch (_: OutOfMemoryError) {
            RssParseResult(null, "OutOfMemory")
        } catch (_: StackOverflowError) {
            RssParseResult(null, "TooDeep")
        }
    }

    // ------------------------------------------------------------------ 形式判定と全体の流れ

    private fun parseFeed(
        parser: XmlPullParser,
        isAtom: Boolean,
        baseUrl: String,
        fallbackSource: String
    ): RssParseResult {
        val rootName = localName(parser.name)
        var feedTitle: String? = null
        val articles = ArrayList<NewsArticle>()
        val seenLinks = HashSet<String>()
        val seenTitles = HashSet<String>()
        val itemTag = if (isAtom) "entry" else "item"
        var event = parser.eventType

        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG) {
                val tag = localName(parser.name)
                when {
                    tag == "rss" || tag == "rdf" || tag == "feed" || tag == "channel" || tag == "group" -> {
                        // 入れ物。そのまま中へ進む。
                    }
                    tag == itemTag -> {
                        val article = if (isAtom) {
                            articleFromAtom(parseAtomEntry(parser), baseUrl, fallbackSource)
                        } else {
                            articleFromRss(parseRssItem(parser), baseUrl, fallbackSource)
                        }
                        if (article != null) {
                            val linkKey = article.link.lowercase(Locale.US)
                            val titleKey = article.title.lowercase(Locale.US)
                            if (seenLinks.add(linkKey) && (article.title.length < 8 || seenTitles.add(titleKey))) {
                                articles.add(article)
                            }
                        }
                        if (articles.size >= MAX_ITEMS_PER_PARSE) break
                    }
                    tag == "title" && feedTitle == null -> {
                        val text = cleanText(readInnerContent(parser).text)
                        if (text.isNotBlank()) feedTitle = text.take(MAX_TITLE_LENGTH)
                    }
                    else -> skipElement(parser)
                }
            }
            event = parser.next()
        }

        val format = when {
            isAtom -> FeedFormat.ATOM
            rootName == "rdf" -> FeedFormat.RDF
            else -> FeedFormat.RSS2
        }
        return RssParseResult(
            feed = ParsedFeed(
                title = feedTitle,
                articles = articles,
                format = format
            ),
            error = null
        )
    }

    // ------------------------------------------------------------------ RSS 2.0 / RDF

    private class RawRssItem {
        var title: String? = null
        var link: String? = null
        var guid: String? = null
        var descriptionHtml: String? = null
        var contentHtml: String? = null
        var pubDate: String? = null
        var dcDate: String? = null
        val images = ArrayList<String>()
    }

    private fun parseRssItem(parser: XmlPullParser): RawRssItem {
        val item = RawRssItem()
        parser.next()
        while (!(parser.eventType == XmlPullParser.END_TAG && localName(parser.name) == "item")) {
            when (parser.eventType) {
                XmlPullParser.END_DOCUMENT -> return item
                XmlPullParser.START_TAG -> handleRssItemTag(parser, item)
                else -> parser.next()
            }
        }
        return item
    }

    private fun handleRssItemTag(parser: XmlPullParser, item: RawRssItem) {
        val tag = localName(parser.name)
        when (tag) {
            "title" -> {
                val text = cleanText(readInnerContent(parser).text)
                if (text.isNotBlank() && item.title == null) item.title = text
            }
            "link" -> {
                val rel = attr(parser, "rel")?.lowercase(Locale.US).orEmpty()
                val type = attr(parser, "type")?.lowercase(Locale.US).orEmpty()
                val href = attr(parser, "href")?.trim()
                val inner = readInnerContent(parser)
                val text = cleanText(inner.text)
                val candidate = text.ifBlank { href.orEmpty().trim() }
                if (rel == "enclosure") {
                    // <link rel="enclosure" type="image/..." href="..."> 形式（添付画像）
                    if (candidate.isNotBlank() && (type.startsWith("image") || looksLikeImageUrl(candidate))) {
                        item.images.add(candidate)
                    }
                } else if (rel != "self" && rel != "replies") {
                    if (candidate.isNotBlank() && item.link.isNullOrBlank()) item.link = candidate
                }
            }
            "guid" -> {
                val text = cleanText(readInnerContent(parser).text)
                val permalinkFalse = attr(parser, "ispermalink")?.equals("false", ignoreCase = true) == true
                if (!permalinkFalse && isHttpUrl(text)) item.guid = text
            }
            "description" -> {
                val inner = readInnerContent(parser)
                if (item.descriptionHtml == null) item.descriptionHtml = inner.text
                item.images.addAll(inner.imageUrls)
            }
            "encoded" -> {
                val inner = readInnerContent(parser)
                if (item.contentHtml == null) item.contentHtml = inner.text
                item.images.addAll(inner.imageUrls)
            }
            "content" -> {
                val url = attr(parser, "url")
                if (url != null) {
                    val type = attr(parser, "type").orEmpty()
                    val medium = attr(parser, "medium").orEmpty()
                    if (medium.equals("image", true) ||
                        type.startsWith("image", true) ||
                        looksLikeImageUrl(url)
                    ) {
                        item.images.add(url)
                    }
                    readInnerContent(parser) // 中身は使わない
                } else {
                    val inner = readInnerContent(parser)
                    if (item.contentHtml == null) item.contentHtml = inner.text
                    item.images.addAll(inner.imageUrls)
                }
            }
            "thumbnail" -> {
                attr(parser, "url")?.let { if (it.isNotBlank()) item.images.add(it) }
                readInnerContent(parser)
            }
            "imageurl" -> {
                // はてなブックマーク RDF などの <hatena:imageurl>（v2.0.1）
                val direct = attr(parser, "href") ?: attr(parser, "url")
                val inner = readInnerContent(parser)
                val raw = direct ?: cleanText(inner.text)
                val candidate = raw?.trim().orEmpty()
                if (candidate.isNotBlank()) item.images.add(candidate)
                item.images.addAll(inner.imageUrls)
            }
            "image" -> {
                // <itunes:image href="...">・<image><url>...</url></image> など（v2.0.1）
                val direct = attr(parser, "href") ?: attr(parser, "url") ?: attr(parser, "src")
                val inner = readInnerContent(parser)
                val fromText = Regex("https?://[^\\s<>\"']+").find(inner.text)?.value
                val candidate = (direct ?: fromText)?.trim().orEmpty()
                if (candidate.isNotBlank()) item.images.add(candidate)
                item.images.addAll(inner.imageUrls)
            }
            "enclosure" -> {
                val url = attr(parser, "url")
                val type = attr(parser, "type").orEmpty()
                if (url != null && (type.startsWith("image", true) || looksLikeImageUrl(url))) {
                    item.images.add(url)
                }
                readInnerContent(parser)
            }
            "pubdate" -> {
                val text = readInnerContent(parser).text.trim()
                if (text.isNotBlank() && item.pubDate == null) item.pubDate = text
            }
            "date" -> {
                val text = readInnerContent(parser).text.trim()
                if (text.isNotBlank() && item.dcDate == null) item.dcDate = text
            }
            "group" -> {
                // media:group の中の media:content などを拾うため、中へ進む。
                parser.next()
            }
            else -> skipElement(parser)
        }
    }

    private fun articleFromRss(
        item: RawRssItem,
        baseUrl: String,
        source: String
    ): NewsArticle? {
        val title = cleanText(item.title.orEmpty()).take(MAX_TITLE_LENGTH)
        if (title.isBlank()) return null
        var linkRaw = cleanText(item.link.orEmpty())
        if (linkRaw.isBlank()) linkRaw = item.guid?.trim().orEmpty()
        val link = resolveUrl(baseUrl, linkRaw) ?: return null
        val candidates = ArrayList<String>(item.images.size + 2)
        candidates.addAll(item.images)
        candidates.addAll(imageCandidatesFromHtml(item.contentHtml))
        candidates.addAll(imageCandidatesFromHtml(item.descriptionHtml))
        val imageUrl = firstResolvedImage(baseUrl, candidates)
        val summary = cleanText(item.descriptionHtml ?: item.contentHtml.orEmpty()).take(MAX_SUMMARY_LENGTH)
        val published = parseDate(item.pubDate) ?: parseDate(item.dcDate) ?: 0L
        return buildArticle(title, link, source, published, imageUrl, summary)
    }

    // ------------------------------------------------------------------ Atom

    private class RawAtomEntry {
        var title: String? = null
        var linkAlternate: String? = null
        var linkOther: String? = null
        var id: String? = null
        var published: String? = null
        var updated: String? = null
        var summaryHtml: String? = null
        var contentHtml: String? = null
        val images = ArrayList<String>()
        var enclosureImage: String? = null
    }

    private fun parseAtomEntry(parser: XmlPullParser): RawAtomEntry {
        val entry = RawAtomEntry()
        parser.next()
        while (!(parser.eventType == XmlPullParser.END_TAG && localName(parser.name) == "entry")) {
            when (parser.eventType) {
                XmlPullParser.END_DOCUMENT -> return entry
                XmlPullParser.START_TAG -> handleAtomEntryTag(parser, entry)
                else -> parser.next()
            }
        }
        return entry
    }

    private fun handleAtomEntryTag(parser: XmlPullParser, entry: RawAtomEntry) {
        val tag = localName(parser.name)
        when (tag) {
            "title" -> {
                val text = cleanText(readInnerContent(parser).text)
                if (text.isNotBlank() && entry.title == null) entry.title = text
            }
            "link" -> {
                val rel = attr(parser, "rel")?.lowercase(Locale.US) ?: "alternate"
                val href = attr(parser, "href")?.trim().orEmpty()
                val type = attr(parser, "type")?.lowercase(Locale.US).orEmpty()
                if (href.isNotBlank()) {
                    if (rel == "enclosure" && (type.startsWith("image") || looksLikeImageUrl(href))) {
                        if (entry.enclosureImage == null) entry.enclosureImage = href
                    } else if (rel == "alternate" || rel.isEmpty()) {
                        if (entry.linkAlternate == null) entry.linkAlternate = href
                    } else if (entry.linkOther == null) {
                        entry.linkOther = href
                    }
                }
                readInnerContent(parser)
            }
            "id" -> {
                val text = cleanText(readInnerContent(parser).text)
                if (text.isNotBlank() && entry.id == null) entry.id = text
            }
            "published", "issued" -> {
                val text = readInnerContent(parser).text.trim()
                if (text.isNotBlank() && entry.published == null) entry.published = text
            }
            "updated", "modified" -> {
                val text = readInnerContent(parser).text.trim()
                if (text.isNotBlank() && entry.updated == null) entry.updated = text
            }
            "summary" -> {
                val inner = readInnerContent(parser)
                if (entry.summaryHtml == null) entry.summaryHtml = inner.text
                entry.images.addAll(inner.imageUrls)
            }
            "content", "encoded" -> {
                val url = attr(parser, "url")
                if (url != null) {
                    val type = attr(parser, "type").orEmpty()
                    val medium = attr(parser, "medium").orEmpty()
                    if (medium.equals("image", true) ||
                        type.startsWith("image", true) ||
                        looksLikeImageUrl(url)
                    ) {
                        entry.images.add(url)
                    }
                    readInnerContent(parser)
                } else {
                    val inner = readInnerContent(parser)
                    if (entry.contentHtml == null) entry.contentHtml = inner.text
                    entry.images.addAll(inner.imageUrls)
                }
            }
            "thumbnail" -> {
                attr(parser, "url")?.let { if (it.isNotBlank()) entry.images.add(it) }
                readInnerContent(parser)
            }
            "imageurl" -> {
                // はてなブックマーク RDF などの <hatena:imageurl>（v2.0.1）
                val direct = attr(parser, "href") ?: attr(parser, "url")
                val inner = readInnerContent(parser)
                val raw = direct ?: cleanText(inner.text)
                val candidate = raw?.trim().orEmpty()
                if (candidate.isNotBlank()) entry.images.add(candidate)
                entry.images.addAll(inner.imageUrls)
            }
            "image" -> {
                // <itunes:image href="...">・<image><url>...</url></image> など（v2.0.1）
                val direct = attr(parser, "href") ?: attr(parser, "url") ?: attr(parser, "src")
                val inner = readInnerContent(parser)
                val fromText = Regex("https?://[^\\s<>\"']+").find(inner.text)?.value
                val candidate = (direct ?: fromText)?.trim().orEmpty()
                if (candidate.isNotBlank()) entry.images.add(candidate)
                entry.images.addAll(inner.imageUrls)
            }
            "enclosure" -> {
                val url = attr(parser, "url") ?: attr(parser, "href")
                val type = attr(parser, "type").orEmpty()
                if (url != null && (type.startsWith("image", ignoreCase = true) || looksLikeImageUrl(url))) {
                    entry.images.add(url)
                }
                readInnerContent(parser)
            }
            "group" -> parser.next()
            else -> skipElement(parser)
        }
    }

    private fun articleFromAtom(
        entry: RawAtomEntry,
        baseUrl: String,
        source: String
    ): NewsArticle? {
        val title = cleanText(entry.title.orEmpty()).take(MAX_TITLE_LENGTH)
        if (title.isBlank()) return null
        val linkRaw = entry.linkAlternate
            ?: entry.linkOther
            ?: entry.id?.takeIf { isHttpUrl(it) }
            ?: return null
        val link = resolveUrl(baseUrl, linkRaw) ?: return null
        val candidates = ArrayList<String>(entry.images.size + 3)
        candidates.addAll(entry.images)
        entry.enclosureImage?.let { candidates.add(it) }
        candidates.addAll(imageCandidatesFromHtml(entry.contentHtml))
        candidates.addAll(imageCandidatesFromHtml(entry.summaryHtml))
        val imageUrl = firstResolvedImage(baseUrl, candidates)
        val summary = cleanText(entry.summaryHtml ?: entry.contentHtml.orEmpty()).take(MAX_SUMMARY_LENGTH)
        val published = parseDate(entry.published) ?: parseDate(entry.updated) ?: 0L
        return buildArticle(title, link, source, published, imageUrl, summary)
    }

    // ------------------------------------------------------------------ 記事の組み立て

    private fun buildArticle(
        title: String,
        link: String,
        source: String,
        publishedAtMs: Long,
        imageUrl: String?,
        summary: String
    ): NewsArticle = NewsArticle(
        id = stableId(link),
        title = title,
        link = link,
        source = source,
        publishedAtMs = publishedAtMs,
        imageUrl = imageUrl,
        summary = summary.ifBlank { null }
    )

    private fun stableId(link: String): String = try {
        val digest = MessageDigest.getInstance("SHA-1").digest(link.toByteArray(Charsets.UTF_8))
        digest.joinToString("") { "%02x".format(it) }.take(16)
    } catch (_: Throwable) {
        link.hashCode().toUInt().toString(16)
    }

    // ------------------------------------------------------------------ 文字コードの判定と復号

    /**
     * フィードのバイト列を文字列へ。BOM → XML 宣言の encoding → Content-Type の charset →
     * UTF-8 の順で決める。不正なバイトは置換して落とさない。
     */
    internal fun decodeXml(bytes: ByteArray, contentType: String?): String {
        if (bytes.size >= 3 &&
            bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()
        ) {
            return decodeWith(charsetOrNull("UTF-8") ?: Charsets.UTF_8, bytes, 3)
        }
        if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
            return decodeWith(charsetOrNull("UTF-16LE") ?: Charsets.UTF_8, bytes, 2)
        }
        if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
            return decodeWith(charsetOrNull("UTF-16BE") ?: Charsets.UTF_8, bytes, 2)
        }
        val head = String(bytes, 0, minOf(bytes.size, 512), Charsets.ISO_8859_1)
        val declared = Regex(
            """encoding\s*=\s*["']([A-Za-z0-9._\-]+)["']""",
            RegexOption.IGNORE_CASE
        ).find(head)?.groupValues?.getOrNull(1)
        val header = Regex(
            """charset\s*=\s*["']?([A-Za-z0-9._\-]+)""",
            RegexOption.IGNORE_CASE
        ).find(contentType.orEmpty())?.groupValues?.getOrNull(1)
        val charset = charsetOrNull(declared)
            ?: charsetOrNull(header)
            ?: Charsets.UTF_8
        return decodeWith(charset, bytes, 0)
    }

    private fun charsetOrNull(name: String?): Charset? {
        if (name.isNullOrBlank()) return null
        return runCatching { Charset.forName(name.trim()) }.getOrNull()
    }

    private fun decodeWith(charset: Charset, bytes: ByteArray, offset: Int): String {
        if (offset >= bytes.size) return ""
        return runCatching {
            val decoder = charset.newDecoder()
                .onMalformedInput(CodingErrorAction.REPLACE)
                .onUnmappableCharacter(CodingErrorAction.REPLACE)
            decoder.decode(ByteBuffer.wrap(bytes, offset, bytes.size - offset)).toString()
                .removePrefix("\uFEFF")
        }.getOrElse {
            runCatching { String(bytes, offset, bytes.size - offset, Charsets.UTF_8).removePrefix("\uFEFF") }
                .getOrDefault("")
        }
    }

    // ------------------------------------------------------------------ XML の読み取り補助

    private fun localName(name: String?): String {
        if (name.isNullOrBlank()) return ""
        return name.substringAfterLast(':').lowercase(Locale.US)
    }

    private fun attr(parser: XmlPullParser, nameLower: String): String? {
        for (i in 0 until parser.attributeCount) {
            val attrName = parser.getAttributeName(i).substringAfterLast(':').lowercase(Locale.US)
            if (attrName == nameLower) return parser.getAttributeValue(i)
        }
        return null
    }

    private data class InnerContent(val text: String, val imageUrls: List<String>)

    /**
     * いま START_TAG にある要素の中身を、対応する END_TAG まで読み切って返す。
     * 途中の `<img src=...>` の URL も拾う。
     */
    private fun readInnerContent(parser: XmlPullParser): InnerContent {
        val sb = StringBuilder()
        val images = ArrayList<String>()
        var depth = 1
        while (depth > 0) {
            when (parser.next()) {
                XmlPullParser.START_TAG -> {
                    depth++
                    val tag = localName(parser.name)
                    if (tag == "img") {
                        for (i in 0 until parser.attributeCount) {
                            val attrName = parser.getAttributeName(i)
                                .substringAfterLast(':')
                                .lowercase(Locale.US)
                            if (attrName == "src" || attrName == "url") {
                                parser.getAttributeValue(i)?.trim()?.let {
                                    if (it.isNotBlank()) images.add(it)
                                }
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> depth--
                XmlPullParser.TEXT, XmlPullParser.CDSECT, XmlPullParser.ENTITY_REF -> {
                    runCatching { parser.text }.getOrNull()?.let { text ->
                        if (sb.length < MAX_RAW_TEXT) sb.append(text)
                    }
                }
                XmlPullParser.END_DOCUMENT -> return InnerContent(sb.toString(), images)
            }
        }
        return InnerContent(sb.toString(), images)
    }

    /** いま START_TAG にある要素を、中身ごと読み飛ばして END_TAG まで進める。 */
    private fun skipElement(parser: XmlPullParser) {
        var depth = 1
        while (depth > 0) {
            when (parser.next()) {
                XmlPullParser.START_TAG -> depth++
                XmlPullParser.END_TAG -> depth--
                XmlPullParser.END_DOCUMENT -> return
            }
        }
    }

    // ------------------------------------------------------------------ テキスト・URL・日時の整形

    /** HTML を剥がしてテキストへ。壊れた HTML でも例外を出さない。 */
    internal fun cleanText(raw: String): String {
        if (raw.isEmpty()) return ""
        val input = if (raw.length > MAX_RAW_TEXT) raw.substring(0, MAX_RAW_TEXT) else raw
        val noHtml = try {
            Html.fromHtml(input, Html.FROM_HTML_MODE_LEGACY).toString()
        } catch (_: Throwable) {
            input.replace(Regex("<[^>]*>"), " ")
        }
        return noHtml
            .replace('\u00A0', ' ')
            .replace('\u3000', ' ')
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    /**
     * HTML 文字列（CDATA・エスケープされた本文）から画像 URL の候補を拾う（v2.0.1）。
     * `<img src>` だけでなく data-src / srcset / <source srcset> も見る。
     */
    private fun imageCandidatesFromHtml(html: String?): List<String> {
        if (html.isNullOrBlank()) return emptyList()
        val input = if (html.length > MAX_RAW_TEXT) html.substring(0, MAX_RAW_TEXT) else html
        val out = ArrayList<String>()
        runCatching {
            for (match in Regex("<img\\b[^>]*>", RegexOption.IGNORE_CASE).findAll(input)) {
                val tag = match.value
                for (name in listOf("src", "data-src", "data-original", "data-lazy-src", "data-url")) {
                    attrValue(tag, name)?.let { addImageCandidate(out, it) }
                }
                attrValue(tag, "srcset")?.let { addSrcsetCandidate(out, it) }
            }
            for (match in Regex("<source\\b[^>]*>", RegexOption.IGNORE_CASE).findAll(input)) {
                attrValue(match.value, "srcset")?.let { addSrcsetCandidate(out, it) }
            }
        }
        return out
    }

    private fun addImageCandidate(out: MutableList<String>, raw: String) {
        val value = raw.trim()
        if (value.isEmpty() || isDataUrl(value)) return
        if (value !in out) out.add(value)
    }

    private fun addSrcsetCandidate(out: MutableList<String>, srcset: String) {
        for (part in srcset.split(',')) {
            val url = part.trim().split(Regex("\\s+")).firstOrNull().orEmpty()
            if (url.isNotBlank()) addImageCandidate(out, url)
        }
    }

    /** タグ文字列から指定の属性値を取り出す（ダブル・シングル・クオートなしに対応）。 */
    private fun attrValue(tag: String, nameLower: String): String? {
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

    /** 候補を順に見て、絶対 URL に解決できる最初の画像 URL を返す（v2.0.1）。 */
    private fun firstResolvedImage(baseUrl: String, candidates: List<String>): String? {
        for (raw in candidates) {
            val trimmed = raw.trim()
            if (trimmed.isEmpty() || isDataUrl(trimmed)) continue
            val decoded = unescapeHtmlEntities(trimmed)
            if (decoded.isEmpty() || isDataUrl(decoded)) continue
            val resolved = resolveUrl(baseUrl, decoded)
            if (resolved != null) return resolved
        }
        return null
    }

    /** URL に残った HTML エンティティ（&amp; など）を戻す。 */
    internal fun unescapeHtmlEntities(raw: String): String {
        if (!raw.contains('&')) return raw
        var s = raw
            .replace("&amp;", "&", ignoreCase = true)
            .replace("&quot;", "\"", ignoreCase = true)
            .replace("&#39;", "'")
            .replace("&apos;", "'", ignoreCase = true)
        s = Regex("&#(x?[0-9A-Fa-f]+);").replace(s) { match ->
            val body = match.groupValues[1]
            val code = runCatching {
                if (body.startsWith("x", ignoreCase = true)) body.substring(1).toInt(16) else body.toInt()
            }.getOrNull()
            if (code != null && code in 1..0x10FFFF) String(Character.toChars(code)) else match.value
        }
        return s.replace("&lt;", "<", ignoreCase = true).replace("&gt;", ">", ignoreCase = true)
    }

    private fun isHttpUrl(raw: String?): Boolean {
        val s = raw?.trim().orEmpty()
        return s.startsWith("http://", ignoreCase = true) || s.startsWith("https://", ignoreCase = true)
    }

    private fun isDataUrl(raw: String): Boolean =
        raw.trim().startsWith("data:", ignoreCase = true)

    private fun looksLikeImageUrl(url: String): Boolean {
        val path = runCatching { URI(url.trim()).path.orEmpty() }.getOrDefault("").lowercase(Locale.US)
        return path.endsWith(".jpg") || path.endsWith(".jpeg") || path.endsWith(".png") ||
            path.endsWith(".webp") || path.endsWith(".gif") || path.endsWith(".avif") ||
            path.endsWith(".bmp")
    }

    /** 相対 URL をフィードの URL 基準で絶対 URL にする。http/https 以外は null。 */
    internal fun resolveUrl(baseUrl: String, ref: String?): String? {
        val r = ref?.trim().orEmpty()
        if (r.isEmpty()) return null
        val cleaned = r.replace(" ", "%20").replace("\t", "").replace("\n", "").replace("\r", "")
        val resolved = if (isHttpUrl(cleaned)) {
            cleaned
        } else {
            runCatching { URI(baseUrl).resolve(cleaned).toString() }.getOrNull()
                ?.let { if (isHttpUrl(it)) it else null }
                ?: runCatching { java.net.URL(java.net.URL(baseUrl), cleaned).toString() }.getOrNull()
                ?: return null
        }
        if (!isHttpUrl(resolved)) return null
        // 空白や制御文字が残っていれば取り除く（HttpURLConnection で落ちないように）。
        return resolved.filter { it.code > 0x20 && it.code != 0x7F }
    }

    /** RFC 822 / RFC 1123 / ISO 8601 の日時をエポックミリ秒へ。読めなければ null。 */
    internal fun parseDate(raw: String?): Long? {
        val s = raw?.trim().orEmpty()
        if (s.isEmpty() || s.length > 80) return null
        val parsed: Long? = runCatching {
            OffsetDateTime.parse(s, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli()
        }.getOrNull() ?: runCatching {
            OffsetDateTime.parse(s, DateTimeFormatter.ISO_OFFSET_DATE_TIME).toInstant().toEpochMilli()
        }.getOrNull() ?: runCatching {
            Instant.parse(s).toEpochMilli()
        }.getOrNull() ?: runCatching {
            LocalDateTime.parse(s, DateTimeFormatter.ISO_LOCAL_DATE_TIME)
                .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        }.getOrNull() ?: parseWithSimpleFormats(s)
        if (parsed == null) return null
        return parsed.takeIf { it in MIN_TIMESTAMP_MS..MAX_TIMESTAMP_MS }
    }

    private fun parseWithSimpleFormats(s: String): Long? {
        val patterns = listOf(
            "EEE, dd MMM yyyy HH:mm:ss Z",
            "EEE, dd MMM yyyy HH:mm:ss zzz",
            "EEE, dd MMM yyyy HH:mm Z",
            "dd MMM yyyy HH:mm:ss Z",
            "dd MMM yyyy HH:mm:ss zzz",
            "yyyy-MM-dd HH:mm:ss",
            "yyyy/MM/dd HH:mm:ss"
        )
        for (pattern in patterns) {
            val result = runCatching {
                val format = SimpleDateFormat(pattern, Locale.ENGLISH).apply {
                    isLenient = true
                    timeZone = TimeZone.getTimeZone("GMT")
                }
                format.parse(s)?.time
            }.getOrNull()
            if (result != null) return result
        }
        return null
    }
}
