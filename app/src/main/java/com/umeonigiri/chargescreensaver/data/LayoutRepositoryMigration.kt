package com.umeonigiri.chargescreensaver.data

import android.content.Context
import android.content.SharedPreferences
import com.umeonigiri.chargescreensaver.notifications.NotificationPreferencesStorage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

// v2.1.16: 旧端末データの移行・読み取り（LayoutRepository から分離）。
// 互換性のため処理内容は変えていない。

internal data class LegacyProfileLayout(
    val layout: LayoutConfig,
    val visibility: LayoutVisibility,
    val appearance: LayoutAppearance = LayoutAppearance()
)


internal fun LayoutRepository.readLegacyAppearance(prefs: SharedPreferences): LayoutAppearance {
    val design = DesignPreferencesStorage.read(
        getBoolean = { key, default -> if (prefs.contains(key)) prefs.getBoolean(key, default) else default },
        getString = { key -> prefs.getString(key, null) }
    )
    val allowLandscape = if (prefs.contains(SettingsRepository.KEY_ALLOW_LANDSCAPE)) {
        prefs.getBoolean(SettingsRepository.KEY_ALLOW_LANDSCAPE, false)
    } else {
        !prefs.getBoolean(SettingsRepository.KEY_KEEP_PORTRAIT, true)
    }
    val albumArtColorMode = DesignPreferencesStorage.enumOrDefault(
        name = prefs.getString("albumArtColorMode", null),
        fallback = AlbumArtColorMode.MATERIAL_YOU
    )
    val autoMin = prefs.getFloat(SettingsRepository.KEY_AUTO_BRIGHTNESS_MIN, AutoBrightness.DEFAULT_MIN)
        .takeIf { it.isFinite() }
        ?.coerceIn(AutoBrightness.LEVEL_RANGE) ?: AutoBrightness.DEFAULT_MIN
    val autoMax = prefs.getFloat(SettingsRepository.KEY_AUTO_BRIGHTNESS_MAX, AutoBrightness.DEFAULT_MAX)
        .takeIf { it.isFinite() }
        ?.coerceIn(AutoBrightness.LEVEL_RANGE) ?: AutoBrightness.DEFAULT_MAX
    return LayoutAppearance(
        allowLandscape = allowLandscape,
        useMaterialYou = prefs.getBoolean("useMaterialYou", true),
        materialYouSource = design.materialYouSource,
        showMainAmbient = design.showMainAmbient,
        ambientAudioReactive = design.ambientAudioReactive,
        ambientStrength = design.ambientStrength,
        albumArtColorMode = albumArtColorMode,
        burnInProtectionEnabled = prefs.getBoolean("burnInProtectionEnabled", true),
        pixelShiftIntervalSec = prefs.getInt("pixelShiftIntervalSec", 120).coerceIn(30, 600),
        brightness = prefs.getFloat("brightness", 0.65f).coerceIn(0.05f, 1.0f),
        brightnessAuto = prefs.getBoolean(SettingsRepository.KEY_BRIGHTNESS_AUTO, false),
        autoBrightnessMin = autoMin,
        autoBrightnessMax = autoMax,
        nightDimmingEnabled = prefs.getBoolean("nightDimmingEnabled", true),
        powerSavingMode = prefs.getBoolean("powerSavingMode", false),
        exitOnUnplug = prefs.getBoolean("exitOnUnplug", true)
    ).sanitized()
}


