package com.umeonigiri.chargescreensaver.data

import com.umeonigiri.chargescreensaver.notifications.NotificationIconColorMode
import com.umeonigiri.chargescreensaver.notifications.NotificationPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/**
 * v2.1.0: レイアウトごとに独立して持つ表示設定。
 *
 * これまで本番／疑似の設定ファイル（charge_clock_prefs など）に共通で保存していた
 * 表示 ON/OFF を「レイアウト 1 件ごと」の値としてまとめたもの。
 * ここに入るのは「表示するか・どう表示するか」だけで、プレーヤーの外観・歌詞の提供元・
 * 共通の歌詞タイミング・RSS フィード・通知対象アプリ・通知アクセス権限などは従来どおり
 * 共通設定（AppSettings の各フィールド・専用ストア）に残す。
 *
 * `showNotification` は「このレイアウトで通知カードを描画するか」だけを表す。
 * 通知の受信可否（notificationDisplayEnabled / 通知リスナーの admission）とは分離する。
 */
data class LayoutVisibility(
    val showClock: Boolean = true,
    val showDate: Boolean = true,
    val showBattery: Boolean = true,
    val showChargeEstimate: Boolean = true,
    val showTemperature: Boolean = false,
    val showPowerWatt: Boolean = false,
    val showVoltage: Boolean = false,
    val showChargeSpeed: Boolean = false,
    val showMedia: Boolean = true,
    val showAlbumArt: Boolean = true,
    val showAudioVisualizer: Boolean = true,
    val showLyrics: Boolean = true,
    val showNewsCards: Boolean = true,
    val showNewsTicker: Boolean = true,
    val showNotification: Boolean = true,
    val chargingLayoutMode: ChargingLayoutMode = ChargingLayoutMode.COMBINED
) {
    companion object {
        /** 既存の AppSettings（旧表示フラグ）から初回移行するときだけ使う。 */
        fun fromLegacy(settings: AppSettings): LayoutVisibility = LayoutVisibility(
            showClock = settings.showClock,
            showDate = settings.showDate,
            showBattery = settings.showBattery,
            showChargeEstimate = settings.showChargeEstimate,
            showTemperature = settings.showTemperature,
            showPowerWatt = settings.showPowerWatt,
            showVoltage = settings.showVoltage,
            showChargeSpeed = settings.showChargeSpeed,
            showMedia = settings.showMedia,
            showAlbumArt = settings.showAlbumArt,
            showAudioVisualizer = settings.showAudioVisualizer,
            showLyrics = settings.showLyrics,
            showNewsCards = settings.news.cardsEnabled,
            showNewsTicker = settings.news.tickerEnabled,
            // 旧版では表示 ON/OFF と受信 ON/OFF が同じ項目だったため、初回だけ旧値を引き継ぐ。
            showNotification = settings.notificationDisplayEnabled,
            chargingLayoutMode = settings.chargingLayoutMode
        )

        /**
         * 組み込みプリセット／プリセットから作ったレイアウトの既定の表示設定。
         * そのプリセットで表示できるウィジェットだけを ON にする。
         */
        fun defaultsForPreset(preset: LayoutPreset): LayoutVisibility {
            if (preset == LayoutPreset.CUSTOM) return LayoutVisibility()
            val allowed = LayoutConfig.allowedForPreset(preset)
            return LayoutVisibility(
                showClock = WidgetId.CLOCK in allowed,
                showDate = WidgetId.CLOCK in allowed,
                showBattery = WidgetId.BATTERY in allowed,
                showChargeEstimate = WidgetId.CHARGING in allowed,
                showTemperature = false,
                showPowerWatt = false,
                showVoltage = false,
                showChargeSpeed = false,
                showMedia = WidgetId.MUSIC in allowed,
                showAlbumArt = WidgetId.MUSIC in allowed,
                showAudioVisualizer = WidgetId.MUSIC in allowed,
                showLyrics = WidgetId.LYRICS in allowed,
                showNewsCards = WidgetId.NEWS_CARDS in allowed,
                showNewsTicker = WidgetId.NEWS_TICKER in allowed,
                showNotification = WidgetId.NOTIFICATION in allowed,
                chargingLayoutMode = ChargingLayoutMode.COMBINED
            )
        }

        /**
         * v2.1.2: 「一から新規作成（Custom）」の真っさらな表示設定。
         * 時計・日付だけを表示し、ほかのウィジェットはユーザーが後から ON にする。
         */
        fun blankCustom(): LayoutVisibility = LayoutVisibility(
            showClock = true,
            showDate = true,
            showBattery = false,
            showChargeEstimate = false,
            showTemperature = false,
            showPowerWatt = false,
            showVoltage = false,
            showChargeSpeed = false,
            showMedia = false,
            showAlbumArt = false,
            showAudioVisualizer = false,
            showLyrics = false,
            showNewsCards = false,
            showNewsTicker = false,
            showNotification = false,
            chargingLayoutMode = ChargingLayoutMode.COMBINED
        )
    }
}

/**
 * v2.1.2: レイアウトごとに独立して持つ「画面・デザイン・自動化」の設定。
 *
 * これまで共通設定（charge_clock_prefs / charge_clock_pseudo_prefs）に置いていた
 * 画面の向き・Material You のカラー・アンビエント・アルバムアートのカラー・
 * 焼き付き防止・明るさ（手動／自動）・夜間減光・省電力表示・電源を抜いたら終了を、
 * レイアウト 1 件ごとの値としてまとめたもの。
 *
 * ここに入るのは「画面の見た目と動作」だけ。音楽プレーヤー本体の再生設定・歌詞の提供元・
 * 共通の歌詞タイミング・再生統計・RSS フィード・通知対象アプリ・通知アクセス権限などは
 * 従来どおり共通設定（AppSettings の各フィールド・専用ストア）に残す。
 * 共通設定側に残っている同名の値は移行時の引き継ぎ元（読み取り専用）として使う。
 *
 * 既定値は AppSettings の既定値と同じ（これまでの見た目・動作を変えない）。
 */
