package com.umeonigiri.chargescreensaver.data

import android.content.Context
import android.content.SharedPreferences
import com.umeonigiri.chargescreensaver.lyrics.LyricsTiming
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * 曲ごとの歌詞タイミング調整（v1.6.11）。
 *
 * 依頼：「（タイミング調整を）曲ごとに覚えておけるようにする機能」→「その機能ほしい」。
 *
 * 提供元（lrc.red / AMLL / Better Lyrics / Unison / LRCLIB / lrcmux）の歌詞は曲によってズレ方が違い、
 * 1秒を超えてずれることもある。そこで「曲名＋アーティスト名」をキーにして、
 * その曲だけの調整値を覚えておく。保存が無い曲は、設定の「共通」の値
 * （[LyricsTiming.DEFAULT_OFFSET_MS] = +0.20秒）を使う。
 *
 *  - キーは曲名とアーティスト名を正規化（前後空白・連続空白・大小文字）して作る
 *  - 調整値は -2.00秒〜+2.00秒（0.05秒刻み）。提供元のデータのズレが1秒を超える場合にも合わせられる
 *  - 保存できる曲数は [MAX_TRACKS]。超えたら古いものから消す（設定が無限に太らないように）
 */
object TrackTiming {

    /** 曲ごとに設定できる調整の下限（ミリ秒）。 */
    const val MIN_TRACK_OFFSET_MS = -2_000

    /** 曲ごとに設定できる調整の上限（ミリ秒）。 */
    const val MAX_TRACK_OFFSET_MS = 2_000

    /** 曲ごとの調整の刻み（ミリ秒）。0.05秒。 */
    const val STEP_MS = 50

    /** 保存する曲数の上限。超えたら [SavedOffset.savedAtMs] の古い順に捨てる。 */
    const val MAX_TRACKS = 200

    /** 曲名とアーティスト名の区切り（曲名に現れない制御文字を使う）。 */
    private const val KEY_SEPARATOR = "\u0001"

    /**
     * 曲を識別するキー。曲名とアーティスト名を正規化してつなぐ。
     *
     * どちらも空（曲名もアーティスト名も分からない）ときは空文字を返し、
     * 呼び出し側は「曲ごとの設定は無い」として共通の値を使う。
     */
    fun key(title: String, artist: String): String {
        val normalizedTitle = normalize(title)
        val normalizedArtist = normalize(artist)
        if (normalizedTitle.isEmpty() && normalizedArtist.isEmpty()) return ""
        return normalizedTitle + KEY_SEPARATOR + normalizedArtist
    }

    /** 表記ゆれをならす（前後の空白・連続空白・大小文字・全角空白）。 */
    fun normalize(value: String): String =
        value.trim()
            .replace(Regex("""[\s\u3000]+"""), " ")
            .lowercase(Locale.ROOT)

    /** 曲ごとの調整値を、範囲内・[STEP_MS] 刻みに丸める。 */
    fun snap(offsetMs: Int): Int {
        val rounded = Math.round(offsetMs.toFloat() / STEP_MS) * STEP_MS
        return rounded.coerceIn(MIN_TRACK_OFFSET_MS, MAX_TRACK_OFFSET_MS)
    }

    /**
     * この曲に実際に使う調整値（ミリ秒）。
     *
     * 曲ごとの保存があればそれを、無ければ共通の値（[commonOffsetMs]）を返す。
     * 曲が分からない（曲名もアーティスト名も空）ときは必ず共通の値。
     */
    fun effectiveOffset(
        savedOffsets: Map<String, Int>,
        title: String,
        artist: String,
        commonOffsetMs: Int
    ): Int {
        val trackKey = key(title, artist)
        if (trackKey.isEmpty()) return commonOffsetMs
        val saved = savedOffsets[trackKey] ?: return commonOffsetMs
        return snap(saved)
    }

