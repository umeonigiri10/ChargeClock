package com.umeonigiri.chargescreensaver.ui.widgets

import com.umeonigiri.chargescreensaver.data.LayoutConfig
import com.umeonigiri.chargescreensaver.data.WidgetConfig
import com.umeonigiri.chargescreensaver.data.WidgetId
import com.umeonigiri.chargescreensaver.data.WidgetRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v2.4.5 の回帰テスト。
 *
 * 1. 単体カードの枠（WidgetHeightScale）が中身の自然な高さより高くなったとき、
 *    カード背景（Surface / Box.background）を枠いっぱいに広げる指定（fillFrame）になること。
 *    v2.4.4 までは枠だけが高くなり、カード本体は自然な高さのまま取り残されていた
 *    （実機報告 2026-12-28 08:40「大きさを編集してもそれに合わせてカードの大きさが変わってない 枠だけ大きくなってる」）。
 * 2. ドラッグ配置編集の重なり順（[FreeCanvasZOrder]）。選択中カード・選択枠・リサイズハンドル・
 *    移動バーが最前面で、他スタックの切替チップより手前でタッチを受け取ること、
 *    選択中スタック自身の切替チップは自分のカードより上に保つこと
 *    （実機報告「下のニュースカードのやつと被ってて操作できないな」「最前面にだしてくれたらいいな」）。
 */
class WidgetFrameFillZOrderTest {

    // -------------------------------------------------- 単体カードの枠と中身

    /** ScreensaverWidgetCard の NONE パスと同じ手順で枠と中身の高さ（基準高さ = 100）を出す。 */
    private fun singleCardHeights(
        widthRatio: Float,
        heightRatio: Float,
        cardScale: Float = 1f,
        baseHeight: Float = 100f
    ): Triple<Float, Float, Float> {
        // returns (contentHeight, frameHeight, frameHeightScale)
        val link = singleCardContentLinkScale(widthRatio, heightRatio)
        val frameScale = singleCardFrameHeightScale(heightRatio, link)
        val content = baseHeight * cardScale * link
        val frame = content * frameScale
        return Triple(content, frame, frameScale)
    }

    @Test
    fun `実機の縦画面で高さ150パーセントにすると枠が中身より高くなりカード背景を広げる指定になる`() {
        // 実機動画（2026-12-28 08:40）の充電情報カード相当: 横画面の既定幅 46% に対して幅 38%（幅比 0.826）・高さ 150%。
        val w = 38f / 46f
        val (content, frame, frameScale) = singleCardHeights(w, 1.5f, cardScale = 1f)
        // 中身は幅比で少し縮む（0.826 倍）。
        assertEquals(82.6f, content, 0.1f)
        // 枠は 基準高さ × 高さ比 = 150（幅比に依存しない）。v2.4.4 までと同じ枠の大きさ。
        assertEquals(150f, frame, 0.1f)
        assertEquals(1.5f / w, frameScale, 0.01f)
        assertTrue(
            "枠(150) > 中身(82.6) なのでカード背景を枠いっぱいに広げる（fillFrame = true）",
            singleCardFrameIsTallerThanContent(frameScale)
        )
    }

    @Test
    fun `高さ100パーセント以下では枠と中身が同じ高さでfillFrameはfalse`() {
        for (h in listOf(0.25f, 0.4f, 0.5f, 0.75f, 1.0f)) {
            val (content, frame, frameScale) = singleCardHeights(1f, h)
            assertEquals("高さ${h}の枠は中身ちょうど", content, frame, 0.01f)
            assertFalse(
                "高さ${h}では余白がないので広げる必要なし",
                singleCardFrameIsTallerThanContent(frameScale)
            )
        }
    }

