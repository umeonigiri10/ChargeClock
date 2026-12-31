package com.umeonigiri.chargescreensaver.data

import android.content.Context
import android.content.SharedPreferences
import com.umeonigiri.chargescreensaver.lyrics.LyricsProvider
import com.umeonigiri.chargescreensaver.lyrics.LyricsTiming
import com.umeonigiri.chargescreensaver.notifications.NotificationIconColorMode
import com.umeonigiri.chargescreensaver.notifications.NotificationPreferences
import com.umeonigiri.chargescreensaver.notifications.NotificationPreferencesStorage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AlbumArtColorMode {
    ORIGINAL,
    MATERIAL_YOU,
    MONOCHROME
}

/**
 * 充電関連（バッテリー残量＋充電情報）のまとめ方（v2.0.2）。
 *
 * - [COMBINED]: 1つの枠にまとめる（左に大きな残量％とバー、右に状態・速度・温度・電圧・電力・予測）。既定。
 * - [LEGACY_SPLIT]: バッテリー残量と充電情報を別々のカードに分けて表示する。
 *
 * v2.5.24: 依頼「v1.xと同じじゃなくて『分ける』と『まとめる』みたいな文言に変え」で
 * ラベル・説明をやさしい表現へ統一した（内部の enum 名は保存値の互換のためそのまま）。
 */
enum class ChargingLayoutMode(val label: String, val description: String) {
    COMBINED(
        label = "まとめて表示",
        description = "バッテリー残量と充電情報を1つのカードにまとめて表示します"
    ),
    LEGACY_SPLIT(
        label = "分けて表示",
        description = "バッテリー残量と充電情報を別々のカードで表示します"
    );

    companion object {
        fun fromName(name: String?): ChargingLayoutMode? {
            if (name.isNullOrBlank()) return null
            return entries.firstOrNull { it.name == name }
        }
    }
}

/**
 * 設定プロファイル（v1.4.8）。
 *
 * 同じアプリでも、**本当のスクリーンセーバー**（Android の DreamService。充電中に端末が
 * 自動で出す画面）と、**疑似スクリーンセーバー**（アプリの「プレビュー」で開く画面）では
 * 出したいものが違う。そこで設定を2つに分け、それぞれ独立して保存・編集できるようにした。
 *
 * - [REAL_SCREENSAVER] は従来の SharedPreferences（`charge_clock_prefs`）をそのまま使うので、
 *   アップデート前の設定がそのまま残る。
 * - [PSEUDO_SCREENSAVER] は別の SharedPreferences（`charge_clock_pseudo_prefs`）に保存し、
 *   一度も保存されていない初回だけ、本番の設定一式をコピーして初期値にする。
 */
enum class SettingsProfile(
    val label: String,
    val shortLabel: String,
    val description: String
) {
    REAL_SCREENSAVER(
        label = "本当のスクリーンセーバー",
        shortLabel = "本番",
        description = "充電中に端末が自動で出す画面（Android のスクリーンセーバー）に効きます"
    ),
    PSEUDO_SCREENSAVER(
        label = "疑似スクリーンセーバー",
        shortLabel = "疑似",
        description = "アプリの「プレビュー」で開く画面に効きます"
    );

    /** もう一方のプロファイル。 */
    val other: SettingsProfile
        get() = if (this == REAL_SCREENSAVER) PSEUDO_SCREENSAVER else REAL_SCREENSAVER

}

