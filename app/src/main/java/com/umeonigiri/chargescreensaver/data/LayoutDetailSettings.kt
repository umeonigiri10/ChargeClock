package com.umeonigiri.chargescreensaver.data

import com.umeonigiri.chargescreensaver.lyrics.LyricsProvider
import com.umeonigiri.chargescreensaver.lyrics.LyricsProviderSettings
import com.umeonigiri.chargescreensaver.lyrics.LyricsTiming
import com.umeonigiri.chargescreensaver.notifications.NotificationIconColorMode
import com.umeonigiri.chargescreensaver.notifications.NotificationPreferences
import org.json.JSONArray
import org.json.JSONObject

/**
 * v2.1.3: レイアウトごとに独立して持つ「時計・歌詞・ニュース・メッセージ通知」の詳細設定。
 *
 * これまで共通設定（charge_clock_prefs / charge_clock_pseudo_prefs）に置いていた
 * 時計の24時間表記・歌詞の表示モード／提供元／タイミング／倍率・RSS ニュース設定
 * （フィード・更新間隔・件数・テロップ速度など）・通知設定（対象アプリ・本文表示・
 * アイコンの色など）を、レイアウト 1 件ごとの値としてまとめたもの。
 *
 * 表示 ON/OFF（LayoutVisibility）と画面・デザイン・自動化（LayoutAppearance）は
 * それぞれ既存のモデルへ分けたままにし、ここには「詳細設定」だけを持つ。
 * 振動・再生統計・診断はアプリ共通のまま。
 *
 * 既定値は AppSettings の既定値と同じ（これまでの見た目・動作を変えない）。
 * 共通設定側に残っている同名の値は、初回移行時の引き継ぎ元（読み取り専用）として使う。
 */
data class LayoutDetailSettings(
    /** 時計: 24時間表記（OFFで12時間表記）。 */
    val use24HourFormat: Boolean = true,

    // ---------------------------------------------------------------- 歌詞
    val lyricsDisplayMode: LyricsDisplayMode = LyricsDisplayMode.EXPAND_ON_TAP,
    val lyricsFontSize: LyricsFontSize = LyricsFontSize.MEDIUM,
    val lyricsAlignment: LyricsAlignment = LyricsAlignment.CENTER,
    val lyricsBoldCurrent: Boolean = true,
    val showInterludeDots: Boolean = true,
    val showLyricsAttribution: Boolean = true,
    val lyricsAttributionPosition: LyricsAttributionPosition = LyricsAttributionPosition.MEDIA_TOP_RIGHT,
    val lyricsProviderOrder: List<LyricsProvider> = LyricsProvider.DEFAULT_ORDER,
    val lyricsEnabledProviders: Set<LyricsProvider> = LyricsProvider.DEFAULT_ORDER.toSet(),
    val lyricsTimingOffsetMs: Int = LyricsTiming.DEFAULT_OFFSET_MS,
    val lyricsSizeTarget: LyricsSizeTarget = LyricsSizeTarget.DEFAULT,
    val playerLyricsScalePercent: Int = LyricsSizeScale.DEFAULT_PERCENT,
    val mainLyricsScalePercent: Int = LyricsSizeScale.DEFAULT_PERCENT,
    // v2.3.15: ジャケット拡大中（曲タブ）の歌詞表示スタイル（縦画面・横画面で独立。既定は複数行）
    val portraitJacketLyricsDisplay: JacketLyricsDisplay = JacketLyricsDisplay.DEFAULT,
    val landscapeJacketLyricsDisplay: JacketLyricsDisplay = JacketLyricsDisplay.DEFAULT,

    // ---------------------------------------------------------------- RSS ニュース
    val news: NewsSettings = NewsSettings(),

    // ---------------------------------------------------------------- メッセージ通知
    val notificationEnabled: Boolean = true,
    val notificationSelectedPackages: Set<String> = emptySet(),
    val notificationShowBody: Boolean = true,
    val notificationAllowAllApps: Boolean = false,
    val notificationIconColorMode: NotificationIconColorMode = NotificationIconColorMode.ORIGINAL
) {
    /** 保存値が壊れていても範囲内に収める。 */
    fun sanitized(): LayoutDetailSettings = copy(
        // v2.3.17: 提供元表記は必須表示のため常に true。
        showLyricsAttribution = true,
        lyricsTimingOffsetMs = LyricsTiming.snap(lyricsTimingOffsetMs),
        playerLyricsScalePercent = LyricsSizeScale.snap(playerLyricsScalePercent),
        mainLyricsScalePercent = LyricsSizeScale.snap(mainLyricsScalePercent),
        notificationSelectedPackages = notificationSelectedPackages.filter { it.isNotBlank() }.toSet()
    )

    /** 通知の表示設定として取り出す。 */
    fun toNotificationPreferences(): NotificationPreferences = NotificationPreferences(
        enabled = notificationEnabled,
        selectedPackages = notificationSelectedPackages,
        showBody = notificationShowBody,
        allowAllApps = notificationAllowAllApps,
        iconColorMode = notificationIconColorMode
    )

    /** 実際に検索する歌詞の提供元（ON のものだけを優先順位どおりに）。 */
    fun activeLyricsProviders(): List<LyricsProvider> =
        LyricsProviderSettings.active(lyricsProviderOrder, lyricsEnabledProviders)

    companion object {
        /** 既存の AppSettings（旧共通設定）から初回移行するときだけ使う。 */
        fun fromLegacy(settings: AppSettings): LayoutDetailSettings = LayoutDetailSettings(
            use24HourFormat = settings.use24HourFormat,
            lyricsDisplayMode = settings.lyricsDisplayMode,
            lyricsFontSize = settings.lyricsFontSize,
            lyricsAlignment = settings.lyricsAlignment,
            lyricsBoldCurrent = settings.lyricsBoldCurrent,
            showInterludeDots = settings.showInterludeDots,
            // v2.3.17: 提供元表記は必須表示のため常に true。
            showLyricsAttribution = true,
            lyricsAttributionPosition = settings.lyricsAttributionPosition,
            lyricsProviderOrder = settings.lyricsProviderOrder,
            lyricsEnabledProviders = settings.lyricsEnabledProviders,
            lyricsTimingOffsetMs = settings.lyricsTimingOffsetMs,
            lyricsSizeTarget = settings.lyricsSizeTarget,
            playerLyricsScalePercent = settings.playerLyricsScalePercent,
            mainLyricsScalePercent = settings.mainLyricsScalePercent,
            portraitJacketLyricsDisplay = settings.portraitJacketLyricsDisplay,
            landscapeJacketLyricsDisplay = settings.landscapeJacketLyricsDisplay,
            news = settings.news,
            notificationEnabled = settings.notificationDisplayEnabled,
            notificationSelectedPackages = settings.notificationSelectedPackages,
            notificationShowBody = settings.notificationShowBody,
            notificationAllowAllApps = settings.notificationAllowAllApps,
            notificationIconColorMode = settings.notificationIconColorMode
        ).sanitized()
    }
}

