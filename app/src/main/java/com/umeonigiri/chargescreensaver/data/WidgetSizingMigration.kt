package com.umeonigiri.chargescreensaver.data

import kotlin.math.abs

/**
 * v2.4.4: カードのドラッグリサイズを「縦横独立」にするための、保存済みウィジェット設定の意味の移行。
 *
 * 【v2.4.3 までの問題】中身の描画倍率に `contentLinkScale(幅比, 高さ比)` を使っていたため、
 * 幅・高さのどちらかを伸ばすと **カード全体（中身）が両方向へ拡大** され、縦のリサイズでは
 * 高さだけでなく横も、横のリサイズでは幅だけでなく縦も大きくなっていた（横に伸ばすと
 * 連動倍率が上がって中身の自然な高さも増え、カード枠の高さまで伸びていた）。
 *
 * 【v2.4.4 からの考え方】
 *  - `widthPercent`（幅）は **枠の幅だけ** を決める。
 *  - `heightPercent`（高さ）は **枠の高さだけ** を決める（枠の高さ = 基準の自然な高さ × カードサイズ比 × 高さ比）。
 *  - 中身の拡大は **カードサイズ（cardScalePercent）と文字サイズ** だけで行う。
 *  - 枠が基準より小さいときだけ、はみ出して切れないよう小さい方の比に合わせて中身を縮める
 *    （下限安全ガード）。これが新しい [WidgetConfig.contentLinkScale]（`min(1, 幅比, 高さ比)`）。
 *
 * この変更で、幅比・高さ比が 1 を超えている既存の保存済み設定は見た目が変わってしまうため、
 * 旧バージョンの JSON（version 6 以下）を読み込むときに、**旧方式と同じ中身の倍率・同じ枠の高さ**
 * になる `(heightPercent, cardScalePercent)` へ自動で読み替える（`widthPercent` はそのまま）。
 * 枠の幅はもともと幅だけで決まっていたので変わらない。
 *
 * 旧方式の式（v2.4.3 まで）:
 *  - 小体カード: `中身の倍率 = cs × link(幅比, 高さ比)`, `枠の高さ = 基準 × cs × max(高さ比, link)`
 *  - スタック内カード: `中身の倍率 = cs × link(幅比, 高さ比)`, `枠の高さ = 基準 × cs × max(幅比 × 高さ比, link)`
 *    （`link` は `contentLinkScale_旧(幅比, 高さ比)`。幅比が 1 未満なら幅比で頭打ち）
 */
object WidgetSizingMigration {

    /** 旧方式（v2.4.3 まで）の `WidgetConfig.contentLinkScale`。 */
    fun legacyContentLinkScale(widthRatio: Float, heightRatio: Float): Float {
        val w = if (widthRatio.isFinite()) widthRatio.coerceIn(0.1f, 8f) else 1f
        val h = if (heightRatio.isFinite()) heightRatio.coerceIn(0.1f, 8f) else 1f
        val lo = minOf(w, h)
        val hi = maxOf(w, h)
        val raw = if (lo >= 1f) {
            hi
        } else {
            lo + (hi - 1f).coerceAtLeast(0f)
        }
        return raw.coerceIn(0.15f, 3.5f)
    }

    /** 旧方式で実際に中身へ掛かっていた連動倍率（幅比が 1 未満なら幅比で頭打ち）。 */
    fun legacyLink(widthRatio: Float, heightRatio: Float): Float {
        val raw = legacyContentLinkScale(widthRatio, heightRatio)
        return if (widthRatio < 1f) raw.coerceAtMost(widthRatio.coerceAtLeast(0.15f)) else raw
    }

    /** 旧方式でのウィジェットの見た目（中身の倍率・枠の高さの倍率。どちらも基準の自然な高さ単位）。 */
    data class LegacyLook(
        val contentScale: Float,
        val frameHeightScale: Float
    )

    /** そのウィジェットの基準幅（向き別の既定幅）。 */
    fun baselineFor(id: WidgetId, landscape: Boolean): Float =
        LayoutConfig.defaultWidthFor(id, landscape)

    /** 幅比（幅 % / 基準幅）。旧 ScreensaverWidgetCard の widthRatioForWidget と同じ式。 */
    fun widthRatioOf(widthPercent: Float, baseline: Float): Float =
        (widthPercent / baseline.coerceAtLeast(1f)).coerceIn(0.05f, 8f)

