package com.umeonigiri.chargescreensaver.data

import android.content.Context
import android.content.SharedPreferences
import com.umeonigiri.chargescreensaver.lyrics.LyricsTiming
import com.umeonigiri.chargescreensaver.notifications.NotificationPreferencesStorage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * v2.1.0: 共通レイアウトライブラリと、本番用／疑似用の時間帯プランを管理する Repository。
 *
 * 保存領域は既存の AppSettings 用 SharedPreferences（charge_clock_prefs /
 * charge_clock_pseudo_prefs）から完全に分離する:
 *  - charge_clock_layout_library_v1 … 保存済みレイアウト（共通ライブラリ）
 *  - charge_clock_layout_real_v1    … 本番用のデフォルトレイアウトと時間帯
 *  - charge_clock_layout_pseudo_v1  … 疑似用のデフォルトレイアウトと時間帯
 *
 * 音楽プレーヤー・歌詞・RSS フィード・通知対象アプリなど、既存の AppSettings や専用ストアの
 * 保存キーには一切書き込まない。初回移行は旧設定を読み取り専用で参照し、バックアップを
 * 確定させてから新領域へ書き出す（音楽設定のキーはそのまま残る）。
 */
class LayoutRepository(context: Context) {

    internal val appContext = context.applicationContext ?: context
    internal val libraryPrefs = appContext.getSharedPreferences(PREFS_LAYOUT_LIBRARY, Context.MODE_PRIVATE)
    internal val realPrefs = appContext.getSharedPreferences(PREFS_LAYOUT_REAL, Context.MODE_PRIVATE)
    internal val pseudoPrefs = appContext.getSharedPreferences(PREFS_LAYOUT_PSEUDO, Context.MODE_PRIVATE)
    internal val oldRealPrefs = appContext.getSharedPreferences(SettingsRepository.PREFS_NAME, Context.MODE_PRIVATE)
    internal val oldPseudoPrefs = appContext.getSharedPreferences(SettingsRepository.PSEUDO_PREFS_NAME, Context.MODE_PRIVATE)

    private val lock = Any()

    internal val _library = MutableStateFlow(LayoutLibrary())
    val library: StateFlow<LayoutLibrary> = _library.asStateFlow()

    internal val _realPlan = MutableStateFlow(ProfileLayoutPlan())
    val realPlan: StateFlow<ProfileLayoutPlan> = _realPlan.asStateFlow()

    internal val _pseudoPlan = MutableStateFlow(ProfileLayoutPlan())
    val pseudoPlan: StateFlow<ProfileLayoutPlan> = _pseudoPlan.asStateFlow()

    internal val _migrationNotices = MutableStateFlow<List<String>>(emptyList())
    val migrationNotices: StateFlow<List<String>> = _migrationNotices.asStateFlow()

    init {
        runCatching { migrateIfNeeded() }
        runCatching { migrateAppearanceIfNeeded() }
        runCatching { migrateDetailIfNeeded() }
        val rawLibrary = libraryPrefs.getString(KEY_LAYOUT_LIBRARY, null)
        val decodedLibrary = runCatching { LayoutLibraryCodec.decodeDetailed(rawLibrary) }.getOrNull()
        // v2.3.18: 全体が壊れている・一部の要素を読み飛ばしたときは、次の保存で元データが
        //   上書きされて消えないよう、先に退避領域へ生の JSON をバックアップする。
        val libraryCorrupt = !rawLibrary.isNullOrBlank() &&
            (decodedLibrary == null || decodedLibrary.droppedSavedCount > 0)
        if (libraryCorrupt) {
            runCatching { backupCorruptLibrary(rawLibrary!!) }
        }
        val loadedLibrary = decodedLibrary?.library ?: LayoutLibrary()
        // v2.5.18: 歌詞の標準オフセットを 0.0秒へ統一。レイアウトごとの値が旧既定値（+0.20秒）の
        //   ままなら、ここで一度だけ 0 へ移行する（手動で合わせたほかの値は触らない）。
        val timingLibrary = runCatching { migrateTimingDefaultZeroIfNeeded(loadedLibrary) }
            .getOrNull() ?: loadedLibrary
        _library.value = timingLibrary
        val notices = ArrayList<String>()
        val realReport = ProfileLayoutPlanCodec.decodeWithReport(realPrefs.getString(KEY_LAYOUT_PLAN, null))
        val pseudoReport = ProfileLayoutPlanCodec.decodeWithReport(pseudoPrefs.getString(KEY_LAYOUT_PLAN, null))
        _realPlan.value = sanitizePlan(realReport?.plan ?: ProfileLayoutPlan(), timingLibrary)
        _pseudoPlan.value = sanitizePlan(pseudoReport?.plan ?: ProfileLayoutPlan(), timingLibrary)
        if (libraryCorrupt) {
            if (decodedLibrary == null) {
                notices += "保存済みレイアウトのデータが壊れていたため、元のデータを退避して既定の状態で起動しました。"
            } else {
                notices += "保存済みレイアウトのうち ${decodedLibrary.droppedSavedCount} 件は壊れていたため読み込みませんでした（元のデータは退避済みです）。"
            }
        }
        val skipped = (realReport?.skippedConflicts ?: 0) + (pseudoReport?.skippedConflicts ?: 0) +
            (realReport?.droppedInvalid ?: 0) + (pseudoReport?.droppedInvalid ?: 0)
        if (skipped > 0) {
            notices += "時間帯設定に重複・不正な項目があったため、$skipped 件を読み込みませんでした。時間帯切り替え画面で確認してください。"
        }
        notices += decodeNotices(libraryPrefs.getString(KEY_MIGRATION_NOTICES, null))
        _migrationNotices.value = notices.distinct()
    }

