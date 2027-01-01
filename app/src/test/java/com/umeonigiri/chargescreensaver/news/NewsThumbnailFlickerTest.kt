package com.umeonigiri.chargescreensaver.news

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * v2.6.1: ニュースカードをスライドしたときの「画像が一瞬チカチカする」修正の再発防止テスト。
 *
 * 原因:
 *  - 隣のページはスライドを始めた瞬間に初めてコンポーズされ、サムネイルは
 *    produceState(initialValue = null) で null から始まっていた。キャッシュに画像が
 *    あっても最初のフレームはプレースホルダー（新聞アイコン）が見え、次のフレームで
 *    画像に差し替わっていた（＝チカ）。
 *  - 切り替え確定時は、ページのコンポジションが key 付けされていなかったため
 *    位置の枠で前の記事の状態が使い回され、前の記事の Bitmap が一瞬残ってから
 *    新しい画像へ差し替わっていた（＝チカ）。
 *
 * 直したあとは:
 *  - メモリキャッシュにある画像は [NewsImageLoader.cached] が待たずに（同期で）返すので、
 *    隣のページも切り替え直後のページも最初のフレームから画像を描ける。
 *  - 現在の記事が決まった時点で前後の記事のサムネイルを [NewsThumbPreload] が先読みする。
 *  - 各ページは記事のリンクで key 付けされ、切り替え確定でも同じコンポジションを引き継ぐ。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NewsThumbnailFlickerTest {

    private val urlA = "https://example.com/news/a.png"
    private val urlB = "https://example.com/news/b.png"
    private val urlC = "https://example.com/news/c.png"

    @Before
    fun setUp() {
        NewsImageLoader.clearForTest()
    }

    @After
    fun tearDown() {
        NewsImageLoader.clearForTest()
    }

    private fun bitmap(width: Int = 320, height: Int = 180): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        Canvas(bmp).drawColor(Color.rgb(20, 40, 80))
        return bmp
    }

    private fun article(
        index: Int,
        imageUrl: String? = null,
        link: String = "https://example.com/news/article-$index"
    ) = NewsArticle(
        id = "id-$index",
        title = "記事$index",
        link = link,
        source = "主要ニュース",
        publishedAtMs = 1L,
        imageUrl = imageUrl
    )

    // ------------------------------------------------------------ メモリキャッシュの即時取得

    @Test
    fun `メモリキャッシュにある画像は待たずにそのまま返る`() {
        NewsImageLoader.putForTest(urlA, bitmap(320, 180))

        val hit = NewsImageLoader.cached(urlA)
        assertNotNull("読み込み済みなら null を挟まずそのまま返す", hit)
        assertEquals(320, hit?.width)
        assertEquals(180, hit?.height)
    }

    @Test
    fun `未読み込みのURLや無効なURLはnullを返す`() {
        NewsImageLoader.putForTest(urlA, bitmap())
        assertNull("キャッシュに無い URL は null（プレースホルダーから始める）", NewsImageLoader.cached(urlB))
        assertNull(NewsImageLoader.cached(null))
        assertNull(NewsImageLoader.cached(""))
        assertNull(NewsImageLoader.cached("   "))
        assertNull("http / https 以外は対象外", NewsImageLoader.cached("ftp://example.com/a.png"))
        assertNull("URL でない文字列は対象外", NewsImageLoader.cached("not a url"))
    }

    @Test
    fun `URLの前後の空白は無視してキャッシュを引く`() {
        NewsImageLoader.putForTest(urlA, bitmap())
        assertNotNull(NewsImageLoader.cached("  $urlA  "))
    }

    @Test
    fun `キャッシュを空にすると未読み込みに戻る`() {
        NewsImageLoader.putForTest(urlA, bitmap())
        assertNotNull(NewsImageLoader.cached(urlA))
        NewsImageLoader.clearForTest()
        assertNull(NewsImageLoader.cached(urlA))
    }

    @Test
    fun `preloadは無効なURLをキャッシュせず慌てず終わる`() = runBlocking {
        NewsImageLoader.preload(null)
        NewsImageLoader.preload("")
        NewsImageLoader.preload("not a url")
        assertNull(NewsImageLoader.cached(urlA))
    }

    // ------------------------------------------------------------ 前後の記事の先読み対象

    @Test
    fun `先読みする隣の記事は次の記事と前の記事を重複なく指す`() {
        assertEquals(listOf(1, 4), NewsThumbPreload.neighborIndexes(0, 5))
        assertEquals(listOf(2, 0), NewsThumbPreload.neighborIndexes(1, 5))
        assertEquals("記事が2件なら次の記事と前の記事は同じ", listOf(1), NewsThumbPreload.neighborIndexes(0, 2))
        assertEquals("記事が1件なら隣が無い", emptyList<Int>(), NewsThumbPreload.neighborIndexes(0, 1))
        assertEquals(emptyList<Int>(), NewsThumbPreload.neighborIndexes(0, 0))
    }

    @Test
    fun `先読みする画像URLは隣の記事のものだけを返す`() {
        val articles = listOf(
            article(0, imageUrl = "https://example.com/news/0.png"),
            article(1, imageUrl = "https://example.com/news/1.png"),
            article(2, imageUrl = "https://example.com/news/2.png"),
            article(3, imageUrl = "https://example.com/news/3.png")
        )
        // 1番目を見ているときは、次の記事（2番目）と前の記事（0番目）を先読みする。
        assertEquals(
            listOf("https://example.com/news/1.png", "https://example.com/news/3.png"),
            NewsThumbPreload.imageUrls(articles, 0)
        )
    }

    @Test
    fun `画像の無い記事や空のURLは先読みから除く`() {
        val articles = listOf(
            article(0, imageUrl = null),
            article(1, imageUrl = "  "),
            article(2, imageUrl = null)
        )
        assertEquals(emptyList<String>(), NewsThumbPreload.imageUrls(articles, 1))
    }

    @Test
    fun `前後の記事の画像URLが同じなら1回だけ先読みする`() {
        val articles = listOf(
            article(0, imageUrl = urlA),
            article(1, imageUrl = urlB),
            article(2, imageUrl = urlA)
        )
        assertEquals(listOf(urlB, urlA), NewsThumbPreload.imageUrls(articles, 0))
        // 0番目と2番目が同じ URL でも、重複は1つにまとめる。
        assertEquals(listOf(urlA), NewsThumbPreload.imageUrls(articles, 1))
    }

    @Test
    fun `記事が1件以下なら先読みしない`() {
        assertEquals(emptyList<String>(), NewsThumbPreload.imageUrls(emptyList(), 0))
        assertEquals(emptyList<String>(), NewsThumbPreload.imageUrls(listOf(article(0, imageUrl = urlA)), 0))
    }

    @Test
    fun `先読み対象のリンクはすべて記事の順番どおりに存在する`() {
        val articles = List(5) { i -> article(i, imageUrl = "https://example.com/news/$i.png") }
        for (current in articles.indices) {
            val urls = NewsThumbPreload.imageUrls(articles, current)
            assertTrue("現在の記事自身の画像は先読みしない", urls.none { it == "https://example.com/news/$current.png" })
            assertEquals("前後の2件（記事が2件以上なら）", 2, urls.size)
        }
    }
}
