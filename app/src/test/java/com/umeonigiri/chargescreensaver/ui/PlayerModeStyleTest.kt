package com.umeonigiri.chargescreensaver.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.7.0: プレーヤーモードの寸法・計算のユニットテスト。
 *
 *  - ジャケットは中身の幅の84%と、残りの高さの両方に収まる（326dpで頭打ち）
 *  - 再生中は1.0倍、一時停止中は0.94倍
 *  - 通知スロットは実測したカード1枚＋わずかな余白。見出しはスクロールで1→2→3と進む
 *  - タブ・通知の文言、時刻、シークの移動量
 */
class PlayerModeStyleTest {

    @Test
    fun `the artwork takes eighty four percent of the content width`() {
        // 幅360dpなら 302.4dp（高さに余裕があるとき）
        assertEquals(302.4f, PlayerModeStyle.artSizeDp(360f, 900f), 0.01f)
        // 幅400dpなら 336dp だが、326dp で頭打ち
        assertEquals(PlayerModeStyle.ART_MAX_DP, PlayerModeStyle.artSizeDp(400f, 1200f), 0.01f)
    }

    @Test
    fun `the artwork shrinks to fit a short screen`() {
        val expected = 500f - PlayerModeStyle.CHROME_BELOW_ART_DP
        assertEquals(expected, PlayerModeStyle.artSizeDp(360f, 500f), 0.01f)
        assertTrue(expected < 360f * PlayerModeStyle.ART_WIDTH_RATIO)
    }

    @Test
    fun `the artwork never goes below the minimum or beyond the width`() {
        // 極端に低い画面でも 96dp は確保する
        assertEquals(PlayerModeStyle.ART_MIN_DP, PlayerModeStyle.artSizeDp(360f, 200f), 0.01f)
        // 幅そのものは超えない
        val narrow = PlayerModeStyle.artSizeDp(80f, 900f)
        assertTrue("幅80dpを超えない: $narrow", narrow <= 80f)
    }

    @Test
    fun `broken screen sizes fall back to the minimum`() {
        assertEquals(PlayerModeStyle.ART_MIN_DP, PlayerModeStyle.artSizeDp(0f, 0f), 0.01f)
        assertEquals(PlayerModeStyle.ART_MIN_DP, PlayerModeStyle.artSizeDp(Float.NaN, Float.NaN), 0.01f)
    }

    // ---------------------------------------------------------------- v1.9.8: 通知なし時の最大化

    @Test
    fun `without notifications the portrait artwork grows`() {
        val withCards = PlayerModeStyle.artSizeDp(360f, 700f)
        val withoutCards = PlayerModeStyle.artSizeDp(360f, 700f, hasNotifications = false)
        assertTrue(
            "通知が無いときのほうが大きい: $withCards → $withoutCards",
            withoutCards > withCards
        )
        // 幅の余白も詰める（84% → 94%）
        assertEquals(360f * PlayerModeStyle.ART_WIDTH_RATIO_FILLED, withoutCards, 0.01f)
    }

    @Test
    fun `the filled artwork keeps a wider cap but still fits the width`() {
        // 幅が広い端末でも上限を超えない
        assertEquals(
            PlayerModeStyle.ART_MAX_FILLED_DP,
            PlayerModeStyle.artSizeDp(500f, 1200f, hasNotifications = false),
            0.01f
        )
        assertTrue(
            "幅そのものは超えない",
            PlayerModeStyle.artSizeDp(200f, 1200f, hasNotifications = false) <= 200f
        )
        // 通知があるときは従来どおりの上限
        assertEquals(PlayerModeStyle.ART_MAX_DP, PlayerModeStyle.artSizeDp(500f, 1200f), 0.01f)
    }

    @Test
    fun `the filled artwork gives the notification area back to the jacket`() {
        // 通知エリア（見出し＋カード1枚＋余白）ぶん、背の高い画面でジャケットが伸びる
        val withCards = PlayerModeStyle.artSizeDp(280f, 640f)
        val withoutCards = PlayerModeStyle.artSizeDp(280f, 640f, hasNotifications = false)
        val byHeight = 640f - (PlayerModeStyle.CHROME_BELOW_ART_DP -
            PlayerModeStyle.NOTIFICATION_AREA_HEIGHT_DP -
            PlayerModeStyle.NOTIFICATION_TOP_GAP_DP)
        assertEquals(
            "通知エリアのぶんだけ下が詰まる",
            minOf(280f * PlayerModeStyle.ART_WIDTH_RATIO_FILLED, byHeight),
            withoutCards,
            0.01f
        )
        assertTrue(withoutCards > withCards)
        assertTrue(
            "通知エリアは見出し＋カード1枚ぶん",
            PlayerModeStyle.NOTIFICATION_AREA_HEIGHT_DP >=
                PlayerModeStyle.NOTIFICATION_SLOT_FALLBACK_DP
        )
    }

    @Test
    fun `the artwork is slightly smaller while paused`() {
        assertEquals(1.0f, PlayerModeStyle.artScale(isPlaying = true), 0.0001f)
        assertEquals(0.94f, PlayerModeStyle.artScale(isPlaying = false), 0.0001f)
    }

