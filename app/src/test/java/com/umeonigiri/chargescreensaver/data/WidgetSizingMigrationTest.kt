package com.umeonigiri.chargescreensaver.data

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * v2.4.4: カードの縦横リサイズ独立化に伴うサイズ設定の移行（[WidgetSizingMigration]）と
 * レイアウト JSON（version 7）のテスト。
 */
class WidgetSizingMigrationTest {

    private fun cfg(
        widthPercent: Float = 100f,
        heightPercent: Float = 100f,
        cardScalePercent: Float = 100f,
        fontScalePercent: Float = 100f
    ) = WidgetConfig(
        visible = true,
        fontScalePercent = fontScalePercent,
        widthPercent = widthPercent,
        heightPercent = heightPercent,
        cardScalePercent = cardScalePercent
    )

    // -------------------------------------------------- 旧方式の式（v2.4.3 まで）

    @Test
    fun `旧contentLinkScaleは両方1以上なら大きい方の比を返す`() {
        assertEquals(1.5f, WidgetSizingMigration.legacyContentLinkScale(1.5f, 1f), 1e-4f)
        assertEquals(2.0f, WidgetSizingMigration.legacyContentLinkScale(1.5f, 2.0f), 1e-4f)
        assertEquals(1.624f, WidgetSizingMigration.legacyContentLinkScale(2.174f, 0.45f), 1e-3f)
    }

    @Test
    fun `新contentLinkScaleは拡大しない_縮小は小さい方の比に合わせる`() {
        assertEquals(1f, WidgetConfig.contentLinkScale(1f, 1f), 1e-4f)
        assertEquals(1f, WidgetConfig.contentLinkScale(1.5f, 1f), 1e-4f)
        assertEquals(1f, WidgetConfig.contentLinkScale(1f, 2f), 1e-4f)
        assertEquals(1f, WidgetConfig.contentLinkScale(2f, 3f), 1e-4f)
        assertEquals(0.5f, WidgetConfig.contentLinkScale(0.5f, 1f), 1e-4f)
        assertEquals(0.5f, WidgetConfig.contentLinkScale(1f, 0.5f), 1e-4f)
        assertEquals(0.3f, WidgetConfig.contentLinkScale(0.3f, 0.7f), 1e-4f)
        assertEquals(0.5f, WidgetConfig.contentLinkScale(0.5f, 2f), 1e-4f)
    }

    // -------------------------------------------------- 代表的な設定の移行値

    @Test
    fun `既定設定（向き別の既定幅_高さ100_カードサイズ100）はそのまま`() {
        for (landscape in listOf(false, true)) {
            for (id in listOf(WidgetId.CLOCK, WidgetId.NEWS_CARDS, WidgetId.MUSIC, WidgetId.NOTIFICATION)) {
                val baseline = WidgetSizingMigration.baselineFor(id, landscape)
                val c = cfg(widthPercent = baseline, heightPercent = 100f, cardScalePercent = 100f)
                val m = WidgetSizingMigration.migrate(c, baseline, stacked = false)
                assertEquals("$id landscape=$landscape", c, m)
                val s = WidgetSizingMigration.migrate(c, baseline, stacked = true)
                assertEquals("$id landscape=$landscape stack", c, s)
            }
        }
    }

    @Test
    fun `幅が基準未満の単体カードはそのまま（すでに新しい式と同じ見た目）`() {
        for (id in listOf(WidgetId.CLOCK, WidgetId.NEWS_CARDS, WidgetId.MUSIC, WidgetId.NOTIFICATION)) {
            val baseline = WidgetSizingMigration.baselineFor(id, false)
            for (w in listOf(25f, 50f, 80f)) for (h in listOf(40f, 100f, 150f, 300f)) for (cs in listOf(50f, 100f, 150f)) {
                val c = cfg(widthPercent = w, heightPercent = h, cardScalePercent = cs)
                if (w >= baseline) continue
                val m = WidgetSizingMigration.migrate(c, baseline, stacked = false)
                assertEquals("$id w=$w h=$h cs=$cs は単体では移行不要", c, m)
            }
        }
    }