    /**
     * v2.5.18: 保存済みレイアウト・組み込みプリセットの上書きに保存された歌詞タイミングが
     * 旧既定値（+0.20秒 = [LyricsTiming.LEGACY_DEFAULT_OFFSET_MS]）ちょうどのままなら、
     * 一度だけ 0.0秒（標準）へ移行する。ほかの値（手動で合わせた値）はそのまま残す。
     */
    private fun migrateTimingDefaultZeroIfNeeded(library: LayoutLibrary): LayoutLibrary {
        if (libraryPrefs.getBoolean(KEY_TIMING_DEFAULT_ZERO_MIGRATED, false)) return library
        fun migrateDetail(d: LayoutDetailSettings): LayoutDetailSettings =
            if (d.lyricsTimingOffsetMs == LyricsTiming.LEGACY_DEFAULT_OFFSET_MS) {
                d.copy(lyricsTimingOffsetMs = LyricsTiming.DEFAULT_OFFSET_MS)
            } else {
                d
            }
        val migrated = library.copy(
            savedLayouts = library.savedLayouts.map { it.copy(detail = migrateDetail(it.detail)) },
            presetOverrides = library.presetOverrides.mapValues { (_, o) ->
                o.copy(detail = o.detail?.let { migrateDetail(it) })
            }
        )
        if (migrated != library && !saveLibraryLocked(migrated)) return library
        libraryPrefs.edit().putBoolean(KEY_TIMING_DEFAULT_ZERO_MIGRATED, true).commit()
        return migrated
    }

    /**
     * v2.3.18: 壊れたレイアウトライブラリの生 JSON を退避領域へ保存する。
     * 成功したら true。書き込みに失敗しても起動は続ける。
     */
    private fun backupCorruptLibrary(rawJson: String, nowMs: Long = System.currentTimeMillis()): Boolean =
        runCatching {
            val backupPrefs = appContext.getSharedPreferences(PREFS_LAYOUT_BACKUP, Context.MODE_PRIVATE)
            backupPrefs.edit()
                .putString(KEY_CORRUPT_LIBRARY_BACKUP, rawJson)
                .putLong(KEY_CORRUPT_LIBRARY_BACKUP_AT, nowMs)
                .commit()
        }.getOrDefault(false)

    // ------------------------------------------------------------------ 読み出し

    fun planFor(profile: SettingsProfile): ProfileLayoutPlan = when (profile) {
        SettingsProfile.REAL_SCREENSAVER -> _realPlan.value
        SettingsProfile.PSEUDO_SCREENSAVER -> _pseudoPlan.value
    }

    /** いまのプランとライブラリから、指定時刻に表示するレイアウトを解決する。 */
    fun resolve(profile: SettingsProfile, minuteOfDay: Int): LayoutResolution =
        LayoutResolver.resolveWithRule(_library.value, planFor(profile), minuteOfDay)

    /** レイアウト ID が本番／疑似のどこで使われているか。 */
    fun layoutUsage(layoutId: String): Map<SettingsProfile, LayoutUsage> {
        val usages = LinkedHashMap<SettingsProfile, LayoutUsage>()
        // v2.1.9: 旧 Standard の ID も Dashboard として数える。
        val targetId = LayoutLibrary.canonicalLayoutId(layoutId) ?: layoutId
        for (profile in SettingsProfile.entries) {
            val plan = planFor(profile)
            val isDefault = LayoutLibrary.canonicalLayoutId(plan.defaultLayoutId) == targetId
            val bandCount = plan.bands.count {
                LayoutLibrary.canonicalLayoutId(it.layoutId) == targetId
            }
            if (isDefault || bandCount > 0) {
                usages[profile] = LayoutUsage(isDefault = isDefault, bandCount = bandCount)
            }
        }
        return usages
    }

    // ------------------------------------------------------------------ プランの保存

    sealed class PlanSaveResult {
        object Saved : PlanSaveResult()
        object SaveFailed : PlanSaveResult()
        data class UnknownLayout(val layoutId: String) : PlanSaveResult()
        data class InvalidBand(val band: LayoutTimeBand) : PlanSaveResult()
        data class Overlap(val candidate: LayoutTimeBand, val conflict: LayoutTimeBand) : PlanSaveResult()
        data class TooManyBands(val limit: Int) : PlanSaveResult()
    }

    private fun validatePlan(next: ProfileLayoutPlan, library: LayoutLibrary): PlanSaveResult {
        if (next.bands.size > LayoutTimeBandRules.MAX_BANDS) {
            return PlanSaveResult.TooManyBands(LayoutTimeBandRules.MAX_BANDS)
        }
        if (library.find(next.defaultLayoutId) == null) {
            return PlanSaveResult.UnknownLayout(next.defaultLayoutId)
        }
        for (band in next.bands) {
            if (band.startMinute !in 0 until 1440 || band.endMinute !in 0 until 1440) {
                return PlanSaveResult.InvalidBand(band)
            }
            if (library.find(band.layoutId) == null) {
                return PlanSaveResult.UnknownLayout(band.layoutId)
            }
        }
        for (i in next.bands.indices) {
            for (j in i + 1 until next.bands.size) {
                if (LayoutTimeBandRules.overlaps(next.bands[i], next.bands[j])) {
                    return PlanSaveResult.Overlap(next.bands[i], next.bands[j])
                }
            }
        }
        return PlanSaveResult.Saved
    }

    private fun sanitizePlan(plan: ProfileLayoutPlan, library: LayoutLibrary): ProfileLayoutPlan {
        val validBands = ArrayList<LayoutTimeBand>()
        for (band in plan.bands) {
            if (band.startMinute !in 0 until 1440 || band.endMinute !in 0 until 1440) continue
            if (library.find(band.layoutId) == null) continue
            if (LayoutTimeBandRules.conflict(band, validBands) != null) continue
            if (validBands.size >= LayoutTimeBandRules.MAX_BANDS) break
            validBands += band
        }
        val defaultId = if (library.find(plan.defaultLayoutId) != null) {
            plan.defaultLayoutId
        } else {
            LayoutLibrary.DEFAULT_LAYOUT_ID
        }
        return plan.copy(defaultLayoutId = defaultId, bands = validBands)
    }

