package com.umeonigiri.chargescreensaver.data

/**
 * v2.1.5: レイアウト間コピー／ペーストの「細分化したコピー項目」。
 *
 * 依頼：「コピーの取り込みの選択できる内容をもっと細分化してほしい／その分とんでもない
 * 行数になると思うからまとめるように」。項目数が増えるため、UI ではカテゴリーごとの
 * 折りたたみ（アコーディオン）でまとめて表示する。
 *
 * ここでは各項目が「どの設定フィールドをコピーするか」を 1 か所にまとめ、
 * 選択された項目だけをコピー元からコピー先へ反映する（[LayoutCopyItems.applyTo]）。
 */
enum class LayoutCopyCategory(val label: String) {
    CLOCK_CHARGING("時計・充電"),
    MUSIC_LYRICS("音楽・歌詞"),
    NEWS_NOTIFICATION("ニュース・通知"),
    SCREEN_DESIGN_AUTOMATION("画面・デザイン・自動化"),
    PLACEMENT_SIZE("配置・サイズ")
}

enum class LayoutCopyItem(
    val category: LayoutCopyCategory,
    val label: String,
    val description: String
) {
    CLOCK_DISPLAY(
        LayoutCopyCategory.CLOCK_CHARGING,
        "時計表示・24時間表記",
        "時計・日付の表示 ON/OFF と 24時間／12時間表記"
    ),
    BATTERY_INFO(
        LayoutCopyCategory.CLOCK_CHARGING,
        "バッテリー・充電情報項目",
        "バッテリー残量・充電推定・温度・電力・電圧・充電速度の表示"
    ),
    CHARGING_CARD_LAYOUT(
        LayoutCopyCategory.CLOCK_CHARGING,
        "バッテリーカードの配置（まとめて・分けて）",
        "バッテリー残量と充電情報を1つのカードにまとめるか、別々のカードに分けるか"
    ),

    MUSIC_PLAYER(
        LayoutCopyCategory.MUSIC_LYRICS,
        "音楽プレーヤー表示・ジャケット",
        "音楽カードとアルバムアート（ジャケット）表示の ON/OFF"
    ),
    VISUALIZER(
        LayoutCopyCategory.MUSIC_LYRICS,
        "ビジュアライザー",
        "オーディオビジュアライザー表示の ON/OFF"
    ),
    LYRICS_STYLE(
        LayoutCopyCategory.MUSIC_LYRICS,
        "歌詞表示・スタイル・サイズ",
        "歌詞の表示・表示モード・文字サイズ・配置・太字・間奏ドット・提供元表記・大きさ"
    ),
    LYRICS_SOURCE(
        LayoutCopyCategory.MUSIC_LYRICS,
        "歌詞提供元・タイミング調整",
        "歌詞の提供元と優先順位・有効/無効・タイミング調整"
    ),

    NEWS_DISPLAY(
        LayoutCopyCategory.NEWS_NOTIFICATION,
        "ニュース表示・件数・テロップ速度",
        "カード／テロップの表示・最大件数・テロップ速度・更新間隔・画像/配信元の表示"
    ),
    NEWS_FEEDS(
        LayoutCopyCategory.NEWS_NOTIFICATION,
        "RSS フィード一覧",
        "登録している RSS フィードと各フィードの有効/無効"
    ),
    NOTIFICATION_DISPLAY(
        LayoutCopyCategory.NEWS_NOTIFICATION,
        "通知表示・本文・アイコン色",
        "通知カードの表示・本文の表示・アイコンの色"
    ),
    NOTIFICATION_APPS(
        LayoutCopyCategory.NEWS_NOTIFICATION,
        "通知対象アプリ",
        "通知を表示するアプリの選択（全アプリを許可を含む）"
    ),

    ORIENTATION(
        LayoutCopyCategory.SCREEN_DESIGN_AUTOMATION,
        "画面の向き",
        "横向き（2列）レイアウトを許可するか"
    ),
    COLOR_AMBIENT(
        LayoutCopyCategory.SCREEN_DESIGN_AUTOMATION,
        "カラー・Material You・アンビエント",
        "Material You・ベースカラー・ジャケット色アンビエント・音連動・アルバムアートのカラー"
    ),
    BACKGROUND_COLORS(
        LayoutCopyCategory.SCREEN_DESIGN_AUTOMATION,
        "背景色（画面全体・カード）",
        "画面全体の背景色（純黒／カラー指定）と、カード背景（標準・Material You・ジャケット連動・色指定・透明度）"
    ),
    BURN_IN(
        LayoutCopyCategory.SCREEN_DESIGN_AUTOMATION,
        "焼き付き防止",
        "ピクセルシフトの ON/OFF と間隔"
    ),
    BRIGHTNESS_NIGHT(
        LayoutCopyCategory.SCREEN_DESIGN_AUTOMATION,
        "明るさ・夜間減光",
        "手動／自動輝度・最低/最高輝度・夜間減光"
    ),
    POWER_UNPLUG(
        LayoutCopyCategory.SCREEN_DESIGN_AUTOMATION,
        "省電力・抜去で終了",
        "省電力表示モードと、充電ケーブルを抜いたら終了"
    ),

    PLACEMENT_PORTRAIT(
        LayoutCopyCategory.PLACEMENT_SIZE,
        "縦画面の配置・サイズ",
        "プリセット/Custom 配置・並び順・位置・幅・高さ・カードサイズ・透明度・文字サイズ・スナップ"
    ),
    PLACEMENT_LANDSCAPE(
        LayoutCopyCategory.PLACEMENT_SIZE,
        "横画面の配置・サイズ",
        "横向きの並び順・位置・幅・高さ・カードサイズ・透明度・文字サイズ"
    );

    companion object {
        fun forCategory(category: LayoutCopyCategory): List<LayoutCopyItem> =
            entries.filter { it.category == category }
    }
}