/** [LayoutDetailSettings] の JSON 変換（v2.1.3）。保存値が壊れていても既定値へ戻す。 */
object LayoutDetailCodec {
    /**
     * v2.2.9: v2 でレイアウトの保存値に版を付けた。
     * v2.2.10: 削除した3提供元（QQ Music / NetEase / KuGou）の名前は `parseEnabled` が読み込み時に無視する。
     */
    private const val VERSION = 2

    fun encode(d: LayoutDetailSettings): JSONObject = JSONObject().apply {
        put("version", VERSION)
        put("use24HourFormat", d.use24HourFormat)

        put("lyricsDisplayMode", d.lyricsDisplayMode.name)
        put("lyricsFontSize", d.lyricsFontSize.name)
        put("lyricsAlignment", d.lyricsAlignment.name)
        put("lyricsBoldCurrent", d.lyricsBoldCurrent)
        put("showInterludeDots", d.showInterludeDots)
        // v2.3.17: 提供元表記は必須表示のため常に true を保存する。
        put("showLyricsAttribution", true)
        put("lyricsAttributionPosition", d.lyricsAttributionPosition.name)
        put("lyricsProviderOrder", LyricsProviderSettings.encodeOrder(d.lyricsProviderOrder))
        put("lyricsEnabledProviders", LyricsProviderSettings.encodeEnabled(d.lyricsEnabledProviders))
        put("lyricsTimingOffsetMs", LyricsTiming.snap(d.lyricsTimingOffsetMs))
        put("lyricsSizeTarget", d.lyricsSizeTarget.name)
        put("playerLyricsScalePercent", LyricsSizeScale.snap(d.playerLyricsScalePercent))
        put("mainLyricsScalePercent", LyricsSizeScale.snap(d.mainLyricsScalePercent))
        put("portraitJacketLyricsDisplay", d.portraitJacketLyricsDisplay.name)
        put("landscapeJacketLyricsDisplay", d.landscapeJacketLyricsDisplay.name)

        put("news", JSONObject(NewsSettingsCodec.encode(d.news)))

        put("notificationEnabled", d.notificationEnabled)
        val packages = JSONArray()
        d.notificationSelectedPackages.filter { it.isNotBlank() }.forEach { packages.put(it) }
        put("notificationSelectedPackages", packages)
        put("notificationShowBody", d.notificationShowBody)
        put("notificationAllowAllApps", d.notificationAllowAllApps)
        put("notificationIconColorMode", d.notificationIconColorMode.name)
    }

