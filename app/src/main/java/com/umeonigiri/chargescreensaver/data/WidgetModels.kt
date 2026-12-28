package com.umeonigiri.chargescreensaver.data

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.roundToInt

/**
 * ウィジェットの種類（v2.0.0）。
 *
 * 充電画面を構成する要素を「独立したウィジェット」として扱うための一覧。
 * 既存の v1.x の各セクション（時計・バッテリー・充電情報・音楽・歌詞）に加えて、
 * RSS ニュースのカードとテロップを追加した。
 *
 * [CALENDAR] と [WEATHER] は将来の拡張スロット（v2.0.0 では未実装）で、
 * 一覧・設定画面の案内には出すが、描画はしない（[implemented] が false）。
 */
enum class WidgetId(
    val title: String,
    val description: String,
    val implemented: Boolean = true
) {
    CLOCK(
        title = "時計・日付",
        description = "時刻と日付を表示します"
    ),
    BATTERY(
        title = "バッテリー残量",
        description = "残量（%）とプログレスバーを表示します"
    ),
    CHARGING(
        title = "充電情報",
        description = "充電／放電の状態・速度・温度・電圧・電力・予測を1つの枠にまとめて表示します"
    ),
    MUSIC(
        title = "音楽",
        description = "再生中の曲名・アーティスト・ジャケット・再生操作を表示します"
    ),
    LYRICS(
        title = "歌詞",
        description = "再生中の曲の歌詞を既存の歌詞アニメーションで表示します"
    ),
    NEWS_CARDS(
        title = "ニュースカード",
        description = "RSS の注目記事を画像・タイトル・配信元・日時つきのカードで表示します"
    ),
    NEWS_TICKER(
        title = "ニューステロップ",
        description = "RSS の見出しを画面下部に横スクロールで表示します"
    ),
    NOTIFICATION(
        title = "メッセージ通知",
        description = "届いた通知をカードで表示します（v2.0.5 から独立ウィジェット）"
    ),
    CALENDAR(
        title = "予定（カレンダー）",
        description = "将来の拡張スロットです（v2.0.0 では未実装）",
        implemented = false
    ),
    WEATHER(
        title = "天気",
        description = "将来の拡張スロットです（v2.0.0 では未実装）",
        implemented = false
    );

    companion object {
        /** 実際に動くウィジェット。 */
        val ACTIVE: List<WidgetId> = entries.filter { it.implemented }

        /** 標準の縦の並び順。 */
        val DEFAULT_ORDER: List<WidgetId> = listOf(
            CLOCK, BATTERY, CHARGING, MUSIC, LYRICS, NEWS_CARDS, NEWS_TICKER, NOTIFICATION
        )

        fun fromName(name: String?): WidgetId? {
            if (name.isNullOrBlank()) return null
            return entries.firstOrNull { it.name == name }
        }
    }
}

/**
 * ウィジェットごとに「どの調整を出すか」の能力（v2.0.0 / v2.0.7 でカードサイズ追加）。
 *
 * すべてのウィジェットに同じ設定を強制しないための表。
 *  - 文字サイズ（[canAdjustFontScale]）: 中の文字だけを変える。カードの枠は変えない。
 *  - 幅（[canAdjustWidth]）: カード枠の幅（画面に対する割合）を変える。
 *  - カードサイズ（[canAdjustCardScale]）: カード全体（文字・アイコン・余白）を一体で拡大縮小する。
 *  - 透明度（[canAdjustOpacity]）: 30〜100%。
 */
data class WidgetCapabilities(
    /** 表示 ON/OFF を切り替えられるか。 */
    val canToggleVisibility: Boolean = true,
    /** 透明度（30〜100%）を調整できるか。 */
    val canAdjustOpacity: Boolean = true,
    /** 文字サイズ（30〜300%）を調整できるか。 */
    val canAdjustFontScale: Boolean = false,
    /** 幅（15〜100%）を調整できるか。 */
    val canAdjustWidth: Boolean = false,
    /** v2.1.1: 高さ（25〜400%・中身の自然な高さに対する倍率）を調整できるか。 */
    val canAdjustHeight: Boolean = false,
    /** カードサイズ（全体スケール 25〜300% = 0.25x〜3.0x）を調整できるか。v2.0.7 */
    val canAdjustCardScale: Boolean = false,
    /** 自由配置（正規化座標）で位置を動かせるか。 */
    val canMoveFreely: Boolean = false
)

/** ウィジェットの能力表（v2.0.0 / v2.0.7 で幅・カードサイズを拡張）。 */
object WidgetRegistry {

    fun capabilities(id: WidgetId): WidgetCapabilities = when (id) {
        WidgetId.CLOCK -> WidgetCapabilities(
            canAdjustFontScale = true,
            // v2.1.1: 時計も幅・高さを独立して変えられる（幅が足りないときは時刻を自動で縮小）。
            canAdjustWidth = true,
            canAdjustHeight = true,
            canAdjustCardScale = true,
            canMoveFreely = true
        )
        WidgetId.BATTERY -> WidgetCapabilities(
            canAdjustFontScale = true,
            canAdjustWidth = true,
            canAdjustHeight = true,
            canAdjustCardScale = true,
            canMoveFreely = true
        )
        WidgetId.CHARGING -> WidgetCapabilities(
            canAdjustFontScale = true,
            canAdjustWidth = true,
            canAdjustHeight = true,
            canAdjustCardScale = true,
            canMoveFreely = true
        )
        WidgetId.MUSIC -> WidgetCapabilities(
            // v2.0.3: 音楽も文字サイズと幅の両方を調整できる（レイアウトの自由度を上げる）。
            canAdjustFontScale = true,
            canAdjustWidth = true,
            canAdjustHeight = true,
            canAdjustCardScale = true,
            canMoveFreely = true
        )
        WidgetId.LYRICS -> WidgetCapabilities(
            // v2.0.2: 歌詞も編集モードで大きさを変えられるようにした。
            // 「歌詞」カテゴリの倍率（mainLyricsScalePercent）に、この倍率が掛け算で効く。
            // v2.0.3: 幅も調整できる（歌詞の折り返し幅）。
            canAdjustFontScale = true,
            canAdjustWidth = true,
            canAdjustHeight = true,
            canAdjustCardScale = true,
            canMoveFreely = true
        )
        WidgetId.NEWS_CARDS -> WidgetCapabilities(
            // v2.0.3: ニュースカードも文字サイズを調整できる。
            canAdjustFontScale = true,
            canAdjustWidth = true,
            canAdjustHeight = true,
            canAdjustCardScale = true,
            canMoveFreely = true
        )
        WidgetId.NEWS_TICKER -> WidgetCapabilities(
            // v2.0.3: テロップも文字サイズと幅の両方を調整できる。
            canAdjustFontScale = true,
            canAdjustWidth = true,
            canAdjustHeight = true,
            canAdjustCardScale = true,
            canMoveFreely = true
        )
        WidgetId.NOTIFICATION -> WidgetCapabilities(
            // v2.0.5: 通知カードも独立ウィジェットとして、幅・文字サイズ・透明度・
            //   自由配置・表示 ON/OFF を他のウィジェットと同じように調整できる。
            canAdjustFontScale = true,
            canAdjustWidth = true,
            canAdjustHeight = true,
            canAdjustCardScale = true,
            canMoveFreely = true
        )
        WidgetId.CALENDAR, WidgetId.WEATHER -> WidgetCapabilities(
            canToggleVisibility = false,
            canAdjustOpacity = false
        )
    }
}

/**
 * 1つのウィジェットの見た目・配置設定（v2.0.0 / v2.0.7 で縦横分離・連続値・カードサイズ対応）。
 *
 * v2.0.7 から、この [WidgetConfig] は **1つの向き（縦画面または横画面）ぶん** の設定を表す。
 * 縦画面と横画面の設定は [LayoutConfig.widgets] / [LayoutConfig.landscapeWidgets] に
 * 完全に分かれて保存される。
 *
 * サイズ関連の値を小数（Float）で保持するので、右下ハンドルのドラッグ量に応じて
 * 5% 刻みに丸めず、指の動きそのままに連続で拡大縮小できる。
 * UI の −／＋ やスライダーは 5% のきりの良い値にスナップして使う。
 */
