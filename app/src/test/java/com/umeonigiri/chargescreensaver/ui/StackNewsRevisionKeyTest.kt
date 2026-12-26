package com.umeonigiri.chargescreensaver.ui

import com.umeonigiri.chargescreensaver.data.NewsSettings
import com.umeonigiri.chargescreensaver.news.NewsArticle
import com.umeonigiri.chargescreensaver.news.NewsUiState
import com.umeonigiri.chargescreensaver.notifications.NotificationCard
import com.umeonigiri.chargescreensaver.ui.widgets.newsStackMeasurementArticles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v2.3.10: 自由配置の合体（スタック）でニュースカードの下が切れる不具合の再発防止テスト。
 *
 * 原因: スタックの基準サイズ計測（StackBaseKey.contentRevision）が通知の変化しか見ていなかったため、
 * 起動直後にニュースが「ニュースを取得中…」の小さい枠で測られると、記事が届いても枠が
 * 小さいまま固定され、カードが潰れて下（見出しの下・配信元/日時）が切れていた。
 *
 *  - 計測パスの仮記事（newsStackMeasurementArticles）は実データの有無に左右されない
 *  - ニュースの高さを決める状態（表示・画像・配信元/日時・2件以上か）が変わったらキーが変わる
 *  - 取得中かどうか・見出しの文字そのものではキーが変わらない（取得のたびに揺れない）
 *  - 充電情報の構成もキーに含まれる
 */
class StackNewsRevisionKeyTest {

    private fun article(title: String = "見出し", link: String = "https://example.com/a") = NewsArticle(
        id = link,
        title = title,
        link = link,
        source = "主要ニュース",
        publishedAtMs = 1L,
        imageUrl = null
    )

    private fun card(id: Long = 1L, body: String = "こんにちは") = NotificationCard(
        id = id,
        packageName = "com.example.chat",
        appName = "Chat",
        sender = "太郎",
        body = body,
        showBody = true,
        postedAtMs = 1L
    )

    // ------------------------------------------------------------ 計測用の仮記事

    @Test
    fun `計測用の仮記事は記事が0件でも1件でも同じ1件を返す`() {
        val forEmpty = newsStackMeasurementArticles(0)
        val forOne = newsStackMeasurementArticles(1)
        assertEquals(1, forEmpty.size)
        assertEquals(1, forOne.size)
        assertEquals(forEmpty, forOne)
        assertTrue("見出しは長い（2行を想定）", forEmpty[0].title.length >= 30)
        assertTrue("配信元は空にしない（配信元・日時の行を測る）", forEmpty[0].source.isNotBlank())
        assertEquals("計測中に画像を取りに行かない", null, forEmpty[0].imageUrl)
    }

    @Test
    fun `計測用の仮記事は記事が2件以上なら2件（前へ次へボタンとドット行つき）`() {
        val two = newsStackMeasurementArticles(2)
        val many = newsStackMeasurementArticles(10)
        assertEquals(2, two.size)
        assertEquals(2, many.size)
        assertNotEquals("同じ内容で別の記事として扱う", two[0].link, two[1].link)
        assertEquals(two, newsStackMeasurementArticles(3))
    }

    // ------------------------------------------------------------ newsStackRevisionKey

    @Test
    fun `取得中かどうかだけではキーが変わらない（取得のたびに再計測しない）`() {
        val settings = NewsSettings()
        val loading = NewsUiState(cards = emptyList(), isLoading = true)
        val idle = NewsUiState(cards = emptyList(), isLoading = false)
        assertEquals(
            newsStackRevisionKey(loading, settings),
            newsStackRevisionKey(idle, settings)
        )
    }

    @Test
    fun `取得中から記事が2件以上に変わったらキーが変わる（記事が届いたら枠を測り直す）`() {
        val settings = NewsSettings()
        val loading = NewsUiState(cards = emptyList(), isLoading = true)
        val loaded = NewsUiState(cards = listOf(article(link = "https://example.com/1"), article(link = "https://example.com/2")))
        assertNotEquals(
            newsStackRevisionKey(loading, settings),
            newsStackRevisionKey(loaded, settings)
        )
    }