data class AppSettings(
    // 表示設定
    val showClock: Boolean = true,
    val showDate: Boolean = true,
    val showBattery: Boolean = true,
    val showChargeEstimate: Boolean = true,
    val showMedia: Boolean = true,
    val showAlbumArt: Boolean = true,
    // v1.3.0: 再生中の曲の同期歌詞（LRCLIB）
    val showLyrics: Boolean = true,
    // v1.4.9: 再生中の音楽に合わせて動くオーディオビジュアライザー（シークバーの右）
    val showAudioVisualizer: Boolean = true,
    // v1.4.6: 歌詞の詳しい表示設定（すべて既定値は v1.4.5 までの見た目と同じ）
    val lyricsDisplayMode: LyricsDisplayMode = LyricsDisplayMode.EXPAND_ON_TAP,
    val lyricsFontSize: LyricsFontSize = LyricsFontSize.MEDIUM,
    val lyricsAlignment: LyricsAlignment = LyricsAlignment.CENTER,
    val lyricsBoldCurrent: Boolean = true,
    val showInterludeDots: Boolean = true,
    val showLyricsAttribution: Boolean = true,
    // v1.4.7: 提供元（Lyrics by LRCLIB）を出す場所（既定は音楽部分の右上）
    val lyricsAttributionPosition: LyricsAttributionPosition = LyricsAttributionPosition.MEDIA_TOP_RIGHT,
    // v1.6.0: 歌詞の提供元の優先順位とON/OFF
    val lyricsProviderOrder: List<LyricsProvider> = LyricsProvider.DEFAULT_ORDER,
    val lyricsEnabledProviders: Set<LyricsProvider> = LyricsProvider.DEFAULT_ORDER.toSet(),
    // v1.6.9: 歌詞のタイミング調整（ミリ秒。＋で早く、－で遅く。v2.5.18 から既定は0.0秒）
    val lyricsTimingOffsetMs: Int = LyricsTiming.DEFAULT_OFFSET_MS,
    /**
     * v2.5.18: 音楽プレーヤーモードの1番左のボタンに割り当てる機能（既定はシャッフル）。
     * 実際の描画は、アクティブなレイアウトの [LayoutAppearance.playerLeftButtonAction] を
     * [withLayoutVisibility] で重ねた値を使う。
     */
    val playerLeftButtonAction: PlayerLeftButtonAction = PlayerLeftButtonAction.DEFAULT,
    // v1.9.2: 歌詞の大きさ（プレーヤー／通常画面それぞれの倍率 % と、どちらを動かすか）
    val lyricsSizeTarget: LyricsSizeTarget = LyricsSizeTarget.DEFAULT,
    val playerLyricsScalePercent: Int = LyricsSizeScale.DEFAULT_PERCENT,
    val mainLyricsScalePercent: Int = LyricsSizeScale.DEFAULT_PERCENT,
    // v2.3.15: ジャケット拡大中（曲タブ）の歌詞表示スタイル（縦画面・横画面で独立。既定はどちらも複数行）
    val portraitJacketLyricsDisplay: JacketLyricsDisplay = JacketLyricsDisplay.DEFAULT,
    val landscapeJacketLyricsDisplay: JacketLyricsDisplay = JacketLyricsDisplay.DEFAULT,
    val albumArtColorMode: AlbumArtColorMode = AlbumArtColorMode.MATERIAL_YOU,
    val useMaterialYou: Boolean = true,
    // v1.8.0: Material You の色を壁紙から作るか、再生中のジャケットから作るか。
    // v2.5.29: 既定をジャケット色ベース（ALBUM_ART）へ変更した（ジャケットが無い・白黒のときは壁紙へ戻る）。
    val materialYouSource: MaterialYouSource = MaterialYouSource.ALBUM_ART,
    // v1.8.0: 通常画面（メイン）にもジャケット色のアンビエント背景を出すか
    // v1.9.2: 既定をONにした（依頼：「アンビエント反映されてないんだよね」。
    //   画面側でアンビエントの上に黒い面が重なっていたのも合わせて直した）
    val showMainAmbient: Boolean = true,
    // v1.8.1: 再生中の音に合わせてアンビエントを動かすか（既定ON）と、アンビエントの強さ
    val ambientAudioReactive: Boolean = true,
    val ambientStrength: AmbientStrength = AmbientStrength.DEFAULT,

    // 動作設定
    /**
     * 手動モードの画面輝度（v1.9.23 までと同じ）。
     * v1.9.24: 自動モードでも、手動へ戻したときのためにこの値をそのまま残す（上書きしない）。
     */
    val brightness: Float = 0.65f,
    /**
     * 自動輝度（v1.9.24 → v2.5.0）。
     *
     * 依頼（メール2）「設定画面で『自動』と『手動』を切り替えられるようにする」。
     * v2.5.0 から「自動」はアプリ独自の照度センサー計算をやめ、
     * OS の明るさ設定（端末の自動明るさ調整を含む）にそのまま従う（[BrightnessPolicy]）。
     */
    val brightnessAuto: Boolean = false,
    /** v1.9.24 の照度センサー自動の最低輝度（v2.5.0 では未使用。保存値の互換のため残す）。 */
    val autoBrightnessMin: Float = AutoBrightness.DEFAULT_MIN,
    /** v1.9.24 の照度センサー自動の最高輝度（v2.5.0 では未使用。保存値の互換のため残す）。 */
    val autoBrightnessMax: Float = AutoBrightness.DEFAULT_MAX,
    val burnInProtectionEnabled: Boolean = true,
    val pixelShiftIntervalSec: Int = 120,
    val nightDimmingEnabled: Boolean = true,
    val powerSavingMode: Boolean = false,
    /**
     * v1.9.0: 横向きを許可する。
     *
     * 依頼：「設定に横向きを許可するボタンを追加しとこう」。
     * OFF（既定）はこれまでどおり縦画面で固定、ON にすると端末の向きに合わせて回転し、
     * 横長のときは2列のレイアウトで表示する。
     * 以前の「縦画面を維持」の逆の意味なので、保存キー `keepPortrait` も裏で一緒に更新する。
     */
    val allowLandscape: Boolean = false,
    val use24HourFormat: Boolean = true,
    val exitOnUnplug: Boolean = true,

    // 追加表示設定
    val showTemperature: Boolean = false,
    val showPowerWatt: Boolean = false,
    val showVoltage: Boolean = false,
    val showChargeSpeed: Boolean = false,
    // v2.0.2: 充電関連（バッテリー残量＋充電情報）のまとめ方。既定は統合1枠。
    val chargingLayoutMode: ChargingLayoutMode = ChargingLayoutMode.COMBINED,

    // 操作のフィードバック（ハプティック）
    val hapticEnabled: Boolean = true,
    val hapticStrength: Float = 0.7f,

    // メッセージ通知カード（選択したアプリのみ・初期は未選択）
    val notificationDisplayEnabled: Boolean = true,
    val notificationSelectedPackages: Set<String> = emptySet(),
    val notificationShowBody: Boolean = true,
    // v1.4.7: すべてのアプリから通知を受け取る／通知アイコンの色
    val notificationAllowAllApps: Boolean = false,
    val notificationIconColorMode: NotificationIconColorMode = NotificationIconColorMode.ORIGINAL,

    // v2.0.0: ウィジェット・レイアウト設定（ウィジェットの表示・配置・サイズ）と RSS ニュース設定。
    //   どちらも独立したデータクラスとして持ち、専用の JSON キーで保存する。
    val layout: LayoutConfig = LayoutConfig(),
    val news: NewsSettings = NewsSettings(),

    // v2.1.8: 画面全体の背景色と、カード背景（スタイル・色・透明度）。
    //   描画時はアクティブなレイアウトの LayoutAppearance から withLayoutVisibility で重ねる
    //   （保存の本体はレイアウト側の appearance。ここは描画用の現在値）。
    val screenBackgroundMode: ScreenBackgroundMode = ScreenBackgroundMode.PURE_BLACK,
    val screenBackgroundColorHex: String = BackgroundColorRules.DEFAULT_SCREEN_COLOR_HEX,
    val cardBackgroundMode: CardBackgroundMode = CardBackgroundMode.STANDARD,
    val cardBackgroundColorHex: String = BackgroundColorRules.DEFAULT_CARD_COLOR_HEX,
    val cardBackgroundAlphaPercent: Int = BackgroundColorRules.DEFAULT_CARD_ALPHA_PERCENT
) {
    fun toNotificationPreferences(): NotificationPreferences = NotificationPreferences(
        enabled = notificationDisplayEnabled,
        selectedPackages = notificationSelectedPackages,
        showBody = notificationShowBody,
        allowAllApps = notificationAllowAllApps,
        iconColorMode = notificationIconColorMode
    )

    /** 歌詞まわりの設定だけを取り出したもの（保存・復元で使う）。 */
    fun toLyricsPreferences(): LyricsPreferences = LyricsPreferences(
        showLyrics = showLyrics,
        displayMode = lyricsDisplayMode,
        fontSize = lyricsFontSize,
        alignment = lyricsAlignment,
        boldCurrent = lyricsBoldCurrent,
        showInterludeDots = showInterludeDots,
        // v2.3.17: 提供元表記は常に表示（必須）。古い設定が false でも true に揃える。
        showAttribution = true,
        attributionPosition = lyricsAttributionPosition,
        providerOrder = lyricsProviderOrder,
        enabledProviders = lyricsEnabledProviders,
        timingOffsetMs = lyricsTimingOffsetMs,
        sizeTarget = lyricsSizeTarget,
        playerFontScalePercent = playerLyricsScalePercent,
        mainFontScalePercent = mainLyricsScalePercent,
        portraitJacketLyricsDisplay = portraitJacketLyricsDisplay,
        landscapeJacketLyricsDisplay = landscapeJacketLyricsDisplay
    )

    /** デザインタブの設定だけを取り出したもの（保存・復元で使う・v1.8.0）。 */
    fun toDesignPreferences(): DesignPreferences = DesignPreferences(
        materialYouSource = materialYouSource,
        showMainAmbient = showMainAmbient,
        ambientAudioReactive = ambientAudioReactive,
        ambientStrength = ambientStrength
    )

    /** 実際に検索する提供元（ON のものだけを優先順位どおりに）。 */
    fun activeLyricsProviders(): List<LyricsProvider> =
        com.umeonigiri.chargescreensaver.lyrics.LyricsProviderSettings
            .active(lyricsProviderOrder, lyricsEnabledProviders)
}

