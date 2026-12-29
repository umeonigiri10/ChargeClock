package com.umeonigiri.chargescreensaver.data

import com.umeonigiri.chargescreensaver.lyrics.LyricsProvider
import com.umeonigiri.chargescreensaver.lyrics.LyricsProviderSettings
import com.umeonigiri.chargescreensaver.lyrics.LyricsTiming

/**
 * 歌詞パネルの詳しい表示設定（v1.4.6）。
 *
 * これまで歌詞は「表示する／しない」と「タップで前後行」だけだった。
 * 画面の見え方を細かく合わせられるように、表示モード・文字サイズ・配置・
 * 現在行の太字・間奏のドット・提供元クレジットを設定できるようにする。
 *
 * 既存の `showLyrics`（キー名 `showLyrics`）はそのまま使い、追加分は別キーで保存する。
 * すべての既定値は v1.4.5 までの見た目と同じ（＝後方互換）。
 */

/** 歌詞の表示モード。 */
enum class LyricsDisplayMode(val label: String, val description: String) {
    /** 現在行のみ（タップしても広がらない）。 */
    SINGLE_LINE("1行だけ", "現在の歌詞だけを表示します"),

    /** タップで前後の行を表示（従来の標準）。 */
    EXPAND_ON_TAP("タップで前後", "タップすると前後の歌詞も表示します"),

    /** 常に前後の行も表示（3行）。 */
    ALWAYS_MULTI("常に前後", "いつも前後の歌詞を表示します");
}

/** 歌詞の文字サイズ。 */
enum class LyricsFontSize(val label: String) {
    SMALL("小"),
    MEDIUM("標準"),
    LARGE("大");
}

/** 歌詞の文字の配置。 */
enum class LyricsAlignment(val label: String) {
    CENTER("中央"),
    LEFT("左");
}

/**
 * 歌詞の大きさを変える範囲（v1.9.2）。
 *
 * 依頼：「歌詞の大きさを調整できるように」「両方に設定できるように（片方だけの設定も置いといて）」。
 * プレーヤーモード（ジャケットをタップして開く画面）と通常の充電時計画面では歌詞の
 * 基準の大きさが違うため、倍率はそれぞれ別に持ち、この設定で「どちらを動かすか」を選ぶ。
 * 両方（既定）のときは、スライダー1本で2つの倍率を同じ値にする。
 */
enum class LyricsSizeTarget(val label: String, val description: String) {
    BOTH("両方", "プレーヤーと通常画面の歌詞を、同じ大きさにします"),
    PLAYER("プレーヤー", "プレーヤーモードの歌詞だけを変えます（通常画面はそのまま）"),
    MAIN("通常画面", "充電時計の画面に出る歌詞だけを変えます（プレーヤーはそのまま）");

    companion object {
        val DEFAULT = BOTH
    }
}

/**
 * 歌詞の大きさの倍率（v1.9.2）。
 *
 * 端末の文字サイズ設定とは別に、歌詞だけを 80%〜140%（5%刻み）で動かせるようにする。
 * 基準の大きさ（100%）は、これまでの見た目とまったく同じ。
 * 範囲外・刻みから外れた値は [snap] で整える（保存値が壊れていても表示が崩れない）。
 */
object LyricsSizeScale {
    /** 基準（これまでの見た目）。 */
    const val DEFAULT_PERCENT = 100

    /** いちばん小さい倍率。文字が読める下限。 */
    const val MIN_PERCENT = 80

    /** いちばん大きい倍率。長い行が2行に折り返しても枠に収まる上限。 */
    const val MAX_PERCENT = 140

    /** スライダーの刻み（%）。 */
    const val STEP_PERCENT = 5

    /** 範囲と刻みに合わせて整える。 */
    fun snap(percent: Int): Int {
        val clamped = percent.coerceIn(MIN_PERCENT, MAX_PERCENT)
        val stepped = (clamped + STEP_PERCENT / 2) / STEP_PERCENT * STEP_PERCENT
        return stepped.coerceIn(MIN_PERCENT, MAX_PERCENT)
    }