data class WidgetConfig(
    val visible: Boolean = true,
    /** 透明度（30〜100%）。 */
    val opacityPercent: Int = DEFAULT_OPACITY,
    /** 文字サイズ（30〜300%）。カードの枠・幅は変えず、中の文字だけに掛ける。 */
    val fontScalePercent: Float = DEFAULT_FONT_SCALE,
    /** カード枠の幅（15〜100%）。画面幅に対する割合。 */
    val widthPercent: Float = DEFAULT_WIDTH,
    /**
     * v2.1.1: カードの高さ（25〜400%）。100% が中身そのままの高さ（自然な高さ）。
     * 幅（[widthPercent]）とは独立して変えられる。100% 未満はカード枠に合わせて上下を
     * 中央基準でクリップし、100% を超えるとその高さの枠に中身を中央寄せで収める。
     */
    val heightPercent: Float = DEFAULT_HEIGHT,
    /** カードサイズ（全体スケール・25〜300% = 0.25x〜3.0x）。文字・アイコン・余白を一体で拡大縮小。 */
    val cardScalePercent: Float = DEFAULT_CARD_SCALE,
    /** 自由配置の横位置（0〜100%・画面幅に対する中心の割合）。null は既定位置。 */
    val positionXPercent: Int? = null,
    /** 自由配置の縦位置（0〜100%・画面上端からの割合）。null は既定位置。 */
    val positionYPercent: Int? = null
) {
    /** 実際に描画に使う透明度（保存値が壊れていても範囲内に収める）。 */
    val opacity: Float
        get() = clampOpacity(opacityPercent.toFloat()) / 100f

    /** 実際に描画に使う文字サイズの倍率。 */
    val fontScale: Float
        get() = clampFontScale(fontScalePercent) / 100f

    /** 実際に描画に使う幅の割合。 */
    val widthFraction: Float
        get() = clampWidth(widthPercent) / 100f

    /** v2.1.1: 実際に描画に使う高さの倍率（0.25〜4.0・1.0 が自然な高さ）。 */
    val heightScale: Float
        get() = clampHeight(heightPercent) / 100f

    /** 実際に描画に使うカード全体のスケール（0.25〜3.0）。 */
    val cardScale: Float
        get() = clampCardScale(cardScalePercent) / 100f

    /** 位置を設定したコピー（向きはこの設定自身が持つ）。 */
    fun withPosition(xPercent: Int, yPercent: Int): WidgetConfig = copy(
        positionXPercent = xPercent.coerceIn(0, 100),
        positionYPercent = yPercent.coerceIn(0, 100)
    )

    companion object {
        const val MIN_OPACITY = 30
        const val MAX_OPACITY = 100
        const val OPACITY_STEP = 5

        // v2.1.12: 文字サイズも 30〜300% まで広げた。
        const val MIN_FONT_SCALE = 30
        const val MAX_FONT_SCALE = 300
        const val FONT_SCALE_STEP = 5

        // v2.0.7: 幅を 20〜100% まで広く変更できるように拡張（旧版の値は範囲内）。
        // v2.1.12: もっと小さく自由に縮められるよう、最小を 15% まで下げた。
        const val MIN_WIDTH = 15
        const val MAX_WIDTH = 100
        const val WIDTH_STEP = 5

        // v2.1.1: 高さ（中身の自然な高さに対する倍率）。40% まで潰せ、300% まで伸ばせる。
        // v2.1.12: 最小 25%・最大 400% まで広げた。
        const val MIN_HEIGHT = 25
        const val MAX_HEIGHT = 400
        const val HEIGHT_STEP = 5

        // v2.0.7: カード全体のサイズ（0.4x〜2.0x）。
        // v2.1.12: 0.25x〜3.0x まで広げた。
        const val MIN_CARD_SCALE = 25
        const val MAX_CARD_SCALE = 300
        const val CARD_SCALE_STEP = 5

        const val DEFAULT_OPACITY = 100
        const val DEFAULT_FONT_SCALE = 100f
        const val DEFAULT_WIDTH = 100f
        const val DEFAULT_HEIGHT = 100f
        const val DEFAULT_CARD_SCALE = 100f

        /**
         * v2.4.6: 中身の連動倍率（[contentLinkScale]）の下限。これより小さくは縮めない
         * （最小幅 15% のときの値）。高さ枠の上限 [com.umeonigiri.chargescreensaver.ui.widgets.MAX_FRAME_HEIGHT_SCALE]
         * はこの下限から決まる。
         */
        const val MIN_CONTENT_LINK_SCALE = 0.15f

        val DEFAULT = WidgetConfig()

        fun clampOpacity(value: Float): Float = value.coerceIn(MIN_OPACITY.toFloat(), MAX_OPACITY.toFloat())

        fun clampFontScale(value: Float): Float = value.coerceIn(MIN_FONT_SCALE.toFloat(), MAX_FONT_SCALE.toFloat())

        fun clampWidth(value: Float): Float = value.coerceIn(MIN_WIDTH.toFloat(), MAX_WIDTH.toFloat())

        fun clampHeight(value: Float): Float = value.coerceIn(MIN_HEIGHT.toFloat(), MAX_HEIGHT.toFloat())

        fun clampCardScale(value: Float): Float = value.coerceIn(MIN_CARD_SCALE.toFloat(), MAX_CARD_SCALE.toFloat())

        fun snapOpacity(value: Float): Float =
            snapToStep(value, MIN_OPACITY, MAX_OPACITY, OPACITY_STEP)

        fun snapFontScale(value: Float): Float =
            snapToStep(value, MIN_FONT_SCALE, MAX_FONT_SCALE, FONT_SCALE_STEP)

        fun snapWidth(value: Float): Float =
            snapToStep(value, MIN_WIDTH, MAX_WIDTH, WIDTH_STEP)

        fun snapHeight(value: Float): Float =
            snapToStep(value, MIN_HEIGHT, MAX_HEIGHT, HEIGHT_STEP)

        fun snapCardScale(value: Float): Float =
            snapToStep(value, MIN_CARD_SCALE, MAX_CARD_SCALE, CARD_SCALE_STEP)

        /** Int 版（既存の呼び出し・スライダー用）。 */
        fun snapFontScaleInt(value: Float): Int = snapFontScale(value).roundToInt()

        fun snapWidthInt(value: Float): Int = snapWidth(value).roundToInt()

        fun snapHeightInt(value: Float): Int = snapHeight(value).roundToInt()

        fun snapCardScaleInt(value: Float): Int = snapCardScale(value).roundToInt()

        /**
         * 枠が基準より小さいときだけ中身を縮める「はみ出し防止」の倍率（v2.4.4）。
         *
         * [widthRatio] はそのウィジェットの基準幅（既定の幅 %）に対する比、
         * [heightRatio] は高さ % / 100。どちらも基準サイズで 1.0 になる。
         *
         * v2.4.4（リサイズの縦横独立化）:
         *  - 枠を **大きく** したときは中身を拡大しない（1.0 のまま）。拡大は「カードサイズ」
         *    （[cardScalePercent]）と「文字サイズ」（[fontScalePercent]）で行う。
         *    以前は伸ばした方の比に合わせて中身を拡大していたため、横に引っ張ると連動倍率が
         *    上がって中身の自然な高さも増え縦まで伸び、縦に引っ張ると中身が横にも広がっていた。
         *  - 枠を **小さく** したとき（幅か高さが基準未満）だけ、小さい方の比に合わせて縮め、
         *    文字・アイコン・バー・余白が枠内に収まるようにする（はみ出して切れない下限安全ガード）。
         *
         * この値はカード全体（文字はさらに「文字 %」の微調整が掛け算で効く）に掛ける。
         */
        fun contentLinkScale(widthRatio: Float, heightRatio: Float): Float {
            val w = if (widthRatio.isFinite()) widthRatio.coerceIn(0.1f, 8f) else 1f
            val h = if (heightRatio.isFinite()) heightRatio.coerceIn(0.1f, 8f) else 1f
            return minOf(1f, w, h).coerceIn(MIN_CONTENT_LINK_SCALE, 1f)
        }

        private fun snapToStep(value: Float, min: Int, max: Int, step: Int): Float {
            val clamped = value.coerceIn(min.toFloat(), max.toFloat())
            val stepped = (clamped / step).roundToInt() * step
            return stepped.coerceIn(min, max).toFloat()
        }
    }
}

/**
 * レイアウトのプリセット（v2.0.0 / v2.1.9 で Standard を Dashboard へ統合）。
 *
 *  - [MUSIC]: 音楽と歌詞を中心にする（充電情報とニュースカードは出さない）。
 *  - [DASHBOARD]: 情報量多め。すべてのウィジェットを詰めて並べる（v1.x の見た目を引き継ぐ標準レイアウト）。
 *  - [MINIMAL]: 時計とバッテリー残量だけの最小表示。
 *  - [CUSTOM]: ウィジェットごとの表示・配置・サイズ・透明度などを自分で調整する。
 *
 * v2.0.7: 組み込みプリセット（MUSIC / DASHBOARD / MINIMAL）は
 * それぞれ固有の既定値だけで描画し、Custom のウィジェット設定を一切参照しない。
 *
 * v2.1.9: 被っていた Standard を廃止し Dashboard に統一。旧データの `STANDARD` や
 * `preset_standard` を読んだときは [fromName] が Dashboard へ読み替える。
 */