class SettingsRepository(context: Context) {
    init {
        // v2.0.0: 初回起動時に v1.x の設定をバックアップしてから v2 の設定へ移行する。
        //   失敗しても旧設定は残り、v2 の項目は既定値で動く（V2Migration 内で例外は握る）。
        runCatching { V2Migration.ensureMigrated(context) }
    }

    private val realPrefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val pseudoPrefs = context.getSharedPreferences(PSEUDO_PREFS_NAME, Context.MODE_PRIVATE)

    private val _realSettings = MutableStateFlow(load(realPrefs))
    private val _pseudoSettings = MutableStateFlow(loadPseudo(_realSettings.value))

    /** 本当のスクリーンセーバー（DreamService）の設定。 */
    val realSettings: StateFlow<AppSettings> = _realSettings.asStateFlow()

    /** 疑似スクリーンセーバー（プレビュー）の設定。 */
    val pseudoSettings: StateFlow<AppSettings> = _pseudoSettings.asStateFlow()

    /** プロファイルを指定して設定の流れを受け取る。 */
    fun settingsFor(profile: SettingsProfile): StateFlow<AppSettings> = when (profile) {
        SettingsProfile.REAL_SCREENSAVER -> realSettings
        SettingsProfile.PSEUDO_SCREENSAVER -> pseudoSettings
    }