    @Test
    fun `横向きニュースの実機設定（スタック内_幅100_高さ110_カードサイズ70）は高さ110_カードサイズ152へ移行`() {
        val c = cfg(widthPercent = 100f, heightPercent = 110f, cardScalePercent = 70f)
        val baseline = WidgetSizingMigration.baselineFor(WidgetId.NEWS_CARDS, landscape = true)
        val m = WidgetSizingMigration.migrate(c, baseline, stacked = true)
        assertEquals("幅はそのまま", 100f, m.widthPercent, 0.001f)
        assertEquals("高さは110%のまま", 110f, m.heightPercent, 0.01f)
        assertEquals("カードサイズが 70% × (100/46) = 152.17% へ", 152.17f, m.cardScalePercent, 0.05f)
        // 旧方式の見た目と一致。
        val old = WidgetSizingMigration.legacyLookForStackMember(c, baseline)
        val new = WidgetSizingMigration.newLook(m, baseline)
        assertEquals(old.contentScale, new.contentScale, 1e-3f)
        assertEquals(old.frameHeightScale, new.frameHeightScale, 1e-3f)
    }

    @Test
    fun `横向きニュースの縦潰れ設定（スタック内_幅100_高さ45_カードサイズ70）は高さ100_カードサイズ113_7へ移行`() {
        val c = cfg(widthPercent = 100f, heightPercent = 45f, cardScalePercent = 70f)
        val baseline = WidgetSizingMigration.baselineFor(WidgetId.NEWS_CARDS, landscape = true)
        val m = WidgetSizingMigration.migrate(c, baseline, stacked = true)
        assertEquals(100f, m.heightPercent, 0.01f)
        assertEquals(113.7f, m.cardScalePercent, 0.1f)
        val old = WidgetSizingMigration.legacyLookForStackMember(c, baseline)
        val new = WidgetSizingMigration.newLook(m, baseline)
        assertEquals(old.contentScale, new.contentScale, 1e-3f)
        assertEquals(old.frameHeightScale, new.frameHeightScale, 1e-3f)
    }

    @Test
    fun `縦画面の高さだけ伸ばした設定は高さ100_カードサイズ拡大へ移行される`() {
        val c = cfg(widthPercent = 100f, heightPercent = 150f, cardScalePercent = 100f)
        val baseline = WidgetSizingMigration.baselineFor(WidgetId.CLOCK, landscape = false)
        val m = WidgetSizingMigration.migrate(c, baseline, stacked = false)
        assertEquals(100f, m.heightPercent, 0.01f)
        assertEquals(150f, m.cardScalePercent, 0.05f)
    }

    @Test
    fun `スタック内で幅が基準未満のカードは旧式の枠の高さに合わせて高さが移行される`() {
        // 縦画面の時計: 幅50%（幅比0.5）・高さ150%。旧スタック枠 = cs × max(w×h=0.75, link=0.5) = 0.75。
        val c = cfg(widthPercent = 50f, heightPercent = 150f, cardScalePercent = 100f)
        val baseline = WidgetSizingMigration.baselineFor(WidgetId.CLOCK, landscape = false)
        val m = WidgetSizingMigration.migrate(c, baseline, stacked = true)
        assertEquals(100f, m.cardScalePercent, 0.05f)
        assertEquals(75f, m.heightPercent, 0.05f)
        val old = WidgetSizingMigration.legacyLookForStackMember(c, baseline)
        val new = WidgetSizingMigration.newLook(m, baseline)
        assertEquals(old.contentScale, new.contentScale, 1e-3f)
        assertEquals(old.frameHeightScale, new.frameHeightScale, 1e-3f)
    }

