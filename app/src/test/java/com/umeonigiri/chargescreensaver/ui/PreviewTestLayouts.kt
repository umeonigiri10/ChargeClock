package com.umeonigiri.chargescreensaver.ui

import com.umeonigiri.chargescreensaver.data.AppSettings
import com.umeonigiri.chargescreensaver.data.EffectiveWidget
import com.umeonigiri.chargescreensaver.data.LayoutAppearance
import com.umeonigiri.chargescreensaver.data.LayoutConfig
import com.umeonigiri.chargescreensaver.data.LayoutDefinition
import com.umeonigiri.chargescreensaver.data.LayoutDetailSettings
import com.umeonigiri.chargescreensaver.data.LayoutEntryKind
import com.umeonigiri.chargescreensaver.data.LayoutPreset
import com.umeonigiri.chargescreensaver.data.LayoutVisibility
import com.umeonigiri.chargescreensaver.data.WidgetLayoutEngine
import com.umeonigiri.chargescreensaver.data.withLayoutVisibility

/**
 * v2.3.1: v2.1.0 以降、[ScreensaverScreen] は共通の [AppSettings] ではなく
 * アクティブなレイアウト（[LayoutDefinition]）の表示・外観・詳細設定で描く。
 *
 * v1.9 時代に書かれたテストは `AppSettings(allowLandscape = true, ...)` のように
 * 共通設定へ直接渡していたため、レイアウトの既定値（横向き許可=false、
 * Material You=true、メインアンビエント=true、アルバムアート=MATERIAL_YOU 等）に
 * 上書きされて失敗するようになっていた。
 *
 * テストが AppSettings に書いた値をそのまま画面へ効かせるための、プレビュー用の
 * レイアウト定義（旧設定からの移行と同じ対応付け）を作るヘルパー。
 */
internal fun AppSettings.asTestPreviewLayout(): LayoutDefinition = LayoutDefinition(
    id = "test-preview",
    name = "テスト用プレビュー",
    kind = LayoutEntryKind.SAVED,
    config = LayoutConfig(preset = LayoutPreset.DASHBOARD),
    visibility = LayoutVisibility.fromLegacy(this),
    appearance = LayoutAppearance.fromLegacy(this),
    detail = LayoutDetailSettings.fromLegacy(this)
)

/**
 * v2.3.1: [ScreensaverLandscape] を直接呼ぶテスト用に、[ScreensaverScreen] が渡すのと
 * 同じウィジェット表示解決（[WidgetLayoutEngine.resolve]）の結果を作る。
 */
internal fun testEffectiveWidgets(
    settings: AppSettings,
    layout: LayoutDefinition,
    mediaActive: Boolean = true,
    landscape: Boolean = false
): List<EffectiveWidget> = WidgetLayoutEngine.resolve(
    layout = layout.standaloneConfig(),
    showClock = settings.showClock,
    showDate = settings.showDate,
    showBattery = settings.showBattery,
    showChargeEstimate = settings.showChargeEstimate,
    showTemperature = settings.showTemperature,
    showPowerWatt = settings.showPowerWatt,
    showVoltage = settings.showVoltage,
    showChargeSpeed = settings.showChargeSpeed,
    showMedia = settings.showMedia,
    mediaActive = mediaActive,
    showLyrics = settings.showLyrics,
    newsEnabled = settings.news.enabled,
    newsCardsEnabled = settings.news.cardsEnabled,
    newsTickerEnabled = settings.news.tickerEnabled,
    hasNewsCards = false,
    hasNewsTicker = false,
    showNotification = settings.notificationDisplayEnabled && layout.visibility.showNotification,
    landscape = landscape
)

/** v2.3.1: テストの [AppSettings] にテスト用レイアウトを重ねた描画用の設定。 */
internal fun AppSettings.withTestPreviewLayout(layout: LayoutDefinition = asTestPreviewLayout()): AppSettings =
    withLayoutVisibility(layout)
