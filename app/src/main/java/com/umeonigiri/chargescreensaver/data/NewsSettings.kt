package com.umeonigiri.chargescreensaver.data

import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.util.Locale

/**
 * RSS ニュースの更新間隔（v2.0.0）。
 */
enum class NewsRefreshInterval(val minutes: Int, val label: String) {
    MIN_15(15, "15分"),
    MIN_30(30, "30分"),
    HOUR_1(60, "1時間"),
    HOUR_3(180, "3時間"),
    HOUR_6(360, "6時間");

    companion object {
        val DEFAULT = MIN_30

        fun fromMinutes(minutes: Int): NewsRefreshInterval =
            entries.firstOrNull { it.minutes == minutes } ?: DEFAULT
    }
}

/**
 * 登録する RSS フィード1件（v2.0.0）。
 *
 * [title] は利用者が付けた表示名（空ならホスト名または配信元のタイトルを使う）。
 */
data class NewsFeed(
    val id: String,
    val url: String,
    val title: String = "",
    val enabled: Boolean = true
) {
    val displayTitle: String
        get() = title.trim().ifBlank { NewsUrl.hostOf(url).ifBlank { url } }
}

/** RSS の URL を安全に扱うための補助。 */
object NewsUrl {

    /** フィードの URL として受け付けてよいか（http / https のみ）。 */
    fun isValidFeedUrl(raw: String): Boolean {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed.length > 2000) return false
        if (trimmed.any { it == '\n' || it == '\r' || it == ' ' || it == '\t' }) return false
        return runCatching {
            val uri = URI(trimmed)
            val scheme = uri.scheme?.lowercase(Locale.US)
            (scheme == "http" || scheme == "https") && !uri.host.isNullOrBlank()
        }.getOrDefault(false)
    }

    /** 記事をブラウザで開く URL として使えるか。 */
    fun isValidArticleUrl(raw: String): Boolean = isValidFeedUrl(raw)

    fun normalizeFeedUrl(raw: String): String = raw.trim()

    fun hostOf(url: String): String =
        runCatching { URI(url.trim()).host.orEmpty() }.getOrDefault("").removePrefix("www.")
}

/** フィード追加の候補（汎用 RSS ビューアのサンプル）。 */
data class SampleNewsFeed(
    val key: String,
    val title: String,
    val url: String
)

/**
 * 最初から登録しておくサンプルフィードと、あとからボタンで追加できる候補（v2.0.0）。
 *
 * 2026-12-17 に日本の主要サイトで取得を実測して確認した URL を使う。
 * アプリは汎用 RSS ビューアとして、利用者が登録したフィードを端末から直接読み込む。
 */
object SampleNewsFeeds {
    val nhk = SampleNewsFeed("nhk", "NHK 主要ニュース", "https://www.nhk.or.jp/rss/news/cat0.xml")
    val itmedia = SampleNewsFeed("itmedia", "ITmedia NEWS", "https://rss.itmedia.co.jp/rss/2.0/news_bursts.xml")
    val gigazine = SampleNewsFeed("gigazine", "GIGAZINE", "https://gigazine.net/news/rss_2.0/")
    val traffic = SampleNewsFeed("traffic", "乗りものニュース", "https://assets.wor.jp/rss/rdf/trafficnews/top.rdf")
    val hatena = SampleNewsFeed("hatena", "はてなブックマーク（総合）", "https://b.hatena.ne.jp/hotentry.rss")
    val yahoo = SampleNewsFeed("yahoo", "Yahoo!ニュース 主要", "https://news.yahoo.co.jp/rss/topics/top-picks.xml")
    val google = SampleNewsFeed("google", "Google ニュース 日本", "https://news.google.com/rss?hl=ja&gl=JP&ceid=JP:ja")
    val impress = SampleNewsFeed("impress", "Impress Watch", "https://www.watch.impress.co.jp/data/rss/1.0/ipw/feed.rdf")
    val ketai = SampleNewsFeed("ketai", "ケータイ Watch", "https://k-tai.watch.impress.co.jp/data/rss/1.0/ktw/feed.rdf")
    val zenn = SampleNewsFeed("zenn", "Zenn トレンド", "https://zenn.dev/feed")

    /** 初期状態で登録しておくフィード（数件）。 */
    val initial: List<SampleNewsFeed> = listOf(nhk, itmedia, gigazine, traffic, hatena)

    /** 「サンプルから追加」に並べる候補。 */
    val extra: List<SampleNewsFeed> = listOf(yahoo, google, impress, ketai, zenn)

    val all: List<SampleNewsFeed> = initial + extra