/** v2.1.5: コピー／ペーストで選んだ細分化項目を実際のレイアウト設定へ適用する。 */
object LayoutCopyItems {

    /** 対象レイアウトで選べる項目。配置が固定のプリセットでは配置カテゴリーを除く。 */
    fun availableItems(allowConfig: Boolean): List<LayoutCopyItem> =
        LayoutCopyItem.entries.filter {
            allowConfig || it.category != LayoutCopyCategory.PLACEMENT_SIZE
        }

    /** カテゴリー内で選べる項目。 */
    fun categoryItems(category: LayoutCopyCategory, allowConfig: Boolean): List<LayoutCopyItem> =
        LayoutCopyItem.forCategory(category).filter {
            allowConfig || it.category != LayoutCopyCategory.PLACEMENT_SIZE
        }

    /** フィードバック用の短い説明（項目が少なければ項目名、多ければカテゴリー名＋項目数）。 */
    fun summaryText(items: Set<LayoutCopyItem>, allowConfig: Boolean): String {
        val available = availableItems(allowConfig).filter { it in items }
        if (available.isEmpty()) return "なし"
        if (available.size <= 3) return available.joinToString("・") { it.label }
        val categories = LayoutCopyCategory.entries.filter { category ->
            available.any { it.category == category }
        }
        return categories.joinToString("・") { it.label } + "（${available.size}項目）"
    }