    private fun writePlan(profile: SettingsProfile, next: ProfileLayoutPlan): Boolean {
        val prefs = when (profile) {
            SettingsProfile.REAL_SCREENSAVER -> realPrefs
            SettingsProfile.PSEUDO_SCREENSAVER -> pseudoPrefs
        }
        val ok = prefs.edit()
            .putString(KEY_LAYOUT_PLAN, ProfileLayoutPlanCodec.encode(next))
            .commit()
        if (!ok) return false
        when (profile) {
            SettingsProfile.REAL_SCREENSAVER -> _realPlan.value = next
            SettingsProfile.PSEUDO_SCREENSAVER -> _pseudoPlan.value = next
        }
        return true
    }

    /** 検証してからプランを更新する。重複・存在しないレイアウトは保存できない。 */
    fun updatePlan(
        profile: SettingsProfile,
        transform: (ProfileLayoutPlan) -> ProfileLayoutPlan
    ): PlanSaveResult = synchronized(lock) {
        val next = transform(planFor(profile))
        val validation = validatePlan(next, _library.value)
        if (validation != PlanSaveResult.Saved) return validation
        if (next == planFor(profile)) return PlanSaveResult.Saved
        if (!writePlan(profile, next)) return PlanSaveResult.SaveFailed
        PlanSaveResult.Saved
    }

    // ------------------------------------------------------------------ ライブラリの保存

    private fun saveLibraryLocked(next: LayoutLibrary): Boolean {
        val ids = next.savedLayouts.map { it.id }
        if (ids.distinct().size != ids.size) return false
        if (next.savedLayouts.size > LayoutLibrary.MAX_SAVED_LAYOUTS) return false
        val json = LayoutLibraryCodec.encode(next)
        if (!libraryPrefs.edit().putString(KEY_LAYOUT_LIBRARY, json).commit()) return false
        _library.value = next
        return true
    }

    /** 保存済みレイアウトを新規追加する。上限到達・重複 ID は null。 */
    fun addLayout(definition: LayoutDefinition): LayoutDefinition? = synchronized(lock) {
        val current = _library.value
        if (current.savedLayouts.size >= LayoutLibrary.MAX_SAVED_LAYOUTS) return null
        val name = LayoutLibrary.sanitizeName(definition.name)
            ?: LayoutLibrary.defaultSavedName(current.savedLayouts)
        var def = definition.copy(
            kind = LayoutEntryKind.SAVED,
            name = name,
            config = definition.standaloneConfig()
        )
        if (def.id.isBlank() || LayoutLibrary.isBuiltInId(def.id) || current.savedLayouts.any { it.id == def.id }) {
            def = def.copy(id = LayoutLibrary.newSavedId(System.currentTimeMillis(), current.savedLayouts))
        }
        val next = current.add(def)
        if (!saveLibraryLocked(next)) return null
        def
    }

    /** 保存済みレイアウトの中身（配置・表示・名前）を更新する。 */
    fun replaceLayout(definition: LayoutDefinition): Boolean = synchronized(lock) {
        val current = _library.value
        val existing = current.findSaved(definition.id) ?: return false
        val name = LayoutLibrary.sanitizeName(definition.name) ?: existing.name
        val nextDef = definition.copy(
            kind = LayoutEntryKind.SAVED,
            name = name,
            config = definition.standaloneConfig()
        )
        if (nextDef == existing) return true
        saveLibraryLocked(current.replace(nextDef))
    }

    fun renameLayout(id: String, rawName: String): Boolean = synchronized(lock) {
        val current = _library.value
        val existing = current.findSaved(id) ?: return false
        val name = LayoutLibrary.sanitizeName(rawName) ?: return false
        if (existing.name == name) return true
        saveLibraryLocked(current.rename(id, name))
    }

    /** 保存済みレイアウトを複製して新しい保存済みレイアウトを作る。 */
    fun duplicateLayout(id: String, rawName: String? = null, now: Long = System.currentTimeMillis()): LayoutDefinition? =
        synchronized(lock) {
            val current = _library.value
            if (current.savedLayouts.size >= LayoutLibrary.MAX_SAVED_LAYOUTS) return null
            val source = current.findSaved(id) ?: return null
            val baseName = rawName?.let { LayoutLibrary.sanitizeName(it) }
                ?: LayoutLibrary.uniqueName("${source.name} のコピー", current.savedLayouts)
            val copy = source.copy(
                id = LayoutLibrary.newSavedId(now, current.savedLayouts),
                name = baseName,
                kind = LayoutEntryKind.SAVED,
                config = source.standaloneConfig(),
                createdAt = now,
                updatedAt = now,
                // v2.1.4: 複製は通常の保存済みレイアウトにする（プリセットの複製はプリセットにしない）。
                isUserPreset = false
            )
            if (!saveLibraryLocked(current.add(copy))) return null
            copy
        }

    /** プリセットを保存済み（カスタム）レイアウトとしてコピーする。 */
    fun copyPresetToSaved(preset: LayoutPreset, rawName: String? = null, now: Long = System.currentTimeMillis()): LayoutDefinition? =
        synchronized(lock) {
            if (preset == LayoutPreset.CUSTOM) return null
            val current = _library.value
            if (current.savedLayouts.size >= LayoutLibrary.MAX_SAVED_LAYOUTS) return null
            val name = rawName?.let { LayoutLibrary.sanitizeName(it) }
                ?: LayoutLibrary.uniqueName("${preset.label} のコピー", current.savedLayouts)
            // v2.1.4: 組み込みプリセットに保存された表示・画面・詳細設定も引き継ぐ。
            val source = current.find(LayoutLibrary.builtInId(preset))
            val def = LayoutDefinition(
                id = LayoutLibrary.newSavedId(now, current.savedLayouts),
                name = name,
                kind = LayoutEntryKind.SAVED,
                config = LayoutConfig(preset = preset, snapEnabled = true),
                visibility = source?.visibility ?: LayoutVisibility.defaultsForPreset(preset),
                appearance = source?.appearance ?: LayoutAppearance(),
                detail = source?.detail ?: LayoutDetailSettings(),
                // v2.5.24: 向き別の上書き設定も引き継ぐ
                portraitOverrides = source?.portraitOverrides ?: LayoutOrientationOverrides(),
                landscapeOverrides = source?.landscapeOverrides ?: LayoutOrientationOverrides(),
                createdAt = now,
                updatedAt = now,
                basePreset = preset
            )
            if (!saveLibraryLocked(current.add(def))) return null
            def
        }