    // -------------------------------------------------- 全組み合わせでの見た目保存

    @Test
    fun `単体カードは幅と高さとカードサイズと向きと種類の全組み合わせで旧方式と同じ見た目へ移行される`() {
        assertGrid(view = "単体", stacked = false)
    }

    @Test
    fun `スタック内カードも幅と高さとカードサイズと向きと種類の全組み合わせで旧方式と同じ見た目へ移行される`() {
        assertGrid(view = "スタック", stacked = true)
    }

    private fun assertGrid(view: String, stacked: Boolean) {
        val ids = listOf(
            WidgetId.CLOCK, WidgetId.BATTERY, WidgetId.CHARGING, WidgetId.MUSIC,
            WidgetId.LYRICS, WidgetId.NEWS_CARDS, WidgetId.NEWS_TICKER, WidgetId.NOTIFICATION
        )
        val widths = listOf(15f, 30f, 46f, 70f, 100f)
        val heights = listOf(25f, 45f, 70f, 100f, 110f, 150f, 250f, 400f)
        val scales = listOf(25f, 50f, 70f, 100f, 150f, 250f, 300f)
        var checked = 0
        var clamped = 0
        for (landscape in listOf(false, true)) {
            for (id in ids) {
                val baseline = WidgetSizingMigration.baselineFor(id, landscape)
                for (w in widths) for (h in heights) for (cs in scales) {
                    val c = cfg(widthPercent = w, heightPercent = h, cardScalePercent = cs)
                    val m = WidgetSizingMigration.migrate(c, baseline, stacked)
                    val old = if (stacked) {
                        WidgetSizingMigration.legacyLookForStackMember(c, baseline)
                    } else {
                        WidgetSizingMigration.legacyLookForSingle(c, baseline)
                    }
                    val new = WidgetSizingMigration.newLook(m, baseline)
                    checked++
                    val hitClamp = m.cardScalePercent >= 299.99f || m.cardScalePercent <= 25.01f ||
                        m.heightPercent >= 399.99f || m.heightPercent <= 25.01f
                    if (hitClamp) {
                        clamped++
                        // クランプ領域でも「枠 >= 中身」は保つ（中身が切れない）。
                        assertTrue(
                            "$view $id land=$landscape w=$w h=$h cs=$cs: 枠 ${new.frameHeightScale} >= 中身 ${new.contentScale}",
                            new.frameHeightScale + 1e-3f >= new.contentScale
                        )
                    } else {
                        assertTrue(
                            "$view $id land=$landscape w=$w h=$h cs=$cs: 中身の倍率 old=${old.contentScale} new=${new.contentScale}",
                            abs(old.contentScale - new.contentScale) <= 0.01f * old.contentScale.coerceAtLeast(0.3f)
                        )
                        assertTrue(
                            "$view $id land=$landscape w=$w h=$h cs=$cs: 枠の高さ old=${old.frameHeightScale} new=${new.frameHeightScale}",
                            abs(old.frameHeightScale - new.frameHeightScale) <= 0.01f * old.frameHeightScale.coerceAtLeast(0.3f)
                        )
                    }
                    // 幅は変えない。
                    assertEquals(c.widthPercent, m.widthPercent, 1e-4f)
                    // 新しい式でも枠の高さは常に中身以上（切れない）。
                    assertTrue(
                        "$view $id land=$landscape w=$w h=$h cs=$cs: 枠 >= 中身",
                        new.frameHeightScale + 1e-3f >= new.contentScale
                    )
                }
            }
        }
        assertTrue("十分な組み合わせを検査した ($checked, clamped=$clamped)", checked > 1000)
    }