enum class LayoutPreset(val label: String, val description: String) {
    MUSIC(
        label = "Music",
        description = "音楽と歌詞を中心にしたレイアウト（充電情報とニュースカードは出しません）"
    ),
    DASHBOARD(
        label = "Dashboard",
        description = "時計・充電情報・音楽・歌詞・ニュースをまとめて表示する標準レイアウト"
    ),
    MINIMAL(
        label = "Minimal",
        description = "時計とバッテリー残量だけの必要最低限のレイアウト"
    ),
    CUSTOM(
        label = "Custom",
        description = "ウィジェットの表示・配置・幅・サイズ・透明度・文字サイズを自由に調整できます"
    );

    companion object {
        fun fromName(name: String?): LayoutPreset? {
            if (name.isNullOrBlank()) return null
            val raw = name.trim().uppercase(Locale.US)
                .removePrefix("PRESET_")
                .removePrefix("BUILTIN:")
            // v2.1.9: 廃止した Standard は Dashboard へ統合（旧データの後方互換）。
            if (raw == "STANDARD") return DASHBOARD
            return entries.firstOrNull { it.name == raw }
        }
    }
}

/**
 * v2.1.17: 重ねて合体したカードの組（ウィジェットスタック）。
 *
 * [members] の順番が本番・疑似スクリーンセーバー中に上下スワイプで交代表示する
 * ページ順になる（先頭が最初に表示）。[positionXPercent] はスタック枠の中心の横位置、
 * [positionYPercent] は上端の縦位置（どちらも画面に対する %）。
 * 各メンバーの幅・高さ・文字サイズなどは [WidgetConfig] をそのまま使う。
 */
data class WidgetStack(
    val id: String,
    val members: List<WidgetId> = emptyList(),
    val positionXPercent: Int = 50,
    val positionYPercent: Int = 50
)

/** v2.1.17: ドラッグ中の単体カードを落としたときの合体先。 */
sealed class StackMergeTarget {
    /** 合体先は単体カード。 */
    data class Widget(val id: WidgetId) : StackMergeTarget()
    /** 合体先は既存のスタック。 */
    data class Stack(val id: String) : StackMergeTarget()
}

/**
 * ウィジェットのレイアウト設定（v2.0.0 / v2.0.7 で縦横を完全分離）。
 *
 * Custom のウィジェット設定は
 *  - 縦画面: [widgets] / [customOrder]
 *  - 横画面: [landscapeWidgets] / [landscapeOrder]
 * に分けて保存する。表示 ON/OFF・位置・幅・カードサイズ・文字サイズ・透明度・並び順の
 * すべてが縦横で独立している。
 *
 * 組み込みプリセット（MUSIC / DASHBOARD / MINIMAL）は [widgets] を参照せず、
 * 常にプリセット固有の既定値で描画する（[WidgetLayoutEngine.resolve] を参照）。
 * したがって Custom で変えた内容が Dashboard 等へ漏れることはなく、Custom に戻せば
 * 保存済みの Custom 設定がそのまま復元される。
 */