    /** プロファイルを指定して、いまの設定値を読む。 */
    fun current(profile: SettingsProfile): AppSettings = settingsFor(profile).value

    private fun preferencesFor(profile: SettingsProfile) = when (profile) {
        SettingsProfile.REAL_SCREENSAVER -> realPrefs
        SettingsProfile.PSEUDO_SCREENSAVER -> pseudoPrefs
    }

    private fun flowFor(profile: SettingsProfile) = when (profile) {
        SettingsProfile.REAL_SCREENSAVER -> _realSettings
        SettingsProfile.PSEUDO_SCREENSAVER -> _pseudoSettings
    }

    /**
     * v2.3.18: キー単位の安全読み取りヘルパー。
     * SharedPreferences の保存値の型が想定と違う（破損・異常な復元等）ときでも
     * ClassCastException で DreamService が起動不能にならないよう、既定値へ落とす。
     */
    private fun safeBoolean(prefs: SharedPreferences, key: String, default: Boolean): Boolean =
        runCatching { prefs.getBoolean(key, default) }.getOrDefault(default)

    private fun safeInt(prefs: SharedPreferences, key: String, default: Int): Int =
        runCatching { prefs.getInt(key, default) }.getOrDefault(default)

    private fun safeFloat(prefs: SharedPreferences, key: String, default: Float): Float =
        runCatching { prefs.getFloat(key, default) }.getOrDefault(default)

    private fun safeString(prefs: SharedPreferences, key: String): String? =
        runCatching { if (prefs.contains(key)) prefs.getString(key, null) else null }.getOrNull()

    private fun safeStringSet(prefs: SharedPreferences, key: String): Set<String>? =
        runCatching { prefs.getStringSet(key, null)?.toSet() }.getOrNull()

    private fun loadNotificationPreferences(prefs: android.content.SharedPreferences): NotificationPreferences =
        NotificationPreferencesStorage.read(
            getBoolean = { key -> if (prefs.contains(key)) safeBoolean(prefs, key, true) else null },
            getStringSet = { key -> safeStringSet(prefs, key) },
            getString = { key -> safeString(prefs, key) }
        )

    private fun loadLyricsPreferences(prefs: android.content.SharedPreferences): LyricsPreferences =
        LyricsPreferencesStorage.read(
            // 未保存のキーは既定値へ（既存の showLyrics は今までどおり true が既定）
            getBoolean = { key, default -> if (prefs.contains(key)) safeBoolean(prefs, key, default) else default },
            getString = { key -> safeString(prefs, key) },
            // v1.6.9: 歌詞のタイミング調整（数値）
            getInt = { key, default -> if (prefs.contains(key)) safeInt(prefs, key, default) else default }
        )

    /**
     * 疑似スクリーンセーバーの設定を読む。
     * まだ一度も保存されていなければ、初回だけ本番の設定一式をコピーして初期値にする。
     */
    private fun loadPseudo(real: AppSettings): AppSettings =
        SettingsProfiles.initialPseudo(
            real = real,
            saved = if (safeBoolean(pseudoPrefs, KEY_PSEUDO_INITIALIZED, false)) load(pseudoPrefs) else null
        ).also { initial ->
            if (!safeBoolean(pseudoPrefs, KEY_PSEUDO_INITIALIZED, false)) {
                persist(pseudoPrefs, initial)
                pseudoPrefs.edit().putBoolean(KEY_PSEUDO_INITIALIZED, true).apply()
            }
        }

    private fun loadDesignPreferences(prefs: android.content.SharedPreferences): DesignPreferences =
        // v1.9.2: v1.9.1 までから上げた端末は、通常画面のアンビエントを一度だけ既定ONにする
        //   （保存済みがOFFでも。以降のOFFはユーザーの選択としてそのまま使う）。
        DesignPreferencesStorage.withMainAmbientDefaultOn(
            saved = DesignPreferencesStorage.read(
                getBoolean = { key, default -> if (prefs.contains(key)) safeBoolean(prefs, key, default) else default },
                getString = { key -> safeString(prefs, key) }
            ),
            migrated = prefs.contains(DesignPreferencesStorage.KEY_MAIN_AMBIENT_DEFAULT_ON)
        )