    @Test
    fun `移行後の設定をエンコードして再読み込みしても二重に移行されない`() {
        val ids = listOf(WidgetId.CLOCK, WidgetId.NEWS_CARDS, WidgetId.NOTIFICATION)
        for (landscape in listOf(false, true)) for (id in ids) {
            val baseline = WidgetSizingMigration.baselineFor(id, landscape)
            for (w in listOf(30f, 46f, 100f)) for (h in listOf(45f, 110f, 200f)) for (cs in listOf(50f, 70f, 100f)) {
                val c = cfg(widthPercent = w, heightPercent = h, cardScalePercent = cs)
                val once = WidgetSizingMigration.migrate(c, baseline, stacked = false)
                val layout = LayoutConfig(
                    preset = LayoutPreset.CUSTOM,
                    widgets = mapOf(id to once),
                    landscapeWidgets = mapOf(id to once)
                )
                val decoded = LayoutConfigCodec.decode(LayoutConfigCodec.encode(layout))!!
                assertEquals("$id land=$landscape w=$w h=$h cs=$cs", once, decoded.widgets.getValue(id))
                assertEquals("$id land=$landscape w=$w h=$h cs=$cs", once, decoded.landscapeWidgets.getValue(id))
            }
        }
    }

    // -------------------------------------------------- レイアウト JSON（version 7）

    private fun legacyLayoutJson(version: Int = 6): String = JSONObject().apply {
        put("version", version)
        put("preset", "CUSTOM")
        put("freePlacement", true)
        put(
            "widgets",
            JSONObject().apply {
                put(
                    "CLOCK",
                    JSONObject().apply {
                        put("visible", true)
                        put("widthPercent", 100.0)
                        put("heightPercent", 150.0)
                        put("cardScalePercent", 100.0)
                    }
                )
                put(
                    "NOTIFICATION",
                    JSONObject().apply {
                        put("visible", true)
                        put("widthPercent", 50.0)
                        put("heightPercent", 100.0)
                        put("cardScalePercent", 100.0)
                    }
                )
            }
        )
        put(
            "landscapeWidgets",
            JSONObject().apply {
                put(
                    "NEWS_CARDS",
                    JSONObject().apply {
                        put("visible", true)
                        put("widthPercent", 100.0)
                        put("heightPercent", 110.0)
                        put("cardScalePercent", 70.0)
                    }
                )
                put(
                    "NOTIFICATION",
                    JSONObject().apply {
                        put("visible", true)
                        put("widthPercent", 46.0)
                        put("heightPercent", 100.0)
                        put("cardScalePercent", 100.0)
                    }
                )
            }
        )
        put(
            "landscapeStacks",
            JSONArray().apply {
                put(
                    JSONObject().apply {
                        put("id", "s1")
                        put("members", JSONArray().apply { put("NEWS_CARDS"); put("NOTIFICATION") })
                        put("positionXPercent", 50)
                        put("positionYPercent", 30)
                    }
                )
            }
        )
    }.toString()

    @Test
    fun `version6のレイアウトJSONは読み込み時に新しいサイズの意味へ移行される`() {
        val layout = LayoutConfigCodec.decode(legacyLayoutJson(6))
        assertNotNull(layout)
        val clock = layout!!.widgets.getValue(WidgetId.CLOCK)
        assertEquals("縦画面時計: 高さ150% → 高さ100%・カードサイズ150%", 100f, clock.heightPercent, 0.01f)
        assertEquals(150f, clock.cardScalePercent, 0.05f)
        val portraitNotif = layout.widgets.getValue(WidgetId.NOTIFICATION)
        assertEquals("縦画面通知 幅50% はそのまま", 50f, portraitNotif.widthPercent, 0.001f)
        assertEquals(100f, portraitNotif.heightPercent, 0.01f)
        assertEquals(100f, portraitNotif.cardScalePercent, 0.01f)

        val news = layout.landscapeWidgets.getValue(WidgetId.NEWS_CARDS)
        assertEquals("横画面ニュース（スタック内）: 高さ110%・カードサイズ152.17%", 110f, news.heightPercent, 0.01f)
        assertEquals(152.17f, news.cardScalePercent, 0.05f)
        assertEquals(100f, news.widthPercent, 0.001f)
        val landscapeNotif = layout.landscapeWidgets.getValue(WidgetId.NOTIFICATION)
        assertEquals("横画面通知（スタック内・幅46%=基準）はそのまま", 100f, landscapeNotif.heightPercent, 0.01f)
        assertEquals(100f, landscapeNotif.cardScalePercent, 0.05f)
    }

