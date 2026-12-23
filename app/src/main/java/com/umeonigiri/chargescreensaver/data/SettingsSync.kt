package com.umeonigiri.chargescreensaver.data

/**
 * 本番と疑似の設定を「同時に」変える（v1.8.1）。
 *
 * 依頼：「疑似、本番共に設定を変更するボタンを追加(押したら変更が自動的に両方に反映される)」。
 *
 * v1.4.8 から本番（DreamService）と疑似（プレビュー）の設定は別々のファイルに分かれていて、
 * 片方ずつ編集するか、「いまの設定を相手へコピー」で丸ごと揃えるしかなかった。
 * ここでは「編集中の基準」と「両方に同時に反映するか」を [SettingsEditing] にまとめ、
 * 変更の適用先（1つ or 2つ）を純粋なロジックとして決められるようにする。
 */
data class SettingsEditing(
    /** 表示の基準にするプロファイル（「両方」のときも、画面に出す現在値はこの側から読む）。 */
    val base: SettingsProfile = SettingsProfile.REAL_SCREENSAVER,
    /** 変更を本番・疑似の両方へ自動で反映するか。 */
    val syncBoth: Boolean = false
) {

    /** カードの見出し。 */
    val title: String
        get() = if (syncBoth) "本番と疑似（同時に変更）" else base.label

    /** バッジの文言（例：「編集中 · 本番＋疑似」）。 */
    val badgeLabel: String
        get() = if (syncBoth) "編集中 · 本番＋疑似" else "編集中 · ${base.shortLabel}"

    /** カードの説明。 */
    val description: String
        get() = if (syncBoth) {
            "充電中に出る本番の画面と、アプリの「プレビュー」の両方に、同じ変更を自動で保存します"
        } else {
            base.description
        }

    companion object {
        /** 3つ目の選択肢（本番・疑似の両方）。 */
        const val BOTH_LABEL = "両方"
    }
}

/**
 * 「本番・疑似を同時に変更」の当てはめ方（Android に依存しない純粋なロジック）。
 *
 * 大事なのは、**変えていない項目の違いは壊さない**こと。両方の設定を丸ごと置き換えるのではなく、
 * 変更関数（[transform]）をそれぞれの現在値へ適用する。たとえば本番だけ明るさが 0.5、
 * 疑似が 0.8 のときに「歌詞をOFF」へ変えても、明るさはそれぞれのまま残り、歌詞だけが両方でOFFになる。
 */
object SettingsSync {

    /** 本番と疑似の両方（表示順）。 */
    val BOTH: List<SettingsProfile> =
        listOf(SettingsProfile.REAL_SCREENSAVER, SettingsProfile.PSEUDO_SCREENSAVER)

    /**
     * 変更関数を本番と疑似の両方へ適用した結果（v1.8.1）。
     *
     * 戻り値は `real to pseudo`。それぞれの現在値に [transform] を当てるので、
     * その設定で違っていた他の項目は、そのまま違ったまま残る。
     */
    fun applyToBoth(
        real: AppSettings,
        pseudo: AppSettings,
        transform: (AppSettings) -> AppSettings
    ): Pair<AppSettings, AppSettings> = transform(real) to transform(pseudo)

    /**
     * いまの設定が両方で同じかどうか（「両方」を選んだときに案内を出し分けるため）。
     * すべての項目を比べるのではなく、画面で「同じ内容」と言えるかの目安に使う。
     */
    fun isSame(real: AppSettings, pseudo: AppSettings): Boolean = real == pseudo
}