    /** この曲に専用の調整値が保存されているか。 */
    fun hasSavedOffset(savedOffsets: Map<String, Int>, title: String, artist: String): Boolean {
        val trackKey = key(title, artist)
        return trackKey.isNotEmpty() && savedOffsets.containsKey(trackKey)
    }

    /** 設定画面に出す長さの表記（例：`+0.35秒（早く）` / `0.00秒（標準）` / `-1.20秒（遅く）`）。 */
    fun label(offsetMs: Int): String {
        val snapped = snap(offsetMs)
        if (snapped == 0) return "0.00秒（標準）"
        val sign = if (snapped > 0) "+" else ""
        val seconds = String.format(Locale.JAPAN, "%.2f", snapped / 1000.0)
        val direction = if (snapped > 0) "早く" else "遅く"
        return "$sign${seconds}秒（$direction）"
    }

    /** 曲名・アーティスト名の表示（例：`SampleSong · Sample Artist`）。 */
    fun trackLabel(title: String, artist: String): String {
        val t = title.trim()
        val a = artist.trim()
        return when {
            t.isEmpty() && a.isEmpty() -> "再生中の曲"
            a.isEmpty() -> t
            t.isEmpty() -> a
            else -> "$t · $a"
        }
    }

    /** スライダーの位置（-2.00..+2.00 を -1f..1f に写す）。 */
    fun toSliderValue(offsetMs: Int): Float = snap(offsetMs) / 1000f / 2f

    /** スライダーの位置（-1f..1f）から保存する値へ。 */
    fun fromSliderValue(value: Float): Int = snap(Math.round(value * 2f * 1000f))

    /** スライダーの目盛りの数（0.05秒刻みで -2.00〜+2.00 は81段階、中間は79）。 */
    const val SLIDER_STEPS = 79

    /**
     * 設定画面のカードに出す内容を作る。
     *
     * 再生中（[isActive]）で、曲名が分かる曲のときだけ個別設定を扱い、
     * それ以外は「再生中の曲がない」案内になる。
     */
    fun cardState(
        isActive: Boolean,
        title: String,
        artist: String,
        savedOffsets: Map<String, Int>,
        commonOffsetMs: Int
    ): TrackTimingUi {
        val hasTrack = isActive && title.isNotBlank()
        val saved = if (hasTrack && hasSavedOffset(savedOffsets, title, artist)) {
            effectiveOffset(savedOffsets, title, artist, commonOffsetMs)
        } else {
            null
        }
        return TrackTimingUi(
            isActive = hasTrack,
            title = if (hasTrack) title else "",
            artist = if (hasTrack) artist else "",
            savedOffsetMs = saved,
            commonOffsetMs = commonOffsetMs
        )
    }

/** 保存する1曲分の値。 */
    data class SavedOffset(val offsetMs: Int, val savedAtMs: Long)

    /**
     * 保存されている全曲分（キー → 値）を、保存順（古い順）の一覧にする。
     * 上限を超えているときは古いものから落とす。
     */
    fun trimToLimit(entries: List<Pair<String, SavedOffset>>): List<Pair<String, SavedOffset>> =
        entries.sortedBy { it.second.savedAtMs }.takeLast(MAX_TRACKS)

    /** 1曲分を足した（または上書きした）一覧を返す。上限を超えた分は古いものから落とす。 */
    fun upsert(
        entries: List<Pair<String, SavedOffset>>,
        trackKey: String,
        offsetMs: Int,
        savedAtMs: Long
    ): List<Pair<String, SavedOffset>> {
        if (trackKey.isEmpty()) return entries
        val without = entries.filterNot { it.first == trackKey }
        return trimToLimit(without + (trackKey to SavedOffset(snap(offsetMs), savedAtMs)))
    }

    /** 1曲分の保存を消した一覧を返す。 */
    fun remove(
        entries: List<Pair<String, SavedOffset>>,
        trackKey: String
    ): List<Pair<String, SavedOffset>> = entries.filterNot { it.first == trackKey }
}