    @Test
    fun `高さを伸ばしても中身の倍率と枠の幅は変わらず高さだけ伸びる`() {
        val baselineWidthRatio = 1f
        val links = ArrayList<Float>()
        val frames = ArrayList<Float>()
        val fills = ArrayList<Boolean>()
        for (hp in listOf(1.0f, 1.25f, 1.5f, 2.5f, 4.0f)) {
            val link = singleCardContentLinkScale(baselineWidthRatio, hp)
            val frameScale = singleCardFrameHeightScale(hp, link)
            val (_, frame, _) = singleCardHeights(baselineWidthRatio, hp)
            links.add(link)
            frames.add(frame)
            fills.add(singleCardFrameIsTallerThanContent(frameScale))
        }
        assertEquals("高さを変えても中身の連動倍率は一定（縦で横が大きくならない）", 1, links.distinct().size)
        assertEquals("中身の倍率は 1.0 のまま", 1f, links.first(), 0.001f)
        assertEquals("高さ100%の枠は中身と同じ", 100f, frames.first(), 0.01f)
        assertEquals("高さ400%の枠は 400", 400f, frames.last(), 0.01f)
        assertEquals("100% は広げない", false, fills.first())
        assertEquals("100% を超えたら広げる", listOf(true, true, true, true), fills.drop(1))
    }

    @Test
    fun `幅を変えても枠の高さは変わらず高さ比だけで決まる`() {
        // 10分の1 dp に丸めて比較する（幅比の掛け算で生じる浮動小数の誤差を除く）。
        val heights = ArrayList<Float>()
        for (wp in listOf(15f, 30f, 46f, 70f, 100f)) {
            val w = wp / 46f
            val (_, frame, _) = singleCardHeights(w, 1.5f, cardScale = 1.37f, baseHeight = 100f)
            heights.add((frame * 10f).toInt() / 10f)
        }
        assertEquals("幅を変えても枠の高さは一定", 1, heights.distinct().size)
        assertEquals("枠の高さ = 基準 × 高さ比 × カードサイズ = 100 × 1.5 × 1.37", 205.5f, heights.first(), 0.2f)
    }

    @Test
    fun `幅と高さとカードサイズの全組み合わせで枠は中身以上で余りがあるときだけfillFrame`() {
        val widths = listOf(15f, 25f, 46f, 70f, 100f)
        val heightPercents = listOf(25f, 45f, 50f, 75f, 100f, 110f, 150f, 300f, 400f)
        val scales = listOf(25f, 50f, 70f, 100f, 150f, 300f)
        for (baseline in listOf(46f, 96f, 100f)) {
            for (wp in widths) {
                val w = wp / baseline
                for (hp in heightPercents) {
                    val h = hp / 100f
                    for (cs in scales) {
                        val link = singleCardContentLinkScale(w, h)
                        val frameScale = singleCardFrameHeightScale(h, link)
                        val (content, frame, _) = singleCardHeights(w, h, cs / 100f)
                        val fill = singleCardFrameIsTallerThanContent(frameScale)
                        assertTrue(
                            "幅${wp}/${baseline} 高さ${hp} サイズ${cs}: 枠($frame) >= 中身($content)",
                            frame >= content - 0.01f
                        )
                        if (frame > content + 0.05f) {
                            assertTrue(
                                "幅${wp}/${baseline} 高さ${hp} サイズ${cs}: 余りがあるので fillFrame",
                                fill
                            )
                        } else {
                            assertFalse(
                                "幅${wp}/${baseline} 高さ${hp} サイズ${cs}: 余りがなければ fillFrame にしない",
                                fill
                            )
                        }
                        // v2.4.6: 高さ枠の倍率はもう 20 倍で頭打ちにならない。
                        //   枠の高さは 基準 × 高さ比 × カードサイズ（幅比・カードサイズの全範囲で一致）。
                        assertTrue(
                            "幅${wp}/${baseline} 高さ${hp}: 枠の倍率($frameScale) は上限 ${MAX_FRAME_HEIGHT_SCALE} 以内",
                            frameScale <= MAX_FRAME_HEIGHT_SCALE + 0.0001f
                        )
                        assertEquals(
                            "幅${wp}/${baseline} 高さ${hp} サイズ${cs}: 枠の高さは指定どおり 基準×高さ比×カードサイズ",
                            100f * (cs / 100f) * h,
                            frame,
                            0.3f
                        )
                        assertTrue(
                            "幅${wp}/${baseline} 高さ${hp} サイズ${cs}: 枠の高さが指定と一致する",
                            singleCardFrameHeightMatchesSpec(100f, h, cs / 100f, link, frameScale)
                        )
                    }
                }
            }
        }
    }

    // -------------------------------------------------- v2.4.6 高さ補正の上限（レビュー指摘 3）