data class LayoutAppearance(
    /** 画面の向き（横向きを許可する）。 */
    val allowLandscape: Boolean = false,
    /** Material You ダイナミックカラー（OFF で完全モノクロ）。 */
    val useMaterialYou: Boolean = true,
    /** Material You のベースカラー（壁紙／ジャケット。v2.5.29 からの既定はジャケット色ベース）。 */
    val materialYouSource: MaterialYouSource = MaterialYouSource.ALBUM_ART,
    /** メイン画面のジャケット色アンビエント。 */
    val showMainAmbient: Boolean = true,
    /** 音に合わせてアンビエントを動かす。 */
    val ambientAudioReactive: Boolean = true,
    /** アンビエントの強さ。 */
    val ambientStrength: AmbientStrength = AmbientStrength.DEFAULT,
    /** アルバムアートのカラー（オリジナル／Material You／モノクロ）。 */
    val albumArtColorMode: AlbumArtColorMode = AlbumArtColorMode.MATERIAL_YOU,
    /** ピクセルシフト（焼き付き防止）。 */
    val burnInProtectionEnabled: Boolean = true,
    /** ピクセルシフトの間隔（秒）。 */
    val pixelShiftIntervalSec: Int = 120,
    /** 手動の画面輝度（0.05〜1.0）。 */
    val brightness: Float = 0.65f,
    /** 自動輝度（v2.5.0 からは OS の明るさ設定にそのまま従う）。 */
    val brightnessAuto: Boolean = false,
    /** v1.9.24 の照度センサー自動の最低輝度（v2.5.0 では未使用。保存値の互換のため残す）。 */
    val autoBrightnessMin: Float = AutoBrightness.DEFAULT_MIN,
    /** v1.9.24 の照度センサー自動の最高輝度（v2.5.0 では未使用。保存値の互換のため残す）。 */
    val autoBrightnessMax: Float = AutoBrightness.DEFAULT_MAX,
    /** 夜間減光（22:00〜6:00）。 */
    val nightDimmingEnabled: Boolean = true,
    /** 省電力表示モード。 */
    val powerSavingMode: Boolean = false,
    /** 充電ケーブルを抜いたら自動終了。 */
    val exitOnUnplug: Boolean = true,
    // v2.1.8: 画面全体の背景色（純黒／カラー指定）と、カード背景（標準・Material You・ジャケット連動・色指定）。
    //   既定は従来どおり（純黒の画面＋標準（黒）のカード）なので、旧データでも見た目は変わらない。
    /** 画面全体の背景色の指定方法。 */
    val screenBackgroundMode: ScreenBackgroundMode = ScreenBackgroundMode.PURE_BLACK,
    /** 画面全体の背景色（HEX `#RRGGBB`・カラー指定のとき使う）。 */
    val screenBackgroundColorHex: String = BackgroundColorRules.DEFAULT_SCREEN_COLOR_HEX,
    /** カード背景のスタイル。 */
    val cardBackgroundMode: CardBackgroundMode = CardBackgroundMode.STANDARD,
    /** カード背景の色（HEX `#RRGGBB`・色を指定のとき使う）。 */
    val cardBackgroundColorHex: String = BackgroundColorRules.DEFAULT_CARD_COLOR_HEX,
    /** カード背景の透明度（%、20〜100）。色を指定のとき使う。 */
    val cardBackgroundAlphaPercent: Int = BackgroundColorRules.DEFAULT_CARD_ALPHA_PERCENT,
    /**
     * v2.5.18: 音楽プレーヤーモードの1番左のボタンに割り当てる機能。
     * 既定は [PlayerLeftButtonAction.SHUFFLE]（依頼「10秒戻しじゃなくてプレイリストのシャッフルにして」）。
     */
    val playerLeftButtonAction: PlayerLeftButtonAction = PlayerLeftButtonAction.DEFAULT
) {
    /** 保存値が壊れていても範囲内に収める。 */
    fun sanitized(): LayoutAppearance = copy(
        pixelShiftIntervalSec = pixelShiftIntervalSec.coerceIn(30, 600),
        brightness = if (brightness.isFinite()) brightness.coerceIn(0.05f, 1f) else 0.65f,
        autoBrightnessMin = if (autoBrightnessMin.isFinite()) {
            autoBrightnessMin.coerceIn(AutoBrightness.LEVEL_RANGE)
        } else {
            AutoBrightness.DEFAULT_MIN
        },
        autoBrightnessMax = if (autoBrightnessMax.isFinite()) {
            autoBrightnessMax.coerceIn(AutoBrightness.LEVEL_RANGE)
        } else {
            AutoBrightness.DEFAULT_MAX
        },
        screenBackgroundColorHex = BackgroundColorRules.sanitizeScreenHex(screenBackgroundColorHex),
        cardBackgroundColorHex = BackgroundColorRules.sanitizeCardHex(cardBackgroundColorHex),
        cardBackgroundAlphaPercent = BackgroundColorRules.sanitizeCardAlphaPercent(cardBackgroundAlphaPercent)
    )

    companion object {
        /** 既存の AppSettings（旧共通設定）から初回移行するときだけ使う。 */
        fun fromLegacy(settings: AppSettings): LayoutAppearance = LayoutAppearance(
            allowLandscape = settings.allowLandscape,
            useMaterialYou = settings.useMaterialYou,
            materialYouSource = settings.materialYouSource,
            showMainAmbient = settings.showMainAmbient,
            ambientAudioReactive = settings.ambientAudioReactive,
            ambientStrength = settings.ambientStrength,
            albumArtColorMode = settings.albumArtColorMode,
            burnInProtectionEnabled = settings.burnInProtectionEnabled,
            pixelShiftIntervalSec = settings.pixelShiftIntervalSec,
            brightness = settings.brightness,
            brightnessAuto = settings.brightnessAuto,
            autoBrightnessMin = settings.autoBrightnessMin,
            autoBrightnessMax = settings.autoBrightnessMax,
            nightDimmingEnabled = settings.nightDimmingEnabled,
            powerSavingMode = settings.powerSavingMode,
            exitOnUnplug = settings.exitOnUnplug,
            playerLeftButtonAction = settings.playerLeftButtonAction
        ).sanitized()
    }
}

enum class LayoutEntryKind { BUILT_IN, SAVED }

/**
 * v2.5.24: レイアウト設定の編集スコープ（両方／縦画面／横画面）。
 *
 * 依頼「昔作ってた本番と疑似、両方みたいに各レイアウトそれぞれで縦画面と横画面で別の設定を
 * できるようにしたい／設定欄のカテゴリーの上に配置みたいな」。既定は [BOTH] で、
 * 変更すると縦画面・横画面の両方へ反映される。[PORTRAIT] / [LANDSCAPE] のときは、
 * その向きだけの上書き設定（[LayoutOrientationOverrides]）を編集する。
 */
enum class OrientationScope(val label: String) {
    BOTH("両方"),
    PORTRAIT("縦画面"),
    LANDSCAPE("横画面");

    companion object {
        fun fromName(name: String?): OrientationScope =
            entries.firstOrNull { it.name == name } ?: BOTH
    }
}

/**
 * v2.5.24: 画面の向きごとに上書きする設定。
 *
 * null の項目は共有設定（[LayoutDefinition.visibility] / [LayoutDefinition.appearance] /
 * [LayoutDefinition.detail]）を使う。向き別の編集を初めてしたときに、その項目だけを
 * まるごとコピーして上書きとして保存する。
 */
data class LayoutOrientationOverrides(
    val visibility: LayoutVisibility? = null,
    val appearance: LayoutAppearance? = null,
    val detail: LayoutDetailSettings? = null
) {
    val isEmpty: Boolean get() = visibility == null && appearance == null && detail == null
}

/**
 * 共通レイアウトライブラリの 1 件。
 *
 * - 組み込みプリセット（[LayoutEntryKind.BUILT_IN]）は ID 固定（`builtin:<PRESET>`）・削除不可。
 *   配置は [LayoutConfig.preset] に従うプリセット本来の見た目で、表示 ON/OFF は
 *   [LayoutVisibility.defaultsForPreset] を既定値として持つ。
 * - 保存済み（[LayoutEntryKind.SAVED]）は配置 [config] と表示設定 [visibility] を独立して持つ。
 *   プリセットからコピーした直後は [config].preset がプリセットのままで、
 *   そのプリセットと同じ見た目を保ちながら表示 ON/OFF だけをレイアウト別に変えられる。
 *   配置そのものを自由に編集したいときは `LayoutLibrary.seedCustomConfigFromPreset` で
 *   Custom 配置（preset = CUSTOM）に変換する。
 *
 * 時間帯設定はレイアウト本体へ混在させない（[standaloneConfig] で取り除く）。
 */