    /**
     * v2.1.4: 組み込みプリセットの表示・画面・詳細設定のオーバーライドを保存する。
     *
     * 配置（カードの位置・サイズ・並び）はプリセット固定のため変更しない。
     * すべて既定値に戻したときはオーバーライドを削除して初期状態へ戻す。
     */
    fun saveBuiltInOverride(
        layoutId: String,
        visibility: LayoutVisibility,
        appearance: LayoutAppearance,
        detail: LayoutDetailSettings,
        now: Long = System.currentTimeMillis(),
        portraitOverrides: LayoutOrientationOverrides = LayoutOrientationOverrides(),
        landscapeOverrides: LayoutOrientationOverrides = LayoutOrientationOverrides()
    ): Boolean = synchronized(lock) {
        if (!LayoutLibrary.isBuiltInId(layoutId)) return false
        val preset = LayoutPreset.fromName(layoutId.removePrefix("builtin:")) ?: return false
        if (preset == LayoutPreset.CUSTOM) return false
        val current = _library.value
        val next = current.withPresetOverride(
            preset = preset,
            visibility = visibility,
            appearance = appearance,
            detail = detail,
            updatedAt = now,
            portraitOverrides = portraitOverrides,
            landscapeOverrides = landscapeOverrides
        )
        if (next == current) return true
        saveLibraryLocked(next)
    }

    /**
     * v2.1.4: 保存済みレイアウトをユーザー追加プリセットに追加／プリセットから戻す。
     *
     * 追加してもレイアウト本体は [LayoutLibrary.savedLayouts] に残るため、
     * デフォルト・時間帯からの参照や既存の使用量チェックはそのまま有効。
     */
    fun setLayoutUserPreset(
        layoutId: String,
        isPreset: Boolean,
        now: Long = System.currentTimeMillis()
    ): Boolean = synchronized(lock) {
        if (LayoutLibrary.isBuiltInId(layoutId)) return false
        val current = _library.value
        val existing = current.findSaved(layoutId) ?: return false
        if (existing.isUserPreset == isPreset) return true
        val updated = existing.copy(isUserPreset = isPreset, updatedAt = now)
        saveLibraryLocked(current.replace(updated))
    }

    /**
     * v2.1.2: 「一から新規作成（Custom）」— 真っさらな Custom ベースの保存済みレイアウトを作る。
     *
     * 時計・日付だけを表示し、ほかのウィジェットは非表示の状態から始める（あとから
     * 編集画面や編集モードの「＋」で追加できる）。画面・デザイン・自動化は既定値。
     */
    fun createBlankCustomLayout(
        rawName: String? = null,
        now: Long = System.currentTimeMillis()
    ): LayoutDefinition? = synchronized(lock) {
        val current = _library.value
        if (current.savedLayouts.size >= LayoutLibrary.MAX_SAVED_LAYOUTS) return null
        val name = rawName?.let { LayoutLibrary.sanitizeName(it) }
            ?: LayoutLibrary.uniqueName(LayoutLibrary.defaultSavedName(current.savedLayouts), current.savedLayouts)
        val def = LayoutDefinition(
            id = LayoutLibrary.newSavedId(now, current.savedLayouts),
            name = name,
            kind = LayoutEntryKind.SAVED,
            config = seedBlankCustomConfig(),
            visibility = LayoutVisibility.blankCustom(),
            appearance = LayoutAppearance(),
            createdAt = now,
            updatedAt = now,
            basePreset = LayoutPreset.CUSTOM,
            fromScratch = true
        )
        if (!saveLibraryLocked(current.add(def))) return null
        def
    }

    /**
     * v2.1.2: コピー元レイアウトの設定のうち、選んだ項目を指定した保存済みレイアウト・
     * 組み込みプリセットへペースト（反映）する。
     *
     * v2.1.5: コピー／ペーストする内容をカテゴリー別の細分化項目（[LayoutCopyItem]）で
     * 選べるようにした。選ばれた項目だけを [LayoutCopyItems.applyTo] で反映する。
     * プリセット（組み込み・マイプリセット）は配置が固定のため、配置項目は無視する。
     *
     * 戻り値は変更した件数。保存に失敗したときは -1、何も変わらなかったときは 0。
     */
    fun pasteLayoutSettings(
        source: LayoutDefinition,
        targetIds: Collection<String>,
        items: Set<LayoutCopyItem>,
        now: Long = System.currentTimeMillis()
    ): Int = synchronized(lock) {
        if (items.isEmpty()) return 0
        val current = _library.value
        var nextLibrary = current
        var updated = 0
        for (id in targetIds.toSet()) {
            // v2.1.4: 組み込みプリセットにもペーストできる（配置は固定のため無視する）。
            if (LayoutLibrary.isBuiltInId(id)) {
                val preset = LayoutPreset.fromName(id.removePrefix("builtin:")) ?: continue
                if (preset == LayoutPreset.CUSTOM) continue
                val target = current.find(id) ?: continue
                val patched = LayoutCopyItems.applyTo(source, target, items, allowConfig = false)
                if (patched.visibility != target.visibility ||
                    patched.appearance != target.appearance ||
                    patched.detail != target.detail ||
                    patched.portraitOverrides != target.portraitOverrides ||
                    patched.landscapeOverrides != target.landscapeOverrides
                ) {
                    nextLibrary = nextLibrary.withPresetOverride(
                        preset = preset,
                        visibility = patched.visibility,
                        appearance = patched.appearance,
                        detail = patched.detail,
                        updatedAt = now,
                        portraitOverrides = patched.portraitOverrides,
                        landscapeOverrides = patched.landscapeOverrides
                    )
                    updated++
                }
                continue
            }
            val target = current.findSaved(id) ?: continue
            // v2.1.4: ユーザー追加プリセットは配置（config）が固定なので config は上書きしない。
            val patched = LayoutCopyItems.applyTo(
                source = source,
                target = target,
                items = items,
                allowConfig = !target.isUserPreset
            )
            val changed = patched.copy(updatedAt = target.updatedAt) != target
            if (changed) {
                nextLibrary = nextLibrary.replace(patched.copy(updatedAt = now))
                updated++
            }
        }
        if (updated == 0) return 0
        if (!saveLibraryLocked(nextLibrary)) return -1
        updated
    }

