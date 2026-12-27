package com.umeonigiri.chargescreensaver.ui.widgets

import com.umeonigiri.chargescreensaver.data.EffectiveWidget
import com.umeonigiri.chargescreensaver.data.NewsSettings
import com.umeonigiri.chargescreensaver.data.WidgetConfig
import com.umeonigiri.chargescreensaver.data.WidgetId
import com.umeonigiri.chargescreensaver.news.NewsArticle
import com.umeonigiri.chargescreensaver.news.NewsUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v2.3.10: 自由配置の合体（スタック）でニュースカードの下が切れる不具合の根本原因と修正の検証。
 *
 * 実機報告（2026-12-26 09:50）「配置のプレビューだと大きいのに実際に見ると下の方が削れて見えない」。
 * 実機スクリーンショットの計測から、ユーザーの横画面ニュースカードは
 * 幅100%・高さ110%・カードサイズ70%（基準幅46%）で、プレビュー時の枠は約149dp・中身は約135dp。
 * 実際の通常会画面では、起動直後にニュースが「ニュースを取得中…」の小さい枠（基準幅で約45dp）で
 * 計測され、記事が届いても枠が約75dpのまま固定されていた（中身は約135dp必要 → 下が切れる）。
 */
class StackNewsBaseHeightTest {

    private fun newsConfig(
        widthPercent: Float = 100f,
        heightPercent: Float = 110f,
        cardScalePercent: Float = 70f,
        fontScalePercent: Float = 100f
    ) = WidgetConfig(
        visible = true,
        fontScalePercent = fontScalePercent,
        widthPercent = widthPercent,
        heightPercent = heightPercent,
        cardScalePercent = cardScalePercent
    )

    private fun member(id: WidgetId, config: WidgetConfig) = EffectiveWidget(
        id = id,
        config = config,
        visible = true
    )

    private fun article(link: String, title: String = "見出し") = NewsArticle(
        id = link,
        title = title,
        link = link,
        source = "主要ニュース",
        publishedAtMs = 1L,
        imageUrl = null
    )

    // -------------------------------------------------- 実機の設定での枠の高さと中身の高さ

    @Test
    fun `実機の設定（横画面 幅100パーセント 高さ110パーセント カードサイズ70パーセント）の枠は149dp相当になる`() {
        val news = member(WidgetId.NEWS_CARDS, newsConfig())
        // 基準幅（横画面の既定 46% = 356dp 幅）で見出し2行の仮カードを測った自然な高さの例 89dp
        val base = 89
        val frame = stackFrameHeightPx(listOf(news), mapOf(WidgetId.NEWS_CARDS to base), landscape = true, capHeight = 4000)
        assertEquals("89 × (100/46) × 1.10 × 0.70 = 148.97 → 149", 149, frame)
    }

    @Test
    fun `取得中の小さい枠（45dp）のまま固定されると中身の描画高さ（135dp）を下回って下が切れる`() {
        val news = member(WidgetId.NEWS_CARDS, newsConfig())
        val realBase = 89      // 記事が届いたときの自然な高さ
        val loadingBase = 45   // 「ニュースを取得中…」の小さい枠の自然な高さ
        val staleFrame = stackFrameHeightPx(
            listOf(news), mapOf(WidgetId.NEWS_CARDS to loadingBase), landscape = true, capHeight = 4000
        )
        val contentHeight = stackMemberContentHeightPx(realBase, news, landscape = true)
        // 旧版（v2.3.9 まで）：取得中の高さで計測した枠のまま固定 → 中身より小さい
        assertEquals("45 × 1.6739 = 75", 75, staleFrame)
        assertEquals("89 × 0.70 × 2.1739 = 135", 135, contentHeight)
        assertTrue(
            "旧版は枠($staleFrame dp) < 中身($contentHeight dp) となり下が削れていた",
            staleFrame < contentHeight
        )
    }

    @Test
    fun `計測パスの仮カード（89dp）で測り直せば枠が中身以上になり切れない`() {
        val news = member(WidgetId.NEWS_CARDS, newsConfig())
        val measuredBase = 89
        val frame = stackFrameHeightPx(
            listOf(news), mapOf(WidgetId.NEWS_CARDS to measuredBase), landscape = true, capHeight = 4000
        )
        val contentHeight = stackMemberContentHeightPx(measuredBase, news, landscape = true)
        assertTrue("枠($frame dp) >= 中身($contentHeight dp)", frame >= contentHeight)
    }