data class LayoutConfig(
    val preset: LayoutPreset = LayoutPreset.DASHBOARD,
    /** 縦画面 Custom の並び順（上から）。 */
    val customOrder: List<WidgetId> = WidgetId.DEFAULT_ORDER,
    /** 縦画面 Custom のウィジェット設定。 */
    val widgets: Map<WidgetId, WidgetConfig> = emptyMap(),
    /** v2.0.7: 横画面 Custom の並び順。 */
    val landscapeOrder: List<WidgetId> = WidgetId.DEFAULT_ORDER,
    /** v2.0.7: 横画面 Custom のウィジェット設定（縦画面とは完全に別）。 */
    val landscapeWidgets: Map<WidgetId, WidgetConfig> = emptyMap(),
    val freePlacement: Boolean = false,
    /** v2.0.3: ドラッグ中に中央・端・他のウィジェットへ吸着するスナップガイドを使うか。 */
    val snapEnabled: Boolean = true,
    /** v2.0.3: 保存済みの Custom レイアウト（スロット）一覧。 */
    val customSlots: List<CustomLayoutSlot> = emptyList(),
    /** v2.0.3: いま適用中のスロット ID。customSlots に無い ID は無視される。 */
    val activeCustomSlotId: String? = null,
    /** v2.0.9: 時間帯によるレイアウト自動切替を使うか。旧 JSON からの読み込みでは false。 */
    val scheduleEnabled: Boolean = false,
    /** v2.0.9: 時間帯ごとの自動切替ルール（上から順に判定）。旧 JSON からの読み込みでは空。 */
    val scheduleRules: List<LayoutScheduleRule> = emptyList(),
    /** v2.1.17: カードを重ねて合体（スタック）する機能を使うか。旧 JSON では true。 */
    val stackEnabled: Boolean = true,
    /** v2.1.17: 縦画面のウィジェットスタック（重ねて合体したカードの組）。旧 JSON では空。 */
    val portraitStacks: List<WidgetStack> = emptyList(),
    /** v2.1.17: 横画面のウィジェットスタック。旧 JSON では空。 */
    val landscapeStacks: List<WidgetStack> = emptyList()
) {
    /** 指定した向きのスタック一覧。 */
    fun stacks(landscape: Boolean): List<WidgetStack> =
        if (landscape) landscapeStacks else portraitStacks

    /** 指定した向きのスタック一覧を置き換えたコピー。 */
    fun withStacks(stacks: List<WidgetStack>, landscape: Boolean): LayoutConfig {
        val sanitized = LayoutConfig.sanitizeStacks(stacks, normalizedOrder(landscape))
        return if (landscape) copy(landscapeStacks = sanitized) else copy(portraitStacks = sanitized)
    }

    /** 指定したウィジェットが入っているスタック（無ければ null）。 */
    fun stackOf(id: WidgetId, landscape: Boolean): WidgetStack? =
        stacks(landscape).firstOrNull { id in it.members }

    /**
     * v2.1.17: 単体カード（[dragged]）を別の単体カード（[targetWidget]）の上へドロップして
     * 1つのスタックに合体する。対象カードが既にスタックの一員なら、そのスタックの末尾へ追加する。
     * スタック枠の位置は合体先（対象カード／対象スタック）の位置を使う。
     */
    fun mergeWidgetIntoStack(dragged: WidgetId, targetWidget: WidgetId, landscape: Boolean): LayoutConfig {
        if (dragged == targetWidget) return this
        val list = stacks(landscape)
        // ドラッグ元が既にスタックの中なら、そのまま移動させる（合体は単体カードのみ対象）。
        if (list.any { dragged in it.members }) return this
        val targetIndex = list.indexOfFirst { targetWidget in it.members }
        if (targetIndex >= 0) {
            return mergeWidgetIntoStack(dragged, list[targetIndex].id, landscape)
        }
        val targetCfg = config(targetWidget, landscape)
        val defaultPos = LayoutConfig.defaultPosition(targetWidget, landscape)
        val x = (targetCfg.positionXPercent ?: defaultPos?.first ?: 50).coerceIn(0, 100)
        val y = (targetCfg.positionYPercent ?: defaultPos?.second ?: 50).coerceIn(0, 100)
        val existingIds = list.map { it.id }.toSet()
        val baseId = "stack_" + System.currentTimeMillis()
        var id = baseId
        var suffix = 1
        while (id in existingIds) id = "${baseId}_${suffix++}"
        val next = list + WidgetStack(
            id = id,
            members = listOf(targetWidget, dragged),
            positionXPercent = x,
            positionYPercent = y
        )
        return withStacks(next, landscape)
    }

    /** v2.1.17: 単体カード（[dragged]）を既存スタック（[targetStackId]）へ追加する。 */
    fun mergeWidgetIntoStack(dragged: WidgetId, targetStackId: String, landscape: Boolean): LayoutConfig {
        val list = stacks(landscape)
        if (list.any { dragged in it.members }) return this
        val index = list.indexOfFirst { it.id == targetStackId }
        if (index < 0) return this
        val target = list[index]
        val next = list.toMutableList().also {
            it[index] = target.copy(members = target.members + dragged)
        }
        return withStacks(next, landscape)
    }

    /** v2.1.17: スタック枠の位置（中心 X %・上端 Y %）を動かす。 */
    fun moveStack(stackId: String, xPercent: Int, yPercent: Int, landscape: Boolean): LayoutConfig {
        val list = stacks(landscape)
        val index = list.indexOfFirst { it.id == stackId }
        if (index < 0) return this
        val stack = list[index]
        val next = list.toMutableList().also {
            it[index] = stack.copy(
                positionXPercent = xPercent.coerceIn(0, 100),
                positionYPercent = yPercent.coerceIn(0, 100)
            )
        }
        return withStacks(next, landscape)
    }

    /**
     * v2.1.17: スタックから1枚を外して単体カードへ戻す（分離）。
     * 残りが1枚になったらスタックを解散し、残ったカードも新しい位置へ置く。
     */
    fun detachFromStack(widgetId: WidgetId, landscape: Boolean): LayoutConfig {
        val list = stacks(landscape)
        val index = list.indexOfFirst { widgetId in it.members }
        if (index < 0) return this
        val stack = list[index]
        val remaining = stack.members.filter { it != widgetId }
        val offsetX = if (remaining.isNotEmpty()) 4 else 0
        val offsetY = if (remaining.isNotEmpty()) 3 else 0
        val detachedX = (stack.positionXPercent + offsetX).coerceIn(0, 100)
        val detachedY = (stack.positionYPercent + offsetY).coerceIn(0, 100)
        var next = withConfig(
            widgetId,
            config(widgetId, landscape).withPosition(detachedX, detachedY),
            landscape
        )
        val nextList = list.toMutableList()
        if (remaining.size >= 2) {
            nextList[index] = stack.copy(members = remaining)
        } else {
            nextList.removeAt(index)
            remaining.firstOrNull()?.let { only ->
                next = next.withConfig(
                    only,
                    next.config(only, landscape).withPosition(stack.positionXPercent, stack.positionYPercent),
                    landscape
                )
            }
        }
        return next.withStacks(nextList, landscape)
    }
    /** 指定した向きのウィジェット設定を返す（未設定は既定値）。 */
    fun config(id: WidgetId, landscape: Boolean = false): WidgetConfig =
        (if (landscape) landscapeWidgets else widgets)[id] ?: WidgetConfig.DEFAULT

    /** 指定した向きのウィジェット設定を更新したコピーを返す。 */
    fun withConfig(
        id: WidgetId,
        config: WidgetConfig,
        landscape: Boolean = false
    ): LayoutConfig =
        if (landscape) copy(landscapeWidgets = landscapeWidgets + (id to config))
        else copy(widgets = widgets + (id to config))

    /** 指定した向きのウィジェット設定マップ。 */
    fun orientationWidgets(landscape: Boolean): Map<WidgetId, WidgetConfig> =
        if (landscape) landscapeWidgets else widgets

    /** 重複・未知の ID を除き、足りないウィジェットを標準順で補った並び。 */
    fun normalizedOrder(landscape: Boolean = false): List<WidgetId> =
        normalizeOrder(if (landscape) landscapeOrder else customOrder)

    // ---------------------------------------------------------------- v2.0.3: カスタムレイアウトのスロット

    /** 現在の Custom 配置（縦画面・横画面の両方）を1つのスロットに切り出す。 */
    fun snapshotSlot(id: String, name: String, updatedAt: Long): CustomLayoutSlot =
        CustomLayoutSlot(
            id = id,
            name = name,
            customOrder = normalizedOrder(false),
            widgets = widgets.toMap(),
            landscapeOrder = normalizedOrder(true),
            landscapeWidgets = landscapeWidgets.toMap(),
            freePlacement = freePlacement,
            updatedAt = updatedAt
        )

    /**
     * 適用中のスロットへ、現在の Custom 配置を書き込む（v2.0.3 / v2.0.7 で縦横両方に同期）。
     * スロットが無い・適用中 ID が無いときは何もせずそのまま返す。
     */
    fun syncActiveSlot(now: Long = System.currentTimeMillis()): LayoutConfig {
        val activeId = activeCustomSlotId ?: return this
        val index = customSlots.indexOfFirst { it.id == activeId }
        if (index < 0) return this
        val existing = customSlots[index]
        val snapshot = snapshotSlot(activeId, existing.name, existing.updatedAt)
        if (snapshot == existing) return this
        return copy(
            customSlots = customSlots.toMutableList().also {
                it[index] = snapshot.copy(updatedAt = now)
            }
        )
    }

    /**
     * 適用中スロットが無ければ用意する（v2.0.3）。
     *  - スロットが1つも無ければ、いまの配置を「カスタム 1」として作る。
     *  - スロットはあるが適用中 ID が無効なら、先頭スロットを適用する。
     */
    fun ensureActiveSlot(now: Long = System.currentTimeMillis()): LayoutConfig {
        if (customSlots.any { it.id == activeCustomSlotId }) return this
        if (customSlots.isEmpty()) {
            val id = newSlotId(now, customSlots)
            val slot = snapshotSlot(id, defaultSlotName(customSlots), now)
            return copy(customSlots = listOf(slot), activeCustomSlotId = id)
        }
        return applySlotInternal(customSlots.first())
    }

    private fun applySlotInternal(slot: CustomLayoutSlot): LayoutConfig =
        copy(
            preset = LayoutPreset.CUSTOM,
            customOrder = normalizeOrder(slot.customOrder),
            widgets = slot.widgets,
            landscapeOrder = normalizeOrder(slot.landscapeOrder),
            landscapeWidgets = slot.landscapeWidgets,
            freePlacement = slot.freePlacement,
            activeCustomSlotId = slot.id,
            // 旧スロットはスタックを持たないため、適用時はスタックを外す。
            portraitStacks = emptyList(),
            landscapeStacks = emptyList()
        )

    /** 重なり順（＝描画順）を最後尾へ＝最前面へ。指定した向きの並び順も合わせる。 */
    fun moveWidgetToFront(id: WidgetId, landscape: Boolean = false): LayoutConfig {
        val order = normalizedOrder(landscape)
        if (id !in order) return this
        val next = order.filter { it != id } + id
        if (next == order) return this
        return if (landscape) copy(landscapeOrder = next) else copy(customOrder = next)
    }

    /** 重なり順（＝描画順）を先頭へ＝最背面へ。 */
    fun moveWidgetToBack(id: WidgetId, landscape: Boolean = false): LayoutConfig {
        val order = normalizedOrder(landscape)
        if (id !in order) return this
        val next = listOf(id) + order.filter { it != id }
        if (next == order) return this
        return if (landscape) copy(landscapeOrder = next) else copy(customOrder = next)
    }

    /**
     * v2.0.7: いまの向きの設定（表示・位置・幅・サイズ・文字サイズ・透明度・並び順）を
     * そのままもう一方の向きへコピーする。
     */
    fun copyOrientationSettings(fromLandscape: Boolean): LayoutConfig {
        val sourceWidgets = orientationWidgets(fromLandscape).toMap()
        val sourceOrder = normalizedOrder(fromLandscape)
        return if (fromLandscape) {
            copy(
                widgets = sourceWidgets,
                customOrder = sourceOrder,
                portraitStacks = landscapeStacks.map { it.copy() }
            )
        } else {
            copy(
                landscapeWidgets = sourceWidgets,
                landscapeOrder = sourceOrder,
                landscapeStacks = portraitStacks.map { it.copy() }
            )
        }
    }

    companion object {
        /** v2.1.17: 1つの向きに保存できるスタックの上限数。 */
        const val MAX_STACKS = 12

        /**
         * v2.1.17: スタック一覧を整合させる。
         *  - 2枚未満・未知のウィジェットを含むスタックは落とす
         *  - 同じウィジェットを複数のスタックに入れない（先勝ち）
         *  - メンバーの重複を除き、ID の重複を解消する
         */
        fun sanitizeStacks(stacks: List<WidgetStack>, order: List<WidgetId>): List<WidgetStack> {
            val valid = order.filter { it.implemented }.toSet()
            val used = HashSet<WidgetId>()
            val usedIds = HashSet<String>()
            val out = ArrayList<WidgetStack>()
            for (raw in stacks) {
                if (out.size >= MAX_STACKS) break
                val members = ArrayList<WidgetId>()
                for (m in raw.members) {
                    if (m in valid && m !in used && m !in members) members.add(m)
                }
                if (members.size < 2) continue
                var id = raw.id.trim().ifEmpty { "stack_${out.size + 1}" }
                var suffix = 1
                while (id in usedIds) id = "${raw.id.ifBlank { "stack" }}_${suffix++}"
                usedIds.add(id)
                used.addAll(members)
                out.add(
                    WidgetStack(
                        id = id,
                        members = members,
                        positionXPercent = raw.positionXPercent.coerceIn(0, 100),
                        positionYPercent = raw.positionYPercent.coerceIn(0, 100)
                    )
                )
            }
            return out
        }

        /** v2.0.3: 保存できるカスタムレイアウトの上限数。 */
        const val MAX_SLOTS = 8
        /** v2.0.3: スロット名の最大文字数。 */
        const val MAX_SLOT_NAME_LENGTH = 20

        private fun sanitizeSlotName(raw: String): String? =
            raw.trim().replace(Regex("\\s+"), " ").take(MAX_SLOT_NAME_LENGTH).ifBlank { null }

        private fun defaultSlotName(slots: List<CustomLayoutSlot>): String {
            var n = slots.size + 1
            while (slots.any { it.name == "カスタム $n" }) n++
            return "カスタム $n"
        }

        private fun newSlotId(now: Long, slots: List<CustomLayoutSlot>): String {
            var id = "slot_$now"
            var suffix = 1
            while (slots.any { it.id == id }) {
                id = "slot_${now}_${suffix++}"
            }
            return id
        }

        /** プリセットごとに表示できるウィジェットの集合（v2.0.3で共通化）。 */
        fun allowedForPreset(preset: LayoutPreset): Set<WidgetId> = when (preset) {
            LayoutPreset.DASHBOARD, LayoutPreset.CUSTOM -> WidgetId.ACTIVE.toSet()
            LayoutPreset.MUSIC -> setOf(
                WidgetId.CLOCK, WidgetId.BATTERY, WidgetId.MUSIC, WidgetId.LYRICS, WidgetId.NEWS_TICKER,
                // v2.0.5: 通知カードも音楽プリセットで従来どおり表示する（独立ウィジェット化）。
                WidgetId.NOTIFICATION
            )
            // v2.0.5: Minimal でも通知カードは v2.0.4 までと同じく画面下部に表示する。
            LayoutPreset.MINIMAL -> setOf(WidgetId.CLOCK, WidgetId.BATTERY, WidgetId.NOTIFICATION)
        }

        /**
         * v2.0.3 / v2.0.7: いまのプリセット（Dashboard など）や Custom の状態から、
         * そのまま自由配置の編集に入れる Custom レイアウトを作る。
         *
         * 縦画面・横画面の両方に初期配置を入れて Custom へ切り替える。
         * 横画面は重ならない2列ベース（左：時計・充電・ニュース、右：音楽・歌詞・通知）で、
         * 幅も 42〜48% 程度にしておく。
         */
        fun enterCustomEditing(
            current: LayoutConfig,
            showClock: Boolean,
            showDate: Boolean,
            showBattery: Boolean,
            showChargeEstimate: Boolean,
            showTemperature: Boolean,
            showPowerWatt: Boolean,
            showVoltage: Boolean,
            showChargeSpeed: Boolean,
            showMedia: Boolean,
            showLyrics: Boolean,
            now: Long = System.currentTimeMillis()
        ): LayoutConfig {
            if (current.preset == LayoutPreset.CUSTOM) {
                val next = if (current.freePlacement) {
                    current
                } else {
                    fillDefaultPositions(
                        current = current,
                        showClock = showClock,
                        showDate = showDate,
                        showBattery = showBattery,
                        showChargeEstimate = showChargeEstimate,
                        showTemperature = showTemperature,
                        showPowerWatt = showPowerWatt,
                        showVoltage = showVoltage,
                        showChargeSpeed = showChargeSpeed,
                        showMedia = showMedia,
                        showLyrics = showLyrics
                    )
                }
                return next.ensureActiveSlot(now).syncActiveSlot(now)
            }
            val allowed = allowedForPreset(current.preset)
            // v2.0.3: プリセットを Custom に「複製」するときは、ウィジェットの既定値＋初期位置から
            //   きれいな配置を作る（以前の Custom の値を引きずらない）。
            val portraitWidgets = HashMap<WidgetId, WidgetConfig>()
            val landscapeWidgets = HashMap<WidgetId, WidgetConfig>()
            for (id in WidgetId.ACTIVE) {
                val portraitPos = DEFAULT_POSITIONS[id]
                val landscapePos = DEFAULT_LANDSCAPE_POSITIONS[id]
                portraitWidgets[id] = WidgetConfig(
                    visible = id in allowed,
                    opacityPercent = WidgetConfig.DEFAULT_OPACITY,
                    fontScalePercent = WidgetConfig.DEFAULT_FONT_SCALE,
                    widthPercent = defaultWidthFor(id, landscape = false),
                    cardScalePercent = WidgetConfig.DEFAULT_CARD_SCALE,
                    positionXPercent = portraitPos?.first,
                    positionYPercent = portraitPos?.second
                )
                landscapeWidgets[id] = WidgetConfig(
                    visible = id in allowed,
                    opacityPercent = WidgetConfig.DEFAULT_OPACITY,
                    fontScalePercent = WidgetConfig.DEFAULT_FONT_SCALE,
                    widthPercent = defaultWidthFor(id, landscape = true),
                    cardScalePercent = WidgetConfig.DEFAULT_CARD_SCALE,
                    positionXPercent = landscapePos?.first,
                    positionYPercent = landscapePos?.second
                )
            }
            val base = current.copy(
                preset = LayoutPreset.CUSTOM,
                customOrder = current.normalizedOrder(false),
                widgets = portraitWidgets,
                landscapeOrder = current.normalizedOrder(true),
                landscapeWidgets = landscapeWidgets,
                freePlacement = true,
                portraitStacks = emptyList(),
                landscapeStacks = emptyList()
            )
            if (current.customSlots.size < MAX_SLOTS) {
                // 既存のスロットを壊さないよう、複製したプリセットは新しいスロットとして保存する。
                val id = newSlotId(now, current.customSlots)
                val slot = base.snapshotSlot(id, defaultSlotName(current.customSlots), now)
                return base.copy(
                    customSlots = current.customSlots + slot,
                    activeCustomSlotId = id
                )
            }
            // 上限に達しているときだけ、適用中（無ければ先頭）のスロットへ入れる。
            val fallbackId = current.activeCustomSlotId?.takeIf { id ->
                current.customSlots.any { it.id == id }
            } ?: current.customSlots.firstOrNull()?.id
            return base.copy(activeCustomSlotId = fallbackId)
                .ensureActiveSlot(now)
                .syncActiveSlot(now)
        }

        /** 自由配置を初めて ON にしたときの仮の位置（縦画面・横 %, 縦 %）。 */
        private val DEFAULT_POSITIONS: Map<WidgetId, Pair<Int, Int>> = mapOf(
            WidgetId.CLOCK to (50 to 1),
            WidgetId.BATTERY to (50 to 19),
            WidgetId.CHARGING to (50 to 43),
            WidgetId.MUSIC to (50 to 52),
            WidgetId.LYRICS to (50 to 66),
            WidgetId.NEWS_CARDS to (50 to 75),
            WidgetId.NEWS_TICKER to (50 to 89),
            // v2.0.5: 通知カードの既定位置は下部中央（画面下端に収まる位置）。
            WidgetId.NOTIFICATION to (50 to 86)
        )

        /**
         * v2.0.7: 横画面の自由配置の既定位置（横 %, 縦 %）。
         *
         * 横画面で重ならない2列ベース：
         *  - 左半分（中心 25%）: 時計・バッテリー/充電情報・ニュースカード
         *  - 右半分（中心 75%）: 音楽・歌詞・通知カード
         *  - 最下部: ニューステロップ（中央・幅広）
         * 幅は [LANDSCAPE_DEFAULT_WIDTHS] で 46% 前後にしている。
         */
        private val DEFAULT_LANDSCAPE_POSITIONS: Map<WidgetId, Pair<Int, Int>> = mapOf(
            WidgetId.CLOCK to (25 to 2),
            WidgetId.BATTERY to (25 to 33),
            WidgetId.CHARGING to (25 to 62),
            WidgetId.MUSIC to (75 to 2),
            WidgetId.LYRICS to (75 to 46),
            WidgetId.NEWS_CARDS to (25 to 70),
            WidgetId.NEWS_TICKER to (50 to 94),
            WidgetId.NOTIFICATION to (75 to 74)
        )

        /** 縦画面の既定の幅（%）。 */
        private val PORTRAIT_DEFAULT_WIDTHS: Map<WidgetId, Float> = mapOf(
            WidgetId.MUSIC to 96f,
            WidgetId.NEWS_CARDS to 94f,
            WidgetId.NOTIFICATION to 100f
        )

        /** v2.0.7: 横画面の既定の幅（%）。2列に収まる 42〜48% 程度。 */
        private val LANDSCAPE_DEFAULT_WIDTHS: Map<WidgetId, Float> = mapOf(
            WidgetId.CLOCK to 46f,
            WidgetId.BATTERY to 46f,
            WidgetId.CHARGING to 46f,
            WidgetId.MUSIC to 46f,
            WidgetId.LYRICS to 46f,
            WidgetId.NEWS_CARDS to 46f,
            WidgetId.NEWS_TICKER to 92f,
            WidgetId.NOTIFICATION to 46f
        )

        /** 指定した向きの既定の幅（%）。 */
        fun defaultWidthFor(id: WidgetId, landscape: Boolean): Float =
            if (landscape) LANDSCAPE_DEFAULT_WIDTHS[id] ?: 46f else PORTRAIT_DEFAULT_WIDTHS[id] ?: 100f

        /** 横画面の既定位置（null は未設定）。 */
        fun landscapeDefaultPosition(id: WidgetId): Pair<Int, Int>? =
            DEFAULT_LANDSCAPE_POSITIONS[id]

        /** 縦画面の既定位置。 */
        fun portraitDefaultPosition(id: WidgetId): Pair<Int, Int>? = DEFAULT_POSITIONS[id]

        /** 指定した向きの既定位置。 */
        fun defaultPosition(id: WidgetId, landscape: Boolean): Pair<Int, Int>? =
            if (landscape) landscapeDefaultPosition(id) else portraitDefaultPosition(id)

        /** 指定した向きの「初期値に戻す」用ウィジェット設定。 */
        fun defaultWidgetConfig(id: WidgetId, landscape: Boolean): WidgetConfig {
            val pos = defaultPosition(id, landscape)
            return WidgetConfig(
                visible = true,
                opacityPercent = WidgetConfig.DEFAULT_OPACITY,
                fontScalePercent = WidgetConfig.DEFAULT_FONT_SCALE,
                widthPercent = defaultWidthFor(id, landscape),
                cardScalePercent = WidgetConfig.DEFAULT_CARD_SCALE,
                positionXPercent = pos?.first,
                positionYPercent = pos?.second
            )
        }

        fun normalizeOrder(order: List<WidgetId>): List<WidgetId> {
            val out = ArrayList<WidgetId>(WidgetId.ACTIVE.size)
            for (id in order) {
                if (id.implemented && id !in out) out.add(id)
            }
            for (id in WidgetId.DEFAULT_ORDER) {
                if (id !in out) out.add(id)
            }
            return out
        }

        /**
         * 自由配置を ON にしたとき、位置が未設定のウィジェットへ仮の位置を入れる。
         * 縦画面・横画面の両方に、それぞれの既定位置（横画面は2列ベース）を入れる。
         */
        fun fillDefaultPositions(
            current: LayoutConfig,
            showClock: Boolean = true,
            showDate: Boolean = true,
            showBattery: Boolean = true,
            showChargeEstimate: Boolean = true,
            showTemperature: Boolean = false,
            showPowerWatt: Boolean = false,
            showVoltage: Boolean = false,
            showChargeSpeed: Boolean = false,
            showMedia: Boolean = true,
            showLyrics: Boolean = true
        ): LayoutConfig {
            val portrait = HashMap<WidgetId, WidgetConfig>()
            val landscape = HashMap<WidgetId, WidgetConfig>()
            for (id in WidgetId.ACTIVE) {
                val pCfg = current.config(id, landscape = false)
                val pos = DEFAULT_POSITIONS[id]
                portrait[id] = pCfg.copy(
                    widthPercent = if (current.widgets.containsKey(id)) {
                        pCfg.widthPercent
                    } else {
                        defaultWidthFor(id, landscape = false)
                    },
                    positionXPercent = pCfg.positionXPercent?.coerceIn(0, 100) ?: pos?.first ?: 50,
                    positionYPercent = pCfg.positionYPercent?.coerceIn(0, 100) ?: pos?.second ?: 50
                )

                val lCfg = current.landscapeWidgets[id] ?: WidgetConfig(
                    visible = pCfg.visible,
                    opacityPercent = pCfg.opacityPercent,
                    fontScalePercent = pCfg.fontScalePercent,
                    widthPercent = defaultWidthFor(id, landscape = true),
                    cardScalePercent = pCfg.cardScalePercent,
                    positionXPercent = null,
                    positionYPercent = null
                )
                val landscapePos = DEFAULT_LANDSCAPE_POSITIONS[id]
                landscape[id] = lCfg.copy(
                    widthPercent = if (current.landscapeWidgets.containsKey(id)) {
                        lCfg.widthPercent
                    } else {
                        defaultWidthFor(id, landscape = true)
                    },
                    positionXPercent = lCfg.positionXPercent?.coerceIn(0, 100) ?: landscapePos?.first ?: 50,
                    positionYPercent = lCfg.positionYPercent?.coerceIn(0, 100) ?: landscapePos?.second ?: 50
                )
            }
            return current.copy(
                widgets = portrait,
                landscapeWidgets = landscape,
                freePlacement = true
            )
        }
    }
}