data class LayoutDefinition(
    val id: String,
    val name: String,
    val kind: LayoutEntryKind,
    val config: LayoutConfig,
    val visibility: LayoutVisibility = LayoutVisibility(),
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    /** 初期状態に戻すときの基準プリセット（Custom から作ったものは CUSTOM）。 */
    val basePreset: LayoutPreset = LayoutPreset.DASHBOARD,
    /** v2.1.2: 画面の向き・デザイン・明るさ・自動化（レイアウトごとの設定）。 */
    val appearance: LayoutAppearance = LayoutAppearance(),
    /** v2.1.3: 時計・歌詞・ニュース・通知の詳細設定（レイアウトごとの設定）。 */
    val detail: LayoutDetailSettings = LayoutDetailSettings(),
    /** v2.5.24: 縦画面だけに効く上書き設定（null の項目は共有設定を使う）。 */
    val portraitOverrides: LayoutOrientationOverrides = LayoutOrientationOverrides(),
    /** v2.5.24: 横画面だけに効く上書き設定（null の項目は共有設定を使う）。 */
    val landscapeOverrides: LayoutOrientationOverrides = LayoutOrientationOverrides(),
    /** v2.1.2: 「一から新規作成（Custom）」で作った真っさらなレイアウトか（初期化の基準が空 Custom）。 */
    val fromScratch: Boolean = false,
    /** v2.1.4: 保存済みレイアウトを「プリセットに追加」してユーザー追加プリセットにしたか。 */
    val isUserPreset: Boolean = false
) {
    val isBuiltIn: Boolean get() = kind == LayoutEntryKind.BUILT_IN
    /** 時間帯設定・旧スロット一覧が混ざらないように取り除いた配置。 */
    fun standaloneConfig(): LayoutConfig = config.copy(
        customSlots = emptyList(),
        activeCustomSlotId = null,
        scheduleEnabled = false,
        scheduleRules = emptyList()
    )

    /** v2.5.24: 指定した向き（true = 横画面）の上書き設定。 */
    fun orientationOverrides(landscape: Boolean): LayoutOrientationOverrides =
        if (landscape) landscapeOverrides else portraitOverrides

    /** v2.5.24: 指定した向きの上書き設定を置き換えたコピー。 */
    fun withOrientationOverrides(landscape: Boolean, value: LayoutOrientationOverrides): LayoutDefinition =
        if (landscape) copy(landscapeOverrides = value) else copy(portraitOverrides = value)

    /** v2.5.24: 指定した向きで実際に使う表示設定（上書きが無ければ共有設定）。 */
    fun effectiveVisibility(landscape: Boolean): LayoutVisibility =
        orientationOverrides(landscape).visibility ?: visibility

    /** v2.5.24: 指定した向きで実際に使う画面・デザイン・自動化設定（上書きが無ければ共有設定）。 */
    fun effectiveAppearance(landscape: Boolean): LayoutAppearance =
        orientationOverrides(landscape).appearance ?: appearance

    /** v2.5.24: 指定した向きで実際に使う詳細設定（上書きが無ければ共有設定）。 */
    fun effectiveDetail(landscape: Boolean): LayoutDetailSettings =
        orientationOverrides(landscape).detail ?: detail

    /**
     * v2.5.24: 編集スコープに従って表示設定を更新する。
     * - [OrientationScope.BOTH]: 共有設定へ当て、既存の縦・横の上書きにも同じ変更を当てる
     *   （変えていない項目の縦横の違いは壊さない）。
     * - [OrientationScope.PORTRAIT] / [OrientationScope.LANDSCAPE]: その向きの上書きだけを更新する。
     */
    fun updateVisibilityScoped(
        scope: OrientationScope,
        transform: (LayoutVisibility) -> LayoutVisibility
    ): LayoutDefinition = when (scope) {
        OrientationScope.BOTH -> copy(
            visibility = transform(visibility),
            portraitOverrides = portraitOverrides.copy(
                visibility = portraitOverrides.visibility?.let(transform)
            ),
            landscapeOverrides = landscapeOverrides.copy(
                visibility = landscapeOverrides.visibility?.let(transform)
            )
        )
        OrientationScope.PORTRAIT -> copy(
            portraitOverrides = portraitOverrides.copy(visibility = transform(effectiveVisibility(false)))
        )
        OrientationScope.LANDSCAPE -> copy(
            landscapeOverrides = landscapeOverrides.copy(visibility = transform(effectiveVisibility(true)))
        )
    }

    /** v2.5.24: 編集スコープに従って画面・デザイン・自動化設定を更新する。 */
    fun updateAppearanceScoped(
        scope: OrientationScope,
        transform: (LayoutAppearance) -> LayoutAppearance
    ): LayoutDefinition = when (scope) {
        OrientationScope.BOTH -> copy(
            appearance = transform(appearance),
            portraitOverrides = portraitOverrides.copy(
                appearance = portraitOverrides.appearance?.let(transform)
            ),
            landscapeOverrides = landscapeOverrides.copy(
                appearance = landscapeOverrides.appearance?.let(transform)
            )
        )
        OrientationScope.PORTRAIT -> copy(
            portraitOverrides = portraitOverrides.copy(appearance = transform(effectiveAppearance(false)))
        )
        OrientationScope.LANDSCAPE -> copy(
            landscapeOverrides = landscapeOverrides.copy(appearance = transform(effectiveAppearance(true)))
        )
    }

    /** v2.5.24: 編集スコープに従って詳細設定を更新する。 */
    fun updateDetailScoped(
        scope: OrientationScope,
        transform: (LayoutDetailSettings) -> LayoutDetailSettings
    ): LayoutDefinition = when (scope) {
        OrientationScope.BOTH -> copy(
            detail = transform(detail),
            portraitOverrides = portraitOverrides.copy(
                detail = portraitOverrides.detail?.let(transform)
            ),
            landscapeOverrides = landscapeOverrides.copy(
                detail = landscapeOverrides.detail?.let(transform)
            )
        )
        OrientationScope.PORTRAIT -> copy(
            portraitOverrides = portraitOverrides.copy(detail = transform(effectiveDetail(false)))
        )
        OrientationScope.LANDSCAPE -> copy(
            landscapeOverrides = landscapeOverrides.copy(detail = transform(effectiveDetail(true)))
        )
    }

    /** 初期状態へ戻したコピー（プリセット基準の配置と表示設定・画面設定）。 */
    fun resetToInitial(now: Long = System.currentTimeMillis()): LayoutDefinition {
        return if (basePreset == LayoutPreset.CUSTOM) {
            if (fromScratch) {
                copy(
                    config = seedBlankCustomConfig(snapEnabled = config.snapEnabled),
                    visibility = LayoutVisibility.blankCustom(),
                    appearance = LayoutAppearance(),
                    detail = LayoutDetailSettings(),
                    portraitOverrides = LayoutOrientationOverrides(),
                    landscapeOverrides = LayoutOrientationOverrides(),
                    updatedAt = now
                )
            } else {
                val seeded = seedCustomConfigFromPreset(LayoutPreset.DASHBOARD, snapEnabled = config.snapEnabled)
                copy(
                    config = seeded,
                    visibility = LayoutVisibility.defaultsForPreset(LayoutPreset.DASHBOARD),
                    appearance = LayoutAppearance(),
                    detail = LayoutDetailSettings(),
                    portraitOverrides = LayoutOrientationOverrides(),
                    landscapeOverrides = LayoutOrientationOverrides(),
                    updatedAt = now
                )
            }
        } else {
            copy(
                config = LayoutConfig(preset = basePreset, snapEnabled = config.snapEnabled),
                visibility = LayoutVisibility.defaultsForPreset(basePreset),
                appearance = LayoutAppearance(),
                detail = LayoutDetailSettings(),
                portraitOverrides = LayoutOrientationOverrides(),
                landscapeOverrides = LayoutOrientationOverrides(),
                updatedAt = now
            )
        }
    }
}

/**
 * v2.1.4: 組み込みプリセットに保存するオーバーライド。
 *
 * カードの配置（[LayoutConfig]）はプリセット固定のままで、表示 ON/OFF・
 * 画面/デザイン/自動化・時計/歌詞/ニュース/通知の詳細設定だけをプリセット ID ごとに保存する。
 */
data class LayoutPresetOverride(
    val visibility: LayoutVisibility? = null,
    val appearance: LayoutAppearance? = null,
    val detail: LayoutDetailSettings? = null,
    val updatedAt: Long = 0L,
    /** v2.5.24: 縦画面だけに効く上書き設定。 */
    val portraitOverrides: LayoutOrientationOverrides = LayoutOrientationOverrides(),
    /** v2.5.24: 横画面だけに効く上書き設定。 */
    val landscapeOverrides: LayoutOrientationOverrides = LayoutOrientationOverrides()
)

/**
 * 共通レイアウトライブラリ。組み込みプリセット（v2.1.9 から 3 種：Dashboard / Music / Minimal）は常に提供し、
 * 保存済みレイアウトとプリセットのオーバーライドを JSON に保存する。
 */