    /** 倍率（1.0 = そのまま）。 */
    fun factor(percent: Int): Float = snap(percent) / 100f

    /** 文字サイズ（sp）に倍率を掛ける。 */
    fun sp(baseSp: Float, percent: Int): Float = baseSp * factor(percent)

    /** 行間・行の高さ（dp）に倍率を掛ける。 */
    fun dp(baseDp: Float, percent: Int): Float = baseDp * factor(percent)

    /** 画面に出す表示（例：`110%`）。 */
    fun label(percent: Int): String = "${snap(percent)}%"
}

/**
 * 歌詞の提供元（`Lyrics by LRCLIB`）を画面のどこに出すか（v1.4.7）。
 *
 * これまでは歌詞パネルの下に固定だった。曲名・歌手名の右上に小さく添えるほうが
 * 歌詞の行を邪魔しない、という声から選べるようにした。
 */
enum class LyricsAttributionPosition(val label: String, val description: String) {
    /** 音楽を表示する部分（通常画面）。v2.3.6 からアーティスト名と同じ行の右端。 */
    MEDIA_TOP_RIGHT("音楽の右上", "通常画面のアーティスト名の横に小さく添えます"),

    /** 歌詞パネルの下（v1.4.6 までの位置）。 */
    LYRICS_BOTTOM("歌詞の下", "歌詞の一番下に小さく添えます"),

    /** 歌詞パネルの右上。 */
    LYRICS_TOP_RIGHT("歌詞の右上", "歌詞の右上に小さく添えます");
}

/**
 * v2.3.15: ジャケット拡大中（曲タブ）に出す歌詞の表示スタイル。
 *
 * 依頼：「縦画面でもジャケット拡大中に歌詞拡大モードと同じような歌詞表示にしよう」
 * 「ジャケット拡大中の歌詞表示はそれぞれの設定で変更できるようにもして」。
 * 縦画面・横画面で別々に選べる（[portraitJacketLyricsDisplay] /
 * [landscapeJacketLyricsDisplay]）。既定はどちらも [MULTI_LINE]（歌詞拡大モード風）。
 */
enum class JacketLyricsDisplay(val label: String, val description: String) {
    /** 歌詞拡大モードと同じ複数行の歌詞（前後の行・カラオケ追従・グローも同じ）。 */
    MULTI_LINE("複数行", "歌詞拡大モードと同じように、前後の行もカラオケ表示します"),

    /** 従来の1行プレビュー（いま歌っている行だけをピル型の枠に出す）。 */
    SINGLE_LINE("1行", "いま歌っている1行だけを表示します");

    companion object {
        /** 縦・横とも既定は複数行（歌詞拡大モード風）。 */
        val DEFAULT: JacketLyricsDisplay = MULTI_LINE
    }
}

/**
 * 歌詞の表示設定をひとまとめにしたもの。
 * 既存の `AppSettings` の項目と1対1で対応する。
 *
 * v1.6.0: 歌詞の提供元の優先順位とON/OFFを持つ。
 */