internal fun LayoutRepository.readLegacyDetail(prefs: SharedPreferences): LayoutDetailSettings {
    val lyrics = LyricsPreferencesStorage.read(
        getBoolean = { key, default -> if (prefs.contains(key)) prefs.getBoolean(key, default) else default },
        getString = { key -> prefs.getString(key, null) },
        getInt = { key, default -> if (prefs.contains(key)) prefs.getInt(key, default) else default }
    )
    val notifications = NotificationPreferencesStorage.read(
        getBoolean = { key -> if (prefs.contains(key)) prefs.getBoolean(key, true) else null },
        getStringSet = { key -> prefs.getStringSet(key, null)?.toSet() },
        getString = { key -> prefs.getString(key, null) }
    )
    val news = NewsSettingsCodec.decode(prefs.getString(SettingsRepository.KEY_NEWS_SETTINGS_V2, null))
        ?: NewsSettings()
    return LayoutDetailSettings(
        use24HourFormat = prefs.getBoolean("use24HourFormat", true),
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
        lyricsSizeTarget = lyrics.sizeTarget,
        playerLyricsScalePercent = lyrics.playerFontScalePercent,
        mainLyricsScalePercent = lyrics.mainFontScalePercent,
        portraitJacketLyricsDisplay = lyrics.portraitJacketLyricsDisplay,
        landscapeJacketLyricsDisplay = lyrics.landscapeJacketLyricsDisplay,
        news = news,
        notificationEnabled = notifications.enabled,
        notificationSelectedPackages = notifications.selectedPackages,
        notificationShowBody = notifications.showBody,
        notificationAllowAllApps = notifications.allowAllApps,
        notificationIconColorMode = notifications.iconColorMode
    ).sanitized()
}


internal fun LayoutRepository.readLegacy(prefs: SharedPreferences): LegacyProfileLayout {
    val layout = LayoutConfigCodec.decode(prefs.getString(SettingsRepository.KEY_LAYOUT_CONFIG_V2, null))
        ?: LayoutConfig()
    val news = NewsSettingsCodec.decode(prefs.getString(SettingsRepository.KEY_NEWS_SETTINGS_V2, null))
        ?: NewsSettings()
    val chargingMode = ChargingLayoutMode.fromName(
        prefs.getString(SettingsRepository.KEY_CHARGING_LAYOUT_MODE, null)
    ) ?: ChargingLayoutMode.COMBINED
    val visibility = LayoutVisibility(
        showClock = prefs.getBoolean("showClock", true),
        showDate = prefs.getBoolean("showDate", true),
        showBattery = prefs.getBoolean("showBattery", true),
        showChargeEstimate = prefs.getBoolean("showChargeEstimate", true),
        showTemperature = prefs.getBoolean("showTemperature", false),
        showPowerWatt = prefs.getBoolean("showPowerWatt", false),
        showVoltage = prefs.getBoolean("showVoltage", false),
        showChargeSpeed = prefs.getBoolean("showChargeSpeed", false),
        showMedia = prefs.getBoolean("showMedia", true),
        showAlbumArt = prefs.getBoolean("showAlbumArt", true),
        showAudioVisualizer = prefs.getBoolean("showAudioVisualizer", true),
        showLyrics = prefs.getBoolean("showLyrics", true),
        showNewsCards = news.cardsEnabled,
        showNewsTicker = news.tickerEnabled,
        showNotification = prefs.getBoolean("notificationDisplayEnabled", true),
        chargingLayoutMode = chargingMode
    )
    return LegacyProfileLayout(
        layout = layout,
        visibility = visibility,
        appearance = this.readLegacyAppearance(prefs)
    )
}