    @Test
    fun `移行後のレイアウトを保存_再読み込みしても二重に移行されない`() {
        val first = LayoutConfigCodec.decode(legacyLayoutJson(6))!!
        val encoded = LayoutConfigCodec.encode(first)
        assertTrue("保存は version 7", encoded.contains("\"version\":7"))
        val second = LayoutConfigCodec.decode(encoded)!!
        assertEquals(first.widgets.getValue(WidgetId.CLOCK), second.widgets.getValue(WidgetId.CLOCK))
        assertEquals(first.landscapeWidgets.getValue(WidgetId.NEWS_CARDS), second.landscapeWidgets.getValue(WidgetId.NEWS_CARDS))
        assertEquals(152.17f, second.landscapeWidgets.getValue(WidgetId.NEWS_CARDS).cardScalePercent, 0.05f)
    }

    @Test
    fun `version7のレイアウトJSONはサイズを移行しない`() {
        val fresh = LayoutConfig(
            preset = LayoutPreset.CUSTOM,
            freePlacement = true,
            widgets = mapOf(WidgetId.CLOCK to cfg(widthPercent = 100f, heightPercent = 120f, cardScalePercent = 100f))
        )
        val decoded = LayoutConfigCodec.decode(LayoutConfigCodec.encode(fresh))
        assertNotNull(decoded)
        val clock = decoded!!.widgets.getValue(WidgetId.CLOCK)
        assertEquals("version 7 の 高さ120% はそのまま（枠だけ高くなる）", 120f, clock.heightPercent, 0.01f)
        assertEquals(100f, clock.cardScalePercent, 0.01f)
    }

    @Test
    fun `スタックに入っていないウィジェットは単体カードの式で移行される`() {
        val widgets = mapOf(
            WidgetId.NEWS_CARDS to cfg(widthPercent = 100f, heightPercent = 110f, cardScalePercent = 70f),
            WidgetId.CLOCK to cfg(widthPercent = 100f, heightPercent = 150f, cardScalePercent = 100f)
        )
        val stack = listOf(WidgetStack(id = "s1", members = listOf(WidgetId.NEWS_CARDS, WidgetId.NOTIFICATION)))
        val migrated = WidgetSizingMigration.migrateWidgetMap(widgets, stack, landscape = true)
        val news = migrated.getValue(WidgetId.NEWS_CARDS)
        // スタック内: 高さ110%・カードサイズ152.17%
        assertEquals(110f, news.heightPercent, 0.01f)
        assertEquals(152.17f, news.cardScalePercent, 0.05f)
        val clock = migrated.getValue(WidgetId.CLOCK)
        // 単体カードの式で移行されている（元の設定と新しい設定の見た目が同じ）。
        val baseline = WidgetSizingMigration.baselineFor(WidgetId.CLOCK, true)
        val old = WidgetSizingMigration.legacyLookForSingle(widgets.getValue(WidgetId.CLOCK), baseline)
        val new = WidgetSizingMigration.newLook(clock, baseline)
        assertEquals(old.contentScale, new.contentScale, 1e-3f)
        assertEquals(old.frameHeightScale, new.frameHeightScale, 1e-3f)
        // 横画面の時計 幅100%（幅比2.174）・高さ150%: カードサイズに幅比が乗り、高さは100%へ。
        assertEquals(217.39f, clock.cardScalePercent, 0.1f)
        assertEquals(100f, clock.heightPercent, 0.01f)
    }
}