    private fun load(prefs: android.content.SharedPreferences): AppSettings {
        val notifications = loadNotificationPreferences(prefs)
        val lyrics = loadLyricsPreferences(prefs)
        val design = loadDesignPreferences(prefs)
        return AppSettings(
            showClock = safeBoolean(prefs, "showClock", true),
            showDate = safeBoolean(prefs, "showDate", true),
            showBattery = safeBoolean(prefs, "showBattery", true),
            showChargeEstimate = safeBoolean(prefs, "showChargeEstimate", true),
            showMedia = safeBoolean(prefs, "showMedia", true),
            showAlbumArt = safeBoolean(prefs, "showAlbumArt", true),
            showLyrics = lyrics.showLyrics,
            showAudioVisualizer = safeBoolean(prefs, "showAudioVisualizer", true),
            lyricsDisplayMode = lyrics.displayMode,
            lyricsFontSize = lyrics.fontSize,
            lyricsAlignment = lyrics.alignment,
            lyricsBoldCurrent = lyrics.boldCurrent,
            showInterludeDots = lyrics.showInterludeDots,
            // v2.3.17: 提供元表記は必須表示のため常に true。
            showLyricsAttribution = true,
            lyricsAttributionPosition = lyrics.attributionPosition,
            lyricsProviderOrder = lyrics.providerOrder,
            lyricsEnabledProviders = lyrics.enabledProviders,
            lyricsTimingOffsetMs = lyrics.timingOffsetMs,
            // v2.5.18: 音楽プレーヤー左端のボタンの割り当て（未保存・知らない名前は既定のシャッフル）
            playerLeftButtonAction = PlayerLeftButtonAction.fromName(
                safeString(prefs, KEY_PLAYER_LEFT_BUTTON_ACTION)
            ) ?: PlayerLeftButtonAction.DEFAULT,
            // v1.9.2: 歌詞の大きさ
            lyricsSizeTarget = lyrics.sizeTarget,
            playerLyricsScalePercent = lyrics.playerFontScalePercent,
            mainLyricsScalePercent = lyrics.mainFontScalePercent,
            // v2.3.15: ジャケット拡大中の歌詞表示スタイル（縦画面・横画面）
            portraitJacketLyricsDisplay = lyrics.portraitJacketLyricsDisplay,
            landscapeJacketLyricsDisplay = lyrics.landscapeJacketLyricsDisplay,
            albumArtColorMode = run {
                val saved = safeString(prefs, "albumArtColorMode")
                if (saved != null) {
                    runCatching { AlbumArtColorMode.valueOf(saved) }.getOrDefault(AlbumArtColorMode.MATERIAL_YOU)
                } else {
                    AlbumArtColorMode.MATERIAL_YOU
                }
            },
            useMaterialYou = safeBoolean(prefs, "useMaterialYou", true),
            // v1.8.0: デザインタブ（Material You のカラーソース・メイン画面のアンビエント）
            materialYouSource = design.materialYouSource,
            showMainAmbient = design.showMainAmbient,
            // v1.8.1: アンビエントの音連動と強さ
            ambientAudioReactive = design.ambientAudioReactive,
            ambientStrength = design.ambientStrength,
            brightness = safeFloat(prefs, "brightness", 0.65f).takeIf { it.isFinite() }?.coerceIn(0.05f, 1.0f) ?: 0.65f,
            // v1.9.24: 照度センサー連動の自動輝度
            brightnessAuto = safeBoolean(prefs, KEY_BRIGHTNESS_AUTO, false),
            autoBrightnessMin = safeFloat(prefs, KEY_AUTO_BRIGHTNESS_MIN, AutoBrightness.DEFAULT_MIN)
                .takeIf { it.isFinite() }
                ?.coerceIn(AutoBrightness.LEVEL_RANGE) ?: AutoBrightness.DEFAULT_MIN,
            autoBrightnessMax = safeFloat(prefs, KEY_AUTO_BRIGHTNESS_MAX, AutoBrightness.DEFAULT_MAX)
                .takeIf { it.isFinite() }
                ?.coerceIn(AutoBrightness.LEVEL_RANGE) ?: AutoBrightness.DEFAULT_MAX,
            burnInProtectionEnabled = safeBoolean(prefs, "burnInProtectionEnabled", true),
            pixelShiftIntervalSec = safeInt(prefs, "pixelShiftIntervalSec", 120).coerceIn(30, 600),
            nightDimmingEnabled = safeBoolean(prefs, "nightDimmingEnabled", true),
            powerSavingMode = safeBoolean(prefs, "powerSavingMode", false),
            // v1.9.0: 新しいキーが無い版から上がってきたときは、これまでの「縦画面を維持」を引き継ぐ
            allowLandscape = if (prefs.contains(KEY_ALLOW_LANDSCAPE)) {
                safeBoolean(prefs, KEY_ALLOW_LANDSCAPE, false)
            } else {
                !safeBoolean(prefs, KEY_KEEP_PORTRAIT, true)
            },
            use24HourFormat = safeBoolean(prefs, "use24HourFormat", true),
            exitOnUnplug = safeBoolean(prefs, "exitOnUnplug", true),
            showTemperature = safeBoolean(prefs, "showTemperature", false),
            showPowerWatt = safeBoolean(prefs, "showPowerWatt", false),
            showVoltage = safeBoolean(prefs, "showVoltage", false),
            showChargeSpeed = safeBoolean(prefs, "showChargeSpeed", false),
            // v2.0.2: 充電関連のまとめ方（未保存の旧版からは既定の統合1枠）
            chargingLayoutMode = ChargingLayoutMode.fromName(safeString(prefs, KEY_CHARGING_LAYOUT_MODE))
                ?: ChargingLayoutMode.COMBINED,
            hapticEnabled = safeBoolean(prefs, "hapticEnabled", true),
            hapticStrength = safeFloat(prefs, "hapticStrength", 0.7f).takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0.7f,
            notificationDisplayEnabled = notifications.enabled,
            notificationSelectedPackages = notifications.selectedPackages,
            notificationShowBody = notifications.showBody,
            notificationAllowAllApps = notifications.allowAllApps,
            notificationIconColorMode = notifications.iconColorMode,
            // v2.0.0: ウィジェット・レイアウト設定と RSS ニュース設定（JSON。壊れていれば既定値）
            layout = LayoutConfigCodec.decode(safeString(prefs, KEY_LAYOUT_CONFIG_V2)) ?: LayoutConfig(),
            news = NewsSettingsCodec.decode(safeString(prefs, KEY_NEWS_SETTINGS_V2)) ?: NewsSettings(),
            // v2.1.8: 画面全体の背景色とカード背景
            screenBackgroundMode = ScreenBackgroundMode.fromName(safeString(prefs, KEY_SCREEN_BACKGROUND_MODE))
                ?: ScreenBackgroundMode.PURE_BLACK,
            screenBackgroundColorHex = BackgroundColorRules.normalizeHex(
                safeString(prefs, KEY_SCREEN_BACKGROUND_COLOR_HEX)
            ) ?: BackgroundColorRules.DEFAULT_SCREEN_COLOR_HEX,
            cardBackgroundMode = CardBackgroundMode.fromName(safeString(prefs, KEY_CARD_BACKGROUND_MODE))
                ?: CardBackgroundMode.STANDARD,
            cardBackgroundColorHex = BackgroundColorRules.normalizeHex(
                safeString(prefs, KEY_CARD_BACKGROUND_COLOR_HEX)
            ) ?: BackgroundColorRules.DEFAULT_CARD_COLOR_HEX,
            cardBackgroundAlphaPercent = BackgroundColorRules.sanitizeCardAlphaPercent(
                safeInt(prefs, KEY_CARD_BACKGROUND_ALPHA_PERCENT, BackgroundColorRules.DEFAULT_CARD_ALPHA_PERCENT)
            )
        )
    }