internal fun LayoutRepository.migrateIfNeeded() {
    if (libraryPrefs.getBoolean(LayoutRepository.KEY_MIGRATION_DONE, false)) return
    val backupPrefs = appContext.getSharedPreferences(LayoutRepository.PREFS_LAYOUT_BACKUP, Context.MODE_PRIVATE)
    // 1) バックアップ（音楽関連キーを含む旧設定の全項目を読み取り専用で退避する）
    if (!backupPrefs.getBoolean(LayoutRepository.KEY_BACKUP_DONE, false)) {
        val now = System.currentTimeMillis()
        val realJson = this.snapshotPrefs(oldRealPrefs)
        val pseudoJson = this.snapshotPrefs(oldPseudoPrefs)
        val fileJson = JSONObject()
            .put("version", 1)
            .put("savedAtMs", now)
            .put("note", "ChargeClock v2.1.0 layout migration backup (old prefs unchanged)")
            .put("real", realJson)
            .put("pseudo", pseudoJson)
            .toString()
        val ok = backupPrefs.edit()
            .putBoolean(LayoutRepository.KEY_BACKUP_DONE, true)
            .putLong(LayoutRepository.KEY_BACKUP_AT, now)
            .putString(LayoutRepository.KEY_REAL_BACKUP, realJson.toString())
            .putString(LayoutRepository.KEY_PSEUDO_BACKUP, pseudoJson.toString())
            .commit()
        // バックアップを確定できなければ移行しない（旧設定はそのまま）
        if (!ok) return
        runCatching {
            File(appContext.filesDir, LayoutRepository.BACKUP_FILE_NAME).writeText(fileJson, Charsets.UTF_8)
        }
    }

    // 2) 旧設定を読み取り専用で取得
    val realLegacy = this.readLegacy(oldRealPrefs)
    val pseudoInitialized = oldPseudoPrefs.getBoolean(SettingsRepository.KEY_PSEUDO_INITIALIZED, false)
    val pseudoLegacy = if (pseudoInitialized) this.readLegacy(oldPseudoPrefs) else realLegacy

    // 3) 新形式（共通ライブラリ＋本番プラン＋疑似プラン）を組み立てる
    val builder = this.MigrationBuilder()
    val realDefault = builder.importProfile(realLegacy, "real")
    val pseudoDefault = if (pseudoInitialized) {
        builder.importProfile(pseudoLegacy, "pseudo")
    } else {
        realDefault
    }
    val realPlan = builder.buildPlan(realLegacy, "real", "本番", realDefault)
    val pseudoPlan = if (pseudoInitialized) {
        builder.buildPlan(pseudoLegacy, "pseudo", "疑似", pseudoDefault)
    } else {
        realPlan
    }
    val library = builder.build()

    // 4) 保存（ライブラリ → 本番プラン → 疑似プラン → 最後に移行完了フラグ）
    val libraryJson = LayoutLibraryCodec.encode(library)
    val noticesJson = this.encodeNotices(builder.notices)
    val libOk = libraryPrefs.edit()
        .putString(LayoutRepository.KEY_LAYOUT_LIBRARY, libraryJson)
        .putString(LayoutRepository.KEY_MIGRATION_NOTICES, noticesJson)
        .commit()
    if (!libOk) return
    val realOk = realPrefs.edit()
        .putString(LayoutRepository.KEY_LAYOUT_PLAN, ProfileLayoutPlanCodec.encode(realPlan))
        .commit()
    if (!realOk) return
    val pseudoOk = pseudoPrefs.edit()
        .putString(LayoutRepository.KEY_LAYOUT_PLAN, ProfileLayoutPlanCodec.encode(pseudoPlan))
        .commit()
    if (!pseudoOk) return
    // すべて成功したときだけ完了フラグを立てる（途中失敗なら次回起動時に同じ内容で再実行できる）
    libraryPrefs.edit()
        .putBoolean(LayoutRepository.KEY_MIGRATION_DONE, true)
        .putBoolean(LayoutRepository.KEY_APPEARANCE_MIGRATION_DONE, true)
        .putInt(LayoutRepository.KEY_APPEARANCE_DATA_VERSION, 2)
        .commit()
}