    @Test
    fun `the notification slot keeps one card of room`() {
        // 標準のカード（約110dp）は、少し余白をつけて1枚ちょうど収まる
        assertEquals(PlayerModeStyle.NOTIFICATION_SLOT_FALLBACK_DP, PlayerModeStyle.notificationSlotDp(110f), 0.01f)
        assertEquals(PlayerModeStyle.NOTIFICATION_SLOT_FALLBACK_DP, PlayerModeStyle.notificationSlotDp(100f), 0.01f)
        // 文字を大きくしてカードが高くなったときは、実測に合わせて広がる
        // v2.3.1: v2.1.15 で NOTIFICATION_SLOT_PEEK_DP を 3 → 2dp にしたため 200 + 2 = 202dp。
        assertEquals(202f, PlayerModeStyle.notificationSlotDp(200f), 0.01f)
    }

    @Test
    fun `an unmeasured card uses the fallback height`() {
        assertEquals(
            PlayerModeStyle.NOTIFICATION_SLOT_FALLBACK_DP,
            PlayerModeStyle.notificationSlotDp(0f),
            0.01f
        )
        assertEquals(
            PlayerModeStyle.NOTIFICATION_SLOT_FALLBACK_DP,
            PlayerModeStyle.notificationSlotDp(Float.NaN),
            0.01f
        )
    }

    @Test
    fun `the visible notification index follows the scroll`() {
        // カード100dp＋すき間8dp → 108dp ごとに次のカード
        assertEquals(1, PlayerModeStyle.visibleNotificationIndex(0f, 100f, 8f, 3))
        assertEquals(1, PlayerModeStyle.visibleNotificationIndex(30f, 100f, 8f, 3))
        assertEquals(2, PlayerModeStyle.visibleNotificationIndex(108f, 100f, 8f, 3))
        assertEquals(2, PlayerModeStyle.visibleNotificationIndex(150f, 100f, 8f, 3))
        assertEquals(3, PlayerModeStyle.visibleNotificationIndex(216f, 100f, 8f, 3))
        // 行き過ぎても件数を超えない
        assertEquals(3, PlayerModeStyle.visibleNotificationIndex(9999f, 100f, 8f, 3))
        // 1件（または0件）なら増えない
        assertEquals(1, PlayerModeStyle.visibleNotificationIndex(500f, 100f, 8f, 1))
        assertEquals(0, PlayerModeStyle.visibleNotificationIndex(500f, 100f, 8f, 0))
    }

    @Test
    fun `the notification header says which card is shown`() {
        assertEquals("通知 · 1 / 3件", PlayerModeStyle.notificationHeaderLabel(1, 3))
        assertEquals("通知 · 2 / 3件", PlayerModeStyle.notificationHeaderLabel(2, 3))
        assertEquals("通知 · 1 / 1件", PlayerModeStyle.notificationHeaderLabel(0, 1))
    }

    @Test
    fun `the notification hint points to where the other cards are`() {
        assertEquals("↓ スライドで他の通知", PlayerModeStyle.notificationHintLabel(1, 3))
        assertEquals("↓ スライドで他の通知", PlayerModeStyle.notificationHintLabel(2, 3))
        assertEquals("↑ スライドで戻る", PlayerModeStyle.notificationHintLabel(3, 3))
        assertEquals("", PlayerModeStyle.notificationHintLabel(1, 1))
    }

    @Test
    fun `durations are written as minutes and seconds`() {
        assertEquals("0:00", PlayerModeStyle.durationLabel(0L))
        assertEquals("0:01", PlayerModeStyle.durationLabel(1_000L))
        assertEquals("3:28", PlayerModeStyle.durationLabel(208_000L))
        assertEquals("12:05", PlayerModeStyle.durationLabel(725_000L))
    }

    @Test
    fun `skipping ten seconds stays inside the track`() {
        assertEquals(5_000L, PlayerModeStyle.shiftedPositionMs(15_000L, -10_000L, 208_000L))
        assertEquals(0L, PlayerModeStyle.shiftedPositionMs(3_000L, -10_000L, 208_000L))
        assertEquals(208_000L, PlayerModeStyle.shiftedPositionMs(202_000L, 10_000L, 208_000L))
        // 長さが分からない曲でもマイナスにはしない
        assertEquals(2_000L, PlayerModeStyle.shiftedPositionMs(12_000L, -10_000L, 0L))
    }

    @Test
    fun `中身は画面の上端から十分下げて置く`() {
        // v1.7.3: 実機でヘッダーがステータスバー／インカメラの際まで詰まっていた
        // インセットが 0 でも最低 40dp は空ける
        assertEquals(40f, PlayerModeStyle.contentTopPaddingDp(0f), 0.001f)
        // ステータスバーがある端末ではその下に、さらに余白を足す
        assertEquals(44f, PlayerModeStyle.contentTopPaddingDp(30f), 0.001f)
        assertEquals(58f, PlayerModeStyle.contentTopPaddingDp(44f), 0.001f)
        // おかしな値（マイナス・無限）でも上端へ張り付かない
        assertEquals(40f, PlayerModeStyle.contentTopPaddingDp(-5f), 0.001f)
        assertEquals(40f, PlayerModeStyle.contentTopPaddingDp(Float.NaN), 0.001f)
        assertTrue(PlayerModeStyle.CONTENT_BOTTOM_PADDING_DP > 0f)
    }
}