    sealed class DeleteResult {
        object Deleted : DeleteResult()
        object BuiltInCannotDelete : DeleteResult()
        object NotFound : DeleteResult()
        object SaveFailed : DeleteResult()
        data class InUse(val usages: Map<SettingsProfile, LayoutUsage>) : DeleteResult()
    }

    data class LayoutUsage(val isDefault: Boolean, val bandCount: Int) {
        val used: Boolean get() = isDefault || bandCount > 0
    }

    /**
     * 保存済みレイアウトを削除する。
     * 本番・疑似のデフォルトレイアウトまたは時間帯から参照されている場合は削除せず [DeleteResult.InUse] を返す。
     */
    fun deleteLayout(id: String): DeleteResult = synchronized(lock) {
        if (LayoutLibrary.isBuiltInId(id)) return DeleteResult.BuiltInCannotDelete
        val current = _library.value
        if (current.findSaved(id) == null) return DeleteResult.NotFound
        val usages = layoutUsage(id)
        if (usages.isNotEmpty()) return DeleteResult.InUse(usages)
        if (!saveLibraryLocked(current.delete(id))) return DeleteResult.SaveFailed
        DeleteResult.Deleted
    }

    /**
     * すべての保存済みレイアウトを消し、本番・疑似のプランも初期状態（デフォルト = Dashboard・
     * 時間帯なし）に戻す。音楽プレーヤーや共通設定には触れない。
     */
    fun resetEverything(): Boolean = synchronized(lock) {
        val defaultLibrary = LayoutLibrary()
        if (!libraryPrefs.edit()
                .putString(KEY_LAYOUT_LIBRARY, LayoutLibraryCodec.encode(defaultLibrary))
                .putString(KEY_MIGRATION_NOTICES, "[]")
                .commit()
        ) return false
        _library.value = defaultLibrary
        _migrationNotices.value = emptyList()
        val okReal = writePlan(SettingsProfile.REAL_SCREENSAVER, ProfileLayoutPlan())
        val okPseudo = writePlan(SettingsProfile.PSEUDO_SCREENSAVER, ProfileLayoutPlan())
        okReal && okPseudo
    }

    fun dismissMigrationNotices() = synchronized(lock) {
        libraryPrefs.edit().putString(KEY_MIGRATION_NOTICES, "[]").apply()
        _migrationNotices.value = emptyList()
    }

    /**
     * プレビュー上のドラッグ配置編集など、描画中のレイアウトへの変更を保存する。
     *
     * - 保存済みレイアウトなら、その配置 [LayoutConfig] だけを [transform] で更新する。
     * - 組み込みプリセットなら、プリセットを土台にした新しい保存済みレイアウトを作り、
     *   指定プロファイルのプラン（デフォルト／時間帯）がそのプリセットを指していた箇所を
     *   新しいレイアウトへ付け替える（プリセット自体は変更しない）。
     *
     * 戻り値は編集後のレイアウト ID（失敗時は null）。
     */
    fun applyLayoutEdit(
        layoutId: String,
        profiles: Collection<SettingsProfile>,
        transform: (LayoutConfig) -> LayoutConfig,
        now: Long = System.currentTimeMillis()
    ): String? = synchronized(lock) {
        val current = _library.value
        val def = current.find(layoutId) ?: return null
        if (def.kind == LayoutEntryKind.SAVED) {
            val nextConfig = runCatching { transform(def.config) }.getOrNull()?.withoutLayoutSchedule() ?: return null
            val nextDef = def.copy(config = nextConfig, updatedAt = now)
            if (nextDef == def) return def.id
            if (!saveLibraryLocked(current.replace(nextDef))) return null
            return def.id
        }
        // 組み込みプリセット → プリセットを土台にした保存済みレイアウトへ変換
        if (current.savedLayouts.size >= LayoutLibrary.MAX_SAVED_LAYOUTS) return null
        val baseConfig = if (def.config.preset == LayoutPreset.CUSTOM) {
            seedCustomConfigFromPreset(def.basePreset)
        } else {
            LayoutConfig(preset = def.basePreset, snapEnabled = true)
        }
        val nextConfig = runCatching { transform(baseConfig) }.getOrNull()?.withoutLayoutSchedule() ?: return null
        val newDef = LayoutDefinition(
            id = LayoutLibrary.newSavedId(now, current.savedLayouts),
            name = LayoutLibrary.uniqueName("${def.name} のコピー", current.savedLayouts),
            kind = LayoutEntryKind.SAVED,
            config = nextConfig,
            visibility = def.visibility,
            createdAt = now,
            updatedAt = now,
            basePreset = def.basePreset,
            appearance = def.appearance,
            // v2.5.24: 向き別の上書き設定も引き継ぐ。
            portraitOverrides = def.portraitOverrides,
            landscapeOverrides = def.landscapeOverrides,
            fromScratch = def.fromScratch
        )
        // v2.4.6: ライブラリ追加→プラン参照の付け替えを1つのトランザクションで行う。
        //   以前は writePlan() の結果を確認せずに新しいレイアウト ID を返していたため、
        //   プランの書き込みに失敗しても成功したように見え、時間帯設定などの参照先が
        //   古いプリセットのまま残ることがあった（レビュー指摘 1）。
        //   途中失敗時は書き換えたプランとライブラリを元へ戻し、失敗（null）を返す。
        val beforeLibrary = current
        val afterLibrary = current.add(newDef)
        val rewrites = profiles.distinct().map { profile ->
            val plan = planFor(profile)
            val updated = plan.copy(
                defaultLayoutId = if (LayoutLibrary.canonicalLayoutId(plan.defaultLayoutId) == def.id) {
                    newDef.id
                } else {
                    plan.defaultLayoutId
                },
                bands = plan.bands.map { band ->
                    if (LayoutLibrary.canonicalLayoutId(band.layoutId) == def.id) {
                        band.copy(layoutId = newDef.id)
                    } else {
                        band
                    }
                }
            )
            LayoutPlanRewrite(profile = profile, before = plan, after = updated)
        }
        val committed = commitLayoutEditTransaction(
            beforeLibrary = beforeLibrary,
            afterLibrary = afterLibrary,
            rewrites = rewrites,
            writeLibrary = { saveLibraryLocked(it) },
            writePlan = { profile, plan -> writePlan(profile, plan) }
        )
        if (!committed) return null
        newDef.id
    }

