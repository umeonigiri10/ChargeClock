package com.umeonigiri.chargescreensaver.news

/**
 * RSS から取り込んだ記事1件（v2.0.0）。
 *
 * [id] はリンクから作る安定した識別子。[publishedAtMs] は 0 のとき日時不明。
 */
data class NewsArticle(
    val id: String,
    val title: String,
    val link: String,
    val source: String,
    val publishedAtMs: Long = 0L,
    val imageUrl: String? = null,
    val summary: String? = null
)

/** RSS の形式。 */
enum class FeedFormat { RSS2, RDF, ATOM, UNKNOWN }

/** パーサーが返す1フィード分の結果。 */
data class ParsedFeed(
    val title: String?,
    val articles: List<NewsArticle>,
    val format: FeedFormat
)

/** パース結果（失敗しても例外は投げず、理由を [error] に載せる）。 */
data class RssParseResult(
    val feed: ParsedFeed?,
    val error: String?
) {
    val isSuccess: Boolean get() = feed != null
}
