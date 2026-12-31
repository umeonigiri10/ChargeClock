package com.umeonigiri.chargescreensaver.data

/**
 * デザインまわりの設定（v1.8.0 / v1.8.1）。
 *
 * 依頼：「MaterialYouの色をアルバムのジャケット色ベースにできる設定と
 * メイン画面の時でもジャケット色のアンビエントにできる設定を追加して」
 * 「デザインタブを新しく追加し、そこに色の調整とかをまとめて」。
 *
 * v1.8.1：「あとアンビエントをもう少し強化したい」「たとえば音に合わせて動くとか」。
 *  - [ambientAudioReactive]: 再生中の音（オーディオビジュアライザーの帯域）に合わせて
 *    アンビエントを脈打たせるか（既定ON）
 *  - [ambientStrength]: アンビエントの強さ（控えめ／標準／くっきり）
 *
 * 設定画面の「デザイン」タブにまとめる項目を持つ。
 *  - [MaterialYouSource]: Material You の色を何から作るか（壁紙／ジャケット）
 *  - [showMainAmbient]: 通常のスクリーンセーバー画面でもジャケット色のアンビエントを出すか
 *  - [ambientAudioReactive] / [ambientStrength]: アンビエントの動きと濃さ（v1.8.1）
 *
 * 既定値は「これまでの見た目を大きく変えない」側（オーディオ連動ON・標準の濃さ）にして、
 * アップデートしても今までの画面が急に変わらないようにしている。
 * ただし通常画面のアンビエントだけは、v1.9.2 で既定を ON にした
 * （依頼：「アンビエント反映されてないんだよね」。既存の端末も一度だけ ON にするため、
 * [DesignPreferencesStorage.KEY_MAIN_AMBIENT_DEFAULT_ON] で移行済みかを見分ける）。
 * v2.5.29: Material You のベースカラーの既定を **ジャケット色ベース**（[MaterialYouSource.ALBUM_ART]）
 * に変更した（依頼：公開版で「ジャケット色ベース」にしても設定画面・at Music のテーマ色が
 * 壁紙ベースのまま変わらない／初期値もジャケット色ベースに）。
 * 本番 `charge_clock_prefs` と疑似 `charge_clock_pseudo_prefs` の両方に保存する。
 */

/** Material You のカラーソース（v1.8.0）。 */
enum class MaterialYouSource(val label: String, val description: String) {
    /** 端末の壁紙から作る（従来の動き）。 */
    WALLPAPER("壁紙ベース", "端末の壁紙から色を作ります"),

    /** 再生中のアルバムジャケットから作る（v2.5.29 からの既定。ジャケットが無い・白黒のときは壁紙へ戻る）。 */
    ALBUM_ART("ジャケット色ベース", "再生中のジャケットから色を作ります。ジャケットが無い・白黒のときは壁紙の色に戻ります");
}

/**
 * アンビエントの強さ（v1.8.1）。
 *
 * 依頼の「アンビエントをもう少し強化したい」に対して、まず全体を少しだけ濃くし、
 * そのうえで「強すぎる／控えめがいい」を選べるようにしたもの。
 * [alphaScale] はアンビエントの色の濃さ（主色・アクセント・光）に掛ける倍率で、
 * [pulseScale] は音に合わせた動きの大きさに掛ける倍率。
 * 文字や白いUIの視認性・AMOLED の黒の締まりを保つため、くっきりでも [1.35] 倍までにする。
 */
enum class AmbientStrength(
    val label: String,
    val alphaScale: Float,
    val pulseScale: Float,
    val description: String
) {
    /** 控えめ（黒の締まりを優先したいとき）。 */
    SUBTLE("控えめ", 0.78f, 0.6f, "ジャケットの色を薄く敷きます（黒の締まりを優先）"),

    /** 標準（これまでの少し上）。 */
    STANDARD("標準", 1f, 1f, "ジャケットの色がほどよく溶け合います"),

    /** くっきり（色をしっかり見せたいとき）。 */
    STRONG("くっきり", 1.32f, 1.35f, "ジャケットの色をしっかり見せます（文字は白のまま）");

    companion object {
        val DEFAULT = STANDARD
    }
}

/**
 * デザインタブの設定をひとまとめにしたもの（[AppSettings] の項目と1対1）。
 */