    fun decode(o: JSONObject?): LayoutDetailSettings {
        if (o == null) return LayoutDetailSettings()
        val defaults = LayoutDetailSettings()
        val orderRaw = o.optString("lyricsProviderOrder", "").ifBlank { null }
        val order = LyricsProviderSettings.parseOrder(orderRaw)
        val enabled = if (o.has("lyricsEnabledProviders")) {
            LyricsProviderSettings.parseEnabled(
                raw = o.optString("lyricsEnabledProviders", ""),
                knownRaw = orderRaw ?: LyricsProviderSettings.encodeOrder(order)
            )
        } else {
            defaults.lyricsEnabledProviders
        }
        val packages = LinkedHashSet<String>()
        val packagesArray = o.optJSONArray("notificationSelectedPackages")
        if (packagesArray != null) {
            for (i in 0 until packagesArray.length()) {
                val pkg = packagesArray.optString(i, "").trim()
                if (pkg.isNotEmpty()) packages += pkg
            }
        }
        val news = if (o.has("news")) {
            NewsSettingsCodec.decode(o.optJSONObject("news")?.toString()) ?: NewsSettings()
        } else {
            defaults.news
        }
        return LayoutDetailSettings(
            use24HourFormat = o.optBoolean("use24HourFormat", defaults.use24HourFormat),
            lyricsDisplayMode = LyricsPreferencesStorage.enumOrDefault(
                name = o.optString("lyricsDisplayMode", "").ifBlank { null },
                fallback = defaults.lyricsDisplayMode
            ),
            lyricsFontSize = LyricsPreferencesStorage.enumOrDefault(
                name = o.optString("lyricsFontSize", "").ifBlank { null },
                fallback = defaults.lyricsFontSize
            ),
            lyricsAlignment = LyricsPreferencesStorage.enumOrDefault(
                name = o.optString("lyricsAlignment", "").ifBlank { null },
                fallback = defaults.lyricsAlignment
            ),
            lyricsBoldCurrent = o.optBoolean("lyricsBoldCurrent", defaults.lyricsBoldCurrent),
            showInterludeDots = o.optBoolean("showInterludeDots", defaults.showInterludeDots),
            // v2.3.17: 古いレイアウトに false が保存されていても常に true で読む。
            showLyricsAttribution = true,
            lyricsAttributionPosition = LyricsPreferencesStorage.enumOrDefault(
                name = o.optString("lyricsAttributionPosition", "").ifBlank { null },
                fallback = defaults.lyricsAttributionPosition
            ),
            lyricsProviderOrder = order,
            lyricsEnabledProviders = enabled,
            lyricsTimingOffsetMs = LyricsTiming.snap(
                o.optInt("lyricsTimingOffsetMs", defaults.lyricsTimingOffsetMs)
            ),
            lyricsSizeTarget = LyricsPreferencesStorage.enumOrDefault(
                name = o.optString("lyricsSizeTarget", "").ifBlank { null },
                fallback = defaults.lyricsSizeTarget
            ),
            playerLyricsScalePercent = LyricsSizeScale.snap(
                o.optInt("playerLyricsScalePercent", defaults.playerLyricsScalePercent)
            ),
            mainLyricsScalePercent = LyricsSizeScale.snap(
                o.optInt("mainLyricsScalePercent", defaults.mainLyricsScalePercent)
            ),
            portraitJacketLyricsDisplay = LyricsPreferencesStorage.enumOrDefault(
                name = o.optString("portraitJacketLyricsDisplay", "").ifBlank { null },
                fallback = defaults.portraitJacketLyricsDisplay
            ),
            landscapeJacketLyricsDisplay = LyricsPreferencesStorage.enumOrDefault(
                name = o.optString("landscapeJacketLyricsDisplay", "").ifBlank { null },
                fallback = defaults.landscapeJacketLyricsDisplay
            ),
            news = news,
            notificationEnabled = o.optBoolean("notificationEnabled", defaults.notificationEnabled),
            notificationSelectedPackages = packages,
            notificationShowBody = o.optBoolean("notificationShowBody", defaults.notificationShowBody),
            notificationAllowAllApps = o.optBoolean("notificationAllowAllApps", defaults.notificationAllowAllApps),
            notificationIconColorMode = LyricsPreferencesStorage.enumOrDefault(
                name = o.optString("notificationIconColorMode", "").ifBlank { null },
                fallback = defaults.notificationIconColorMode
            )
        ).sanitized()
    }
}
