package com.umeonigiri.chargescreensaver.ui.widgets

import com.umeonigiri.chargescreensaver.data.EffectiveWidget
import com.umeonigiri.chargescreensaver.data.NewsSettings
import com.umeonigiri.chargescreensaver.data.WidgetConfig
import com.umeonigiri.chargescreensaver.data.WidgetId
import com.umeonigiri.chargescreensaver.data.WidgetSizingMigration
import com.umeonigiri.chargescreensaver.news.NewsArticle
import com.umeonigiri.chargescreensaver.news.NewsUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * 自由配置の合体（スタック）でニュースカードの下が切れる不具合の根本原因と修正の検証、
 * および v2.4.4 の「縦横リサイズ独立化」の回帰テスト。
 *
 * v2.3.10: 実機報告（2026-12-26 09:50）「配置のプレビューだと大きいのに実際に見ると下の方が削れて見えない」。
 * v2.4.1: 横向きニュースの縦潰れ（幅100%・高さ45%・カードサイズ70%で枠61dp < 中身101dp）を修正。
 * v2.4.4: 中身の連動倍率を「枠が基準より小さいときだけ縮める」倍率 (min(1, 幅比, 高さ比)) にし、
 *   枠の高さを「基準高さ × 高さ比 × カードサイズ比」に変更。幅ドラッグで高さが変わらず、
 *   高さドラッグで幅が変わらない。既存の保存済み設定（version 6 以下）は
 *   [WidgetSizingMigration] で同じ見た目になる値へ読み替える。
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

    /** v2.4.3 までの保存済み設定を、v2.4.4 の同じ見た目になる設定へ移行する。 */
    private fun migrated(
        id: WidgetId,
        cfg: WidgetConfig,
        landscape: Boolean,
        stacked: Boolean = true
    ): WidgetConfig = WidgetSizingMigration.migrate(
        cfg,
        WidgetSizingMigration.baselineFor(id, landscape),
        stacked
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
    fun `旧設定（横画面 幅100パーセント 高さ110パーセント カードサイズ70パーセント）は移行後も枠149dp相当のまま`() {
        // v2.4.3 までの実機設定。旧方式の枠 = 89 × (100/46 × 1.10) × 0.70 = 148.97 → 149dp。
        val legacy = member(WidgetId.NEWS_CARDS, newsConfig())
        val migratedMember = member(
            WidgetId.NEWS_CARDS,
            migrated(WidgetId.NEWS_CARDS, legacy.config, landscape = true)
        )
        // 移行後: 高さは 110% のまま、カードサイズが 70% → 約 152.2% になる。
        assertEquals(110f, migratedMember.config.heightPercent, 0.01f)
        assertEquals(152.17f, migratedMember.config.cardScalePercent, 0.05f)
        // 幅は変えない。
        assertEquals(100f, migratedMember.config.widthPercent, 0.001f)

        val base = 89
        val frame = stackFrameHeightPx(
            listOf(migratedMember), mapOf(WidgetId.NEWS_CARDS to base), landscape = true, capHeight = 4000
        )
        val content = stackMemberContentHeightPx(base, migratedMember, landscape = true)
        assertEquals("移行後も旧方式と同じ149dp", 149, frame)
        assertEquals("中身は 89 × 1.522 × min(1, 2.174, 1.10) ≒ 135dp", 135, content)
        assertTrue("枠($frame) >= 中身($content) で切れない", frame >= content)
    }

    @Test
    fun `旧方式で取得中の小さい枠（45dp）のまま固定されると中身の描画高さを下回る回帰`() {
        // v2.3.10 で直した不具合の記録（旧方式の式で確認する）。
        val news = member(WidgetId.NEWS_CARDS, newsConfig())
        val w = stackMemberWidthRatio(news, landscape = true)
        val h = stackMemberHeightRatio(news)
        val cs = stackMemberCardScale(news)
        val legacyLink = WidgetSizingMigration.legacyLink(w, h)
        val staleFrame = (45 * cs * maxOf(w * h, legacyLink)).toInt() // 旧方式: 45 × 0.70 × 2.391 = 75
        val realContent = (89 * cs * legacyLink).toInt()               // 旧方式: 89 × 0.70 × 2.174 = 135
        assertEquals("旧方式の小さい枠は 75dp", 75, staleFrame)
        assertEquals("中身は 135dp 必要", 135, realContent)
        assertTrue("旧方式は枠($staleFrame) < 中身($realContent)", staleFrame < realContent)
    }

    @Test
    fun `計測パスの仮カード（89dp）で測った移行後設定は枠が中身以上になり切れない`() {
        val news = member(WidgetId.NEWS_CARDS, migrated(WidgetId.NEWS_CARDS, newsConfig(), landscape = true))
        val measuredBase = 89
        val frame = stackFrameHeightPx(
            listOf(news), mapOf(WidgetId.NEWS_CARDS to measuredBase), landscape = true, capHeight = 4000
        )
        val content = stackMemberContentHeightPx(measuredBase, news, landscape = true)
        assertTrue("枠($frame) >= 中身($content)", frame >= content)
    }

    @Test
    fun `プレビュー（ニュース＋通知の合体）と通常表示（通知なしのニュース単独）で枠の高さが変わらない`() {
        val news = member(WidgetId.NEWS_CARDS, migrated(WidgetId.NEWS_CARDS, newsConfig(), landscape = true))
        val notification = member(
            WidgetId.NOTIFICATION,
            migrated(
                WidgetId.NOTIFICATION,
                WidgetConfig.DEFAULT.copy(widthPercent = 46f),
                landscape = true
            )
        )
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

    // -------------------------------------------------- v2.4.4 縦横リサイズ独立化

    @Test
    fun `横リサイズ（幅だけ変更）では枠の高さと中身の高さが変わらない`() {
        for (landscape in listOf(false, true)) {
            val baseline = WidgetSizingMigration.baselineFor(WidgetId.NEWS_CARDS, landscape)
            // 高さ 100%・カードサイズ 100% のカードの幅だけを変える。
            val widths = listOf(baseline, baseline * 1.2f, baseline * 1.5f, 100f)
                .map { it.coerceIn(15f, 100f) }
                .distinct()
            val heights = ArrayList<Int>()
            val contents = ArrayList<Int>()
            for (w in widths) {
                val m = member(WidgetId.NEWS_CARDS, WidgetConfig.DEFAULT.copy(widthPercent = w))
                heights.add(stackFrameHeightPx(listOf(m), mapOf(WidgetId.NEWS_CARDS to 89), landscape, 100000))
                contents.add(stackMemberContentHeightPx(89, m, landscape))
            }
            assertEquals("landscape=$landscape 幅を変えても枠の高さは一定", 1, heights.distinct().size)
            assertEquals("landscape=$landscape 幅を変えても中身の高さは一定", 1, contents.distinct().size)
            // 幅そのものは変わる。
            val w0 = member(WidgetId.NEWS_CARDS, WidgetConfig.DEFAULT.copy(widthPercent = widths.first()))
            val w1 = member(WidgetId.NEWS_CARDS, WidgetConfig.DEFAULT.copy(widthPercent = widths.last()))
            assertTrue(
                "幅は広がる",
                stackFrameWidthPx(listOf(w1), 1000) > stackFrameWidthPx(listOf(w0), 1000)
            )
        }
    }

    @Test
    fun `縦リサイズ（高さだけ変更）では枠の幅も中身の大きさも変わらない`() {
        for (landscape in listOf(false, true)) {
            val baseline = WidgetSizingMigration.baselineFor(WidgetId.NEWS_CARDS, landscape)
            val widths = ArrayList<Int>()
            val links = ArrayList<Float>()
            val heights = ArrayList<Int>()
            for (hp in listOf(100f, 120f, 150f, 250f, 400f)) {
                val m = member(
                    WidgetId.NEWS_CARDS,
                    WidgetConfig.DEFAULT.copy(widthPercent = baseline, heightPercent = hp)
                )
                widths.add(stackFrameWidthPx(listOf(m), 1000))
                links.add(stackMemberContentLinkScale(m, landscape))
                heights.add(stackFrameHeightPx(listOf(m), mapOf(WidgetId.NEWS_CARDS to 89), landscape, 100000))
            }
            assertEquals("landscape=$landscape 高さを変えても枠の幅は一定", 1, widths.distinct().size)
            assertEquals("landscape=$landscape 高さを変えても中身の連動倍率は一定（縦で横が大きくならない）", 1, links.distinct().size)
            assertTrue("高さは伸びる", heights.last() > heights.first())
        }
    }

    @Test
    fun `単体カードでも横リサイズで枠の高さが変わらず縦リサイズで枠の幅が変わらない`() {
        // 単体カードの式（ScreensaverWidgetCard と同じ）: 中身 = cs × link、枠の高さ = cs × h
        for (landscape in listOf(false, true)) {
            val baseline = WidgetSizingMigration.baselineFor(WidgetId.CLOCK, landscape)
            val heights = listOf(baseline, baseline * 1.3f, 100f).map { it.coerceIn(15f, 100f) }.distinct()
                .map { w ->
                    val cfg = WidgetConfig.DEFAULT.copy(widthPercent = w, heightPercent = 100f, cardScalePercent = 100f)
                    // 枠の高さは高さ比とカードサイズだけで決まる（幅に依存しない）。
                    cfg.heightScale * cfg.cardScale
                }
            assertEquals("landscape=$landscape 単体: 幅を変えても枠の高さは一定", 1, heights.distinct().size)

            val links = listOf(100f, 120f, 150f, 300f).map { hp ->
                val cfg = WidgetConfig.DEFAULT.copy(widthPercent = baseline, heightPercent = hp, cardScalePercent = 100f)
                WidgetSizingMigration.newLook(cfg, baseline).contentScale
            }
            assertEquals("landscape=$landscape 単体: 高さを変えても中身の倍率は一定", 1, links.distinct().size)
        }
    }

    @Test
    fun `移行後の既定幅のウィジェットは高さ設定が25〜400パーセントのどれでも枠が中身以上になる`() {
        for (id in listOf(WidgetId.CLOCK, WidgetId.BATTERY, WidgetId.CHARGING, WidgetId.MUSIC, WidgetId.LYRICS, WidgetId.NOTIFICATION)) {
            val baseline = WidgetSizingMigration.baselineFor(id, landscape = true)
            for (h in listOf(25f, 50f, 100f, 150f, 300f, 400f)) {
                val legacy = WidgetConfig.DEFAULT.copy(widthPercent = baseline, heightPercent = h, cardScalePercent = 100f)
                val m = member(id, migrated(id, legacy, landscape = true))
                val frame = stackFrameHeightPx(listOf(m), mapOf(id to 100), landscape = true, capHeight = 100000)
                val content = stackMemberContentHeightPx(100, m, landscape = true)
                assertTrue("$id 高さ${h} は枠($frame) >= 中身($content)", frame >= content)
            }
        }
    }

    @Test
    fun `v2_4_1 幅を広げたまま高さを100パーセント未満に絞った旧設定を移行しても潰れない`() {
        // v2.4.1 の実機不具合の旧設定: 横向き 幅100%（幅比2.174）・高さ45%・カードサイズ70%。
        val legacy = newsConfig(widthPercent = 100f, heightPercent = 45f, cardScalePercent = 70f)
        val migratedCfg = migrated(WidgetId.NEWS_CARDS, legacy, landscape = true)
        // 移行後: 高さ 100%・カードサイズ約113.7%（幅比の分をカードサイズへ移した）。
        assertEquals(100f, migratedCfg.heightPercent, 0.01f)
        assertEquals(113.7f, migratedCfg.cardScalePercent, 0.1f)
        val news = member(WidgetId.NEWS_CARDS, migratedCfg)
        val frame = stackFrameHeightPx(listOf(news), mapOf(WidgetId.NEWS_CARDS to 89), landscape = true, capHeight = 4000)
        val content = stackMemberContentHeightPx(89, news, landscape = true)
        assertEquals("移行後も v2.4.1 の修正後と同じ約101dp", 101, frame)
        assertEquals("中身も約101dp", 101, content)
        assertTrue("枠($frame) >= 中身($content): 記事本体が潰れずに収まる", frame >= content)
        assertEquals("枠=中身（余りも切れもない）", content, frame)
    }

    @Test
    fun `v2_4_1 旧式の枠（61dp）では記事本体が潰れていたことを回帰として示す`() {
        val news = member(WidgetId.NEWS_CARDS, newsConfig(widthPercent = 100f, heightPercent = 45f, cardScalePercent = 70f))
        val cs = stackMemberCardScale(news)
        val oldFrame = (89 * 2.174f * 0.45f * cs).toInt() // 旧式: 61dp
        val oldContent = (89 * cs * WidgetSizingMigration.legacyLink(2.174f, 0.45f)).toInt() // 旧方式の中身: 101dp
        assertTrue("旧式の枠($oldFrame) < 中身($oldContent)", oldFrame < oldContent)

        val migratedNews = member(WidgetId.NEWS_CARDS, migrated(WidgetId.NEWS_CARDS, news.config, landscape = true))
        val newFrame = stackFrameHeightPx(listOf(migratedNews), mapOf(WidgetId.NEWS_CARDS to 89), landscape = true, capHeight = 4000)
        val newContent = stackMemberContentHeightPx(89, migratedNews, landscape = true)
        assertTrue("移行後の枠($newFrame) >= 中身($newContent)", newFrame >= newContent)
        assertEquals("旧方式の中身の高さを保つ", oldContent, newContent)
    }

    @Test
    fun `v2_4_1 幅と高さとカードサイズと向きの全組み合わせで移行後も枠が中身以上になる`() {
        val widths = listOf(15f, 30f, 46f, 70f, 100f)
        val heights = listOf(25f, 45f, 50f, 75f, 100f, 110f, 150f, 300f, 400f)
        val scales = listOf(25f, 50f, 70f, 100f, 150f, 300f)
        for (landscape in listOf(false, true)) {
            for (w in widths) for (h in heights) for (cs in scales) {
                val legacy = WidgetConfig.DEFAULT.copy(
                    widthPercent = w.coerceAtMost(100f),
                    heightPercent = h,
                    cardScalePercent = cs
                )
                // 旧方式の枠 >= 中身（v2.4.1 の保証）だったので、見た目を保つ移行後も同じ関係になる。
                val oldLook = WidgetSizingMigration.legacyLookForStackMember(
                    legacy, WidgetSizingMigration.baselineFor(WidgetId.NEWS_CARDS, landscape)
                )
                if (oldLook.frameHeightScale + 1e-3f < oldLook.contentScale) continue
                val m = member(WidgetId.NEWS_CARDS, migrated(WidgetId.NEWS_CARDS, legacy, landscape))
                val frame = stackFrameHeightPx(listOf(m), mapOf(WidgetId.NEWS_CARDS to 89), landscape = landscape, capHeight = 100000)
                val content = stackMemberContentHeightPx(89, m, landscape = landscape)
                assertTrue(
                    "landscape=$landscape w=$w h=$h cs=$cs: 枠($frame) >= 中身($content)",
                    frame >= content
                )
                // 旧方式の見た目（中身の倍率）を保っている（極端なクランプ領域を除く）。
                val newLook = WidgetSizingMigration.newLook(m.config, WidgetSizingMigration.baselineFor(WidgetId.NEWS_CARDS, landscape))
                if (m.config.cardScalePercent < 299.9f && m.config.heightPercent < 399.9f && m.config.heightPercent > 25.1f) {
                    assertTrue(
                        "landscape=$landscape w=$w h=$h cs=$cs: 中身の倍率が保たれる old=${oldLook.contentScale} new=${newLook.contentScale}",
                        abs(oldLook.contentScale - newLook.contentScale) <= 0.02f * oldLook.contentScale.coerceAtLeast(1f)
                    )
                    assertTrue(
                        "landscape=$landscape w=$w h=$h cs=$cs: 枠の高さが保たれる old=${oldLook.frameHeightScale} new=${newLook.frameHeightScale}",
                        abs(oldLook.frameHeightScale - newLook.frameHeightScale) <= 0.02f * oldLook.frameHeightScale.coerceAtLeast(1f)
                    )
                }
            }
        }
    }
}