/**
 * v2.0.3 / v2.0.7: 保存済みのカスタムレイアウト1つ分（スロット）。
 *
 * 1つのスロットが、縦画面（[widgets] / [customOrder]）と
 * 横画面（[landscapeWidgets] / [landscapeOrder]）をセットで持つ。
 * 縦画面・横画面それぞれの表示 ON/OFF・位置・幅・カードサイズ・文字サイズ・透明度・並び順が
 * 完全に分かれて保存される。
 */
data class CustomLayoutSlot(
    val id: String,
    val name: String,
    val customOrder: List<WidgetId> = WidgetId.DEFAULT_ORDER,
    val widgets: Map<WidgetId, WidgetConfig> = emptyMap(),
    val landscapeOrder: List<WidgetId> = WidgetId.DEFAULT_ORDER,
    val landscapeWidgets: Map<WidgetId, WidgetConfig> = emptyMap(),
    val freePlacement: Boolean = true,
    val updatedAt: Long = 0L
)

/** 実際に描画するときに解決済みのウィジェット1件。 */
data class EffectiveWidget(
    val id: WidgetId,
    val config: WidgetConfig,
    val visible: Boolean
)

/**
 * プリセット・個別設定・既存の v1.x トグルから、各ウィジェットの表示を決める（v2.0.0 / v2.0.7）。
 *
 * 既存の v1.x のトグル（showClock / showMedia / showLyrics など）は従来どおり
 * 各ウィジェットの中身の表示を制御する。プリセットは「どのウィジェットを出すか」と
 * 「並べ方」を決める。
 *
 * v2.0.7:
 *  - Custom のときだけ、指定した向き（[landscape]）の Custom 設定（表示・幅・サイズ・文字サイズ・
 *    透明度・並び順）を使う。
 *  - Music / Dashboard / Minimal などの組み込みプリセットは、Custom の設定を
 *    一切参照せず、常に [WidgetConfig.DEFAULT]（プリセット固有の既定の幅・サイズ・透明度）で描画する。
 *    これにより Custom で変えた内容が Dashboard 等に漏れない。
 */