    @Test
    fun `プレビュー（ニュース＋通知の合体）と通常表示（通知なしのニュース単独）で枠の高さが変わらない`() {
        val news = member(WidgetId.NEWS_CARDS, newsConfig())
        val notification = member(WidgetId.NOTIFICATION, WidgetConfig.DEFAULT.copy(widthPercent = 46f))
        val baseHeights = mapOf(WidgetId.NEWS_CARDS to 89, WidgetId.NOTIFICATION to 60)
        val previewFrame = stackFrameHeightPx(listOf(news, notification), baseHeights, landscape = true, capHeight = 4000)
        val normalFrame = stackFrameHeightPx(listOf(news), baseHeights, landscape = true, capHeight = 4000)
        assertEquals("小さい通知を合体していても枠はニュース基準の同じ高さ", normalFrame, previewFrame)
    }

    // -------------------------------------------------- 計測パスの入力（newsCardsDisplayArgs）

    @Test
    fun `計測パスは取得中でも記事ありでも仮カードを使い、取得中表示のままにしない`() {
        val loading = NewsUiState(cards = emptyList(), isLoading = true)
        val loadedOne = NewsUiState(cards = listOf(article("https://example.com/1")))
        val loadedTwo = NewsUiState(
            cards = listOf(article("https://example.com/1"), article("https://example.com/2"))
        )

        val argsLoading = newsCardsDisplayArgs(loading, measuringStackBase = true)
        val argsOne = newsCardsDisplayArgs(loadedOne, measuringStackBase = true)
        val argsTwo = newsCardsDisplayArgs(loadedTwo, measuringStackBase = true)

        for (args in listOf(argsLoading, argsOne, argsTwo)) {
            assertFalse("計測パスでは取得中表示にしない", args.isLoading)
            assertEquals("見出しの最低2行を確保して測る", 2, args.titleMinLines)
            assertTrue("仮カードで測る（記事0件でも空にしない）", args.articles.isNotEmpty())
        }
        assertEquals("記事が0〜1件なら同じ1件の仮カード", argsLoading.articles, argsOne.articles)
        assertEquals("記事が2件以上なら2件の仮カード（ドット行・前へ次へつき）", 2, argsTwo.articles.size)
    }

    @Test
    fun `通常表示（計測パスでない）は実際の記事と取得中表示をそのまま使う`() {
        val loading = NewsUiState(cards = emptyList(), isLoading = true)
        val argsLoading = newsCardsDisplayArgs(loading, measuringStackBase = false)
        assertTrue(argsLoading.articles.isEmpty())
        assertTrue(argsLoading.isLoading)
        assertEquals(1, argsLoading.titleMinLines)

        val cards = listOf(article("https://example.com/1"), article("https://example.com/2"))
        val argsLoaded = newsCardsDisplayArgs(NewsUiState(cards = cards), measuringStackBase = false)
        assertEquals(cards, argsLoaded.articles)
        assertFalse(argsLoaded.isLoading)
        assertEquals(1, argsLoaded.titleMinLines)
    }

    // -------------------------------------------------- 横展開：他のウィジェットでも枠 >= 中身

    @Test
    fun `既定幅のウィジェットは高さ設定が25〜400パーセントのどれでも枠が中身以上になる`() {
        for (id in listOf(WidgetId.CLOCK, WidgetId.BATTERY, WidgetId.CHARGING, WidgetId.MUSIC, WidgetId.LYRICS, WidgetId.NOTIFICATION)) {
            val baseline = com.umeonigiri.chargescreensaver.data.LayoutConfig.defaultWidthFor(id, landscape = true)
            for (h in listOf(25f, 50f, 100f, 150f, 300f, 400f)) {
                val m = member(
                    id,
                    WidgetConfig.DEFAULT.copy(widthPercent = baseline, heightPercent = h, cardScalePercent = 100f)
                )
                val frame = stackFrameHeightPx(listOf(m), mapOf(id to 100), landscape = true, capHeight = 4000)
                val content = stackMemberContentHeightPx(100, m, landscape = true)
                assertTrue("$id 高さ${h} は枠($frame) >= 中身($content)", frame >= content)
                if (h <= 350f) {
                    assertEquals("$id 高さ${h} は枠=中身（切れも余りもなし）", content, frame)
                }
            }
        }
    }