data class LayoutLibrary(
    val savedLayouts: List<LayoutDefinition> = emptyList(),
    val presetOverrides: Map<LayoutPreset, LayoutPresetOverride> = emptyMap()
) {
    /** v2.1.4: ユーザーがプリセットとして追加した保存済みレイアウト。 */
    fun userPresets(): List<LayoutDefinition> = savedLayouts.filter { it.isUserPreset }

    /** v2.1.4: 通常の保存済みレイアウト（ユーザー追加プリセットを除く）。 */
    fun regularSavedLayouts(): List<LayoutDefinition> = savedLayouts.filterNot { it.isUserPreset }

    fun builtIns(): List<LayoutDefinition> = LayoutPreset.entries
        .filter { it != LayoutPreset.CUSTOM }
        .map { preset ->
            val base = LayoutDefinition(
                id = builtInId(preset),
                name = preset.label,
                kind = LayoutEntryKind.BUILT_IN,
                config = LayoutConfig(preset = preset),
                visibility = LayoutVisibility.defaultsForPreset(preset),
                basePreset = preset
            )
            val override = presetOverrides[preset] ?: return@map base
            base.copy(
                visibility = override.visibility ?: base.visibility,
                appearance = override.appearance ?: base.appearance,
                detail = override.detail ?: base.detail,
                portraitOverrides = override.portraitOverrides,
                landscapeOverrides = override.landscapeOverrides,
                updatedAt = override.updatedAt
            )
        }

    /** v2.1.4: 組み込みプリセットのオーバーライドを更新したライブラリを返す。 */
    fun withPresetOverride(
        preset: LayoutPreset,
        visibility: LayoutVisibility,
        appearance: LayoutAppearance,
        detail: LayoutDetailSettings,
        updatedAt: Long,
        portraitOverrides: LayoutOrientationOverrides = LayoutOrientationOverrides(),
        landscapeOverrides: LayoutOrientationOverrides = LayoutOrientationOverrides()
    ): LayoutLibrary {
        if (preset == LayoutPreset.CUSTOM) return this
        val normalizedAppearance = appearance.sanitized()
        val normalizedDetail = detail.sanitized()
        val defaults = LayoutVisibility.defaultsForPreset(preset)
        // すべて既定値に戻ったらオーバーライド自体を消して、初期状態へ戻す。
        return if (visibility == defaults &&
            normalizedAppearance == LayoutAppearance() &&
            normalizedDetail == LayoutDetailSettings() &&
            portraitOverrides.isEmpty &&
            landscapeOverrides.isEmpty
        ) {
            copy(presetOverrides = presetOverrides - preset)
        } else {
            copy(
                presetOverrides = presetOverrides + (preset to LayoutPresetOverride(
                    visibility = visibility,
                    appearance = normalizedAppearance,
                    detail = normalizedDetail,
                    updatedAt = updatedAt,
                    portraitOverrides = portraitOverrides,
                    landscapeOverrides = landscapeOverrides
                ))
            )
        }
    }

    fun all(): List<LayoutDefinition> = builtIns() + savedLayouts

    fun find(id: String?): LayoutDefinition? {
        if (id.isNullOrBlank()) return null
        // v2.1.9: 旧 Standard の ID（builtin:STANDARD / preset_standard など）は Dashboard へ読み替える。
        val canonical = canonicalLayoutId(id)
        return all().firstOrNull { it.id == canonical }
    }

    fun findSaved(id: String?): LayoutDefinition? {
        if (id.isNullOrBlank()) return null
        return savedLayouts.firstOrNull { it.id == id }
    }

    fun add(layout: LayoutDefinition): LayoutLibrary {
        require(layout.kind == LayoutEntryKind.SAVED) { "Built-in layouts cannot be inserted" }
        require(savedLayouts.none { it.id == layout.id }) { "Duplicate layout ID" }
        require(savedLayouts.size < MAX_SAVED_LAYOUTS) { "Layout limit reached" }
        return copy(savedLayouts = savedLayouts + layout.copy(config = layout.standaloneConfig()))
    }

    fun replace(layout: LayoutDefinition): LayoutLibrary {
        require(layout.kind == LayoutEntryKind.SAVED) { "Built-in layouts cannot be replaced" }
        val index = savedLayouts.indexOfFirst { it.id == layout.id }
        require(index >= 0) { "Saved layout not found" }
        return copy(
            savedLayouts = savedLayouts.toMutableList().also {
                it[index] = layout.copy(config = layout.standaloneConfig())
            }
        )
    }

    fun delete(id: String): LayoutLibrary =
        copy(savedLayouts = savedLayouts.filterNot { it.id == id })

    fun rename(id: String, rawName: String): LayoutLibrary {
        val name = sanitizeName(rawName) ?: return this
        val index = savedLayouts.indexOfFirst { it.id == id }
        if (index < 0) return this
        if (savedLayouts[index].name == name) return this
        return copy(
            savedLayouts = savedLayouts.toMutableList().also {
                it[index] = it[index].copy(name = name)
            }
        )
    }

    companion object {
        /** 保存できるカスタムレイアウトの上限数。 */
        const val MAX_SAVED_LAYOUTS = 30
        const val MAX_LAYOUT_NAME_LENGTH = 20
        /** v2.1.9: Standard を Dashboard へ統合したため、既定は Dashboard。 */
        const val DEFAULT_LAYOUT_ID = "builtin:DASHBOARD"

        fun builtInId(preset: LayoutPreset): String = "builtin:${preset.name}"

        /**
         * v2.1.9: レイアウト ID を正規化する。
         * 旧 Standard を指す `builtin:STANDARD`・`preset_standard`・`STANDARD` などは
         * `builtin:DASHBOARD` へ読み替える。通常の保存済み ID（`layout_...` など）はそのまま。
         */
        fun canonicalLayoutId(id: String?): String? {
            if (id.isNullOrBlank()) return id
            val trimmed = id.trim()
            val isBuiltIn = trimmed.startsWith("builtin:", ignoreCase = true)
            val isPresetAlias = trimmed.startsWith("preset_", ignoreCase = true)
            if (!isBuiltIn && !isPresetAlias) return trimmed
            val preset = LayoutPreset.fromName(trimmed) ?: return trimmed
            return builtInId(preset)
        }

        fun isBuiltInId(id: String?): Boolean = id?.startsWith("builtin:") == true

        fun sanitizeName(raw: String): String? =
            raw.trim().replace(Regex("\\s+"), " ").take(MAX_LAYOUT_NAME_LENGTH).ifBlank { null }

        /** 保存済みで重複しない ID を作る。 */
        fun newSavedId(now: Long, existing: List<LayoutDefinition>): String {
            var id = "layout_$now"
            var suffix = 1
            while (existing.any { it.id == id }) {
                id = "layout_${now}_${suffix++}"
            }
            return id
        }

        /** 重複しない既定の名前（「カスタム N」）。 */
        fun defaultSavedName(existing: List<LayoutDefinition>): String {
            var n = existing.size + 1
            while (existing.any { it.name == "カスタム $n" }) n++
            return "カスタム $n"
        }

        fun uniqueName(base: String, existing: List<LayoutDefinition>): String {
            val sanitized = sanitizeName(base) ?: defaultSavedName(existing)
            if (existing.none { it.name == sanitized }) return sanitized
            var n = 2
            while (true) {
                val suffix = " $n"
                val head = sanitized.take((MAX_LAYOUT_NAME_LENGTH - suffix.length).coerceAtLeast(1))
                val candidate = (head + suffix).trim()
                if (existing.none { it.name == candidate }) return candidate
                n++
            }
        }
    }
}

/** プリセットの見た目を引き継ぐ Custom 配置（widgets map）を作る。 */
fun seedCustomConfigFromPreset(
    preset: LayoutPreset,
    snapEnabled: Boolean = true
): LayoutConfig {
    val allowed = LayoutConfig.allowedForPreset(preset)
    val portrait = HashMap<WidgetId, WidgetConfig>()
    val landscape = HashMap<WidgetId, WidgetConfig>()
    for (id in WidgetId.ACTIVE) {
        val pPos = LayoutConfig.portraitDefaultPosition(id)
        val lPos = LayoutConfig.landscapeDefaultPosition(id)
        portrait[id] = WidgetConfig(
            visible = id in allowed,
            widthPercent = LayoutConfig.defaultWidthFor(id, landscape = false),
            positionXPercent = pPos?.first,
            positionYPercent = pPos?.second
        )
        landscape[id] = WidgetConfig(
            visible = id in allowed,
            widthPercent = LayoutConfig.defaultWidthFor(id, landscape = true),
            positionXPercent = lPos?.first,
            positionYPercent = lPos?.second
        )
    }
    return LayoutConfig(
        preset = LayoutPreset.CUSTOM,
        customOrder = LayoutConfig.normalizeOrder(WidgetId.DEFAULT_ORDER),
        widgets = portrait,
        landscapeOrder = LayoutConfig.normalizeOrder(WidgetId.DEFAULT_ORDER),
        landscapeWidgets = landscape,
        freePlacement = false,
        snapEnabled = snapEnabled
    )
}

/**
 * v2.1.2: 「一から新規作成（Custom）」の真っさらな Custom 配置を作る。
 *
 * 時計だけを表示した状態で、残りのウィジェットは非表示（あとから編集画面や
 * 配置編集で ON にできる）。位置は既定位置を入れておき、すぐドラッグで動かせる
 * よう自由配置（freePlacement = true）にしておく。
 */
fun seedBlankCustomConfig(
    snapEnabled: Boolean = true
): LayoutConfig {
    val portrait = HashMap<WidgetId, WidgetConfig>()
    val landscape = HashMap<WidgetId, WidgetConfig>()
    for (id in WidgetId.ACTIVE) {
        val pPos = LayoutConfig.portraitDefaultPosition(id)
        val lPos = LayoutConfig.landscapeDefaultPosition(id)
        val visible = id == WidgetId.CLOCK
        portrait[id] = WidgetConfig(
            visible = visible,
            widthPercent = LayoutConfig.defaultWidthFor(id, landscape = false),
            positionXPercent = pPos?.first,
            positionYPercent = pPos?.second
        )
        landscape[id] = WidgetConfig(
            visible = visible,
            widthPercent = LayoutConfig.defaultWidthFor(id, landscape = true),
            positionXPercent = lPos?.first,
            positionYPercent = lPos?.second
        )
    }
    return LayoutConfig(
        preset = LayoutPreset.CUSTOM,
        customOrder = LayoutConfig.normalizeOrder(WidgetId.DEFAULT_ORDER),
        widgets = portrait,
        landscapeOrder = LayoutConfig.normalizeOrder(WidgetId.DEFAULT_ORDER),
        landscapeWidgets = landscape,
        freePlacement = true,
        snapEnabled = snapEnabled
    )
}

/** 1 日の時間帯 1 件分（0:00 からの分・半開区間 [start, end)・start == end は終日）。 */
data class LayoutTimeBand(
    val id: String,
    val startMinute: Int,
    val endMinute: Int,
    val layoutId: String,
    val enabled: Boolean = true
)

/** 本番用／疑似用それぞれが独立して持つ時間帯プラン。 */
data class ProfileLayoutPlan(
    val defaultLayoutId: String = LayoutLibrary.DEFAULT_LAYOUT_ID,
    val scheduleEnabled: Boolean = false,
    val bands: List<LayoutTimeBand> = emptyList()
)