object WidgetLayoutEngine {

    fun resolve(
        layout: LayoutConfig,
        showClock: Boolean,
        showDate: Boolean,
        showBattery: Boolean,
        showChargeEstimate: Boolean,
        showTemperature: Boolean,
        showPowerWatt: Boolean,
        showVoltage: Boolean,
        showChargeSpeed: Boolean,
        showMedia: Boolean,
        mediaActive: Boolean,
        showLyrics: Boolean,
        newsEnabled: Boolean,
        newsCardsEnabled: Boolean,
        newsTickerEnabled: Boolean,
        hasNewsCards: Boolean,
        hasNewsTicker: Boolean,
        /** v2.1.0: このレイアウトで通知カードを描画するか（受信判定とは別）。 */
        showNotification: Boolean = true,
        landscape: Boolean = false
    ): List<EffectiveWidget> {
        val preset = layout.preset
        val isCustom = preset == LayoutPreset.CUSTOM
        val order = if (isCustom) layout.normalizedOrder(landscape) else WidgetId.DEFAULT_ORDER
        val allowed: Set<WidgetId> = LayoutConfig.allowedForPreset(preset)
        return order.map { id ->
            // v2.0.7: 組み込みプリセットには Custom の設定を絶対に使わない（漏れ防止）。
            val config = if (isCustom) layout.config(id, landscape) else WidgetConfig.DEFAULT
            val contentOk = when (id) {
                WidgetId.CLOCK -> showClock || showDate
                WidgetId.BATTERY -> showBattery
                WidgetId.CHARGING -> showChargeEstimate || showTemperature ||
                    showPowerWatt || showVoltage || showChargeSpeed
                WidgetId.MUSIC -> showMedia && mediaActive
                WidgetId.LYRICS -> showLyrics && mediaActive
                WidgetId.NEWS_CARDS -> newsEnabled && newsCardsEnabled && hasNewsCards
                WidgetId.NEWS_TICKER -> newsEnabled && newsTickerEnabled && hasNewsTicker
                // v2.0.5: 通知カードは通知が無いときもプレビューで仮カードを出すため常に表示対象。
                // v2.1.0: レイアウト別の表示 ON/OFF（描画だけに使う。通知の受信判定には渡さない）。
                WidgetId.NOTIFICATION -> showNotification
                WidgetId.CALENDAR, WidgetId.WEATHER -> false
            }
            val presetOk = id in allowed && (!isCustom || config.visible)
            EffectiveWidget(id = id, config = config, visible = id.implemented && contentOk && presetOk)
        }
    }
}