data class LyricsPreferences(
    val showLyrics: Boolean = true,
    val displayMode: LyricsDisplayMode = LyricsDisplayMode.EXPAND_ON_TAP,
    val fontSize: LyricsFontSize = LyricsFontSize.MEDIUM,
    val alignment: LyricsAlignment = LyricsAlignment.CENTER,
    val boldCurrent: Boolean = true,
    val showInterludeDots: Boolean = true,
    /** v2.3.17: 提供元表記は必須表示のため常に true（保存値が false でも読み込み時に true に戻す）。 */
    val showAttribution: Boolean = true,
    val attributionPosition: LyricsAttributionPosition = LyricsAttributionPosition.MEDIA_TOP_RIGHT,
    val providerOrder: List<LyricsProvider> = LyricsProvider.DEFAULT_ORDER,
    val enabledProviders: Set<LyricsProvider> = LyricsProvider.DEFAULT_ORDER.toSet(),
    // v1.6.9: 歌詞のタイミング調整（＋で早く、－で遅く。ミリ秒）
    val timingOffsetMs: Int = LyricsTiming.DEFAULT_OFFSET_MS,
    // v1.9.2: 歌詞の大きさ（変える範囲と、プレーヤー／通常画面それぞれの倍率 %）
    val sizeTarget: LyricsSizeTarget = LyricsSizeTarget.DEFAULT,
    val playerFontScalePercent: Int = LyricsSizeScale.DEFAULT_PERCENT,
    val mainFontScalePercent: Int = LyricsSizeScale.DEFAULT_PERCENT,
    // v2.3.15: ジャケット拡大中（曲タブ）の歌詞表示スタイル（縦画面・横画面で独立）
    val portraitJacketLyricsDisplay: JacketLyricsDisplay = JacketLyricsDisplay.DEFAULT,
    val landscapeJacketLyricsDisplay: JacketLyricsDisplay = JacketLyricsDisplay.DEFAULT
) {
}

/**
 * 歌詞設定の SharedPreferences への読み書きを、Android に依存しない形で切り出したもの。
 *
 * `NotificationPreferencesStorage` と同じく、読み込みはキーごとの取得関数、
 * 書き込みは保存するキーと値の対応表を返す。保存値が壊れていても既定値へ戻す。
 */
object LyricsPreferencesStorage {
    const val KEY_SHOW = "showLyrics"
    const val KEY_DISPLAY_MODE = "lyricsDisplayMode"
    const val KEY_FONT_SIZE = "lyricsFontSize"
    const val KEY_ALIGNMENT = "lyricsAlignment"
    const val KEY_BOLD_CURRENT = "lyricsBoldCurrent"
    const val KEY_INTERLUDE_DOTS = "showInterludeDots"
    const val KEY_ATTRIBUTION = "showLyricsAttribution"
    const val KEY_ATTRIBUTION_POSITION = "lyricsAttributionPosition"

    /** v1.6.0: 歌詞の提供元の優先順位（`LRC_RED,AMLL,LRCLIB` の形）。 */
    const val KEY_PROVIDER_ORDER = "lyricsProviderOrder"

    /**
     * v2.2.9: リスクの高い提供元を既定OFFへ移行するため、v2 キーへ分けた。
     * v2.2.10: その3提供元（QQ Music / NetEase / KuGou）は削除済み。旧キーの値に名前が残っていても読み込み時に無視される。
     */
    const val KEY_ENABLED_PROVIDERS = "lyricsEnabledProvidersV2"

    /**
     * v2.2.9: v2.2.8 以前の旧キー。読むだけで、書き込みには使わない。
     */
    private const val LEGACY_KEY_ENABLED_PROVIDERS = "lyricsEnabledProviders"

    /** v1.6.9: 歌詞のタイミング調整（ミリ秒。＋で早く、－で遅く）。 */
    const val KEY_TIMING_OFFSET_MS = "lyricsTimingOffsetMs"

    /**
     * v2.5.18: 歌詞の標準オフセットを 0.2秒 → 0.0秒へ移行したことを示す目印。
     * 未移行で保存値が旧既定値（+0.20秒）ちょうどのときだけ 0 へ読み替える（[LyricsTiming.migrateLegacyDefault]）。
     */
    const val KEY_TIMING_DEFAULT_ZERO_MIGRATED = "lyricsTimingDefaultZeroMigrated"

    /** v1.9.2: 歌詞の大きさを変える範囲（`BOTH` / `PLAYER` / `MAIN`）。 */
    const val KEY_SIZE_TARGET = "lyricsSizeTarget"

    /** v1.9.2: プレーヤーモードの歌詞の倍率（%）。 */
    const val KEY_PLAYER_FONT_SCALE = "playerLyricsScalePercent"