/** 時間帯の重複判定・包含判定（Android 非依存）。 */
object LayoutTimeBandRules {
    private const val DAY = 24 * 60

    /** 登録できる時間帯の上限。 */
    const val MAX_BANDS = 20

    /** 時刻ピッカーの分の刻み。 */
    const val MINUTE_STEP = 5

    data class Segment(val start: Int, val endExclusive: Int)

    fun segments(band: LayoutTimeBand): List<Segment> {
        val s = band.startMinute.coerceIn(0, DAY - 1)
        val e = band.endMinute.coerceIn(0, DAY - 1)
        return when {
            s == e -> listOf(Segment(0, DAY))
            s < e -> listOf(Segment(s, e))
            else -> listOf(Segment(s, DAY), Segment(0, e))
        }
    }

    fun overlaps(a: LayoutTimeBand, b: LayoutTimeBand): Boolean =
        segments(a).any { left ->
            segments(b).any { right ->
                left.start < right.endExclusive && right.start < left.endExclusive
            }
        }

    /**
     * 無効化中のルールも含め、登録済み時間帯との重複を返す（無ければ null）。
     * 自分自身（同じ ID）とは重ならないものとして扱う。
     */
    fun conflict(candidate: LayoutTimeBand, existing: List<LayoutTimeBand>): LayoutTimeBand? =
        existing.firstOrNull { it.id != candidate.id && overlaps(candidate, it) }

    fun contains(band: LayoutTimeBand, minuteOfDay: Int): Boolean {
        val t = minuteOfDay.coerceIn(0, DAY - 1)
        val s = band.startMinute.coerceIn(0, DAY - 1)
        val e = band.endMinute.coerceIn(0, DAY - 1)
        return when {
            s == e -> true
            s < e -> t >= s && t < e
            else -> t >= s || t < e
        }
    }

    fun isAllDay(band: LayoutTimeBand): Boolean =
        band.startMinute.coerceIn(0, DAY - 1) == band.endMinute.coerceIn(0, DAY - 1)

    fun crossesMidnight(band: LayoutTimeBand): Boolean =
        band.startMinute.coerceIn(0, DAY - 1) > band.endMinute.coerceIn(0, DAY - 1)

    fun minuteOfDay(hour: Int, minute: Int): Int =
        hour.coerceIn(0, 23) * 60 + minute.coerceIn(0, 59)

    fun formatTime(minutes: Int): String {
        val m = minutes.coerceIn(0, DAY - 1)
        return String.format(Locale.US, "%02d:%02d", m / 60, m % 60)
    }

    fun rangeText(band: LayoutTimeBand): String {
        val s = band.startMinute.coerceIn(0, DAY - 1)
        val e = band.endMinute.coerceIn(0, DAY - 1)
        return when {
            s == e -> "終日"
            s < e -> "${formatTime(s)}〜${formatTime(e)}"
            else -> "${formatTime(s)}〜翌${formatTime(e)}"
        }
    }

    fun newBandId(now: Long, existing: List<LayoutTimeBand>): String {
        var id = "band_$now"
        var suffix = 1
        while (existing.any { it.id == id }) {
            id = "band_${now}_${suffix++}"
        }
        return id
    }
}

/** ある時刻に表示するレイアウトの解決結果。 */
data class LayoutResolution(
    val definition: LayoutDefinition,
    val band: LayoutTimeBand? = null,
    val scheduled: Boolean = false,
    val usedDefault: Boolean = true
)

object LayoutResolver {
    private fun fallbackDefinition(library: LayoutLibrary): LayoutDefinition =
        library.find(LayoutLibrary.DEFAULT_LAYOUT_ID)
            ?: library.builtIns().firstOrNull()
            ?: LayoutDefinition(
                id = LayoutLibrary.DEFAULT_LAYOUT_ID,
                name = LayoutPreset.DASHBOARD.label,
                kind = LayoutEntryKind.BUILT_IN,
                config = LayoutConfig(preset = LayoutPreset.DASHBOARD),
                visibility = LayoutVisibility.defaultsForPreset(LayoutPreset.DASHBOARD),
                basePreset = LayoutPreset.DASHBOARD
            )

    fun resolve(
        library: LayoutLibrary,
        plan: ProfileLayoutPlan,
        minuteOfDay: Int
    ): LayoutDefinition = resolveWithRule(library, plan, minuteOfDay).definition

    fun resolveWithRule(
        library: LayoutLibrary,
        plan: ProfileLayoutPlan,
        minuteOfDay: Int
    ): LayoutResolution {
        if (plan.scheduleEnabled) {
            val match = plan.bands.firstOrNull { it.enabled && LayoutTimeBandRules.contains(it, minuteOfDay) }
            val target = match?.let { library.find(it.layoutId) }
            if (match != null && target != null) {
                return LayoutResolution(definition = target, band = match, scheduled = true, usedDefault = false)
            }
        }
        val def = library.find(plan.defaultLayoutId) ?: fallbackDefinition(library)
        return LayoutResolution(definition = def, band = null, scheduled = false, usedDefault = true)
    }

}

/**
 * 描画へ渡すときだけ、共通 AppSettings にレイアウト別表示設定（表示 ON/OFF）と
 * 画面・デザイン・自動化設定（[LayoutAppearance]）を反映する。
 * 保存はしない（SettingsRepository.persist には渡さない）。
 *
 * v2.5.24: [landscape] を指定すると、その向き専用の上書き設定（あれば）を重ねる。
 * 縦画面は [landscape] = false、横画面は true。
 */
fun AppSettings.withLayoutVisibility(layout: LayoutDefinition, landscape: Boolean = false): AppSettings {
    val v = layout.effectiveVisibility(landscape)
    val a = layout.effectiveAppearance(landscape).sanitized()
    val d = layout.effectiveDetail(landscape).sanitized()
    return copy(
        layout = layout.standaloneConfig(),
        showClock = v.showClock,
        showDate = v.showDate,
        showBattery = v.showBattery,
        showChargeEstimate = v.showChargeEstimate,
        showTemperature = v.showTemperature,
        showPowerWatt = v.showPowerWatt,
        showVoltage = v.showVoltage,
        showChargeSpeed = v.showChargeSpeed,
        showMedia = v.showMedia,
        showAlbumArt = v.showAlbumArt,
        showAudioVisualizer = v.showAudioVisualizer,
        showLyrics = v.showLyrics,
        chargingLayoutMode = v.chargingLayoutMode,
        // v2.1.3: 時計（24時間表記）・歌詞・RSS ニュース・メッセージ通知も
        //   アクティブなレイアウトの詳細設定を使う。
        use24HourFormat = d.use24HourFormat,
        lyricsDisplayMode = d.lyricsDisplayMode,
        lyricsFontSize = d.lyricsFontSize,
        lyricsAlignment = d.lyricsAlignment,
        lyricsBoldCurrent = d.lyricsBoldCurrent,
        showInterludeDots = d.showInterludeDots,
        // v2.3.17: 提供元表記は必須表示のため常に true。
        showLyricsAttribution = true,
        lyricsAttributionPosition = d.lyricsAttributionPosition,
        lyricsProviderOrder = d.lyricsProviderOrder,
        lyricsEnabledProviders = d.lyricsEnabledProviders,
        lyricsTimingOffsetMs = d.lyricsTimingOffsetMs,
        playerLeftButtonAction = a.playerLeftButtonAction,
        lyricsSizeTarget = d.lyricsSizeTarget,
        playerLyricsScalePercent = d.playerLyricsScalePercent,
        mainLyricsScalePercent = d.mainLyricsScalePercent,
        portraitJacketLyricsDisplay = d.portraitJacketLyricsDisplay,
        landscapeJacketLyricsDisplay = d.landscapeJacketLyricsDisplay,
        news = d.news.copy(
            cardsEnabled = v.showNewsCards,
            tickerEnabled = v.showNewsTicker
        ),
        notificationDisplayEnabled = d.notificationEnabled,
        notificationSelectedPackages = d.notificationSelectedPackages,
        notificationShowBody = d.notificationShowBody,
        notificationAllowAllApps = d.notificationAllowAllApps,
        notificationIconColorMode = d.notificationIconColorMode,
        // v2.1.2: 画面の向き・デザイン・明るさ・自動化もアクティブなレイアウトの設定を使う
        allowLandscape = a.allowLandscape,
        useMaterialYou = a.useMaterialYou,
        materialYouSource = a.materialYouSource,
        showMainAmbient = a.showMainAmbient,
        ambientAudioReactive = a.ambientAudioReactive,
        ambientStrength = a.ambientStrength,
        albumArtColorMode = a.albumArtColorMode,
        burnInProtectionEnabled = a.burnInProtectionEnabled,
        pixelShiftIntervalSec = a.pixelShiftIntervalSec,
        brightness = a.brightness,
        brightnessAuto = a.brightnessAuto,
        autoBrightnessMin = a.autoBrightnessMin,
        autoBrightnessMax = a.autoBrightnessMax,
        nightDimmingEnabled = a.nightDimmingEnabled,
        powerSavingMode = a.powerSavingMode,
        exitOnUnplug = a.exitOnUnplug,
        // v2.1.8: 画面全体の背景色・カード背景色
        screenBackgroundMode = a.screenBackgroundMode,
        screenBackgroundColorHex = a.screenBackgroundColorHex,
        cardBackgroundMode = a.cardBackgroundMode,
        cardBackgroundColorHex = a.cardBackgroundColorHex,
        cardBackgroundAlphaPercent = a.cardBackgroundAlphaPercent
    )
}