data class DesignPreferences(
    /** Material You の色の作り方（壁紙／ジャケット。v2.5.29 からの既定はジャケット色ベース）。 */
    val materialYouSource: MaterialYouSource = MaterialYouSource.ALBUM_ART,
    /**
     * 通常画面（メインのスクリーンセーバー）にもジャケット色のアンビエントを出すか。
     * v1.9.2: 既定を ON にした（アンビエントが「反映されていない」と言われていたため）。
     */
    val showMainAmbient: Boolean = true,
    /** v1.8.1: 再生中の音に合わせてアンビエントを動かすか。 */
    val ambientAudioReactive: Boolean = true,
    /** v1.8.1: アンビエントの強さ（控えめ／標準／くっきり）。 */
    val ambientStrength: AmbientStrength = AmbientStrength.DEFAULT
)

/**
 * デザイン設定の SharedPreferences への読み書きを、Android に依存しない形で切り出したもの。
 *
 * `LyricsPreferencesStorage` などと同じく、読み込みはキーごとの取得関数、
 * 書き込みは保存するキーと値の対応表を返す。保存値が壊れていても既定値へ戻す。
 */
object DesignPreferencesStorage {
    /** Material You のカラーソース（`WALLPAPER` / `ALBUM_ART`）。 */
    const val KEY_MATERIAL_YOU_SOURCE = "materialYouSource"

    /** メイン画面のジャケット色アンビエント（ON/OFF）。 */
    const val KEY_SHOW_MAIN_AMBIENT = "showMainAmbient"

    /** 音に合わせてアンビエントを動かす（ON/OFF・v1.8.1）。 */
    const val KEY_AMBIENT_AUDIO_REACTIVE = "ambientAudioReactive"

    /** アンビエントの強さ（`SUBTLE` / `STANDARD` / `STRONG`・v1.8.1）。 */
    const val KEY_AMBIENT_STRENGTH = "ambientStrength"

    /**
     * v1.9.2: 通常画面のアンビエントを既定 ON にする移行を済ませたか。
     *
     * このキーが無い端末（v1.9.1 までから上げた端末）は、保存済みの値が OFF でも
     * 一度だけ ON にして `showMainAmbient` を書き直す。以降はユーザーの選択（OFF）を尊重する。
     */
    const val KEY_MAIN_AMBIENT_DEFAULT_ON = "showMainAmbientDefaultOn"

    fun read(
        getBoolean: (String, Boolean) -> Boolean,
        getString: (String) -> String?
    ): DesignPreferences = DesignPreferences(
        materialYouSource = enumOrDefault(
            name = getString(KEY_MATERIAL_YOU_SOURCE),
            fallback = MaterialYouSource.ALBUM_ART
        ),
        showMainAmbient = getBoolean(KEY_SHOW_MAIN_AMBIENT, true),
        // v1.8.1: 未保存の端末（アップデート直後）はオーディオ連動ON・標準の濃さで始める
        ambientAudioReactive = getBoolean(KEY_AMBIENT_AUDIO_REACTIVE, true),
        ambientStrength = enumOrDefault(
            name = getString(KEY_AMBIENT_STRENGTH),
            fallback = AmbientStrength.DEFAULT
        )
    )

    fun writeBooleans(preferences: DesignPreferences): Map<String, Boolean> = mapOf(
        KEY_SHOW_MAIN_AMBIENT to preferences.showMainAmbient,
        KEY_AMBIENT_AUDIO_REACTIVE to preferences.ambientAudioReactive,
        // v1.9.2: 保存した時点で「既定 ON への移行」は済み（以降はユーザーの選択に従う）
        KEY_MAIN_AMBIENT_DEFAULT_ON to true
    )

    /**
     * v1.9.2: 保存済みのデザイン設定に、既定 ON への移行を一度だけ当てる。
     *
     * @param saved 保存済みの値
     * @param migrated すでに移行済みか（[KEY_MAIN_AMBIENT_DEFAULT_ON] があるか）
     */
    fun withMainAmbientDefaultOn(saved: DesignPreferences, migrated: Boolean): DesignPreferences =
        if (migrated) saved else saved.copy(showMainAmbient = true)

    fun writeStrings(preferences: DesignPreferences): Map<String, String> = mapOf(
        KEY_MATERIAL_YOU_SOURCE to preferences.materialYouSource.name,
        KEY_AMBIENT_STRENGTH to preferences.ambientStrength.name
    )

    /**
     * 保存された名前から enum を戻す。未保存・改名後の古い値・壊れた値はすべて [fallback]。
     */
    inline fun <reified T : Enum<T>> enumOrDefault(name: String?, fallback: T): T =
        name?.let { runCatching { enumValueOf<T>(it) }.getOrNull() } ?: fallback
}