    /**
     * v2.0.3: Custom レイアウトの更新を、適用中のカスタムスロットへ反映する。
     *
     * Custom のときは適用中スロットが無ければ用意し、現在の配置をスロットに同期する。
     * これにより、設定スライダー・プレビュー上のドラッグ・スロット切替のどこから変えても、
     * スロットの中身と画面の配置がずれない。
     */
    private fun AppSettings.withLayoutSlotSynced(): AppSettings {
        val current = layout
        if (current.preset != LayoutPreset.CUSTOM) return this
        return copy(layout = current.ensureActiveSlot().syncActiveSlot())
    }

    /** 指定したプロファイルの設定だけを更新して保存する。 */
    fun update(profile: SettingsProfile, transform: (AppSettings) -> AppSettings) {
        val flow = flowFor(profile)
        val next = transform(flow.value).withLayoutSlotSynced()
        flow.value = next
        persist(preferencesFor(profile), next)
        if (profile == SettingsProfile.PSEUDO_SCREENSAVER) {
            preferencesFor(profile).edit().putBoolean(KEY_PSEUDO_INITIALIZED, true).apply()
        }
    }

    /**
     * 本番と疑似の両方へ同じ変更を反映して保存する（v1.8.1）。
     *
     * 依頼：「疑似、本番共に設定を変更するボタンを追加(押したら変更が自動的に両方に反映される)」。
     * 丸ごとコピーするのではなく、[transform] をそれぞれの現在値へ当てるので、
     * その設定で違っていた他の項目はそのまま残る。
     * 戻り値はいまの本番→疑似の組（画面の表示用）。
     */
    fun updateBoth(transform: (AppSettings) -> AppSettings): Pair<AppSettings, AppSettings> {
        val next = SettingsSync.applyToBoth(
            _realSettings.value,
            _pseudoSettings.value,
            { settings -> transform(settings).withLayoutSlotSynced() }
        )
        _realSettings.value = next.first
        persist(realPrefs, next.first)
        _pseudoSettings.value = next.second
        persist(pseudoPrefs, next.second)
        pseudoPrefs.edit().putBoolean(KEY_PSEUDO_INITIALIZED, true).apply()
        return next
    }

    /**
     * いまのプロファイルの設定一式を、もう一方へコピーする（v1.4.8）。
     * コピー元・コピー先はどちらも丸ごと置き換える。
     */
    fun copySettings(
        from: SettingsProfile,
        to: SettingsProfile = from.other
    ): AppSettings {
        val source = current(from)
        flowFor(to).value = SettingsProfiles.copiedValue(source)
        persist(preferencesFor(to), source)
        if (to == SettingsProfile.PSEUDO_SCREENSAVER) {
            preferencesFor(to).edit().putBoolean(KEY_PSEUDO_INITIALIZED, true).apply()
        }
        return source
    }