/** レイアウト JSON の変換（保存済みレイアウトだけを保存する）。 */
object LayoutLibraryCodec {
    // v2.1.4: 組み込みプリセットのオーバーライド（presetOverrides）を追加。
    // v2.1.8: appearance に背景色（画面全体・カード）を追加。version 5。
    // v2.5.24: 向き別の上書き設定（portrait / landscape）を追加。version 6。
    //   version 1（appearance なし）・2（detail なし）・3（presetOverrides なし）・4（背景色なし）・5（向き別上書きなし）も読める。
    private const val VERSION = 6

    /** v2.1.3: 読み込み結果。appearance / detail が無い旧データの ID を移行のために返す。 */
    data class Decoded(
        val library: LayoutLibrary,
        val missingAppearanceIds: Set<String> = emptySet(),
        val missingDetailIds: Set<String> = emptySet(),
        /** v2.3.18: 壊れていて読み飛ばした保存済みレイアウトの件数。 */
        val droppedSavedCount: Int = 0
    )

    fun encode(library: LayoutLibrary): String {
        val entries = JSONArray()
        library.savedLayouts.take(LayoutLibrary.MAX_SAVED_LAYOUTS).forEach { item ->
            val v = item.visibility
            entries.put(JSONObject().apply {
                put("id", item.id)
                put("name", item.name)
                put("basePreset", item.basePreset.name)
                put("createdAt", item.createdAt)
                put("updatedAt", item.updatedAt)
                if (item.fromScratch) put("fromScratch", true)
                put("config", JSONObject(LayoutConfigCodec.encode(item.standaloneConfig())))
                put("visibility", JSONObject().apply {
                    put("showClock", v.showClock)
                    put("showDate", v.showDate)
                    put("showBattery", v.showBattery)
                    put("showChargeEstimate", v.showChargeEstimate)
                    put("showTemperature", v.showTemperature)
                    put("showPowerWatt", v.showPowerWatt)
                    put("showVoltage", v.showVoltage)
                    put("showChargeSpeed", v.showChargeSpeed)
                    put("showMedia", v.showMedia)
                    put("showAlbumArt", v.showAlbumArt)
                    put("showAudioVisualizer", v.showAudioVisualizer)
                    put("showLyrics", v.showLyrics)
                    put("showNewsCards", v.showNewsCards)
                    put("showNewsTicker", v.showNewsTicker)
                    put("showNotification", v.showNotification)
                    put("chargingLayoutMode", v.chargingLayoutMode.name)
                })
                put("appearance", encodeAppearance(item.appearance))
                put("detail", LayoutDetailCodec.encode(item.detail))
                if (!item.portraitOverrides.isEmpty) {
                    put("portrait", encodeOrientationOverrides(item.portraitOverrides))
                }
                if (!item.landscapeOverrides.isEmpty) {
                    put("landscape", encodeOrientationOverrides(item.landscapeOverrides))
                }
                if (item.isUserPreset) put("userPreset", true)
            })
        }
        val overrides = JSONObject()
        library.presetOverrides.forEach { (preset, o) ->
            if (preset == LayoutPreset.CUSTOM) return@forEach
            overrides.put(preset.name, JSONObject().apply {
                o.visibility?.let { put("visibility", encodeVisibility(it)) }
                o.appearance?.let { put("appearance", encodeAppearance(it)) }
                o.detail?.let { put("detail", LayoutDetailCodec.encode(it)) }
                if (!o.portraitOverrides.isEmpty) put("portrait", encodeOrientationOverrides(o.portraitOverrides))
                if (!o.landscapeOverrides.isEmpty) put("landscape", encodeOrientationOverrides(o.landscapeOverrides))
                put("updatedAt", o.updatedAt)
            })
        }
        return JSONObject()
            .put("version", VERSION)
            .put("savedLayouts", entries)
            .put("presetOverrides", overrides)
            .toString()
    }

    private fun encodeVisibility(v: LayoutVisibility): JSONObject = JSONObject().apply {
        put("showClock", v.showClock)
        put("showDate", v.showDate)
        put("showBattery", v.showBattery)
        put("showChargeEstimate", v.showChargeEstimate)
        put("showTemperature", v.showTemperature)
        put("showPowerWatt", v.showPowerWatt)
        put("showVoltage", v.showVoltage)
        put("showChargeSpeed", v.showChargeSpeed)
        put("showMedia", v.showMedia)
        put("showAlbumArt", v.showAlbumArt)
        put("showAudioVisualizer", v.showAudioVisualizer)
        put("showLyrics", v.showLyrics)
        put("showNewsCards", v.showNewsCards)
        put("showNewsTicker", v.showNewsTicker)
        put("showNotification", v.showNotification)
        put("chargingLayoutMode", v.chargingLayoutMode.name)
    }

    private fun decodeVisibility(o: JSONObject?, defaults: LayoutVisibility): LayoutVisibility = LayoutVisibility(
        showClock = o?.optBoolean("showClock", defaults.showClock) ?: defaults.showClock,
        showDate = o?.optBoolean("showDate", defaults.showDate) ?: defaults.showDate,
        showBattery = o?.optBoolean("showBattery", defaults.showBattery) ?: defaults.showBattery,
        showChargeEstimate = o?.optBoolean("showChargeEstimate", defaults.showChargeEstimate) ?: defaults.showChargeEstimate,
        showTemperature = o?.optBoolean("showTemperature", defaults.showTemperature) ?: defaults.showTemperature,
        showPowerWatt = o?.optBoolean("showPowerWatt", defaults.showPowerWatt) ?: defaults.showPowerWatt,
        showVoltage = o?.optBoolean("showVoltage", defaults.showVoltage) ?: defaults.showVoltage,
        showChargeSpeed = o?.optBoolean("showChargeSpeed", defaults.showChargeSpeed) ?: defaults.showChargeSpeed,
        showMedia = o?.optBoolean("showMedia", defaults.showMedia) ?: defaults.showMedia,
        showAlbumArt = o?.optBoolean("showAlbumArt", defaults.showAlbumArt) ?: defaults.showAlbumArt,
        showAudioVisualizer = o?.optBoolean("showAudioVisualizer", defaults.showAudioVisualizer) ?: defaults.showAudioVisualizer,
        showLyrics = o?.optBoolean("showLyrics", defaults.showLyrics) ?: defaults.showLyrics,
        showNewsCards = o?.optBoolean("showNewsCards", defaults.showNewsCards) ?: defaults.showNewsCards,
        showNewsTicker = o?.optBoolean("showNewsTicker", defaults.showNewsTicker) ?: defaults.showNewsTicker,
        showNotification = o?.optBoolean("showNotification", defaults.showNotification) ?: defaults.showNotification,
        chargingLayoutMode = ChargingLayoutMode.fromName(o?.optString("chargingLayoutMode") ?: "")
            ?: defaults.chargingLayoutMode
    )

    /** v2.5.24: 向き別の上書き設定（null の項目は書かない）。 */
    private fun encodeOrientationOverrides(o: LayoutOrientationOverrides): JSONObject = JSONObject().apply {
        o.visibility?.let { put("visibility", encodeVisibility(it)) }
        o.appearance?.let { put("appearance", encodeAppearance(it)) }
        o.detail?.let { put("detail", LayoutDetailCodec.encode(it)) }
    }

    /** v2.5.24: 向き別の上書き設定を読む。無い項目は null（＝共有設定を使う）。 */
    private fun decodeOrientationOverrides(o: JSONObject?): LayoutOrientationOverrides {
        if (o == null) return LayoutOrientationOverrides()
        return LayoutOrientationOverrides(
            visibility = o.optJSONObject("visibility")?.let { decodeVisibility(it, LayoutVisibility()) },
            appearance = o.optJSONObject("appearance")?.let { decodeAppearance(it) },
            detail = o.optJSONObject("detail")?.let { LayoutDetailCodec.decode(it) }
        )
    }