    fun defaultFeeds(): List<NewsFeed> = initial.map { sample ->
        NewsFeed(
            id = "sample-${sample.key}",
            url = sample.url,
            title = sample.title,
            enabled = true
        )
    }

}

/**
 * RSS ニュースの設定（v2.0.0）。
 *
 * カードとテロップは独立して ON/OFF でき、両方 OFF にもできる（その場合は通信も控える）。
 * フィードは追加・削除・編集・個別 ON/OFF に対応する。
 */
data class NewsSettings(
    /** RSS ニュース機能全体の ON/OFF。 */
    val enabled: Boolean = true,
    /** ニュースカードを表示する。 */
    val cardsEnabled: Boolean = true,
    /** ニューステロップを表示する。 */
    val tickerEnabled: Boolean = true,
    /**
     * ニューステロップのスクロール速度（v2.0.1）。
     *
     * 1秒あたりに進む距離（dp/秒）。記事の件数や文字数には依存しない時間ベースの速度。
     * テロップの表示処理はこの値だけを見て位置を進める（フレームレートにも依存しない）。
     */
    val tickerSpeedDpPerSec: Int = DEFAULT_TICKER_SPEED,
    /** 自動更新の間隔。 */
    val refreshInterval: NewsRefreshInterval = NewsRefreshInterval.DEFAULT,
    /** カードに出す最大件数。 */
    val maxCards: Int = DEFAULT_MAX_CARDS,
    /** テロップに流す最大件数。 */
    val maxTickerItems: Int = DEFAULT_MAX_TICKER_ITEMS,
    /** 1つのフィードから保持する最大記事数。 */
    val maxArticlesPerFeed: Int = DEFAULT_MAX_ARTICLES_PER_FEED,
    /** カードに記事画像を表示する。 */
    val showCardImages: Boolean = true,
    /** カードに配信元と日時を表示する。 */
    val showCardSourceAndTime: Boolean = true,
    /** カードとテロップで同じ記事を重複させない（できるだけ別の記事を流す）。 */
    val avoidCardsTickerDuplicates: Boolean = true,
    /** 登録フィード。 */
    val feeds: List<NewsFeed> = SampleNewsFeeds.defaultFeeds()
) {
    val enabledFeeds: List<NewsFeed>
        get() = feeds.filter { it.enabled && NewsUrl.isValidFeedUrl(it.url) }

    /** 保存値が壊れていても範囲内に収めたテロップ速度（dp/秒）。 */
    val safeTickerSpeed: Int
        get() = tickerSpeedDpPerSec.coerceIn(MIN_TICKER_SPEED, MAX_TICKER_SPEED)

    /** 実際にニュースを取得する必要があるか。 */
    val needsFetch: Boolean
        get() = enabled && (cardsEnabled || tickerEnabled) && enabledFeeds.isNotEmpty()

    companion object {
        const val MAX_FEEDS = 30
        const val DEFAULT_MAX_CARDS = 5
        const val MIN_CARDS = 1
        const val MAX_CARDS = 10
        const val DEFAULT_MAX_TICKER_ITEMS = 8
        const val MIN_TICKER = 1
        const val MAX_TICKER = 20
        /** テロップのスクロール速度（dp/秒）の範囲と初期値（v2.0.1）。 */
        const val MIN_TICKER_SPEED = 10
        const val MAX_TICKER_SPEED = 150
        const val DEFAULT_TICKER_SPEED = 46
        const val TICKER_SPEED_STEP = 1
        const val DEFAULT_MAX_ARTICLES_PER_FEED = 20
        const val MIN_ARTICLES = 5
        const val MAX_ARTICLES = 50
    }
}

/**
 * [NewsSettings] の JSON 変換（v2.0.0）。
 *
 * 保存値が壊れていても既定値・空のフィード一覧へ安全に戻す。
 * フィードの URL は http / https のみ受け付け、重複は読み込み時に除く。
 */
object NewsSettingsCodec {
    private const val VERSION = 1