internal fun LayoutRepository.migrateAppearanceIfNeeded() {
    if (libraryPrefs.getBoolean(LayoutRepository.KEY_APPEARANCE_MIGRATION_DONE, false)) return
    // 新規移行（v2.0.10 以前から直接）やライブラリ未作成のときは migrateIfNeeded の結果に任せる
    if (!libraryPrefs.getBoolean(LayoutRepository.KEY_MIGRATION_DONE, false)) return
    val decoded = LayoutLibraryCodec.decodeDetailed(libraryPrefs.getString(LayoutRepository.KEY_LAYOUT_LIBRARY, null)) ?: return
    if (decoded.missingAppearanceIds.isEmpty() && libraryPrefs.contains(LayoutRepository.KEY_APPEARANCE_DATA_VERSION)) {
        libraryPrefs.edit().putBoolean(LayoutRepository.KEY_APPEARANCE_MIGRATION_DONE, true).apply()
        return
    }

    val realAppearance = this.readLegacyAppearance(oldRealPrefs)
    val pseudoInitialized = oldPseudoPrefs.getBoolean(SettingsRepository.KEY_PSEUDO_INITIALIZED, false)
    val pseudoAppearance = if (pseudoInitialized) this.readLegacyAppearance(oldPseudoPrefs) else realAppearance
    var realPlan = ProfileLayoutPlanCodec.decode(realPrefs.getString(LayoutRepository.KEY_LAYOUT_PLAN, null)) ?: ProfileLayoutPlan()
    var pseudoPlan = ProfileLayoutPlanCodec.decode(pseudoPrefs.getString(LayoutRepository.KEY_LAYOUT_PLAN, null)) ?: ProfileLayoutPlan()

    fun uses(plan: ProfileLayoutPlan, id: String): Boolean =
        plan.defaultLayoutId == id || plan.bands.any { it.layoutId == id }

    fun replaceRefs(plan: ProfileLayoutPlan, fromId: String, toId: String): ProfileLayoutPlan {
        if (!uses(plan, fromId)) return plan
        return plan.copy(
            defaultLayoutId = if (plan.defaultLayoutId == fromId) toId else plan.defaultLayoutId,
            bands = plan.bands.map { band -> if (band.layoutId == fromId) band.copy(layoutId = toId) else band }
        )
    }

    val result = ArrayList<LayoutDefinition>()
    val missing = decoded.missingAppearanceIds

    fun uniqueId(base: String): String {
        if (result.none { it.id == base } && !LayoutLibrary.isBuiltInId(base)) return base
        var suffix = 2
        while (result.any { it.id == "${base}_$suffix" }) suffix++
        return "${base}_$suffix"
    }

    fun findOrCreatePresetCopy(preset: LayoutPreset, appearance: LayoutAppearance): String? {
        val visibility = LayoutVisibility.defaultsForPreset(preset)
        result.firstOrNull {
            it.kind == LayoutEntryKind.SAVED && it.config.preset == preset &&
                it.basePreset == preset && it.visibility == visibility && it.appearance == appearance
        }?.let { return it.id }
        if (result.size >= LayoutLibrary.MAX_SAVED_LAYOUTS) return null
        val id = uniqueId("migrated_${preset.name.lowercase()}_appearance")
        val name = LayoutLibrary.uniqueName("${preset.label}（引き継ぎ）", result)
        result += LayoutDefinition(
            id = id,
            name = name,
            kind = LayoutEntryKind.SAVED,
            config = LayoutConfig(preset = preset, snapEnabled = true),
            visibility = visibility,
            basePreset = preset,
            appearance = appearance.sanitized()
        )
        return id
    }

    for (orig in decoded.library.savedLayouts) {
        if (orig.id !in missing) {
            result += orig
            continue
        }
        val usedReal = uses(realPlan, orig.id)
        val usedPseudo = uses(pseudoPlan, orig.id)
        when {
            usedPseudo && !usedReal -> result += orig.copy(appearance = pseudoAppearance)
            usedPseudo && usedReal && pseudoAppearance != realAppearance -> {
                result += orig.copy(appearance = realAppearance)
                if (result.size < LayoutLibrary.MAX_SAVED_LAYOUTS) {
                    val dupId = uniqueId("${orig.id}_pseudo")
                    val dupName = LayoutLibrary.uniqueName("${orig.name}（疑似）", result)
                    result += orig.copy(id = dupId, name = dupName, appearance = pseudoAppearance)
                    pseudoPlan = replaceRefs(pseudoPlan, orig.id, dupId)
                }
            }
            else -> result += orig.copy(appearance = realAppearance)
        }
    }

    // 組み込みプリセットを指しているプランに、既定と異なる画面設定がある場合は保存済みコピーへ引き継ぐ
    fun migrateBuiltInRefs(plan: ProfileLayoutPlan, appearance: LayoutAppearance): ProfileLayoutPlan {
        if (appearance == LayoutAppearance()) return plan
        var next = plan
        val ids = buildList {
            if (LayoutLibrary.isBuiltInId(next.defaultLayoutId)) add(next.defaultLayoutId)
            next.bands.forEach { band ->
                if (LayoutLibrary.isBuiltInId(band.layoutId) && band.layoutId !in this) add(band.layoutId)
            }
        }
        for (builtInId in ids) {
            val preset = LayoutPreset.fromName(builtInId.removePrefix("builtin:")) ?: continue
            if (preset == LayoutPreset.CUSTOM) continue
            val newId = findOrCreatePresetCopy(preset, appearance) ?: continue
            next = replaceRefs(next, builtInId, newId)
        }
        return next
    }
    realPlan = migrateBuiltInRefs(realPlan, realAppearance)
    pseudoPlan = migrateBuiltInRefs(pseudoPlan, pseudoAppearance)

    val newLibrary = LayoutLibrary(result.take(LayoutLibrary.MAX_SAVED_LAYOUTS))
    val libOk = libraryPrefs.edit()
        .putString(LayoutRepository.KEY_LAYOUT_LIBRARY, LayoutLibraryCodec.encode(newLibrary))
        .putInt(LayoutRepository.KEY_APPEARANCE_DATA_VERSION, 2)
        .commit()
    if (!libOk) return
    val realOk = realPrefs.edit()
        .putString(LayoutRepository.KEY_LAYOUT_PLAN, ProfileLayoutPlanCodec.encode(realPlan))
        .commit()
    if (!realOk) return
    val pseudoOk = pseudoPrefs.edit()
        .putString(LayoutRepository.KEY_LAYOUT_PLAN, ProfileLayoutPlanCodec.encode(pseudoPlan))
        .commit()
    if (!pseudoOk) return
    libraryPrefs.edit().putBoolean(LayoutRepository.KEY_APPEARANCE_MIGRATION_DONE, true).commit()
}