/**
 * 曲ごとの調整の保存形式（JSON）。
 *
 * `{"v":1,"tracks":[{"k":"killkiss\u0001ave mujica","o":350,"s":1765300000000}]}`
 * 壊れた値・知らない版は空として扱い、アプリが落ちないようにする。
 */
object TrackTimingCodec {

    const val VERSION = 1

    fun encode(entries: List<Pair<String, TrackTiming.SavedOffset>>): String {
        val tracks = JSONArray()
        TrackTiming.trimToLimit(entries).forEach { (trackKey, saved) ->
            tracks.put(
                JSONObject()
                    .put("k", trackKey)
                    .put("o", TrackTiming.snap(saved.offsetMs))
                    .put("s", saved.savedAtMs)
            )
        }
        return JSONObject()
            .put("v", VERSION)
            .put("tracks", tracks)
            .toString()
    }

    fun decode(raw: String?): List<Pair<String, TrackTiming.SavedOffset>> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val root = JSONObject(raw)
            val tracks = root.optJSONArray("tracks") ?: return emptyList()
            val out = ArrayList<Pair<String, TrackTiming.SavedOffset>>(tracks.length())
            for (index in 0 until tracks.length()) {
                val item = tracks.optJSONObject(index) ?: continue
                val trackKey = item.optString("k")
                if (trackKey.isEmpty()) continue
                out += trackKey to TrackTiming.SavedOffset(
                    offsetMs = TrackTiming.snap(item.optInt("o", 0)),
                    savedAtMs = item.optLong("s", 0L)
                )
            }
            TrackTiming.trimToLimit(out)
        }.getOrDefault(emptyList())
    }

    /** キー → 値（アプリの画面・表示側が使う形）に落とす。 */
    fun toMap(entries: List<Pair<String, TrackTiming.SavedOffset>>): Map<String, Int> =
        entries.associate { it.first to it.second.offsetMs }
}

/**
 * 設定画面の「この曲のタイミング調整」カードに出す内容（v1.6.11）。
 *
 * 再生中の曲がないときは [isActive] = false で、案内だけを小さく出す。
 * 曲の個別設定が無いときは [savedOffsetMs] が null（＝共通の値が使われている）。
 */
data class TrackTimingUi(
    val isActive: Boolean = false,
    val title: String = "",
    val artist: String = "",
    val savedOffsetMs: Int? = null,
    val commonOffsetMs: Int = LyricsTiming.DEFAULT_OFFSET_MS
) {
    /** カードに出す曲名（例：`SampleSong · Sample Artist`）。 */
    val trackLabel: String get() = TrackTiming.trackLabel(title, artist)

    /** 個別設定が保存されているか。 */
    val isSaved: Boolean get() = savedOffsetMs != null

    /** スライダーに出す値（個別設定が無ければ共通の値）。 */
    val sliderOffsetMs: Int get() = savedOffsetMs ?: commonOffsetMs
}

/**
 * 曲ごとの調整値の、SharedPreferences への読み書き（v1.6.11）。
 *
 * 設定本体（[SettingsRepository]）と同じく、本番（DreamService）と疑似（プレビュー）で
 * 別のファイルに保存する。曲の一覧は1つのJSON文字列として持つ。
 *
 * v1.9.1: 曲ごとのタイミング調整は、**どこから変えても本番・疑似の両方へ保存する**。
 *
 * 依頼：「（曲ごとのずれが）きちんと保存されてない気がする」「このずれも本番とプレビューで
 * 異なるようにしてるんだったら歌詞は常に両方に保存されるようにして」。
 *
 * v1.9.0 までは、プレビューのプレーヤー画面から合わせた値が疑似プロファイルにだけ入り、
 * 本番（充電中の画面）では共通の値のままだった。さらに [MainActivity] と
 * [com.umeonigiri.chargescreensaver.service.ChargeDreamService] が別々の
 * [TrackTimingStore] を持っていて互いの変更を知らなかったため、保存しても反映されなかった。
 * そこで、
 *  - 保存・削除は常に両方のプロファイルへ書く（片方にしか無い曲の保存は消さない）
 *  - [SharedPreferences.OnSharedPreferenceChangeListener] で、別のインスタンスが書いた
 *    変更もすぐに自分のフローへ取り込む
 * ようにした。
 */