    /** v1.9.2: 通常画面の歌詞の倍率（%）。 */
    const val KEY_MAIN_FONT_SCALE = "mainLyricsScalePercent"

    /** v2.3.15: ジャケット拡大中（曲タブ）の歌詞表示スタイル・縦画面（`MULTI_LINE` / `SINGLE_LINE`）。 */
    const val KEY_PORTRAIT_JACKET_LYRICS = "portraitJacketLyricsDisplay"

    /** v2.3.15: ジャケット拡大中（曲タブ）の歌詞表示スタイル・横画面（`MULTI_LINE` / `SINGLE_LINE`）。 */
    const val KEY_LANDSCAPE_JACKET_LYRICS = "landscapeJacketLyricsDisplay"

    fun read(
        getBoolean: (String, Boolean) -> Boolean,
        getString: (String) -> String?,
        // v1.6.9: 数値の設定（未保存・壊れた値は既定値へ）。
        getInt: (String, Int) -> Int = { _, default -> default }
    ): LyricsPreferences = LyricsPreferences(
        showLyrics = getBoolean(KEY_SHOW, true),
        displayMode = enumOrDefault(
            name = getString(KEY_DISPLAY_MODE),
            fallback = LyricsDisplayMode.EXPAND_ON_TAP
        ),
        fontSize = enumOrDefault(
            name = getString(KEY_FONT_SIZE),
            fallback = LyricsFontSize.MEDIUM
        ),
        alignment = enumOrDefault(
            name = getString(KEY_ALIGNMENT),
            fallback = LyricsAlignment.CENTER
        ),
        boldCurrent = getBoolean(KEY_BOLD_CURRENT, true),
        showInterludeDots = getBoolean(KEY_INTERLUDE_DOTS, true),
        // v2.3.17: 提供元表記は必須表示。古い保存値が false でも常に true として読む。
        showAttribution = true,
        attributionPosition = enumOrDefault(
            name = getString(KEY_ATTRIBUTION_POSITION),
            fallback = LyricsAttributionPosition.MEDIA_TOP_RIGHT
        ),
        providerOrder = LyricsProviderSettings.parseOrder(getString(KEY_PROVIDER_ORDER)),
        // v1.6.4: 保存時には無かった新しい提供元（AMLL）を既定でONにするため、
        // 保存済みの優先順位を渡す（そこに名前があるかないかで「OFFにした」と区別する）。
        // v2.2.9: リスクの高い提供元は既定OFF。旧バージョンの保存値からは一度だけ移行する。
        enabledProviders = readEnabledProviders(getString),
        // v1.6.9: 範囲外・刻みから外れた保存値は、読み出しのときに整える。
        // v2.5.18: 標準（既定）を 0.0秒へ統一。旧既定値（+0.20秒）のままの保存値は一度だけ 0 へ移行する。
        timingOffsetMs = LyricsTiming.migrateLegacyDefault(
            savedMs = LyricsTiming.snap(getInt(KEY_TIMING_OFFSET_MS, LyricsTiming.DEFAULT_OFFSET_MS)),
            migrated = getBoolean(KEY_TIMING_DEFAULT_ZERO_MIGRATED, false)
        ),
        // v1.9.2: 歌詞の大きさ（未保存・範囲外の値は既定値／刻みへ整える）
        sizeTarget = enumOrDefault(name = getString(KEY_SIZE_TARGET), fallback = LyricsSizeTarget.DEFAULT),
        playerFontScalePercent = LyricsSizeScale.snap(
            getInt(KEY_PLAYER_FONT_SCALE, LyricsSizeScale.DEFAULT_PERCENT)
        ),
        mainFontScalePercent = LyricsSizeScale.snap(
            getInt(KEY_MAIN_FONT_SCALE, LyricsSizeScale.DEFAULT_PERCENT)
        ),
        // v2.3.15: ジャケット拡大中の歌詞表示スタイル（未保存・壊れた値は既定の複数行へ）
        portraitJacketLyricsDisplay = enumOrDefault(
            name = getString(KEY_PORTRAIT_JACKET_LYRICS),
            fallback = JacketLyricsDisplay.DEFAULT
        ),
        landscapeJacketLyricsDisplay = enumOrDefault(
            name = getString(KEY_LANDSCAPE_JACKET_LYRICS),
            fallback = JacketLyricsDisplay.DEFAULT
        )
    )