    @Test
    fun `記事が1件と2件以上でキーが変わるが2件と10件は同じ`() {
        val settings = NewsSettings()
        fun state(count: Int) = NewsUiState(
            cards = List(count) { article(link = "https://example.com/$it") }
        )
        assertNotEquals(
            newsStackRevisionKey(state(1), settings),
            newsStackRevisionKey(state(2), settings)
        )
        assertEquals(
            newsStackRevisionKey(state(2), settings),
            newsStackRevisionKey(state(10), settings)
        )
    }

    @Test
    fun `見出しの文字が変わってもキーは変わらない（計測は常に仮カードなので揺れない）`() {
        val settings = NewsSettings()
        val a = NewsUiState(cards = listOf(article(title = "短い見出し", link = "https://example.com/1")))
        val b = NewsUiState(cards = listOf(article(title = "とても長い見出しが2行に折り返す記事のタイトルです", link = "https://example.com/2")))
        assertEquals(
            newsStackRevisionKey(a, settings),
            newsStackRevisionKey(b, settings)
        )
    }

    @Test
    fun `画像や配信元と日時の表示設定を変えるとキーが変わる（高さが変わるため）`() {
        val news = NewsUiState(cards = listOf(article(link = "https://example.com/1"), article(link = "https://example.com/2")))
        assertEquals(
            newsStackRevisionKey(news, NewsSettings(showCardImages = true)),
            newsStackRevisionKey(news, NewsSettings(showCardImages = true))
        )
        assertNotEquals(
            newsStackRevisionKey(news, NewsSettings(showCardImages = true)),
            newsStackRevisionKey(news, NewsSettings(showCardImages = false))
        )
        assertNotEquals(
            newsStackRevisionKey(news, NewsSettings(showCardSourceAndTime = true)),
            newsStackRevisionKey(news, NewsSettings(showCardSourceAndTime = false))
        )
        assertNotEquals(
            newsStackRevisionKey(news, NewsSettings(cardsEnabled = true)),
            newsStackRevisionKey(news, NewsSettings(cardsEnabled = false))
        )
    }

    // ------------------------------------------------------------ stackContentRevisionKey

    @Test
    fun `統合キーは通知とニュースと充電情報の変化に反応する`() {
        val settings = NewsSettings()
        val news = NewsUiState(cards = listOf(article(link = "https://example.com/1"), article(link = "https://example.com/2")))
        val base = stackContentRevisionKey(
            notifications = listOf(card()),
            heldCount = 0,
            dummyShown = false,
            news = news,
            newsSettings = settings,
            chargingKey = "1|5|1"
        )
        // 通知が変わると変わる
        assertNotEquals(
            base,
            stackContentRevisionKey(
                notifications = listOf(card(body = "とても長い本文に変わって折り返しが増える")),
                heldCount = 0,
                dummyShown = false,
                news = news,
                newsSettings = settings,
                chargingKey = "1|5|1"
            )
        )
        // ニュースの状態が変わると変わる
        assertNotEquals(
            base,
            stackContentRevisionKey(
                notifications = listOf(card()),
                heldCount = 0,
                dummyShown = false,
                news = NewsUiState(cards = emptyList(), isLoading = true),
                newsSettings = settings,
                chargingKey = "1|5|1"
            )
        )
        // 充電情報のセル構成が変わると変わる
        assertNotEquals(
            base,
            stackContentRevisionKey(
                notifications = listOf(card()),
                heldCount = 0,
                dummyShown = false,
                news = news,
                newsSettings = settings,
                chargingKey = "0|3|1"
            )
        )
        // 同じ入力なら同じ
        assertEquals(
            base,
            stackContentRevisionKey(
                notifications = listOf(card()),
                heldCount = 0,
                dummyShown = false,
                news = news,
                newsSettings = settings,
                chargingKey = "1|5|1"
            )
        )
    }
}