class TrackTimingStore(context: Context) {

    private val realPrefs: SharedPreferences =
        context.getSharedPreferences(SettingsRepository.PREFS_NAME, Context.MODE_PRIVATE)
    private val pseudoPrefs: SharedPreferences =
        context.getSharedPreferences(SettingsRepository.PSEUDO_PREFS_NAME, Context.MODE_PRIVATE)

    private val realFlow = MutableStateFlow(load(realPrefs))
    private val pseudoFlow = MutableStateFlow(load(pseudoPrefs))

    /**
     * 別インスタンス（プレビューの Activity ⇄ 本番の DreamService）が書いた変更を取り込む。
     *
     * [SharedPreferences] はリスナーを弱参照で持つため、フィールドで強く参照しておく。
     */
    private val changeListener = SharedPreferences.OnSharedPreferenceChangeListener { prefs, key ->
        if (key != null && key != KEY_TRACK_TIMING) return@OnSharedPreferenceChangeListener
        when (prefs) {
            realPrefs -> realFlow.value = load(realPrefs)
            pseudoPrefs -> pseudoFlow.value = load(pseudoPrefs)
            else -> Unit
        }
    }

    init {
        runCatching { migrateTimingDefaultZero(realPrefs) }
        runCatching { migrateTimingDefaultZero(pseudoPrefs) }
        realPrefs.registerOnSharedPreferenceChangeListener(changeListener)
        pseudoPrefs.registerOnSharedPreferenceChangeListener(changeListener)
    }

    /**
     * v2.5.18: 歌詞の標準オフセットを 0.0秒へ統一したのに合わせ、曲ごとに保存された値が
     * 旧既定値（+0.20秒 = [LyricsTiming.LEGACY_DEFAULT_OFFSET_MS]）ちょうどのままなら
     * 一度だけ 0（標準）へ移行する。手動で合わせたほかの値はそのまま残す。
     */
    private fun migrateTimingDefaultZero(prefs: SharedPreferences) {
        if (prefs.getBoolean(KEY_TRACK_TIMING_DEFAULT_ZERO_MIGRATED, false)) return
        val raw = TrackTimingCodec.decode(prefs.getString(KEY_TRACK_TIMING, null))
        val migrated = raw.map { (key, saved) ->
            key to saved.copy(
                offsetMs = LyricsTiming.migrateLegacyDefault(saved.offsetMs, migrated = false)
            )
        }
        val editor = prefs.edit().putBoolean(KEY_TRACK_TIMING_DEFAULT_ZERO_MIGRATED, true)
        if (migrated != raw) editor.putString(KEY_TRACK_TIMING, TrackTimingCodec.encode(migrated))
        editor.apply()
        flowFor(profileOf(prefs)).value = TrackTimingCodec.toMap(migrated)
    }

    private fun profileOf(prefs: SharedPreferences): SettingsProfile =
        if (prefs === pseudoPrefs) SettingsProfile.PSEUDO_SCREENSAVER else SettingsProfile.REAL_SCREENSAVER

    /** 本番プロファイルの曲ごとの調整値。 */
    val realOffsets: StateFlow<Map<String, Int>> = realFlow.asStateFlow()

    /** 疑似プロファイルの曲ごとの調整値。 */
    val pseudoOffsets: StateFlow<Map<String, Int>> = pseudoFlow.asStateFlow()

    fun offsetsFor(profile: SettingsProfile): StateFlow<Map<String, Int>> = when (profile) {
        SettingsProfile.REAL_SCREENSAVER -> realOffsets
        SettingsProfile.PSEUDO_SCREENSAVER -> pseudoOffsets
    }