/**
 * [LayoutConfig] を SharedPreferences に保存できる JSON 文字列へ変換する（v2.0.0 / v2.0.7）。
 *
 * 読み込みで壊れた値・未知の名前があった場合は、その項目だけ既定値へ戻す。
 * 全体として解釈できないときは null を返し、呼び出し側で既定のレイアウトを使う。
 *
 * v2.0.7（version 3）:
 *  - 縦画面: `customOrder` / `widgets`
 *  - 横画面: `landscapeOrder` / `landscapeWidgets`
 *  - `cardScalePercent`・小数の `widthPercent` / `fontScalePercent` を追加
 *  - 旧 version 1/2 の JSON も読める。旧 JSON は横画面の位置（positionXPercentLandscape /
 *    positionYPercentLandscape）だけがあったので、残りの設定は横画面用の既定値
 *    （幅 42〜48%・2列配置）で補う。
 *
 * v2.0.9（version 4）:
 *  - `scheduleEnabled` / `scheduleRules`（時間帯ごとのレイアウト自動切替）を追加。
 *  - 旧 version 1〜3 の JSON も読める（自動切替は OFF・ルール無しになる）。
 */
object LayoutConfigCodec {
    // v2.1.17: stackEnabled / portraitStacks / landscapeStacks を追加（旧 version 1〜5 も読める）。
    // v2.4.4: version 7。サイズの意味を「幅=枠の幅・高さ=枠の高さ・拡大はカードサイズ」に変更し、
    //   旧 version 1〜6 の (heightPercent, cardScalePercent) を同じ見た目になる値へ読み替える。
    private const val VERSION = 7
    internal const val LEGACY_SIZING_MAX_VERSION = 6

    fun encode(layout: LayoutConfig): String {
        val root = JSONObject()
        root.put("version", VERSION)
        root.put("preset", layout.preset.name)
        root.put("freePlacement", layout.freePlacement)
        root.put("snapEnabled", layout.snapEnabled)
        root.put("customOrder", encodeOrder(layout.normalizedOrder(false)))
        root.put("widgets", encodeWidgets(layout.widgets))
        root.put("landscapeOrder", encodeOrder(layout.normalizedOrder(true)))
        root.put("landscapeWidgets", encodeWidgets(layout.landscapeWidgets))
        layout.activeCustomSlotId?.let { root.put("activeCustomSlotId", it) }
        val slots = JSONArray()
        layout.customSlots.take(LayoutConfig.MAX_SLOTS).forEach { slot ->
            slots.put(JSONObject().apply {
                put("id", slot.id)
                put("name", slot.name)
                put("freePlacement", slot.freePlacement)
                put("updatedAt", slot.updatedAt)
                put("customOrder", encodeOrder(LayoutConfig.normalizeOrder(slot.customOrder)))
                put("widgets", encodeWidgets(slot.widgets))
                put("landscapeOrder", encodeOrder(LayoutConfig.normalizeOrder(slot.landscapeOrder)))
                put("landscapeWidgets", encodeWidgets(slot.landscapeWidgets))
            })
        }
        root.put("customSlots", slots)
        // v2.0.9: 時間帯によるレイアウト自動切替
        root.put("scheduleEnabled", layout.scheduleEnabled)
        val rules = JSONArray()
        layout.scheduleRules.take(LayoutSchedule.MAX_RULES).forEach { rule ->
            rules.put(JSONObject().apply {
                put("id", rule.id)
                put("enabled", rule.enabled)
                put("startMinutes", rule.safeStart)
                put("endMinutes", rule.safeEnd)
                put("targetPreset", rule.targetPreset.name)
                rule.slotIdOrNull?.let { put("targetSlotId", it) }
            })
        }
        root.put("scheduleRules", rules)
        // v2.1.17: カードの合体（ウィジェットスタック）
        root.put("stackEnabled", layout.stackEnabled)
        root.put("portraitStacks", encodeStacks(layout.portraitStacks))
        root.put("landscapeStacks", encodeStacks(layout.landscapeStacks))
        return root.toString()
    }

    private fun encodeStacks(stacks: List<WidgetStack>): JSONArray {
        val arr = JSONArray()
        stacks.take(LayoutConfig.MAX_STACKS).forEach { stack ->
            arr.put(JSONObject().apply {
                put("id", stack.id)
                put("members", JSONArray().apply { stack.members.forEach { put(it.name) } })
                put("positionXPercent", stack.positionXPercent.coerceIn(0, 100))
                put("positionYPercent", stack.positionYPercent.coerceIn(0, 100))
            })
        }
        return arr
    }

    private fun decodeStacks(array: JSONArray?, validIds: List<WidgetId>): List<WidgetStack> {
        if (array == null) return emptyList()
        val raw = ArrayList<WidgetStack>()
        for (i in 0 until array.length()) {
            val o = array.optJSONObject(i) ?: continue
            val membersArr = o.optJSONArray("members") ?: continue
            val members = ArrayList<WidgetId>()
            for (j in 0 until membersArr.length()) {
                WidgetId.fromName(membersArr.optString(j, "").ifBlank { null })?.let { members.add(it) }
            }
            if (members.isEmpty()) continue
            raw.add(
                WidgetStack(
                    id = o.optString("id", "").trim(),
                    members = members,
                    positionXPercent = o.optInt("positionXPercent", 50).coerceIn(0, 100),
                    positionYPercent = o.optInt("positionYPercent", 50).coerceIn(0, 100)
                )
            )
        }
        return LayoutConfig.sanitizeStacks(raw, validIds)
    }

    fun decode(raw: String?): LayoutConfig? {
        if (raw.isNullOrBlank()) return null
        return try {
            val root = JSONObject(raw)
            val storedVersion = root.optInt("version", 0)
            val preset = LayoutPreset.fromName(root.optString("preset", "").ifBlank { null })
                ?: LayoutPreset.DASHBOARD
            val order = decodeOrder(root.optJSONArray("customOrder"))
            val widgetsObj = root.optJSONObject("widgets")
            val widgets = decodeWidgets(widgetsObj)
            val landscapeWidgets = if (root.has("landscapeWidgets")) {
                decodeWidgets(root.optJSONObject("landscapeWidgets"))
            } else {
                deriveLandscapeWidgets(widgetsObj, widgets)
            }
            val landscapeOrder = if (root.has("landscapeOrder")) {
                decodeOrder(root.optJSONArray("landscapeOrder"))
            } else {
                order
            }
            val slots = ArrayList<CustomLayoutSlot>()
            val slotsArray = root.optJSONArray("customSlots")
            if (slotsArray != null) {
                for (i in 0 until slotsArray.length()) {
                    if (slots.size >= LayoutConfig.MAX_SLOTS) break
                    val o = slotsArray.optJSONObject(i) ?: continue
                    val id = o.optString("id", "").trim()
                    if (id.isEmpty() || slots.any { it.id == id }) continue
                    val name = o.optString("name", "").trim().ifEmpty { "カスタム ${slots.size + 1}" }
                        .take(LayoutConfig.MAX_SLOT_NAME_LENGTH)
                    val slotWidgetsObj = o.optJSONObject("widgets")
                    val slotWidgets = decodeWidgets(slotWidgetsObj)
                    val slotLandscapeWidgets = if (o.has("landscapeWidgets")) {
                        decodeWidgets(o.optJSONObject("landscapeWidgets"))
                    } else {
                        deriveLandscapeWidgets(slotWidgetsObj, slotWidgets)
                    }
                    val slotOrder = decodeOrder(o.optJSONArray("customOrder"))
                    val slotLandscapeOrder = if (o.has("landscapeOrder")) {
                        decodeOrder(o.optJSONArray("landscapeOrder"))
                    } else {
                        slotOrder
                    }
                    slots.add(
                        CustomLayoutSlot(
                            id = id,
                            name = name,
                            customOrder = LayoutConfig.normalizeOrder(slotOrder),
                            widgets = slotWidgets,
                            landscapeOrder = LayoutConfig.normalizeOrder(slotLandscapeOrder),
                            landscapeWidgets = slotLandscapeWidgets,
                            freePlacement = o.optBoolean("freePlacement", true),
                            updatedAt = o.optLong("updatedAt", 0L)
                        )
                    )
                }
            }
            val activeId = root.optString("activeCustomSlotId", "").trim()
                .ifEmpty { null }
                ?.takeIf { candidate -> slots.any { it.id == candidate } }
            // v2.0.9: 時間帯によるレイアウト自動切替（旧 JSON には無いので既定は OFF・ルール無し）。
            val scheduleRules = ArrayList<LayoutScheduleRule>()
            val rulesArray = root.optJSONArray("scheduleRules")
            if (rulesArray != null) {
                for (i in 0 until rulesArray.length()) {
                    if (scheduleRules.size >= LayoutSchedule.MAX_RULES) break
                    val o = rulesArray.optJSONObject(i) ?: continue
                    val rawStart = o.optInt("startMinutes", -1)
                    val rawEnd = o.optInt("endMinutes", -1)
                    if (rawStart !in 0 until LayoutSchedule.MINUTES_PER_DAY) continue
                    if (rawEnd !in 0 until LayoutSchedule.MINUTES_PER_DAY) continue
                    var ruleId = o.optString("id", "").trim().ifEmpty { "rule_$i" }
                    var suffix = 1
                    while (scheduleRules.any { it.id == ruleId }) {
                        ruleId = "${ruleId}_${suffix++}"
                    }
                    val rawPreset = LayoutPreset.fromName(
                        o.optString("targetPreset", "").ifBlank { null }
                    ) ?: LayoutPreset.DASHBOARD
                    val rawSlotId = o.optString("targetSlotId", "").trim().ifEmpty { null }
                    val validSlotId = rawSlotId?.takeIf { candidate -> slots.any { it.id == candidate } }
                    val targetPreset = if (validSlotId != null) LayoutPreset.CUSTOM else rawPreset
                    scheduleRules.add(
                        LayoutScheduleRule(
                            id = ruleId,
                            enabled = o.optBoolean("enabled", true),
                            startMinutes = rawStart,
                            endMinutes = rawEnd,
                            targetPreset = targetPreset,
                            targetSlotId = validSlotId
                        )
                    )
                }
            }
            val normalizedPortraitOrder = LayoutConfig.normalizeOrder(order)
            val normalizedLandscapeOrder = LayoutConfig.normalizeOrder(landscapeOrder)
            // v2.1.17: スタック（旧 JSON には無いので空、stackEnabled の既定は true）。
            val portraitStacks = decodeStacks(root.optJSONArray("portraitStacks"), normalizedPortraitOrder)
            val landscapeStacks = decodeStacks(root.optJSONArray("landscapeStacks"), normalizedLandscapeOrder)
            // v2.4.4: 旧方式（version 6 以下）のサイズ設定を、新方式でも同じ見た目になる値へ移行する。
            val migratedWidgets = if (storedVersion <= LEGACY_SIZING_MAX_VERSION) {
                WidgetSizingMigration.migrateWidgetMap(widgets, portraitStacks, landscape = false)
            } else {
                widgets
            }
            val migratedLandscapeWidgets = if (storedVersion <= LEGACY_SIZING_MAX_VERSION) {
                WidgetSizingMigration.migrateWidgetMap(landscapeWidgets, landscapeStacks, landscape = true)
            } else {
                landscapeWidgets
            }
            val migratedSlots = if (storedVersion <= LEGACY_SIZING_MAX_VERSION) {
                slots.map { slot ->
                    slot.copy(
                        widgets = WidgetSizingMigration.migrateWidgetMap(slot.widgets, emptyList(), landscape = false),
                        landscapeWidgets = WidgetSizingMigration.migrateWidgetMap(
                            slot.landscapeWidgets, emptyList(), landscape = true
                        )
                    )
                }
            } else {
                slots
            }
            return LayoutConfig(
                preset = preset,
                customOrder = normalizedPortraitOrder,
                widgets = migratedWidgets,
                landscapeOrder = normalizedLandscapeOrder,
                landscapeWidgets = migratedLandscapeWidgets,
                freePlacement = root.optBoolean("freePlacement", false),
                snapEnabled = root.optBoolean("snapEnabled", true),
                customSlots = migratedSlots,
                activeCustomSlotId = activeId,
                scheduleEnabled = root.optBoolean("scheduleEnabled", false),
                scheduleRules = scheduleRules,
                stackEnabled = root.optBoolean("stackEnabled", true),
                portraitStacks = portraitStacks,
                landscapeStacks = landscapeStacks
            )
        } catch (_: Throwable) {
            null
        }
    }

