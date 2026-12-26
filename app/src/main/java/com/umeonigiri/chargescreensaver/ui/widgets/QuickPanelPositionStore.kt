package com.umeonigiri.chargescreensaver.ui.widgets

import android.content.Context
import android.content.SharedPreferences
import com.umeonigiri.chargescreensaver.data.WidgetId

/**
 * v2.1.13: クイックパネル自体の位置（画面に対する中心の割合 0..1）を
 * 縦画面・横画面それぞれで保存する専用ストア。
 *
 * v2.1.14: カード（widgetId）ごと × 画面方向（portrait / landscape）ごとの保存に変更した。
 * `quick_panel_position_${widgetId}_${orientation}` に "x,y" 形式で保存する。
 * 旧版（v2.1.13）の共通キー（center_x_portrait / center_y_portrait など）が残っている端末では、
 * 初回アクセス時に旧共通位置を各カードの初期値として引き継ぎ、位置が突然失われないようにする。
 *
 * 既存のレイアウト設定（LayoutLibrary / WidgetConfig の位置・サイズ）や音楽・RSS・通知の
 * 保存データには一切触れず、別の SharedPreferences ファイルにだけ書く。
 */
internal object QuickPanelPositionStore {
    internal const val PREFS_NAME = "chargeclock_quick_panel_position_v1"
    private const val KEY_POSITION_PREFIX = "quick_panel_position_"
    private const val KEY_LEGACY_X_PREFIX = "center_x_"
    private const val KEY_LEGACY_Y_PREFIX = "center_y_"
    private const val KEY_LEGACY_MIGRATED = "legacy_common_position_migrated_v2"

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun orientationSuffix(isLandscape: Boolean): String =
        if (isLandscape) "landscape" else "portrait"

    internal fun positionKey(widgetId: WidgetId, isLandscape: Boolean): String =
        "$KEY_POSITION_PREFIX${widgetId.name}_${orientationSuffix(isLandscape)}"

    private fun legacyKeyX(isLandscape: Boolean): String =
        KEY_LEGACY_X_PREFIX + orientationSuffix(isLandscape)

    private fun legacyKeyY(isLandscape: Boolean): String =
        KEY_LEGACY_Y_PREFIX + orientationSuffix(isLandscape)

    private fun encode(xFraction: Float, yFraction: Float): String =
        "${xFraction.coerceIn(0f, 1f)},${yFraction.coerceIn(0f, 1f)}"

    private fun decode(raw: String): Pair<Float, Float>? {
        val parts = raw.split(',')
        if (parts.size != 2) return null
        val x = parts[0].trim().toFloatOrNull() ?: return null
        val y = parts[1].trim().toFloatOrNull() ?: return null
        if (!x.isFinite() || !y.isFinite() || x < 0f || x > 1f || y < 0f || y > 1f) return null
        return x to y
    }

    /**
     * v2.1.13 以前の「縦横それぞれ1つだけ」の共通位置を、初回だけ各カードの保存値へ引き継ぐ。
     * 引き継ぎ後は旧キーを削除する（リセットしたあとに旧位置が復活しないようにするため）。
     */
    private fun migrateLegacyIfNeeded(p: SharedPreferences) {
        if (p.getBoolean(KEY_LEGACY_MIGRATED, false)) return
        val editor = p.edit()
        for (landscape in listOf(false, true)) {
            val lx = legacyKeyX(landscape)
            val ly = legacyKeyY(landscape)
            if (!p.contains(lx) || !p.contains(ly)) continue
            val x = p.getFloat(lx, -1f)
            val y = p.getFloat(ly, -1f)
            if (!x.isFinite() || !y.isFinite() || x < 0f || x > 1f || y < 0f || y > 1f) continue
            val encoded = encode(x, y)
            for (id in WidgetId.entries) {
                val key = positionKey(id, landscape)
                if (!p.contains(key)) {
                    editor.putString(key, encoded)
                }
            }
        }
        editor.putBoolean(KEY_LEGACY_MIGRATED, true)
            .remove(legacyKeyX(false))
            .remove(legacyKeyY(false))
            .remove(legacyKeyX(true))
            .remove(legacyKeyY(true))
            .apply()
    }

    /** 保存済みの中心位置（x, y の割合）。未保存・壊れた値なら null。 */
    fun load(context: Context, widgetId: WidgetId, isLandscape: Boolean): Pair<Float, Float>? {
        val p = prefs(context)
        migrateLegacyIfNeeded(p)
        val raw = p.getString(positionKey(widgetId, isLandscape), null) ?: return null
        return decode(raw)
    }

    /** 中心位置を割合で保存する。 */
    fun save(
        context: Context,
        widgetId: WidgetId,
        isLandscape: Boolean,
        xFraction: Float,
        yFraction: Float
    ) {
        val p = prefs(context)
        migrateLegacyIfNeeded(p)
        p.edit()
            .putString(positionKey(widgetId, isLandscape), encode(xFraction, yFraction))
            .apply()
    }

    /**
     * v2.1.14: 指定したカード・画面方向の保存位置を削除し、デフォルト位置へ戻す。
     * 他のカード・他の画面方向の保存位置には触れない。
     */
    fun resetPosition(context: Context, widgetId: WidgetId, isLandscape: Boolean) {
        val p = prefs(context)
        migrateLegacyIfNeeded(p)
        p.edit()
            .remove(positionKey(widgetId, isLandscape))
            .apply()
    }
}