    /**
     * v2.1.1: 編集モードの「＋」から、非表示のウィジェットをレイアウトへ追加（表示 ON）する。
     *
     * 配置側は [applyLayoutEdit] と同じ手順で「表示 ON ＋ 位置が未設定なら既定位置」にし、
     * あわせてそのレイアウトの表示設定（[LayoutVisibility]）でも対象の表示フラグを有効にする。
     * これにより、表示フラグ側が原因で隠れていた場合もキャンバスに現れる。
     *
     * 戻り値は編集後のレイアウト ID（失敗時は null）。
     */
    fun addLayoutWidget(
        layoutId: String,
        profiles: Collection<SettingsProfile>,
        id: WidgetId,
        landscape: Boolean,
        now: Long = System.currentTimeMillis()
    ): String? = synchronized(lock) {
        // v2.4.6: 配置の追加（applyLayoutEdit）と表示設定の保存を1つの操作として扱う。
        //   表示設定の保存に失敗したときに成功を返していたため、途中失敗時は
        //   applyLayoutEdit が作った新しい保存済みレイアウトやプランの付け替えも含めて
        //   操作前の状態へ戻し、失敗（null）を返す（レビュー指摘 1）。
        val beforeLibrary = _library.value
        val beforeRealPlan = _realPlan.value
        val beforePseudoPlan = _pseudoPlan.value
        val updatedId = applyLayoutEdit(
            layoutId = layoutId,
            profiles = profiles,
            transform = { config ->
                val base = config.config(id, landscape)
                val defaultPos = LayoutConfig.defaultPosition(id, landscape)
                config.withConfig(
                    id,
                    base.copy(
                        visible = true,
                        positionXPercent = base.positionXPercent ?: defaultPos?.first ?: 50,
                        positionYPercent = base.positionYPercent ?: defaultPos?.second ?: 50
                    ),
                    landscape
                )
            },
            now = now
        ) ?: return null
        val current = _library.value
        val def = current.findSaved(updatedId)
        if (def == null) {
            restoreLayoutState(beforeLibrary, beforeRealPlan, beforePseudoPlan)
            return null
        }
        val v = def.visibility
        val enabled = when (id) {
            WidgetId.CLOCK -> v.copy(showClock = true, showDate = true)
            WidgetId.BATTERY -> v.copy(showBattery = true)
            WidgetId.CHARGING -> v.copy(showChargeEstimate = true)
            WidgetId.MUSIC -> v.copy(showMedia = true)
            WidgetId.LYRICS -> v.copy(showLyrics = true)
            WidgetId.NEWS_CARDS -> v.copy(showNewsCards = true)
            WidgetId.NEWS_TICKER -> v.copy(showNewsTicker = true)
            WidgetId.NOTIFICATION -> v.copy(showNotification = true)
            WidgetId.CALENDAR, WidgetId.WEATHER -> v
        }
        if (enabled != v) {
            if (!saveLibraryLocked(current.replace(def.copy(visibility = enabled, updatedAt = now)))) {
                restoreLayoutState(beforeLibrary, beforeRealPlan, beforePseudoPlan)
                return null
            }
        }
        updatedId
    }

    /**
     * v2.4.6: 複数段階の保存（[applyLayoutEdit] / [addLayoutWidget]）が途中で失敗したとき、
     * ライブラリと本番・疑似のプランを操作前の状態へ戻す（最善努力）。
     */
    private fun restoreLayoutState(
        library: LayoutLibrary,
        realPlan: ProfileLayoutPlan,
        pseudoPlan: ProfileLayoutPlan
    ) {
        runCatching { saveLibraryLocked(library) }
        if (_realPlan.value != realPlan) {
            runCatching { writePlan(SettingsProfile.REAL_SCREENSAVER, realPlan) }
        }
        if (_pseudoPlan.value != pseudoPlan) {
            runCatching { writePlan(SettingsProfile.PSEUDO_SCREENSAVER, pseudoPlan) }
        }
    }

    // ------------------------------------------------------------------ 初回移行（v2.0.10 以前 → v2.1.0）