    @Test
    fun `幅15パーセント高さ400パーセントの境界でも枠は400パーセントで頭打ちにならない`() {
        // レビュー指摘の例: 幅15%（基準幅100%）・高さ400% → 連動倍率0.15、必要な高さ倍率は約26.67倍。
        val w = 15f / 100f
        val h = 4f
        val link = singleCardContentLinkScale(w, h)
        assertEquals(0.15f, link, 0.0001f)
        val frameScale = singleCardFrameHeightScale(h, link)
        assertEquals("26.67 倍（20 倍で頭打ちしない）", 4f / 0.15f, frameScale, 0.01f)
        val (content, frame, _) = singleCardHeights(w, h)
        assertEquals("中身は 15% に縮む", 15f, content, 0.01f)
        assertEquals("枠は指定どおり 400%（300% 相当で止まらない）", 400f, frame, 0.05f)
        assertEquals(MAX_FRAME_HEIGHT_SCALE, 4f / 0.15f, 0.01f)
        assertTrue(singleCardFrameIsTallerThanContent(frameScale))
        assertTrue(singleCardFrameHeightMatchesSpec(100f, h, 1f, link, frameScale))
    }

    @Test
    fun `横画面の基準幅46パーセントでも幅15パーセント高さ400パーセントの枠は400パーセントになる`() {
        val w = 15f / 46f
        val h = 4f
        val link = singleCardContentLinkScale(w, h)
        val frameScale = singleCardFrameHeightScale(h, link)
        val frame = 100f * link * frameScale
        assertEquals(400f, frame, 0.05f)
        assertTrue(frameScale < MAX_FRAME_HEIGHT_SCALE)
    }

    @Test
    fun `全ウィジェット種別の縦横と最大設定でも枠は常に指定どおりの高さになる`() {
        // 幅・高さ・カードサイズの端から端まで（最小・最大を含む）を、向き別の既定幅で確認する。
        for (id in listOf(
            WidgetId.CLOCK, WidgetId.BATTERY, WidgetId.CHARGING, WidgetId.MUSIC,
            WidgetId.LYRICS, WidgetId.NEWS_CARDS, WidgetId.NEWS_TICKER, WidgetId.NOTIFICATION
        )) {
            val caps = WidgetRegistry.capabilities(id)
            for (landscape in listOf(false, true)) {
                val baseline = LayoutConfig.defaultWidthFor(id, landscape).coerceAtLeast(1f)
                for (wp in listOf(15f, 100f)) {
                    for (hp in listOf(25f, 100f, 400f)) {
                        for (cs in listOf(25f, 100f, 300f)) {
                            val w = if (caps.canAdjustWidth) (wp / baseline).coerceIn(0.05f, 8f) else 1f
                            val h = if (caps.canAdjustHeight) hp / 100f else 1f
                            val link = singleCardContentLinkScale(w, h)
                            val frameScale = singleCardFrameHeightScale(h, link)
                            val cardScale = if (caps.canAdjustCardScale) cs / 100f else 1f
                            val frame = 100f * cardScale * link * frameScale
                            assertEquals(
                                "$id landscape=$landscape wp=$wp hp=$hp cs=$cs: 枠の高さ",
                                100f * cardScale * h,
                                frame,
                                0.5f
                            )
                            assertTrue(
                                "$id landscape=$landscape wp=$wp hp=$hp cs=$cs: 上限内",
                                frameScale <= MAX_FRAME_HEIGHT_SCALE + 0.0001f
                            )
                        }
                    }
                }
            }
        }
    }

    @Test
    fun `通知カードの独立描画の高さ式も15パーセント400パーセントで指定どおりになる`() {
        // ScreensaverNotificationCard は contentLinkScale + linkedHeightFrameScale を使う。
        val w = 15f / 100f
        val h = 4f
        val linkBase = WidgetConfig.contentLinkScale(w, h)
        val link = if (w < 1f) {
            minOf(linkBase, w.coerceAtLeast(WidgetConfig.MIN_CONTENT_LINK_SCALE))
        } else {
            linkBase
        }
        assertEquals(0.15f, link, 0.0001f)
        val frameScale = linkedHeightFrameScale(h, link)
        assertEquals(4f / 0.15f, frameScale, 0.01f)
        assertEquals(400f, 100f * link * frameScale, 0.05f)
    }