    fun encodeAppearance(a: LayoutAppearance): JSONObject = JSONObject().apply {
        put("allowLandscape", a.allowLandscape)
        put("useMaterialYou", a.useMaterialYou)
        put("materialYouSource", a.materialYouSource.name)
        put("showMainAmbient", a.showMainAmbient)
        put("ambientAudioReactive", a.ambientAudioReactive)
        put("ambientStrength", a.ambientStrength.name)
        put("albumArtColorMode", a.albumArtColorMode.name)
        put("burnInProtectionEnabled", a.burnInProtectionEnabled)
        put("pixelShiftIntervalSec", a.pixelShiftIntervalSec)
        put("brightness", a.brightness.toDouble())
        put("brightnessAuto", a.brightnessAuto)
        put("autoBrightnessMin", a.autoBrightnessMin.toDouble())
        put("autoBrightnessMax", a.autoBrightnessMax.toDouble())
        put("nightDimmingEnabled", a.nightDimmingEnabled)
        put("powerSavingMode", a.powerSavingMode)
        put("exitOnUnplug", a.exitOnUnplug)
        // v2.1.8: 画面全体の背景色・カード背景
        put("screenBackgroundMode", a.screenBackgroundMode.name)
        put("screenBackgroundColorHex", a.screenBackgroundColorHex)
        put("cardBackgroundMode", a.cardBackgroundMode.name)
        put("cardBackgroundColorHex", a.cardBackgroundColorHex)
        put("cardBackgroundAlphaPercent", a.cardBackgroundAlphaPercent)
        // v2.5.18: 音楽プレーヤー左端のボタンの割り当て
        put("playerLeftButtonAction", a.playerLeftButtonAction.name)
    }

    fun decodeAppearance(o: JSONObject?): LayoutAppearance {
        if (o == null) return LayoutAppearance()
        val defaults = LayoutAppearance()
        return LayoutAppearance(
            allowLandscape = o.optBoolean("allowLandscape", defaults.allowLandscape),
            useMaterialYou = o.optBoolean("useMaterialYou", defaults.useMaterialYou),
            materialYouSource = DesignPreferencesStorage.enumOrDefault(
                name = o.optString("materialYouSource", "").ifBlank { null },
                fallback = defaults.materialYouSource
            ),
            showMainAmbient = o.optBoolean("showMainAmbient", defaults.showMainAmbient),
            ambientAudioReactive = o.optBoolean("ambientAudioReactive", defaults.ambientAudioReactive),
            ambientStrength = DesignPreferencesStorage.enumOrDefault(
                name = o.optString("ambientStrength", "").ifBlank { null },
                fallback = defaults.ambientStrength
            ),
            albumArtColorMode = DesignPreferencesStorage.enumOrDefault(
                name = o.optString("albumArtColorMode", "").ifBlank { null },
                fallback = defaults.albumArtColorMode
            ),
            burnInProtectionEnabled = o.optBoolean("burnInProtectionEnabled", defaults.burnInProtectionEnabled),
            pixelShiftIntervalSec = o.optInt("pixelShiftIntervalSec", defaults.pixelShiftIntervalSec),
            brightness = o.optDouble("brightness", defaults.brightness.toDouble()).toFloat(),
            brightnessAuto = o.optBoolean("brightnessAuto", defaults.brightnessAuto),
            autoBrightnessMin = o.optDouble("autoBrightnessMin", defaults.autoBrightnessMin.toDouble()).toFloat(),
            autoBrightnessMax = o.optDouble("autoBrightnessMax", defaults.autoBrightnessMax.toDouble()).toFloat(),
            nightDimmingEnabled = o.optBoolean("nightDimmingEnabled", defaults.nightDimmingEnabled),
            powerSavingMode = o.optBoolean("powerSavingMode", defaults.powerSavingMode),
            exitOnUnplug = o.optBoolean("exitOnUnplug", defaults.exitOnUnplug),
            // v2.1.8: 画面全体の背景色・カード背景（無い旧 JSON は既定＝従来の見た目）
            screenBackgroundMode = ScreenBackgroundMode.fromName(o.optString("screenBackgroundMode", ""))
                ?: defaults.screenBackgroundMode,
            screenBackgroundColorHex = o.optString("screenBackgroundColorHex", defaults.screenBackgroundColorHex)
                .ifBlank { defaults.screenBackgroundColorHex },
            cardBackgroundMode = CardBackgroundMode.fromName(o.optString("cardBackgroundMode", ""))
                ?: defaults.cardBackgroundMode,
            cardBackgroundColorHex = o.optString("cardBackgroundColorHex", defaults.cardBackgroundColorHex)
                .ifBlank { defaults.cardBackgroundColorHex },
            cardBackgroundAlphaPercent = o.optInt("cardBackgroundAlphaPercent", defaults.cardBackgroundAlphaPercent),
            // v2.5.18: 音楽プレーヤー左端のボタンの割り当て（無い旧 JSON は既定のシャッフル）
            playerLeftButtonAction = PlayerLeftButtonAction.fromName(o.optString("playerLeftButtonAction", ""))
                ?: defaults.playerLeftButtonAction
        ).sanitized()
    }

    fun decode(raw: String?): LayoutLibrary? = decodeDetailed(raw)?.library

    fun decodeDetailed(raw: String?): Decoded? {
        if (raw.isNullOrBlank()) return null
        return try {
            val root = JSONObject(raw)
            val array = root.optJSONArray("savedLayouts") ?: JSONArray()
            val layouts = ArrayList<LayoutDefinition>()
            val missingAppearance = LinkedHashSet<String>()
            val missingDetail = LinkedHashSet<String>()
            // v2.3.18: 要素単位で runCatching し、壊れた1件だけをスキップして残りの保存済み
            //   レイアウトを救う（以前は1件の破損で全体が null になっていた）。
            var dropped = 0
            for (i in 0 until array.length()) {
                if (layouts.size >= LayoutLibrary.MAX_SAVED_LAYOUTS) break
                val item = array.optJSONObject(i)
                if (item == null) {
                    dropped++
                    continue
                }
                val parsedResult = runCatching {
                    val id = item.optString("id", "").trim()
                    if (id.isBlank() || id.startsWith("builtin:") || layouts.any { it.id == id }) {
                        return@runCatching null
                    }
                    val config = LayoutConfigCodec.decode(item.optJSONObject("config")?.toString())
                        ?: return@runCatching null
                    val visibility = decodeVisibility(item.optJSONObject("visibility"), LayoutVisibility())
                    val appearanceObj = item.optJSONObject("appearance")
                    val detailObj = item.optJSONObject("detail")
                    val appearance = decodeAppearance(appearanceObj)
                    val detail = LayoutDetailCodec.decode(detailObj)
                    val basePreset = LayoutPreset.fromName(item.optString("basePreset", ""))
                        ?: config.preset
                    val rawName = item.optString("name", "")
                    Triple(
                        LayoutDefinition(
                            id = id,
                            name = LayoutLibrary.sanitizeName(rawName) ?: "レイアウト ${layouts.size + 1}",
                            kind = LayoutEntryKind.SAVED,
                            config = config.copy(
                                customSlots = emptyList(),
                                activeCustomSlotId = null,
                                scheduleEnabled = false,
                                scheduleRules = emptyList()
                            ),
                            visibility = visibility,
                            createdAt = item.optLong("createdAt", 0L),
                            updatedAt = item.optLong("updatedAt", 0L),
                            basePreset = basePreset,
                            appearance = appearance,
                            detail = detail,
                            // v2.5.24: 向き別の上書き設定（無い旧データは共有設定を使う）
                            portraitOverrides = decodeOrientationOverrides(item.optJSONObject("portrait")),
                            landscapeOverrides = decodeOrientationOverrides(item.optJSONObject("landscape")),
                            fromScratch = item.optBoolean("fromScratch", false),
                            isUserPreset = item.optBoolean("userPreset", false)
                        ),
                        appearanceObj == null,
                        detailObj == null
                    )
                }
                if (parsedResult.isFailure) {
                    dropped++
                    continue
                }
                val parsed = parsedResult.getOrNull() ?: continue
                val (definition, missingApp, missingDet) = parsed
                if (missingApp) missingAppearance += definition.id
                if (missingDet) missingDetail += definition.id
                layouts += definition
            }
            val overrides = LinkedHashMap<LayoutPreset, LayoutPresetOverride>()
            val overridesObj = root.optJSONObject("presetOverrides")
            if (overridesObj != null) {
                for (preset in LayoutPreset.entries) {
                    if (preset == LayoutPreset.CUSTOM) continue
                    // v2.3.18: オーバーライド1件の破損でも他のプリセットの設定を失わない。
                    runCatching {
                        var o = overridesObj.optJSONObject(preset.name)
                        // v2.1.9: 旧 Standard のオーバーライド設定は Dashboard 側が空なら引き継ぐ。
                        if (preset == LayoutPreset.DASHBOARD && !hasOverrideContent(o)) {
                            val legacy = overridesObj.optJSONObject("STANDARD")
                            if (hasOverrideContent(legacy)) o = legacy
                        }
                        if (o == null) return@runCatching
                        val defaults = LayoutVisibility.defaultsForPreset(preset)
                        val visibility = o.optJSONObject("visibility")?.let { decodeVisibility(it, defaults) }
                        val appearance = o.optJSONObject("appearance")?.let { decodeAppearance(it) }
                        val detail = o.optJSONObject("detail")?.let { LayoutDetailCodec.decode(it) }
                        // v2.5.24: 向き別の上書き設定
                        val portraitOverrides = decodeOrientationOverrides(o.optJSONObject("portrait"))
                        val landscapeOverrides = decodeOrientationOverrides(o.optJSONObject("landscape"))
                        if (visibility != null || appearance != null || detail != null ||
                            !portraitOverrides.isEmpty || !landscapeOverrides.isEmpty
                        ) {
                            overrides[preset] = LayoutPresetOverride(
                                visibility = visibility,
                                appearance = appearance,
                                detail = detail,
                                updatedAt = o.optLong("updatedAt", 0L),
                                portraitOverrides = portraitOverrides,
                                landscapeOverrides = landscapeOverrides
                            )
                        }
                    }
                }
            }
            Decoded(LayoutLibrary(layouts, overrides), missingAppearance, missingDetail, dropped)
        } catch (_: Throwable) {
            null
        }
    }