    fun encode(settings: NewsSettings): String {
        val root = JSONObject()
        root.put("version", VERSION)
        root.put("enabled", settings.enabled)
        root.put("cardsEnabled", settings.cardsEnabled)
        root.put("tickerEnabled", settings.tickerEnabled)
        root.put(
            "tickerSpeedDpPerSec",
            settings.tickerSpeedDpPerSec.coerceIn(NewsSettings.MIN_TICKER_SPEED, NewsSettings.MAX_TICKER_SPEED)
        )
        root.put("refreshIntervalMinutes", settings.refreshInterval.minutes)
        root.put("maxCards", settings.maxCards.coerceIn(NewsSettings.MIN_CARDS, NewsSettings.MAX_CARDS))
        root.put("maxTickerItems", settings.maxTickerItems.coerceIn(NewsSettings.MIN_TICKER, NewsSettings.MAX_TICKER))
        root.put(
            "maxArticlesPerFeed",
            settings.maxArticlesPerFeed.coerceIn(NewsSettings.MIN_ARTICLES, NewsSettings.MAX_ARTICLES)
        )
        root.put("showCardImages", settings.showCardImages)
        root.put("showCardSourceAndTime", settings.showCardSourceAndTime)
        root.put("avoidCardsTickerDuplicates", settings.avoidCardsTickerDuplicates)
        val feeds = JSONArray()
        settings.feeds.take(NewsSettings.MAX_FEEDS).forEach { feed ->
            feeds.put(JSONObject().apply {
                put("id", feed.id)
                put("url", feed.url.trim())
                put("title", feed.title.trim())
                put("enabled", feed.enabled)
            })
        }
        root.put("feeds", feeds)
        return root.toString()
    }

    /**
     * 保存された JSON を戻す。解釈できないときは null（呼び出し側で既定値へ）。
     * `feeds` キーが無い保存値だけはサンプルを補う。空配列は「全部削除した」として尊重する。
     */
    fun decode(raw: String?): NewsSettings? {
        if (raw.isNullOrBlank()) return null
        return try {
            val root = JSONObject(raw)
            val feeds = ArrayList<NewsFeed>()
            val seenIds = HashSet<String>()
            val seenUrls = HashSet<String>()
            val feedsArray = root.optJSONArray("feeds")
            if (feedsArray != null) {
                for (i in 0 until feedsArray.length()) {
                    if (feeds.size >= NewsSettings.MAX_FEEDS) break
                    val obj = feedsArray.optJSONObject(i) ?: continue
                    val url = obj.optString("url", "").trim()
                    if (!NewsUrl.isValidFeedUrl(url)) continue
                    val urlKey = url.lowercase(Locale.US)
                    if (!seenUrls.add(urlKey)) continue
                    var id = obj.optString("id", "").trim().take(64)
                    if (id.isEmpty() || id in seenIds) {
                        var n = 1
                        var generated = "feed-$n"
                        while (generated in seenIds) {
                            n++
                            generated = "feed-$n"
                        }
                        id = generated
                    }
                    seenIds.add(id)
                    val title = obj.optString("title", "").trim().take(80)
                    feeds.add(
                        NewsFeed(
                            id = id,
                            url = url,
                            title = title,
                            enabled = obj.optBoolean("enabled", true)
                        )
                    )
                }
            }
            NewsSettings(
                enabled = root.optBoolean("enabled", true),
                cardsEnabled = root.optBoolean("cardsEnabled", true),
                tickerEnabled = root.optBoolean("tickerEnabled", true),
                // v2.0.1: 速度のキーが無い v2.0.0 の保存値は初期値（46 dp/秒）として読み込む。
                tickerSpeedDpPerSec = root.optInt("tickerSpeedDpPerSec", NewsSettings.DEFAULT_TICKER_SPEED)
                    .coerceIn(NewsSettings.MIN_TICKER_SPEED, NewsSettings.MAX_TICKER_SPEED),
                refreshInterval = NewsRefreshInterval.fromMinutes(root.optInt("refreshIntervalMinutes", 30)),
                maxCards = root.optInt("maxCards", NewsSettings.DEFAULT_MAX_CARDS)
                    .coerceIn(NewsSettings.MIN_CARDS, NewsSettings.MAX_CARDS),
                maxTickerItems = root.optInt("maxTickerItems", NewsSettings.DEFAULT_MAX_TICKER_ITEMS)
                    .coerceIn(NewsSettings.MIN_TICKER, NewsSettings.MAX_TICKER),
                maxArticlesPerFeed = root.optInt(
                    "maxArticlesPerFeed",
                    NewsSettings.DEFAULT_MAX_ARTICLES_PER_FEED
                ).coerceIn(NewsSettings.MIN_ARTICLES, NewsSettings.MAX_ARTICLES),
                showCardImages = root.optBoolean("showCardImages", true),
                showCardSourceAndTime = root.optBoolean("showCardSourceAndTime", true),
                avoidCardsTickerDuplicates = root.optBoolean("avoidCardsTickerDuplicates", true),
                feeds = if (feedsArray == null) SampleNewsFeeds.defaultFeeds() else feeds
            )
        } catch (_: Throwable) {
            null
        }
    }
}