    /**
     * [source] のうち [items] に選ばれた項目だけを [target] へ反映したレイアウトを返す。
     * [allowConfig] が false のとき、配置（PLACEMENT_SIZE の項目）は無視する。
     */
    fun applyTo(
        source: LayoutDefinition,
        target: LayoutDefinition,
        items: Set<LayoutCopyItem>,
        allowConfig: Boolean
    ): LayoutDefinition {
        fun selected(item: LayoutCopyItem): Boolean =
            item in items && (allowConfig || item.category != LayoutCopyCategory.PLACEMENT_SIZE)

        val srcVisibility = source.visibility
        val srcAppearance = source.appearance
        val srcDetail = source.detail
        var visibility = target.visibility
        var appearance = target.appearance
        var detail = target.detail
        var config = target.config
        var basePreset = target.basePreset
        var fromScratch = target.fromScratch

        // ------------------------------------------------------------ 時計・充電
        if (selected(LayoutCopyItem.CLOCK_DISPLAY)) {
            visibility = visibility.copy(
                showClock = srcVisibility.showClock,
                showDate = srcVisibility.showDate
            )
            detail = detail.copy(use24HourFormat = srcDetail.use24HourFormat)
        }
        if (selected(LayoutCopyItem.BATTERY_INFO)) {
            visibility = visibility.copy(
                showBattery = srcVisibility.showBattery,
                showChargeEstimate = srcVisibility.showChargeEstimate,
                showTemperature = srcVisibility.showTemperature,
                showPowerWatt = srcVisibility.showPowerWatt,
                showVoltage = srcVisibility.showVoltage,
                showChargeSpeed = srcVisibility.showChargeSpeed
            )
        }
        if (selected(LayoutCopyItem.CHARGING_CARD_LAYOUT)) {
            visibility = visibility.copy(chargingLayoutMode = srcVisibility.chargingLayoutMode)
        }

        // ------------------------------------------------------------ 音楽・歌詞
        if (selected(LayoutCopyItem.MUSIC_PLAYER)) {
            visibility = visibility.copy(
                showMedia = srcVisibility.showMedia,
                showAlbumArt = srcVisibility.showAlbumArt
            )
        }
        if (selected(LayoutCopyItem.VISUALIZER)) {
            visibility = visibility.copy(showAudioVisualizer = srcVisibility.showAudioVisualizer)
        }
        if (selected(LayoutCopyItem.LYRICS_STYLE)) {
            visibility = visibility.copy(showLyrics = srcVisibility.showLyrics)
            detail = detail.copy(
                lyricsDisplayMode = srcDetail.lyricsDisplayMode,
                lyricsFontSize = srcDetail.lyricsFontSize,
                lyricsAlignment = srcDetail.lyricsAlignment,
                lyricsBoldCurrent = srcDetail.lyricsBoldCurrent,
                showInterludeDots = srcDetail.showInterludeDots,
                // v2.3.17: 提供元表記は必須表示のため常に true。
                showLyricsAttribution = true,
                lyricsAttributionPosition = srcDetail.lyricsAttributionPosition,
                lyricsSizeTarget = srcDetail.lyricsSizeTarget,
                playerLyricsScalePercent = srcDetail.playerLyricsScalePercent,
                mainLyricsScalePercent = srcDetail.mainLyricsScalePercent,
                portraitJacketLyricsDisplay = srcDetail.portraitJacketLyricsDisplay,
                landscapeJacketLyricsDisplay = srcDetail.landscapeJacketLyricsDisplay
            )
        }
        if (selected(LayoutCopyItem.LYRICS_SOURCE)) {
            detail = detail.copy(
                lyricsProviderOrder = srcDetail.lyricsProviderOrder,
                lyricsEnabledProviders = srcDetail.lyricsEnabledProviders,
                lyricsTimingOffsetMs = srcDetail.lyricsTimingOffsetMs
            )
        }

        // ------------------------------------------------------------ ニュース・通知
        if (selected(LayoutCopyItem.NEWS_DISPLAY)) {
            visibility = visibility.copy(
                showNewsCards = srcVisibility.showNewsCards,
                showNewsTicker = srcVisibility.showNewsTicker
            )
            // フィード一覧は NEWS_FEEDS で別に選べるため、ここでは既存のフィードを保つ。
            detail = detail.copy(news = srcDetail.news.copy(feeds = detail.news.feeds))
        }
        if (selected(LayoutCopyItem.NEWS_FEEDS)) {
            detail = detail.copy(news = detail.news.copy(feeds = srcDetail.news.feeds))
        }
        if (selected(LayoutCopyItem.NOTIFICATION_DISPLAY)) {
            visibility = visibility.copy(showNotification = srcVisibility.showNotification)
            detail = detail.copy(
                notificationEnabled = srcDetail.notificationEnabled,
                notificationShowBody = srcDetail.notificationShowBody,
                notificationIconColorMode = srcDetail.notificationIconColorMode
            )
        }
        if (selected(LayoutCopyItem.NOTIFICATION_APPS)) {
            detail = detail.copy(
                notificationSelectedPackages = srcDetail.notificationSelectedPackages,
                notificationAllowAllApps = srcDetail.notificationAllowAllApps
            )
        }

        // ------------------------------------------------------------ 画面・デザイン・自動化
        if (selected(LayoutCopyItem.ORIENTATION)) {
            appearance = appearance.copy(allowLandscape = srcAppearance.allowLandscape)
        }
        if (selected(LayoutCopyItem.COLOR_AMBIENT)) {
            appearance = appearance.copy(
                useMaterialYou = srcAppearance.useMaterialYou,
                materialYouSource = srcAppearance.materialYouSource,
                showMainAmbient = srcAppearance.showMainAmbient,
                ambientAudioReactive = srcAppearance.ambientAudioReactive,
                ambientStrength = srcAppearance.ambientStrength,
                albumArtColorMode = srcAppearance.albumArtColorMode
            )
        }
        if (selected(LayoutCopyItem.BACKGROUND_COLORS)) {
            appearance = appearance.copy(
                screenBackgroundMode = srcAppearance.screenBackgroundMode,
                screenBackgroundColorHex = srcAppearance.screenBackgroundColorHex,
                cardBackgroundMode = srcAppearance.cardBackgroundMode,
                cardBackgroundColorHex = srcAppearance.cardBackgroundColorHex,
                cardBackgroundAlphaPercent = srcAppearance.cardBackgroundAlphaPercent
            )
        }
        if (selected(LayoutCopyItem.BURN_IN)) {
            appearance = appearance.copy(
                burnInProtectionEnabled = srcAppearance.burnInProtectionEnabled,
                pixelShiftIntervalSec = srcAppearance.pixelShiftIntervalSec
            )
        }
        if (selected(LayoutCopyItem.BRIGHTNESS_NIGHT)) {
            appearance = appearance.copy(
                brightness = srcAppearance.brightness,
                brightnessAuto = srcAppearance.brightnessAuto,
                autoBrightnessMin = srcAppearance.autoBrightnessMin,
                autoBrightnessMax = srcAppearance.autoBrightnessMax,
                nightDimmingEnabled = srcAppearance.nightDimmingEnabled
            )
        }
        if (selected(LayoutCopyItem.POWER_UNPLUG)) {
            appearance = appearance.copy(
                powerSavingMode = srcAppearance.powerSavingMode,
                exitOnUnplug = srcAppearance.exitOnUnplug
            )
        }

        // ------------------------------------------------------------ 配置・サイズ
        val srcConfig = source.standaloneConfig()
        var configTouched = false
        if (selected(LayoutCopyItem.PLACEMENT_PORTRAIT)) {
            config = config.copy(
                preset = srcConfig.preset,
                customOrder = srcConfig.customOrder,
                widgets = srcConfig.widgets,
                freePlacement = srcConfig.freePlacement,
                snapEnabled = srcConfig.snapEnabled,
                // v2.1.17: カードの合体（ウィジェットスタック）も縦画面の配置と一緒にコピーする。
                stackEnabled = srcConfig.stackEnabled,
                portraitStacks = srcConfig.portraitStacks
            )
            configTouched = true
        }
        if (selected(LayoutCopyItem.PLACEMENT_LANDSCAPE)) {
            config = config.copy(
                landscapeOrder = srcConfig.landscapeOrder,
                landscapeWidgets = srcConfig.landscapeWidgets,
                landscapeStacks = srcConfig.landscapeStacks
            )
            configTouched = true
        }
        if (configTouched) {
            basePreset = source.basePreset
            fromScratch = source.fromScratch
        }

        // v2.5.24: 向き別の上書き設定（既にある向きだけ）にも、コピーした項目の値を反映する。
        //   上書きが無い向きは共有設定（上でコピーした値）をそのまま使う。
        fun patchVisibility(cur: LayoutVisibility, src: LayoutVisibility): LayoutVisibility {
            var v = cur
            if (selected(LayoutCopyItem.CLOCK_DISPLAY)) {
                v = v.copy(showClock = src.showClock, showDate = src.showDate)
            }
            if (selected(LayoutCopyItem.BATTERY_INFO)) {
                v = v.copy(
                    showBattery = src.showBattery,
                    showChargeEstimate = src.showChargeEstimate,
                    showTemperature = src.showTemperature,
                    showPowerWatt = src.showPowerWatt,
                    showVoltage = src.showVoltage,
                    showChargeSpeed = src.showChargeSpeed
                )
            }
            if (selected(LayoutCopyItem.CHARGING_CARD_LAYOUT)) {
                v = v.copy(chargingLayoutMode = src.chargingLayoutMode)
            }
            if (selected(LayoutCopyItem.MUSIC_PLAYER)) {
                v = v.copy(showMedia = src.showMedia, showAlbumArt = src.showAlbumArt)
            }
            if (selected(LayoutCopyItem.VISUALIZER)) {
                v = v.copy(showAudioVisualizer = src.showAudioVisualizer)
            }
            if (selected(LayoutCopyItem.LYRICS_STYLE)) {
                v = v.copy(showLyrics = src.showLyrics)
            }
            if (selected(LayoutCopyItem.NEWS_DISPLAY)) {
                v = v.copy(showNewsCards = src.showNewsCards, showNewsTicker = src.showNewsTicker)
            }
            if (selected(LayoutCopyItem.NOTIFICATION_DISPLAY)) {
                v = v.copy(showNotification = src.showNotification)
            }
            return v
        }
        val portraitOverrides = target.portraitOverrides.copy(
            visibility = target.portraitOverrides.visibility?.let {
                patchVisibility(it, source.effectiveVisibility(false))
            }
        )
        val landscapeOverrides = target.landscapeOverrides.copy(
            visibility = target.landscapeOverrides.visibility?.let {
                patchVisibility(it, source.effectiveVisibility(true))
            }
        )

        return target.copy(
            config = config,
            visibility = visibility,
            appearance = appearance.sanitized(),
            detail = detail.sanitized(),
            portraitOverrides = portraitOverrides,
            landscapeOverrides = landscapeOverrides,
            basePreset = basePreset,
            fromScratch = fromScratch
        )
    }
}