    /**
     * v2.2.9: 使う提供元を読む。旧キーしか無い（v2.2.8 以前から更新した）ときは旧キーから読む。
     * v2.2.10: 削除した3提供元（QQ Music / NetEase / KuGou）の名前は読み込み時に無視される。
     */
    private fun readEnabledProviders(getString: (String) -> String?): Set<LyricsProvider> {
        val orderRaw = getString(KEY_PROVIDER_ORDER)
        val current = getString(KEY_ENABLED_PROVIDERS)
        if (current != null) {
            return LyricsProviderSettings.parseEnabled(current, orderRaw)
        }
        val legacy = getString(LEGACY_KEY_ENABLED_PROVIDERS)
        if (legacy == null) {
            // 新規: 既定ONの全6提供元。
            return LyricsProviderSettings.parseEnabled(raw = null, knownRaw = orderRaw)
        }
        return LyricsProviderSettings.parseEnabled(legacy, orderRaw)
    }

    fun writeBooleans(preferences: LyricsPreferences): Map<String, Boolean> = mapOf(
        KEY_SHOW to preferences.showLyrics,
        KEY_BOLD_CURRENT to preferences.boldCurrent,
        KEY_INTERLUDE_DOTS to preferences.showInterludeDots,
        // v2.3.17: 保存済みの false も true で上書きする（提供元表記は常に表示）。
        KEY_ATTRIBUTION to true,
        // v2.5.18: 標準オフセット 0.0秒への移行は一度で済ませる。
        KEY_TIMING_DEFAULT_ZERO_MIGRATED to true
    )

    /** v1.6.9: 数値の設定（歌詞のタイミング調整・v1.9.2 の歌詞の大きさ）。 */
    fun writeInts(preferences: LyricsPreferences): Map<String, Int> = mapOf(
        KEY_TIMING_OFFSET_MS to LyricsTiming.snap(preferences.timingOffsetMs),
        KEY_PLAYER_FONT_SCALE to LyricsSizeScale.snap(preferences.playerFontScalePercent),
        KEY_MAIN_FONT_SCALE to LyricsSizeScale.snap(preferences.mainFontScalePercent)
    )

    fun writeStrings(preferences: LyricsPreferences): Map<String, String> = mapOf(
        KEY_DISPLAY_MODE to preferences.displayMode.name,
        KEY_FONT_SIZE to preferences.fontSize.name,
        KEY_ALIGNMENT to preferences.alignment.name,
        KEY_ATTRIBUTION_POSITION to preferences.attributionPosition.name,
        KEY_PROVIDER_ORDER to LyricsProviderSettings.encodeOrder(preferences.providerOrder),
        KEY_ENABLED_PROVIDERS to LyricsProviderSettings.encodeEnabled(preferences.enabledProviders),
        KEY_SIZE_TARGET to preferences.sizeTarget.name,
        KEY_PORTRAIT_JACKET_LYRICS to preferences.portraitJacketLyricsDisplay.name,
        KEY_LANDSCAPE_JACKET_LYRICS to preferences.landscapeJacketLyricsDisplay.name
    )

    /**
     * 保存された名前から enum を戻す。未保存・改名後の古い値・壊れた値はすべて [fallback]。
     */
    inline fun <reified T : Enum<T>> enumOrDefault(name: String?, fallback: T): T =
        name?.let { runCatching { enumValueOf<T>(it) }.getOrNull() } ?: fallback
}