    internal inner class MigrationBuilder {
        val saved = ArrayList<LayoutDefinition>()
        val slotMaps = HashMap<String, MutableMap<String, String>>()
        val customMaterialized = HashMap<String, String>()
        val notices = ArrayList<String>()

        /** 同じ ID の既存レイアウトと内容が同じなら共有し、異なれば別 ID を割り当てる。 */
        fun addOrReuse(def: LayoutDefinition): String {
            val sameId = saved.firstOrNull { it.id == def.id }
            if (sameId != null) {
                if (sameId.config == def.config && sameId.visibility == def.visibility &&
                    sameId.basePreset == def.basePreset && sameId.appearance == def.appearance &&
                    sameId.detail == def.detail
                ) {
                    return sameId.id
                }
                var suffix = 2
                var candidate = "${def.id}_$suffix"
                while (saved.any { it.id == candidate }) {
                    suffix++
                    candidate = "${def.id}_$suffix"
                }
                val renamed = def.copy(
                    id = candidate,
                    name = LayoutLibrary.uniqueName(def.name, saved)
                )
                saved.add(renamed)
                return renamed.id
            }
            val name = if (saved.any { it.name == def.name }) {
                LayoutLibrary.uniqueName(def.name, saved)
            } else {
                def.name
            }
            val added = def.copy(name = name)
            saved.add(added)
            return added.id
        }

        fun findEquivalent(def: LayoutDefinition): String? =
            saved.firstOrNull {
                it.config == def.config && it.visibility == def.visibility &&
                    it.basePreset == def.basePreset && it.appearance == def.appearance &&
                    it.detail == def.detail
            }?.id

        fun seedPresetSaved(
            preset: LayoutPreset,
            visibility: LayoutVisibility,
            appearance: LayoutAppearance
        ): String {
            val def = LayoutDefinition(
                id = "migrated_${preset.name.lowercase()}_display",
                name = "${preset.label}（引き継ぎ）",
                kind = LayoutEntryKind.SAVED,
                config = LayoutConfig(preset = preset, snapEnabled = true),
                visibility = visibility,
                basePreset = preset,
                appearance = appearance
            )
            findEquivalent(def)?.let { return it }
            return addOrReuse(def)
        }

        fun materializeCustom(legacy: LegacyProfileLayout, profileKey: String): String {
            customMaterialized[profileKey]?.let { return it }
            val layout = legacy.layout
            val config = if (layout.preset == LayoutPreset.CUSTOM) {
                LayoutConfig(
                    preset = LayoutPreset.CUSTOM,
                    customOrder = LayoutConfig.normalizeOrder(layout.customOrder),
                    widgets = layout.widgets,
                    landscapeOrder = LayoutConfig.normalizeOrder(layout.landscapeOrder),
                    landscapeWidgets = layout.landscapeWidgets,
                    freePlacement = layout.freePlacement,
                    snapEnabled = layout.snapEnabled
                )
            } else {
                seedCustomConfigFromPreset(layout.preset, snapEnabled = layout.snapEnabled)
            }
            val existingEquivalent = findEquivalent(
                LayoutDefinition(
                    id = "",
                    name = "",
                    kind = LayoutEntryKind.SAVED,
                    config = config,
                    visibility = legacy.visibility,
                    basePreset = LayoutPreset.CUSTOM,
                    appearance = legacy.appearance
                )
            )
            val id = existingEquivalent ?: addOrReuse(
                LayoutDefinition(
                    id = "migrated_custom_$profileKey",
                    name = if (layout.preset == LayoutPreset.CUSTOM) "カスタム（引き継ぎ）" else "${layout.preset.label}（引き継ぎ）",
                    kind = LayoutEntryKind.SAVED,
                    config = config,
                    visibility = legacy.visibility,
                    basePreset = if (layout.preset == LayoutPreset.CUSTOM) LayoutPreset.CUSTOM else layout.preset,
                    appearance = legacy.appearance
                )
            )
            customMaterialized[profileKey] = id
            return id
        }

        /** プロファイルの現在選択レイアウトとスロットを取り込み、デフォルトレイアウト ID を返す。 */
        fun importProfile(legacy: LegacyProfileLayout, profileKey: String): String {
            val layout = legacy.layout
            val slotIds = LinkedHashMap<String, String>()
            layout.customSlots.forEach { slot ->
                val def = LayoutDefinition(
                    id = slot.id,
                    name = slot.name,
                    kind = LayoutEntryKind.SAVED,
                    config = LayoutConfig(
                        preset = LayoutPreset.CUSTOM,
                        customOrder = LayoutConfig.normalizeOrder(slot.customOrder),
                        widgets = slot.widgets,
                        landscapeOrder = LayoutConfig.normalizeOrder(slot.landscapeOrder),
                        landscapeWidgets = slot.landscapeWidgets,
                        freePlacement = slot.freePlacement,
                        snapEnabled = true
                    ),
                    visibility = legacy.visibility,
                    createdAt = slot.updatedAt,
                    updatedAt = slot.updatedAt,
                    basePreset = LayoutPreset.CUSTOM,
                    appearance = legacy.appearance
                )
                slotIds[slot.id] = addOrReuse(def)
            }
            slotMaps[profileKey] = slotIds

            return if (layout.preset == LayoutPreset.CUSTOM) {
                val active = layout.activeCustomSlotId?.takeIf { slotIds.containsKey(it) }
                if (active != null) slotIds[active]!! else materializeCustom(legacy, profileKey)
            } else {
                if (legacy.visibility == LayoutVisibility() && legacy.appearance == LayoutAppearance()) {
                    LayoutLibrary.builtInId(layout.preset)
                } else {
                    seedPresetSaved(layout.preset, legacy.visibility, legacy.appearance)
                }
            }
        }

        fun buildPlan(
            legacy: LegacyProfileLayout,
            profileKey: String,
            profileLabel: String,
            defaultId: String
        ): ProfileLayoutPlan {
            val layout = legacy.layout
            val slotIds = slotMaps[profileKey] ?: emptyMap()
            val bands = ArrayList<LayoutTimeBand>()
            for (rule in layout.scheduleRules.take(LayoutSchedule.MAX_RULES)) {
                val target: String? = when {
                    rule.slotIdOrNull != null -> {
                        val mapped = slotIds[rule.slotIdOrNull]
                        if (mapped == null) {
                            notices += "$profileLabel: 時間帯ルール「${LayoutSchedule.rangeText(rule)}」の対象が見つからなかったため、Custom（現在の配置）として引き継ぎました"
                            materializeCustom(legacy, profileKey)
                        } else {
                            mapped
                        }
                    }
                    rule.targetPreset == LayoutPreset.CUSTOM -> materializeCustom(legacy, profileKey)
                    else -> LayoutLibrary.builtInId(rule.targetPreset)
                }
                if (target == null) continue
                val band = LayoutTimeBand(
                    id = rule.id,
                    startMinute = rule.safeStart,
                    endMinute = rule.safeEnd,
                    layoutId = target,
                    enabled = rule.enabled
                )
                val conflict = LayoutTimeBandRules.conflict(band, bands)
                if (conflict != null) {
                    notices += "$profileLabel: 時間帯「${LayoutTimeBandRules.rangeText(band)}」は「${LayoutTimeBandRules.rangeText(conflict)}」と重なっていたため引き継ぎませんでした（先にあるルールを優先）"
                } else {
                    bands += band
                }
            }
            val safeDefault = if (saved.any { it.id == defaultId } || LayoutLibrary.isBuiltInId(defaultId)) defaultId else LayoutLibrary.DEFAULT_LAYOUT_ID
            return ProfileLayoutPlan(
                defaultLayoutId = safeDefault,
                scheduleEnabled = layout.scheduleEnabled,
                bands = bands
            )
        }

        fun build(): LayoutLibrary = LayoutLibrary(saved.toList())
    }