    /** この曲の保存値（無ければ null）。 */
    fun savedOffset(profile: SettingsProfile, title: String, artist: String): Int? {
        val trackKey = TrackTiming.key(title, artist)
        if (trackKey.isEmpty()) return null
        return offsetsFor(profile).value[trackKey]
    }

    /**
     * この曲の値を保存する（同じ曲は上書き）。v1.9.1: **本番・疑似の両方**へ保存する。
     *
     * 片方のプロファイルにしか無い他の曲の保存はそのまま残す（両方を消して揃えるのは
     * [clearOffset] の役目）。
     */
    fun setOffset(
        title: String,
        artist: String,
        offsetMs: Int,
        nowMs: Long = System.currentTimeMillis()
    ) {
        val trackKey = TrackTiming.key(title, artist)
        if (trackKey.isEmpty()) return
        saveBoth { entries ->
            TrackTiming.upsert(
                entries = entries,
                trackKey = trackKey,
                offsetMs = offsetMs,
                savedAtMs = nowMs
            )
        }
    }

    /** この曲の保存を消す（共通の値に戻す）。v1.9.1: **本番・疑似の両方**から消す。 */
    fun clearOffset(title: String, artist: String) {
        val trackKey = TrackTiming.key(title, artist)
        if (trackKey.isEmpty()) return
        saveBoth { entries -> TrackTiming.remove(entries, trackKey) }
    }

    /** 本番・疑似の両方に、それぞれの今の内容へ [transform] を当てた結果を書く。 */
    private inline fun saveBoth(
        transform: (List<Pair<String, TrackTiming.SavedOffset>>) -> List<Pair<String, TrackTiming.SavedOffset>>
    ) {
        SettingsProfile.entries.forEach { profile ->
            save(profile, transform(loadEntries(prefsFor(profile))))
        }
    }

    /** いまのプロファイルの曲ごとの値を、もう一方へ丸ごとコピーする。 */
    fun copyOffsets(from: SettingsProfile, to: SettingsProfile = from.other) {
        save(to, loadEntries(prefsFor(from)))
    }

    private fun prefsFor(profile: SettingsProfile): SharedPreferences = when (profile) {
        SettingsProfile.REAL_SCREENSAVER -> realPrefs
        SettingsProfile.PSEUDO_SCREENSAVER -> pseudoPrefs
    }

    private fun flowFor(profile: SettingsProfile): MutableStateFlow<Map<String, Int>> = when (profile) {
        SettingsProfile.REAL_SCREENSAVER -> realFlow
        SettingsProfile.PSEUDO_SCREENSAVER -> pseudoFlow
    }

    private fun load(prefs: SharedPreferences): Map<String, Int> =
        TrackTimingCodec.toMap(loadEntries(prefs))

    private fun loadEntries(prefs: SharedPreferences): List<Pair<String, TrackTiming.SavedOffset>> =
        TrackTimingCodec.decode(prefs.getString(KEY_TRACK_TIMING, null))

    private fun save(
        profile: SettingsProfile,
        entries: List<Pair<String, TrackTiming.SavedOffset>>
    ) {
        // 値が同じなら書かない（別インスタンスのリスナーを無駄に起こさない）。
        val encoded = TrackTimingCodec.encode(entries)
        if (prefsFor(profile).getString(KEY_TRACK_TIMING, null) != encoded) {
            prefsFor(profile).edit().putString(KEY_TRACK_TIMING, encoded).apply()
        }
        flowFor(profile).value = TrackTimingCodec.toMap(entries)
    }

    companion object {
        /** 曲ごとの調整値の一覧（JSON）を入れるキー。 */
        const val KEY_TRACK_TIMING = "lyricsTrackTimingOffsets"

        /** v2.5.18: 曲ごとの値の旧既定値（+0.20秒）→ 0 移行を済ませた目印。 */
        const val KEY_TRACK_TIMING_DEFAULT_ZERO_MIGRATED = "lyricsTrackTimingDefaultZeroMigrated"
    }
}