    private fun persist(prefs: android.content.SharedPreferences, next: AppSettings) {
        val notificationPreferences = next.toNotificationPreferences()
        // v1.4.6: 歌詞の詳細設定も保存する（既存の showLyrics キーはそのまま）
        val lyricsPreferences = next.toLyricsPreferences()
        // v1.8.0: デザイン（Material You のカラーソース・メイン画面のアンビエント）
        val designPreferences = next.toDesignPreferences()
        val editor = prefs.edit()
            .putBoolean("showClock", next.showClock)
            .putBoolean("showDate", next.showDate)
            .putBoolean("showBattery", next.showBattery)
            .putBoolean("showChargeEstimate", next.showChargeEstimate)
            .putBoolean("showMedia", next.showMedia)
            .putBoolean("showAlbumArt", next.showAlbumArt)
            .putBoolean("showLyrics", next.showLyrics)
            .putBoolean("showAudioVisualizer", next.showAudioVisualizer)
            // v2.5.18: 音楽プレーヤー左端のボタンの割り当て
            .putString(KEY_PLAYER_LEFT_BUTTON_ACTION, next.playerLeftButtonAction.name)
            .putString("albumArtColorMode", next.albumArtColorMode.name)
            .putBoolean("useMaterialYou", next.useMaterialYou)
            .putFloat("brightness", next.brightness)
            // v1.9.24: 自動輝度（自動／手動の選択と、自動の最低・最高輝度）
            .putBoolean(KEY_BRIGHTNESS_AUTO, next.brightnessAuto)
            .putFloat(KEY_AUTO_BRIGHTNESS_MIN, next.autoBrightnessMin)
            .putFloat(KEY_AUTO_BRIGHTNESS_MAX, next.autoBrightnessMax)
            .putBoolean("burnInProtectionEnabled", next.burnInProtectionEnabled)
            .putInt("pixelShiftIntervalSec", next.pixelShiftIntervalSec)
            .putBoolean("nightDimmingEnabled", next.nightDimmingEnabled)
            .putBoolean("powerSavingMode", next.powerSavingMode)
            // v1.9.0: 横向きを許可する（旧「縦画面を維持」のキーも、逆の値で一緒に保つ）
            .putBoolean(KEY_ALLOW_LANDSCAPE, next.allowLandscape)
            .putBoolean(KEY_KEEP_PORTRAIT, !next.allowLandscape)
            .putBoolean("use24HourFormat", next.use24HourFormat)
            .putBoolean("exitOnUnplug", next.exitOnUnplug)
            .putBoolean("showTemperature", next.showTemperature)
            .putBoolean("showPowerWatt", next.showPowerWatt)
            .putBoolean("showVoltage", next.showVoltage)
            .putBoolean("showChargeSpeed", next.showChargeSpeed)
            // v2.0.2: 充電関連のまとめ方（統合1枠／v1.xの配置）
            .putString(KEY_CHARGING_LAYOUT_MODE, next.chargingLayoutMode.name)
            .putBoolean("hapticEnabled", next.hapticEnabled)
            .putFloat("hapticStrength", next.hapticStrength)
            // v2.0.0: ウィジェット・レイアウト設定と RSS ニュース設定（JSON）
            .putString(KEY_LAYOUT_CONFIG_V2, LayoutConfigCodec.encode(next.layout))
            .putString(KEY_NEWS_SETTINGS_V2, NewsSettingsCodec.encode(next.news))
            // v2.1.8: 画面全体の背景色とカード背景
            .putString(KEY_SCREEN_BACKGROUND_MODE, next.screenBackgroundMode.name)
            .putString(KEY_SCREEN_BACKGROUND_COLOR_HEX, BackgroundColorRules.sanitizeScreenHex(next.screenBackgroundColorHex))
            .putString(KEY_CARD_BACKGROUND_MODE, next.cardBackgroundMode.name)
            .putString(KEY_CARD_BACKGROUND_COLOR_HEX, BackgroundColorRules.sanitizeCardHex(next.cardBackgroundColorHex))
            .putInt(KEY_CARD_BACKGROUND_ALPHA_PERCENT, BackgroundColorRules.sanitizeCardAlphaPercent(next.cardBackgroundAlphaPercent))
        LyricsPreferencesStorage.writeBooleans(lyricsPreferences).forEach { (key, value) ->
            editor.putBoolean(key, value)
        }
        LyricsPreferencesStorage.writeStrings(lyricsPreferences).forEach { (key, value) ->
            editor.putString(key, value)
        }
        // v1.6.9: 歌詞のタイミング調整（数値）。本番・疑似の両方の設定ファイルに保存する。
        LyricsPreferencesStorage.writeInts(lyricsPreferences).forEach { (key, value) ->
            editor.putInt(key, value)
        }
        // v1.8.0: デザイン設定も本番・疑似の両方の設定ファイルに保存する
        DesignPreferencesStorage.writeBooleans(designPreferences).forEach { (key, value) ->
            editor.putBoolean(key, value)
        }
        DesignPreferencesStorage.writeStrings(designPreferences).forEach { (key, value) ->
            editor.putString(key, value)
        }
        NotificationPreferencesStorage.writeBooleans(notificationPreferences).forEach { (key, value) ->
            editor.putBoolean(key, value)
        }
        NotificationPreferencesStorage.writeStrings(notificationPreferences).forEach { (key, value) ->
            editor.putString(key, value)
        }
        editor.putStringSet(
            NotificationPreferencesStorage.KEY_SELECTED_APPS,
            NotificationPreferencesStorage.writeSelectedPackages(notificationPreferences)
        )
        editor.apply()
    }