    @Test
    fun `幅を広げても高さが100パーセント以上なら枠が中身以上になる（同根の下切れが起きない）`() {
        for (id in listOf(WidgetId.CLOCK, WidgetId.BATTERY, WidgetId.CHARGING, WidgetId.MUSIC, WidgetId.LYRICS, WidgetId.NOTIFICATION, WidgetId.NEWS_CARDS)) {
            val baseline = com.umeonigiri.chargescreensaver.data.LayoutConfig.defaultWidthFor(id, landscape = true)
            for (w in listOf(baseline, baseline * 1.5f, 100f)) {
                for (h in listOf(100f, 110f, 150f, 200f)) {
                    val m = member(
                        id,
                        WidgetConfig.DEFAULT.copy(
                            widthPercent = w.coerceIn(15f, 100f),
                            heightPercent = h,
                            cardScalePercent = 70f
                        )
                    )
                    val frame = stackFrameHeightPx(listOf(m), mapOf(id to 89), landscape = true, capHeight = 4000)
                    val content = stackMemberContentHeightPx(89, m, landscape = true)
                    assertTrue(
                        "$id w=$w h=$h: 枠($frame) >= 中身($content)",
                        frame >= content
                    )
                }
            }
        }
    }

    @Test
    fun `v2_4_1 幅を広げたまま高さを100パーセント未満に絞っても枠は中身の高さを下回らない（縦潰れの根本修正）`() {
        // v2.4.1 の実機不具合（横向きで「ニュース」カードの記事本体行が 20dp ほどに潰れる）の設定:
        // 幅100%（基準幅46%→幅比2.174）・高さ45%・カードサイズ70%。
        // 中身は カードサイズ比 × 連動倍率（0.70 × (0.45 + (2.174 - 1)) = 1.137）倍で描かれるため
        // 自然な高さ 89dp のとき約101dp 必要。旧式の枠は 89 × 2.174 × 0.45 × 0.70 ≒ 61dp で
        // 記事本体が 20dp ほどしか見えなかった。
        val news = member(WidgetId.NEWS_CARDS, newsConfig(widthPercent = 100f, heightPercent = 45f, cardScalePercent = 70f))
        val frame = stackFrameHeightPx(listOf(news), mapOf(WidgetId.NEWS_CARDS to 89), landscape = true, capHeight = 4000)
        val content = stackMemberContentHeightPx(89, news, landscape = true)
        assertEquals("89 × 0.70 × (0.45 + 1.174) ≒ 101", 101, content)
        assertTrue("枠($frame) >= 中身($content): 記事本体が潰れずに収まる", frame >= content)
        assertEquals("縦潰れの設定では枠=中身（余りも切れもない）", content, frame)
    }

    @Test
    fun `v2_4_1 旧式の枠（61dp）では記事本体が潰れていたことを回帰として示す`() {
        val news = member(WidgetId.NEWS_CARDS, newsConfig(widthPercent = 100f, heightPercent = 45f, cardScalePercent = 70f))
        val w = stackMemberWidthRatio(news, landscape = true)
        val h = stackMemberHeightRatio(news)
        val cs = stackMemberCardScale(news)
        val oldFrame = (89 * w * h * cs).toInt()
        val content = stackMemberContentHeightPx(89, news, landscape = true)
        assertTrue("旧式の枠($oldFrame) < 中身($content)", oldFrame < content)
        val newFrame = stackFrameHeightPx(listOf(news), mapOf(WidgetId.NEWS_CARDS to 89), landscape = true, capHeight = 4000)
        assertTrue("新式の枠($newFrame) >= 中身($content)", newFrame >= content)
    }

    @Test
    fun `v2_4_1 幅と高さとカードサイズと向きの全組み合わせで枠が中身以上になる`() {
        val widths = listOf(15f, 30f, 46f, 70f, 100f)
        val heights = listOf(25f, 45f, 50f, 75f, 100f, 110f, 150f, 300f, 400f)
        val scales = listOf(25f, 50f, 70f, 100f, 150f, 300f)
        for (landscape in listOf(false, true)) {
            val baseline = com.umeonigiri.chargescreensaver.data.LayoutConfig.defaultWidthFor(WidgetId.NEWS_CARDS, landscape)
            for (w in widths) for (h in heights) for (cs in scales) {
                val m = member(
                    WidgetId.NEWS_CARDS,
                    WidgetConfig.DEFAULT.copy(
                        widthPercent = (w.coerceAtMost(100f)),
                        heightPercent = h,
                        cardScalePercent = cs
                    )
                )
                val base = 89
                val frame = stackFrameHeightPx(listOf(m), mapOf(WidgetId.NEWS_CARDS to base), landscape = landscape, capHeight = 100000)
                val content = stackMemberContentHeightPx(base, m, landscape = landscape)
                assertTrue(
                    "landscape=$landscape 幅比ベース$baseline w=$w h=$h cs=$cs: 枠($frame) >= 中身($content)",
                    frame >= content
                )
            }
        }
    }
}