/** v2.1.14: クイックパネルの配置結果（px）。[avoidedOverlap] はカードとの重なりを避けて自動配置したか。 */
internal data class QuickPanelPlacement(
    val left: Float,
    val top: Float,
    val avoidedOverlap: Boolean = false
)

/**
 * v2.3.11: クイックパネル（展開時）の幅（dp）を決める。
 *
 * 実機スクリーンショット（AQUOS R10 縦 360dp 幅・2026-12-26）で、パネルが 280dp しかなく
 * 左のグリップ・右の「折りたたむ ▼」に挟まれた本文が約 150dp しか使えず、
 * 「スタックから外す」の右端切れ・「−/＋」のバラけが起きていた。
 * 縦画面では画面幅いっぱい近く（上限 360dp）まで広げて折り返し表示する。
 * 横画面は従来どおり上限幅の 88%（最小 280dp）に抑える。
 */
internal fun quickPanelExpandedWidthDp(panelMaxWidthDp: Float, isLandscape: Boolean): Float {
    val maxW = panelMaxWidthDp.coerceAtLeast(1f)
    return if (isLandscape) {
        maxOf(280f, maxW * 0.88f).coerceAtMost(maxW)
    } else {
        minOf(maxW, 360f)
    }
}

/**
 * v2.1.14: クイックパネルの位置を計算する。
 *
 *  - [fraction] が null（未保存・リセット直後）なら、既定の下部中央へ置く。
 *    選択中カードと重なるときは、カードの上へ退避できるなら上へ出す（v2.0.5 の挙動を維持）。
 *  - [fraction] がある場合は、その中心位置を画面内（[edgePad] の余白込み）にクランプして使う。
 *  - [avoidOverlap] が true（カード切替直後・初期配置）で、保存位置が選択中カードと重なる場合は、
 *    重なりを避けた自動配置へフォールバックする。ドラッグで置いた直後は false にして、
 *    ユーザーが選んだ位置をそのまま尊重する。
 */
internal fun resolveQuickPanelPlacement(
    width: Float,
    height: Float,
    panelWidth: Float,
    panelHeight: Float,
    fraction: Pair<Float, Float>?,
    widgetLeft: Float,
    widgetTop: Float,
    widgetWidth: Float,
    widgetHeight: Float,
    gap: Float,
    edgePad: Float,
    bottomPad: Float,
    avoidOverlap: Boolean = true
): QuickPanelPlacement {
    val safeWidth = width.coerceAtLeast(1f)
    val safeHeight = height.coerceAtLeast(1f)
    val safePanelWidth = panelWidth.coerceAtLeast(0f)
    val safePanelHeight = panelHeight.coerceAtLeast(0f)
    val maxLeft = (safeWidth - safePanelWidth).coerceAtLeast(0f)
    val maxTop = (safeHeight - safePanelHeight).coerceAtLeast(0f)
    val minLeft = minOf(edgePad.coerceAtLeast(0f), maxLeft)
    val maxLeftClamped = (maxLeft - edgePad.coerceAtLeast(0f)).coerceAtLeast(minLeft)
    val minTop = minOf(edgePad.coerceAtLeast(0f), maxTop)
    val maxTopClamped = (maxTop - edgePad.coerceAtLeast(0f)).coerceAtLeast(minTop)

    fun clamp(left: Float, top: Float): Pair<Float, Float> =
        left.coerceIn(minLeft, maxLeftClamped) to top.coerceIn(minTop, maxTopClamped)

    fun autoPlacement(): Pair<Float, Float> {
        val bottomTop = safeHeight - safePanelHeight - bottomPad
        val widgetBottom = widgetTop + widgetHeight
        val overlapsBottom = widgetBottom + gap > bottomTop && widgetTop < safeHeight
        val aboveTop = widgetTop - safePanelHeight - gap
        val placeAbove = overlapsBottom && aboveTop >= 0f
        val autoLeft = ((safeWidth - safePanelWidth) * 0.5f).coerceAtLeast(0f)
        val autoTop = (if (placeAbove) aboveTop else bottomTop).coerceAtLeast(0f)
        return clamp(autoLeft, autoTop)
    }

    if (fraction == null) {
        val (left, top) = autoPlacement()
        return QuickPanelPlacement(left = left, top = top, avoidedOverlap = false)
    }

    val desiredLeft = fraction.first * safeWidth - safePanelWidth / 2f
    val desiredTop = fraction.second * safeHeight - safePanelHeight / 2f
    val (left, top) = clamp(desiredLeft, desiredTop)

    if (avoidOverlap) {
        val overlapsWidget =
            left < widgetLeft + widgetWidth + gap &&
                left + safePanelWidth > widgetLeft - gap &&
                top < widgetTop + widgetHeight + gap &&
                top + safePanelHeight > widgetTop - gap
        if (overlapsWidget) {
            val (autoLeft, autoTop) = autoPlacement()
            return QuickPanelPlacement(left = autoLeft, top = autoTop, avoidedOverlap = true)
        }
    }
    return QuickPanelPlacement(left = left, top = top, avoidedOverlap = false)
}