    /** 旧方式の見た目（単体カード）。 */
    fun legacyLookForSingle(cfg: WidgetConfig, baseline: Float): LegacyLook {
        val w = widthRatioOf(cfg.widthPercent, baseline)
        val h = cfg.heightScale
        val cs = cfg.cardScale
        val link = legacyLink(w, h)
        return LegacyLook(
            contentScale = cs * link,
            frameHeightScale = cs * maxOf(h, link)
        )
    }

    /** 旧方式の見た目（スタック内カード）。 */
    fun legacyLookForStackMember(cfg: WidgetConfig, baseline: Float): LegacyLook {
        val w = widthRatioOf(cfg.widthPercent, baseline)
        val h = cfg.heightScale
        val cs = cfg.cardScale
        val link = legacyLink(w, h)
        return LegacyLook(
            contentScale = cs * link,
            frameHeightScale = cs * maxOf(w * h, link)
        )
    }

    /** 新方式での見た目（単体・スタック共通）。 */
    fun newLook(cfg: WidgetConfig, baseline: Float): LegacyLook {
        val w = widthRatioOf(cfg.widthPercent, baseline)
        val h = cfg.heightScale
        val cs = cfg.cardScale
        val link = WidgetConfig.contentLinkScale(w, h)
        return LegacyLook(
            contentScale = cs * link,
            frameHeightScale = cs * h
        )
    }

    /**
     * 旧方式の設定 [cfg] を、新方式でも同じ見た目になる `(heightPercent, cardScalePercent)` へ移行する。
     * `widthPercent`・文字サイズ・透明度などは変えない。
     *
     * 新方式では `中身の倍率 = cs' × min(1, 幅比, 高さ比')`、`枠の高さ = 基準 × cs' × 高さ比'`。
     * 旧方式の `S = cs × link`、`H = cs × frameFactor` と一致させるため、
     *  - 幅比 >= 1: `cs' = S`, `高さ比' = H / S`（>= 1）
     *  - 幅比 <  1: `cs' = S / 幅比`, `高さ比' = H / cs'`
     * を解として使う（すでに旧方式でそのまま同じ見た目になる設定は触らない）。
     */
    fun migrate(cfg: WidgetConfig, baseline: Float, stacked: Boolean): WidgetConfig {
        val w = widthRatioOf(cfg.widthPercent, baseline)
        val h = cfg.heightScale
        val cs = cfg.cardScale
        val link = legacyLink(w, h)
        val targetS = cs * link
        val targetH = cs * (if (stacked) maxOf(w * h, link) else maxOf(h, link))

        val current = newLook(cfg, baseline)
        if (abs(current.contentScale - targetS) <= 1e-3f &&
            abs(current.frameHeightScale - targetH) <= 1e-3f
        ) {
            return cfg
        }

        var newCs: Float
        var newH: Float
        if (w >= 1f) {
            newCs = targetS
            newH = if (targetS > 1e-4f) targetH / targetS else h
        } else {
            newCs = targetS / w
            newH = if (newCs > 1e-4f) targetH / newCs else h
        }
        newCs = WidgetConfig.clampCardScale(newCs * 100f) / 100f
        newH = WidgetConfig.clampHeight(newH * 100f) / 100f
        // カードサイズが上限・下限に当たって枠の高さが変わる分は、高さ側で寄せて枠の高さを保つ。
        if (newCs > 1e-4f) {
            newH = WidgetConfig.clampHeight((targetH / newCs) * 100f) / 100f
        }
        return cfg.copy(
            heightPercent = newH * 100f,
            cardScalePercent = newCs * 100f
        )
    }

    /** レイアウト1方向ぶんのウィジェット設定マップを移行する（スタックに入っているメンバーは枠の式が違う）。 */
    fun migrateWidgetMap(
        widgets: Map<WidgetId, WidgetConfig>,
        stacks: List<WidgetStack>,
        landscape: Boolean
    ): Map<WidgetId, WidgetConfig> {
        if (widgets.isEmpty()) return widgets
        val stackedIds = HashSet<WidgetId>()
        for (stack in stacks) stackedIds.addAll(stack.members)
        return widgets.mapValues { (id, cfg) ->
            migrate(
                cfg,
                baseline = baselineFor(id, landscape),
                stacked = id in stackedIds
            )
        }
    }
}