    @Test
    fun `壊れた高さ倍率は等倍扱いで極端な値にならない`() {
        assertEquals(1f, linkedHeightFrameScale(Float.NaN, 0.5f), 0f)
        assertEquals(1f, linkedHeightFrameScale(4f, Float.NaN), 0f)
        assertEquals(1f, linkedHeightFrameScale(4f, 0f), 0f)
        assertEquals(1f, linkedHeightFrameScale(0.5f, 0.5f), 0f)
        assertEquals(MAX_FRAME_HEIGHT_SCALE, linkedHeightFrameScale(4f, 0.15f), 0.01f)
        // それ以上に小さい連動倍率を渡されても上限を超えない。
        assertEquals(MAX_FRAME_HEIGHT_SCALE, linkedHeightFrameScale(4f, 0.01f), 0.001f)
    }

    // -------------------------------------------------- 重なり順（zIndex）

    @Test
    fun `重なり順の基本関係_通常カードよりチップが上で選択中カードがチップより上`() {
        assertTrue(FreeCanvasZOrder.CARD < FreeCanvasZOrder.STACK_CHIPS_BEHIND)
        assertTrue(FreeCanvasZOrder.STACK_CHIPS_BEHIND < FreeCanvasZOrder.SELECTED_CARD)
        assertTrue(FreeCanvasZOrder.SELECTED_CARD < FreeCanvasZOrder.SELECTED_STACK_CHIPS)
        assertTrue(FreeCanvasZOrder.SELECTED_STACK_CHIPS < FreeCanvasZOrder.GUIDE)
        assertTrue(FreeCanvasZOrder.GUIDE < FreeCanvasZOrder.PANEL)
        assertTrue(FreeCanvasZOrder.PANEL < FreeCanvasZOrder.SHEET)
    }

    @Test
    fun `選択中の充電情報カードは下のニューススタックの切替チップより手前でタッチを受け取る`() {
        // 動画の状況: 充電情報（単体カード）を選択中、下のニュース＋通知スタックは非選択。
        val selectedCardZ = FreeCanvasZOrder.cardZIndex(selected = true, dragging = false)
        val otherStackChipsZ = FreeCanvasZOrder.stackChipsZIndex(stackSelected = false)
        assertTrue(
            "選択中カード($selectedCardZ) > 他スタックのチップ($otherStackChipsZ)",
            selectedCardZ > otherStackChipsZ
        )
        // ハンドルは選択中カード本体の子なので同じ zIndex。チップより手前で当たる。
        val draggingCardZ = FreeCanvasZOrder.cardZIndex(selected = false, dragging = true)
        assertEquals("ドラッグ中も最前面", selectedCardZ, draggingCardZ, 0f)
    }

    @Test
    fun `選択中スタック自身の切替チップは自分のカードより上に保ち操作できる`() {
        val selectedStackZ = FreeCanvasZOrder.cardZIndex(selected = true, dragging = false)
        val ownChipsZ = FreeCanvasZOrder.stackChipsZIndex(stackSelected = true)
        assertTrue("自分のチップ($ownChipsZ) > 自分のカード($selectedStackZ)", ownChipsZ > selectedStackZ)
    }

    @Test
    fun `非選択のカードとスタックは同じ重なり順のまま宣言順を保つ`() {
        assertEquals(FreeCanvasZOrder.CARD, FreeCanvasZOrder.cardZIndex(false, false), 0f)
        // 非選択スタックのチップは通常カードより上（従来どおり見えて押せる）。
        assertTrue(
            FreeCanvasZOrder.stackChipsZIndex(false) > FreeCanvasZOrder.cardZIndex(false, false)
        )
    }

    @Test
    fun `ガイドやクイックパネルや設定シートは選択中カードよりさらに手前`() {
        val selectedCardZ = FreeCanvasZOrder.cardZIndex(true, false)
        val selectedStackChipsZ = FreeCanvasZOrder.stackChipsZIndex(true)
        assertTrue(FreeCanvasZOrder.GUIDE > selectedCardZ)
        assertTrue(FreeCanvasZOrder.PANEL > selectedCardZ)
        assertTrue(FreeCanvasZOrder.PANEL > selectedStackChipsZ)
        assertTrue(FreeCanvasZOrder.SHEET > selectedStackChipsZ)
    }
}