internal fun LayoutRepository.migrateDetailIfNeeded() {
    if (libraryPrefs.getBoolean(LayoutRepository.KEY_DETAIL_MIGRATION_DONE, false)) return
    // 新規移行（v2.1.0 以前から直接）やライブラリ未作成のときは migrateIfNeeded の結果に任せる
    if (!libraryPrefs.getBoolean(LayoutRepository.KEY_MIGRATION_DONE, false)) return
    val decoded = LayoutLibraryCodec.decodeDetailed(libraryPrefs.getString(LayoutRepository.KEY_LAYOUT_LIBRARY, null)) ?: return
    if (decoded.missingDetailIds.isEmpty() && libraryPrefs.contains(LayoutRepository.KEY_DETAIL_DATA_VERSION)) {
        libraryPrefs.edit().putBoolean(LayoutRepository.KEY_DETAIL_MIGRATION_DONE, true).apply()
        return
    }

    // 1) バックアップ（音楽関連キーを含む旧設定の全項目を読み取り専用で退避する）
    val backupPrefs = appContext.getSharedPreferences(LayoutRepository.PREFS_LAYOUT_BACKUP, Context.MODE_PRIVATE)
    if (!backupPrefs.getBoolean(LayoutRepository.KEY_DETAIL_BACKUP_DONE, false)) {
        val now = System.currentTimeMillis()
        val realJson = this.snapshotPrefs(oldRealPrefs)
        val pseudoJson = this.snapshotPrefs(oldPseudoPrefs)
        val fileJson = JSONObject()
            .put("version", 3)
            .put("savedAtMs", now)
            .put("note", "ChargeClock v2.1.3 detail settings migration backup (old prefs unchanged)")
            .put("real", realJson)
            .put("pseudo", pseudoJson)
            .toString()
        val ok = backupPrefs.edit()
            .putBoolean(LayoutRepository.KEY_DETAIL_BACKUP_DONE, true)
            .putLong(LayoutRepository.KEY_DETAIL_BACKUP_AT, now)
            .putString(LayoutRepository.KEY_REAL_DETAIL_BACKUP, realJson.toString())
            .putString(LayoutRepository.KEY_PSEUDO_DETAIL_BACKUP, pseudoJson.toString())
            .commit()
        // バックアップを確定できなければ移行しない（旧設定はそのまま）
        if (!ok) return
        runCatching {
            File(appContext.filesDir, LayoutRepository.BACKUP_FILE_DETAIL_NAME).writeText(fileJson, Charsets.UTF_8)
        }
    }

    // 2) 旧設定を読み取り専用で取得
    val realDetail = this.readLegacyDetail(oldRealPrefs)
    val pseudoInitialized = oldPseudoPrefs.getBoolean(SettingsRepository.KEY_PSEUDO_INITIALIZED, false)
    val pseudoDetail = if (pseudoInitialized) this.readLegacyDetail(oldPseudoPrefs) else realDetail
    val realAppearance = this.readLegacyAppearance(oldRealPrefs)
    val pseudoAppearance = if (pseudoInitialized) this.readLegacyAppearance(oldPseudoPrefs) else realAppearance
    var realPlan = ProfileLayoutPlanCodec.decode(realPrefs.getString(LayoutRepository.KEY_LAYOUT_PLAN, null)) ?: ProfileLayoutPlan()
    var pseudoPlan = ProfileLayoutPlanCodec.decode(pseudoPrefs.getString(LayoutRepository.KEY_LAYOUT_PLAN, null)) ?: ProfileLayoutPlan()

    fun uses(plan: ProfileLayoutPlan, id: String): Boolean =
        plan.defaultLayoutId == id || plan.bands.any { it.layoutId == id }

    fun replaceRefs(plan: ProfileLayoutPlan, fromId: String, toId: String): ProfileLayoutPlan {
        if (!uses(plan, fromId)) return plan
        return plan.copy(
            defaultLayoutId = if (plan.defaultLayoutId == fromId) toId else plan.defaultLayoutId,
            bands = plan.bands.map { band -> if (band.layoutId == fromId) band.copy(layoutId = toId) else band }
        )
    }

    val result = ArrayList<LayoutDefinition>()

    fun uniqueId(base: String): String {
        if (result.none { it.id == base } && !LayoutLibrary.isBuiltInId(base)) return base
        var suffix = 2
        while (result.any { it.id == "${base}_$suffix" }) suffix++
        return "${base}_$suffix"
    }

    fun findOrCreatePresetCopy(
        preset: LayoutPreset,
        appearance: LayoutAppearance,
        detail: LayoutDetailSettings
    ): String? {
        val visibility = LayoutVisibility.defaultsForPreset(preset)
        result.firstOrNull {
            it.kind == LayoutEntryKind.SAVED && it.config.preset == preset &&
                it.basePreset == preset && it.visibility == visibility &&
                it.appearance == appearance && it.detail == detail
        }?.let { return it.id }
        if (result.size >= LayoutLibrary.MAX_SAVED_LAYOUTS) return null
        val id = uniqueId("migrated_${preset.name.lowercase()}_detail")
        val name = LayoutLibrary.uniqueName("${preset.label}（引き継ぎ）", result)
        result += LayoutDefinition(
            id = id,
            name = name,
            kind = LayoutEntryKind.SAVED,
            config = LayoutConfig(preset = preset, snapEnabled = true),
            visibility = visibility,
            basePreset = preset,
            appearance = appearance.sanitized(),
            detail = detail.sanitized()
        )
        return id
    }

    for (orig in decoded.library.savedLayouts) {
        val usedReal = uses(realPlan, orig.id)
        val usedPseudo = uses(pseudoPlan, orig.id)
        when {
            usedPseudo && !usedReal -> result += orig.copy(detail = pseudoDetail)
            usedPseudo && usedReal && pseudoDetail != realDetail -> {
                result += orig.copy(detail = realDetail)
                if (result.size < LayoutLibrary.MAX_SAVED_LAYOUTS) {
                    val dupId = uniqueId("${orig.id}_pseudo")
                    val dupName = LayoutLibrary.uniqueName("${orig.name}（疑似）", result)
                    result += orig.copy(id = dupId, name = dupName, detail = pseudoDetail)
                    pseudoPlan = replaceRefs(pseudoPlan, orig.id, dupId)
                }
            }
            else -> result += orig.copy(detail = realDetail)
        }
    }

    // 組み込みプリセットを指しているプランに、既定と異なる詳細設定がある場合は保存済みコピーへ引き継ぐ
    fun migrateBuiltInRefs(
        plan: ProfileLayoutPlan,
        appearance: LayoutAppearance,
        detail: LayoutDetailSettings
    ): ProfileLayoutPlan {
        if (detail == LayoutDetailSettings()) return plan
        var next = plan
        val ids = buildList {
            if (LayoutLibrary.isBuiltInId(next.defaultLayoutId)) add(next.defaultLayoutId)
            next.bands.forEach { band ->
                if (LayoutLibrary.isBuiltInId(band.layoutId) && band.layoutId !in this) add(band.layoutId)
            }
        }
        for (builtInId in ids) {
            val preset = LayoutPreset.fromName(builtInId.removePrefix("builtin:")) ?: continue
            if (preset == LayoutPreset.CUSTOM) continue
            val newId = findOrCreatePresetCopy(preset, appearance, detail) ?: continue
            next = replaceRefs(next, builtInId, newId)
        }
        return next
    }
    realPlan = migrateBuiltInRefs(realPlan, realAppearance, realDetail)
    pseudoPlan = migrateBuiltInRefs(pseudoPlan, pseudoAppearance, pseudoDetail)

    val newLibrary = LayoutLibrary(result.take(LayoutLibrary.MAX_SAVED_LAYOUTS))
    val libOk = libraryPrefs.edit()
        .putString(LayoutRepository.KEY_LAYOUT_LIBRARY, LayoutLibraryCodec.encode(newLibrary))
        .commit()
    if (!libOk) return
    val realOk = realPrefs.edit()
        .putString(LayoutRepository.KEY_LAYOUT_PLAN, ProfileLayoutPlanCodec.encode(realPlan))
        .commit()
    if (!realOk) return
    val pseudoOk = pseudoPrefs.edit()
        .putString(LayoutRepository.KEY_LAYOUT_PLAN, ProfileLayoutPlanCodec.encode(pseudoPlan))
        .commit()
    if (!pseudoOk) return
    // すべて成功したときだけデータ版と完了フラグを立てる（途中失敗なら次回起動時に同じ内容で再実行できる）
    libraryPrefs.edit()
        .putInt(LayoutRepository.KEY_DETAIL_DATA_VERSION, 3)
        .putBoolean(LayoutRepository.KEY_DETAIL_MIGRATION_DONE, true)
        .commit()
}


internal fun LayoutRepository.snapshotPrefs(prefs: SharedPreferences): JSONObject {
    val root = JSONObject()
    for ((key, value) in prefs.all) {
        if (key == null || value == null) continue
        when (value) {
            is Boolean -> root.put(key, value)
            is Int -> root.put(key, value)
            is Long -> root.put(key, value)
            is Float -> root.put(key, value.toDouble())
            is String -> root.put(key, value)
            is Set<*> -> {
                val arr = JSONArray()
                value.forEach { arr.put(it.toString()) }
                root.put(key, arr)
            }
            else -> root.put(key, value.toString())
        }
    }
    return root
}


internal fun LayoutRepository.encodeNotices(notices: List<String>): String {
    val arr = JSONArray()
    notices.forEach { arr.put(it) }
    return arr.toString()
}


internal fun LayoutRepository.decodeNotices(raw: String?): List<String> {
    if (raw.isNullOrBlank()) return emptyList()
    return runCatching {
        val arr = JSONArray(raw)
        (0 until arr.length()).mapNotNull { arr.optString(it, "").takeIf { s -> s.isNotBlank() } }
    }.getOrDefault(emptyList())
}