    private fun LayoutConfig.withoutLayoutSchedule(): LayoutConfig = copy(
        customSlots = emptyList(),
        activeCustomSlotId = null,
        scheduleEnabled = false,
        scheduleRules = emptyList()
    )

    companion object {
        const val PREFS_LAYOUT_LIBRARY = "charge_clock_layout_library_v1"
        const val PREFS_LAYOUT_REAL = "charge_clock_layout_real_v1"
        const val PREFS_LAYOUT_PSEUDO = "charge_clock_layout_pseudo_v1"
        const val PREFS_LAYOUT_BACKUP = "charge_clock_layout_backup_v1"

        const val KEY_LAYOUT_LIBRARY = "layoutLibraryJson"
        /** v2.3.18: 破損したレイアウトライブラリ JSON の退避先（PREFS_LAYOUT_BACKUP 側）。 */
        const val KEY_CORRUPT_LIBRARY_BACKUP = "corruptLayoutLibraryJson"
        const val KEY_CORRUPT_LIBRARY_BACKUP_AT = "corruptLayoutLibraryBackupAtMs"
        const val KEY_LAYOUT_PLAN = "layoutPlanJson"
        const val KEY_MIGRATION_DONE = "layoutLibraryMigrationV1Done"
        const val KEY_MIGRATION_NOTICES = "layoutMigrationNoticesV1"
        const val KEY_APPEARANCE_MIGRATION_DONE = "layoutAppearanceMigrationV1Done"
        const val KEY_APPEARANCE_DATA_VERSION = "layoutAppearanceDataVersion"
        /** v2.1.3: 詳細設定（時計・歌詞・ニュース・通知）の移行を済ませたか。 */
        const val KEY_DETAIL_MIGRATION_DONE = "layoutDetailMigrationV1Done"

        /** v2.5.18: レイアウト内の歌詞タイミングを旧既定値（+0.20秒）から 0 へ移行した目印。 */
        const val KEY_TIMING_DEFAULT_ZERO_MIGRATED = "layoutLyricsTimingDefaultZeroMigrated"
        /** v2.1.3: 保存済みレイアウトに detail を保存したデータ版。 */
        const val KEY_DETAIL_DATA_VERSION = "layoutDetailDataVersion"
        /** v2.1.3: 詳細設定の移行前バックアップ（旧設定は変更しない）。 */
        const val KEY_DETAIL_BACKUP_DONE = "layoutDetailBackupDone"
        const val KEY_DETAIL_BACKUP_AT = "layoutDetailBackupAtMs"
        const val KEY_REAL_DETAIL_BACKUP = "realBeforeDetailMigrationJson"
        const val KEY_PSEUDO_DETAIL_BACKUP = "pseudoBeforeDetailMigrationJson"
        const val BACKUP_FILE_DETAIL_NAME = "layout-v2.1.2-backup.json"

        const val KEY_BACKUP_DONE = "layoutBackupDone"
        const val KEY_BACKUP_AT = "layoutBackupAtMs"
        const val KEY_REAL_BACKUP = "realBeforeLayoutMigrationJson"
        const val KEY_PSEUDO_BACKUP = "pseudoBeforeLayoutMigrationJson"
        const val BACKUP_FILE_NAME = "layout-v2.0.10-backup.json"
    }
}

/**
 * v2.4.6: 1つのプロファイルのプランに適用する「参照先の付け替え」1段階分。
 * [after] が [before] と等しいときは書き込みを省略する。
 */
internal data class LayoutPlanRewrite(
    val profile: SettingsProfile,
    val before: ProfileLayoutPlan,
    val after: ProfileLayoutPlan
)

/**
 * v2.4.6: 「新しいレイアウトをライブラリへ保存 → プラン（デフォルト／時間帯）の参照先を
 * 付け替える」という複数段階の保存を、途中失敗時のロールバック付きで実行する純粋な手順。
 *
 * - 1段階目（ライブラリ保存）が失敗したら何も書き戻さず false。
 * - 2段階目（プラン保存）の途中で失敗したら、それまでに書き換えたプランを逆順で元へ戻し、
 *   ライブラリも事前の状態へ戻してから false を返す（成功を返して保存失敗を隠さない）。
 * - ロールバック中に1つの書き込みが失敗しても、残りの復旧書き込みは続ける。
 *   万一ロールバックも失敗して参照切れのプランが残っても、[LayoutRepository] の起動時
 *   `sanitizePlan` が存在しないレイアウトを指す項目を取り除いて起動するため、
 *   次回起動時に参照切れのまま壊れることはない。
 */
internal fun commitLayoutEditTransaction(
    beforeLibrary: LayoutLibrary,
    afterLibrary: LayoutLibrary,
    rewrites: List<LayoutPlanRewrite>,
    writeLibrary: (LayoutLibrary) -> Boolean,
    writePlan: (SettingsProfile, ProfileLayoutPlan) -> Boolean
): Boolean {
    if (!writeLibrary(afterLibrary)) return false
    val applied = ArrayList<LayoutPlanRewrite>()
    for (rewrite in rewrites) {
        if (rewrite.after == rewrite.before) continue
        if (writePlan(rewrite.profile, rewrite.after)) {
            applied += rewrite
        } else {
            for (done in applied.asReversed()) {
                runCatching { writePlan(done.profile, done.before) }
            }
            runCatching { writeLibrary(beforeLibrary) }
            return false
        }
    }
    return true
}