    /** v2.1.9: プリセットのオーバーライドに実際の設定が入っているか（空の JSON は空とみなす）。 */
    private fun hasOverrideContent(o: JSONObject?): Boolean {
        if (o == null) return false
        return o.has("visibility") || o.has("appearance") || o.has("detail") ||
            o.has("portrait") || o.has("landscape")
    }
}

/** 時間帯プランの JSON 変換。重複していた時間帯は読み込み時に読み飛ばし、件数を返す。 */
object ProfileLayoutPlanCodec {
    data class DecodeResult(
        val plan: ProfileLayoutPlan,
        val skippedConflicts: Int = 0,
        val droppedInvalid: Int = 0
    )

    fun encode(plan: ProfileLayoutPlan): String {
        val bands = JSONArray()
        plan.bands.take(LayoutTimeBandRules.MAX_BANDS).forEach { band ->
            bands.put(JSONObject().apply {
                put("id", band.id)
                put("startMinute", band.startMinute)
                put("endMinute", band.endMinute)
                put("layoutId", band.layoutId)
                put("enabled", band.enabled)
            })
        }
        return JSONObject()
            .put("version", 1)
            .put("defaultLayoutId", plan.defaultLayoutId)
            .put("scheduleEnabled", plan.scheduleEnabled)
            .put("bands", bands)
            .toString()
    }

    fun decode(raw: String?): ProfileLayoutPlan? = decodeWithReport(raw)?.plan

    fun decodeWithReport(raw: String?): DecodeResult? {
        if (raw.isNullOrBlank()) return null
        return try {
            val root = JSONObject(raw)
            val array = root.optJSONArray("bands") ?: JSONArray()
            val bands = ArrayList<LayoutTimeBand>()
            var skipped = 0
            var dropped = 0
            for (i in 0 until array.length()) {
                if (bands.size >= LayoutTimeBandRules.MAX_BANDS) break
                val item = array.optJSONObject(i) ?: continue
                val start = item.optInt("startMinute", -1)
                val end = item.optInt("endMinute", -1)
                var id = item.optString("id", "").trim().ifBlank { "band-$i" }
                var suffix = 1
                while (bands.any { it.id == id }) {
                    id = "${id}_${suffix++}"
                }
                val rawLayoutId = item.optString("layoutId", "").trim()
                val layoutId = LayoutLibrary.canonicalLayoutId(rawLayoutId) ?: ""
                if (start !in 0 until 1440 || end !in 0 until 1440 || layoutId.isBlank()) {
                    dropped++
                    continue
                }
                val candidate = LayoutTimeBand(id, start, end, layoutId, item.optBoolean("enabled", true))
                if (LayoutTimeBandRules.conflict(candidate, bands) == null) {
                    bands += candidate
                } else {
                    skipped++
                }
            }
            DecodeResult(
                plan = ProfileLayoutPlan(
                    defaultLayoutId = LayoutLibrary.canonicalLayoutId(
                        root.optString("defaultLayoutId", LayoutLibrary.DEFAULT_LAYOUT_ID)
                            .ifBlank { LayoutLibrary.DEFAULT_LAYOUT_ID }
                    ) ?: LayoutLibrary.DEFAULT_LAYOUT_ID,
                    scheduleEnabled = root.optBoolean("scheduleEnabled", false),
                    bands = bands
                ),
                skippedConflicts = skipped,
                droppedInvalid = dropped
            )
        } catch (_: Throwable) {
            null
        }
    }
}

/** 本番・疑似のプランが参照しているレイアウト ID の集合。 */
fun LayoutLibrary.referencedLayoutIds(realPlan: ProfileLayoutPlan, pseudoPlan: ProfileLayoutPlan): Set<String> {
    val ids = LinkedHashSet<String>()
    fun collect(plan: ProfileLayoutPlan) {
        if (plan.defaultLayoutId.isNotBlank()) ids += plan.defaultLayoutId
        if (plan.scheduleEnabled) {
            plan.bands.filter { it.enabled }.forEach { if (it.layoutId.isNotBlank()) ids += it.layoutId }
        }
    }
    collect(realPlan)
    collect(pseudoPlan)
    return ids
}

fun LayoutLibrary.anyReferencedUsesNewsCards(realPlan: ProfileLayoutPlan, pseudoPlan: ProfileLayoutPlan): Boolean {
    val ids = referencedLayoutIds(realPlan, pseudoPlan)
    val targets = all().filter { it.id in ids }
    val effective = if (targets.isEmpty()) all() else targets
    return effective.any { it.visibility.showNewsCards }
}

fun LayoutLibrary.anyReferencedUsesNewsTicker(realPlan: ProfileLayoutPlan, pseudoPlan: ProfileLayoutPlan): Boolean {
    val ids = referencedLayoutIds(realPlan, pseudoPlan)
    val targets = all().filter { it.id in ids }
    val effective = if (targets.isEmpty()) all() else targets
    return effective.any { it.visibility.showNewsTicker }
}

/**
 * RSS の取得判定（NewsSettings.needsFetch）用。
 *
 * 表示 ON/OFF をレイアウトごとに移したため、「いま表示中のレイアウトだけ」ではなく
 * 「本番・疑似のプランが参照しているレイアウトの中に、ニュースカード／テロップを使うものが
 * あるか」で取得するかどうかを決める。表示が一時的に OFF でも、次の時間帯で必要な取得は止めない。
 */
fun NewsSettings.withLibraryFetchDecision(
    library: LayoutLibrary,
    realPlan: ProfileLayoutPlan,
    pseudoPlan: ProfileLayoutPlan
): NewsSettings = copy(
    cardsEnabled = library.anyReferencedUsesNewsCards(realPlan, pseudoPlan),
    tickerEnabled = library.anyReferencedUsesNewsTicker(realPlan, pseudoPlan)
)

/**
 * v2.1.3: そのレイアウトで実際に使う RSS ニュース設定。
 * 詳細設定（フィード・更新間隔・件数・速度など）に、表示 ON/OFF を重ねたもの。
 */
fun LayoutDefinition.effectiveNewsSettings(): NewsSettings = detail.news.copy(
    cardsEnabled = visibility.showNewsCards,
    tickerEnabled = visibility.showNewsTicker
)

/**
 * v2.1.3: 通知リスナーがキューに入れてよいか（admission）の判定を、
 * 本番・疑似のプランが参照しているレイアウトの通知設定から作る。
 *
 * 通知の対象アプリ・「すべてのアプリ」・本文表示・ON/OFF がレイアウトごとに
 * 分かれたため、参照中のどれかのレイアウトで許可されていれば受け取る
 * （実際に画面に出すときは、その画面のレイアウトの設定で絞り込む）。
 */
fun LayoutLibrary.referencedNotificationAdmission(
    realPlan: ProfileLayoutPlan,
    pseudoPlan: ProfileLayoutPlan
): NotificationPreferences {
    val ids = referencedLayoutIds(realPlan, pseudoPlan)
    val targets = all().filter { it.id in ids }.ifEmpty { all() }
    val prefs = targets.map { it.detail.toNotificationPreferences() }
    if (prefs.isEmpty()) return NotificationPreferences(enabled = false)
    return NotificationPreferences(
        enabled = prefs.any { it.enabled },
        selectedPackages = prefs.flatMap { it.selectedPackages }.toSet(),
        showBody = prefs.any { it.showBody },
        allowAllApps = prefs.any { it.allowAllApps },
        iconColorMode = NotificationIconColorMode.ORIGINAL
    )
}