    companion object {
        /** 本当のスクリーンセーバーの設定（v1.4.7 までと同じファイル）。 */
        const val PREFS_NAME = "charge_clock_prefs"

        /** 疑似スクリーンセーバーの設定（v1.4.8 で追加）。 */
        const val PSEUDO_PREFS_NAME = "charge_clock_pseudo_prefs"

        /** 疑似側を一度でも保存したかどうかのフラグ。 */
        const val KEY_PSEUDO_INITIALIZED = "pseudoSettingsInitialized"

        /** 横向きを許可する（v1.9.0）。 */
        const val KEY_ALLOW_LANDSCAPE = "allowLandscape"

        /** 旧「縦画面を維持」（v1.9.0 以降は [KEY_ALLOW_LANDSCAPE] と逆の値で保存）。 */
        const val KEY_KEEP_PORTRAIT = "keepPortrait"

        /** 照度センサー連動の自動輝度を使うか（v1.9.24）。 */
        const val KEY_BRIGHTNESS_AUTO = "brightnessAuto"

        /** 自動モードの最低輝度（v1.9.24）。 */
        const val KEY_AUTO_BRIGHTNESS_MIN = "autoBrightnessMin"

        /** 自動モードの最高輝度（v1.9.24）。 */
        const val KEY_AUTO_BRIGHTNESS_MAX = "autoBrightnessMax"

        /** v2.0.0: ウィジェット・レイアウト設定（JSON）。 */
        const val KEY_LAYOUT_CONFIG_V2 = "layoutConfigV2"

        /** v2.0.0: RSS ニュース設定（JSON）。 */
        const val KEY_NEWS_SETTINGS_V2 = "newsSettingsV2"

        /** v2.0.0: v1.x からの移行を済ませたか。 */
        const val KEY_V2_MIGRATION_DONE = "v2MigrationDone"

        /** v2.0.2: 充電関連のまとめ方（ChargingLayoutMode の名前）。 */
        const val KEY_CHARGING_LAYOUT_MODE = "chargingLayoutMode"

        /** v2.1.8: 画面全体の背景色の指定方法（ScreenBackgroundMode の名前）。 */
        const val KEY_SCREEN_BACKGROUND_MODE = "screenBackgroundMode"

        /** v2.1.8: 画面全体の背景色（HEX）。 */
        const val KEY_SCREEN_BACKGROUND_COLOR_HEX = "screenBackgroundColorHex"

        /** v2.1.8: カード背景のスタイル（CardBackgroundMode の名前）。 */
        const val KEY_CARD_BACKGROUND_MODE = "cardBackgroundMode"

        /** v2.1.8: カード背景の色（HEX）。 */
        const val KEY_CARD_BACKGROUND_COLOR_HEX = "cardBackgroundColorHex"

        /** v2.1.8: カード背景の透明度（%）。 */
        const val KEY_CARD_BACKGROUND_ALPHA_PERCENT = "cardBackgroundAlphaPercent"

        /** v2.5.18: 音楽プレーヤー左端のボタンの割り当て（[PlayerLeftButtonAction] の名前）。 */
        const val KEY_PLAYER_LEFT_BUTTON_ACTION = "playerLeftButtonAction"
    }
}

/**
 * 設定プロファイルまわりの、Android に依存しない純粋なロジック（v1.4.8）。
 * SharedPreferences を持ち出さずにテストできるよう、ここへ切り出している。
 */
object SettingsProfiles {
    /**
     * 疑似スクリーンセーバーの初期値。
     * まだ保存されていなければ（[saved] が null）本番の設定をそのまま引き継ぎ、
     * 一度でも保存されていれば保存済みの値をそのまま使う。
     */
    fun initialPseudo(real: AppSettings, saved: AppSettings?): AppSettings = saved ?: real

    /**
     * コピー後のコピー先の値。コピー元を丸ごと使う（見た目・通知・動作のすべて）。
     */
    fun copiedValue(source: AppSettings): AppSettings = source

    /**
     * 通知リスナーが「キューに入れてよいか」を判定するときの設定。
     * 本番と疑似のどちらかで許可されていれば通す（画面ごとの絞り込みは表示時に行う）。
     */
    fun notificationAdmission(real: AppSettings, pseudo: AppSettings): NotificationPreferences =
        com.umeonigiri.chargescreensaver.notifications.NotificationProfileRules.admission(
            real.toNotificationPreferences(),
            pseudo.toNotificationPreferences()
        )
}