    private fun encodeOrder(order: List<WidgetId>): JSONArray {
        val arr = JSONArray()
        order.forEach { arr.put(it.name) }
        return arr
    }

    private fun encodeWidgets(configs: Map<WidgetId, WidgetConfig>): JSONObject {
        val widgets = JSONObject()
        for (id in WidgetId.ACTIVE) {
            val cfg = configs[id] ?: WidgetConfig.DEFAULT
            widgets.put(id.name, JSONObject().apply {
                put("visible", cfg.visible)
                put("opacityPercent", WidgetConfig.clampOpacity(cfg.opacityPercent.toFloat()).roundToInt())
                put("fontScalePercent", WidgetConfig.clampFontScale(cfg.fontScalePercent).toDouble())
                put("widthPercent", WidgetConfig.clampWidth(cfg.widthPercent).toDouble())
                put("heightPercent", WidgetConfig.clampHeight(cfg.heightPercent).toDouble())
                put("cardScalePercent", WidgetConfig.clampCardScale(cfg.cardScalePercent).toDouble())
                cfg.positionXPercent?.let { put("positionXPercent", it.coerceIn(0, 100)) }
                cfg.positionYPercent?.let { put("positionYPercent", it.coerceIn(0, 100)) }
            })
        }
        return widgets
    }

    private fun decodeOrder(orderArray: JSONArray?): List<WidgetId> {
        val order = ArrayList<WidgetId>()
        if (orderArray != null) {
            for (i in 0 until orderArray.length()) {
                WidgetId.fromName(orderArray.optString(i, "").ifBlank { null })?.let { order.add(it) }
            }
        }
        return order
    }

    private fun decodeWidgets(widgetsObj: JSONObject?): Map<WidgetId, WidgetConfig> {
        val widgets = HashMap<WidgetId, WidgetConfig>()
        if (widgetsObj == null) return widgets
        for (id in WidgetId.ACTIVE) {
            val o = widgetsObj.optJSONObject(id.name) ?: continue
            widgets[id] = decodeWidgetConfig(o)
        }
        return widgets
    }

    private fun decodeWidgetConfig(o: JSONObject): WidgetConfig {
        val x = if (o.has("positionXPercent") && !o.isNull("positionXPercent")) {
            o.optInt("positionXPercent", 50).coerceIn(0, 100)
        } else {
            null
        }
        val y = if (o.has("positionYPercent") && !o.isNull("positionYPercent")) {
            o.optInt("positionYPercent", 50).coerceIn(0, 100)
        } else {
            null
        }
        return WidgetConfig(
            visible = o.optBoolean("visible", true),
            opacityPercent = WidgetConfig.clampOpacity(
                o.optDouble("opacityPercent", WidgetConfig.DEFAULT_OPACITY.toDouble()).toFloat()
            ).roundToInt(),
            fontScalePercent = WidgetConfig.clampFontScale(
                o.optDouble("fontScalePercent", WidgetConfig.DEFAULT_FONT_SCALE.toDouble()).toFloat()
            ),
            widthPercent = WidgetConfig.clampWidth(
                o.optDouble("widthPercent", WidgetConfig.DEFAULT_WIDTH.toDouble()).toFloat()
            ),
            heightPercent = WidgetConfig.clampHeight(
                o.optDouble("heightPercent", WidgetConfig.DEFAULT_HEIGHT.toDouble()).toFloat()
            ),
            cardScalePercent = WidgetConfig.clampCardScale(
                o.optDouble("cardScalePercent", WidgetConfig.DEFAULT_CARD_SCALE.toDouble()).toFloat()
            ),
            positionXPercent = x,
            positionYPercent = y
        )
    }

    /**
     * v2.0.6 以前の JSON（横画面の位置だけ別持ち）から、横画面用のウィジェット設定を作る。
     * 幅・カードサイズは横画面の既定値（46%前後）にし、位置は旧来の横画面位置があればそれを使う。
     */
    private fun deriveLandscapeWidgets(
        legacyWidgetsObj: JSONObject?,
        portrait: Map<WidgetId, WidgetConfig>
    ): Map<WidgetId, WidgetConfig> {
        val out = HashMap<WidgetId, WidgetConfig>()
        if (legacyWidgetsObj == null) return out
        for (id in WidgetId.ACTIVE) {
            val o = legacyWidgetsObj.optJSONObject(id.name) ?: continue
            val base = portrait[id] ?: WidgetConfig.DEFAULT
            val lx = if (o.has("positionXPercentLandscape") && !o.isNull("positionXPercentLandscape")) {
                o.optInt("positionXPercentLandscape", 50).coerceIn(0, 100)
            } else {
                null
            }
            val ly = if (o.has("positionYPercentLandscape") && !o.isNull("positionYPercentLandscape")) {
                o.optInt("positionYPercentLandscape", 50).coerceIn(0, 100)
            } else {
                null
            }
            val defaultPos = LayoutConfig.landscapeDefaultPosition(id)
            out[id] = WidgetConfig(
                visible = base.visible,
                opacityPercent = base.opacityPercent,
                fontScalePercent = base.fontScalePercent,
                widthPercent = LayoutConfig.defaultWidthFor(id, landscape = true),
                cardScalePercent = WidgetConfig.DEFAULT_CARD_SCALE,
                positionXPercent = lx ?: defaultPos?.first,
                positionYPercent = ly ?: defaultPos?.second
            )
        }
        return out
    }
}

/** ログや表示用の短い文字列（例：`custom:clock,music`）を作る補助。 */
internal fun LayoutConfig.debugSignature(): String =
    preset.name.lowercase(Locale.US) + ":" + normalizedOrder().joinToString(",") { it.name.lowercase(Locale.US) }
